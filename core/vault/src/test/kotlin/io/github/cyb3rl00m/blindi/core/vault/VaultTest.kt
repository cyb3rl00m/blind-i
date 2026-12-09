package io.github.cyb3rl00m.blindi.core.vault

import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import javax.crypto.AEADBadTagException

class VaultTest {

    /** Stand-in for Android Keystore: AES-GCM with a key that exists only in this object. */
    private class FakeWrapper : KeyWrapper {
        var key: ByteArray? = VaultCrypto.randomBytes(32)
        override fun wrap(plain: ByteArray) = VaultCrypto.seal(key!!, plain, "wrap".toByteArray())
        override fun unwrap(blob: ByteArray) = VaultCrypto.open(key ?: error("gone"), blob, "wrap".toByteArray())
        override fun destroy() { key = null }
    }

    private lateinit var dir: File
    private var clock = 1_000_000L
    private lateinit var wrapper: FakeWrapper
    private lateinit var store: VaultStore

    @Before
    fun setUp() {
        dir = Files.createTempDirectory("vault").toFile()
        wrapper = FakeWrapper()
        store = VaultStore(File(dir, "v"), wrapper, { clock }, iterations = 1_000)
    }

    @After
    fun tearDown() {
        dir.deleteRecursively()
    }

    private fun roundTrip(size: Int) {
        val data = VaultCrypto.randomBytes(size)
        val mk = VaultCrypto.randomBytes(32)
        val id = VaultCrypto.randomBytes(16)
        val enc = ByteArrayOutputStream()
        assertEquals(size.toLong(), VaultCrypto.encryptFile(mk, id, ByteArrayInputStream(data), enc))
        val dec = ByteArrayOutputStream()
        VaultCrypto.decryptFile(mk, id, ByteArrayInputStream(enc.toByteArray()), dec)
        assertArrayEquals(data, dec.toByteArray())
    }

    @Test
    fun streamEncryption_roundTripsAtChunkBoundaries() {
        listOf(0, 1, VaultCrypto.CHUNK - 1, VaultCrypto.CHUNK, VaultCrypto.CHUNK + 1, 3 * VaultCrypto.CHUNK).forEach(::roundTrip)
    }

    @Test
    fun tamperingTruncationAndWrongEntry_areDetected() {
        val mk = VaultCrypto.randomBytes(32)
        val id = VaultCrypto.randomBytes(16)
        val enc = ByteArrayOutputStream().also {
            VaultCrypto.encryptFile(mk, id, ByteArrayInputStream(VaultCrypto.randomBytes(2 * VaultCrypto.CHUNK + 10)), it)
        }.toByteArray()

        val flipped = enc.copyOf().also { it[it.size - 5] = (it[it.size - 5].toInt() xor 1).toByte() }
        assertThrows(Exception::class.java) { VaultCrypto.decryptFile(mk, id, ByteArrayInputStream(flipped), ByteArrayOutputStream()) }

        // Drop the final chunk exactly at a chunk boundary: the "last" flag no longer matches.
        val header = 4 + 1 + 16 + 2 + (12 + 32 + 16) + 7
        val truncated = enc.copyOf(header + 2 * (VaultCrypto.CHUNK + 16))
        assertThrows(Exception::class.java) { VaultCrypto.decryptFile(mk, id, ByteArrayInputStream(truncated), ByteArrayOutputStream()) }

        assertThrows(Exception::class.java) {
            VaultCrypto.decryptFile(mk, VaultCrypto.randomBytes(16), ByteArrayInputStream(enc), ByteArrayOutputStream())
        }
        assertThrows(AEADBadTagException::class.java) {
            VaultCrypto.decryptFile(VaultCrypto.randomBytes(32), id, ByteArrayInputStream(enc), ByteArrayOutputStream())
        }
    }

    @Test
    fun ciphertextContainsNoPlaintextOrNames() {
        val session = store.create("correct horse".toCharArray())
        val secret = "MY-SECRET-CONTENT-12345".repeat(10).toByteArray()
        session.import("passport-scan.txt", "text/plain", ByteArrayInputStream(secret), 1)
        val everything = File(dir, "v").walkTopDown().filter { it.isFile }.map { it.readBytes() }.reduce { a, b -> a + b }
        val text = String(everything, Charsets.ISO_8859_1)
        assertFalse(text.contains("MY-SECRET-CONTENT"))
        assertFalse(text.contains("passport-scan"))
    }

    @Test
    fun createImportLockUnlockExport() {
        val session = store.create("correct horse".toCharArray())
        val data = "hello vault".toByteArray()
        val entry = session.import("note.txt", "text/plain", ByteArrayInputStream(data), 42)
        session.close()
        assertFalse(session.isOpen)

        val result = store.unlock("correct horse".toCharArray())
        assertTrue(result is UnlockResult.Success)
        val reopened = (result as UnlockResult.Success).session
        assertEquals(listOf(entry), reopened.entries())
        assertArrayEquals(data, reopened.readBytes(entry))

        reopened.delete(entry)
        assertTrue(reopened.entries().isEmpty())
    }

    @Test
    fun wrongPassphrase_countsFailures_andLocksOutAfterFreeAttempts() {
        store.create("right".toCharArray()).close()
        repeat(Lockout.FREE_ATTEMPTS - 1) {
            val r = store.unlock("wrong".toCharArray()) as UnlockResult.WrongPassphrase
            assertEquals(clock, r.lockedUntil)
        }
        val fifth = store.unlock("wrong".toCharArray()) as UnlockResult.WrongPassphrase
        assertEquals(clock + 30_000, fifth.lockedUntil)
        assertTrue(store.unlock("right".toCharArray()) is UnlockResult.LockedOut)

        clock += 30_001
        assertTrue(store.unlock("right".toCharArray()) is UnlockResult.Success)
        assertEquals(0, Lockout.delayMs(0))
        assertEquals(60_000, Lockout.delayMs(6))
        assertEquals(24 * 60 * 60 * 1000L, Lockout.delayMs(40))
    }

    @Test
    fun changePassphrase_keepsFiles() {
        val session = store.create("old pass".toCharArray())
        val entry = session.import("a", "text/plain", ByteArrayInputStream(byteArrayOf(1, 2, 3)), 0)
        store.changePassphrase(session, "new pass".toCharArray())
        session.close()
        assertTrue(store.unlock("old pass".toCharArray()) is UnlockResult.WrongPassphrase)
        val s = (store.unlock("new pass".toCharArray()) as UnlockResult.Success).session
        assertArrayEquals(byteArrayOf(1, 2, 3), s.readBytes(entry))
    }

    @Test
    fun lostKeystoreKey_isReportedNotCrashed_andDestroyRemovesEverything() {
        store.create("pass".toCharArray()).close()
        wrapper.key = null
        assertEquals(UnlockResult.KeyLost, store.unlock("pass".toCharArray()))
        store.destroy()
        assertFalse(store.exists())
        assertFalse(File(dir, "v").exists())
    }
}
