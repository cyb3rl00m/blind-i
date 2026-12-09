package io.github.cyb3rl00m.blindi.core.vault

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import javax.crypto.AEADBadTagException

/** Second layer around the passphrase-wrapped master key. On Android this is a non-exportable Keystore key. */
interface KeyWrapper {
    fun wrap(plain: ByteArray): ByteArray
    fun unwrap(blob: ByteArray): ByteArray
    fun destroy()
}

data class VaultEntry(val id: String, val name: String, val mimeType: String, val size: Long, val addedAt: Long)

sealed interface UnlockResult {
    class Success(val session: VaultSession) : UnlockResult
    data class WrongPassphrase(val failures: Int, val lockedUntil: Long) : UnlockResult
    data class LockedOut(val until: Long) : UnlockResult

    /** The Keystore key is gone (for example after a device reset). The vault cannot be opened again. */
    data object KeyLost : UnlockResult
}

object Lockout {
    const val FREE_ATTEMPTS = 5
    private const val BASE_MS = 30_000L
    private const val MAX_MS = 24 * 60 * 60 * 1000L

    /** Delay after [failures] consecutive wrong passphrases: none for the first 5, then 30 s doubling up to 24 h. */
    fun delayMs(failures: Int): Long {
        if (failures < FREE_ATTEMPTS) return 0
        val shift = (failures - FREE_ATTEMPTS).coerceAtMost(20)
        return (BASE_MS shl shift).coerceAtMost(MAX_MS)
    }
}

/**
 * Encrypted file vault in private app storage. Only random IDs and ciphertext are written to disk:
 * file names, types and sizes live in an encrypted index.
 */
class VaultStore(
    private val dir: File,
    private val wrapper: KeyWrapper,
    private val now: () -> Long = System::currentTimeMillis,
    private val iterations: Int = DEFAULT_ITERATIONS,
) {
    private val metaFile get() = File(dir, "vault.meta")
    private val lockFile get() = File(dir, "lockout")
    internal val indexFile get() = File(dir, "index.bin")
    internal val filesDir get() = File(dir, "files")

    fun exists(): Boolean = metaFile.exists()

    fun create(passphrase: CharArray): VaultSession {
        check(!exists()) { "A vault already exists" }
        filesDir.mkdirs()
        val masterKey = VaultCrypto.randomBytes(VaultCrypto.KEY_BYTES)
        writeMeta(masterKey, passphrase)
        val session = VaultSession(masterKey, this)
        session.saveIndex(emptyList())
        writeLockout(0, 0)
        return session
    }

    fun lockedUntil(): Long = readLockout().second

    fun unlock(passphrase: CharArray): UnlockResult {
        val (failures, until) = readLockout()
        if (now() < until) return UnlockResult.LockedOut(until)
        val meta = readMeta()
        val inner = try {
            wrapper.unwrap(meta.outer)
        } catch (e: Exception) {
            return UnlockResult.KeyLost
        }
        val passKey = VaultCrypto.derive(passphrase, meta.salt, meta.iterations)
        return try {
            val masterKey = VaultCrypto.open(passKey, inner, AAD_MASTER)
            writeLockout(0, 0)
            UnlockResult.Success(VaultSession(masterKey, this))
        } catch (e: AEADBadTagException) {
            val next = failures + 1
            val lockedUntil = now() + Lockout.delayMs(next)
            writeLockout(next, lockedUntil)
            UnlockResult.WrongPassphrase(next, lockedUntil)
        } finally {
            passKey.fill(0)
            inner.fill(0)
        }
    }

    fun changePassphrase(session: VaultSession, newPassphrase: CharArray) = writeMeta(session.masterKey(), newPassphrase)

    /** Deletes all vault data and the Keystore key. Flash storage may still hold old blocks; see the threat model. */
    fun destroy() {
        dir.deleteRecursively()
        runCatching { wrapper.destroy() }
    }

    private class Meta(val iterations: Int, val salt: ByteArray, val outer: ByteArray)

    private fun writeMeta(masterKey: ByteArray, passphrase: CharArray) {
        dir.mkdirs()
        val salt = VaultCrypto.randomBytes(VaultCrypto.SALT_BYTES)
        val rounds = if (iterations == AUTO_ITERATIONS) VaultCrypto.calibrateIterations() else iterations
        val passKey = VaultCrypto.derive(passphrase, salt, rounds)
        val inner = VaultCrypto.seal(passKey, masterKey, AAD_MASTER)
        passKey.fill(0)
        val outer = wrapper.wrap(inner)
        val bytes = ByteArrayOutputStream().also { b ->
            DataOutputStream(b).use {
                it.writeInt(META_MAGIC); it.writeInt(rounds)
                it.write(salt)
                it.writeInt(outer.size); it.write(outer)
            }
        }.toByteArray()
        atomicWrite(metaFile, bytes)
    }

    private fun readMeta(): Meta = DataInputStream(metaFile.inputStream()).use {
        if (it.readInt() != META_MAGIC) throw IOException("Unknown vault format")
        val iterations = it.readInt()
        val salt = ByteArray(VaultCrypto.SALT_BYTES).also(it::readFully)
        val outer = ByteArray(it.readInt()).also(it::readFully)
        Meta(iterations, salt, outer)
    }

    private fun readLockout(): Pair<Int, Long> = try {
        DataInputStream(lockFile.inputStream()).use { it.readInt() to it.readLong() }
    } catch (e: IOException) {
        0 to 0L
    }

    private fun writeLockout(failures: Int, until: Long) {
        val b = ByteArrayOutputStream()
        DataOutputStream(b).use { it.writeInt(failures); it.writeLong(until) }
        atomicWrite(lockFile, b.toByteArray())
    }

    internal fun atomicWrite(target: File, bytes: ByteArray) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) {
            target.delete()
            if (!tmp.renameTo(target)) throw IOException("Could not write ${target.name}")
        }
    }

    companion object {
        /** OWASP 2023 guidance for PBKDF2-HMAC-SHA256. */
        const val DEFAULT_ITERATIONS = 600_000

        /** Calibrate per device when the vault is created or its passphrase changes (at least 210,000). */
        const val AUTO_ITERATIONS = 0
        private const val META_MAGIC = 0x424C564D // "BLVM"
        internal val AAD_MASTER = "blindi-vault-master-v1".toByteArray()
        internal val AAD_INDEX = "blindi-vault-index-v1".toByteArray()
    }
}

/** An unlocked vault. Holds the master key in memory until [close]. */
class VaultSession internal constructor(private var key: ByteArray?, private val store: VaultStore) {

    internal fun masterKey(): ByteArray = key ?: throw IllegalStateException("Vault is locked")

    val isOpen: Boolean get() = key != null

    fun entries(): List<VaultEntry> {
        if (!store.indexFile.exists()) return emptyList()
        val plain = VaultCrypto.open(masterKey(), store.indexFile.readBytes(), VaultStore.AAD_INDEX)
        return DataInputStream(ByteArrayInputStream(plain)).use { d ->
            List(d.readInt()) { VaultEntry(d.readUTF(), d.readUTF(), d.readUTF(), d.readLong(), d.readLong()) }
        }.also { plain.fill(0) }
    }

    internal fun saveIndex(entries: List<VaultEntry>) {
        val b = ByteArrayOutputStream()
        DataOutputStream(b).use { d ->
            d.writeInt(entries.size)
            entries.forEach { d.writeUTF(it.id); d.writeUTF(it.name.take(500)); d.writeUTF(it.mimeType.take(200)); d.writeLong(it.size); d.writeLong(it.addedAt) }
        }
        val plain = b.toByteArray()
        store.atomicWrite(store.indexFile, VaultCrypto.seal(masterKey(), plain, VaultStore.AAD_INDEX))
        plain.fill(0)
    }

    private fun idBytes(id: String) = ByteArray(VaultCrypto.FILE_ID_BYTES) { i -> id.substring(i * 2, i * 2 + 2).toInt(16).toByte() }

    /** Streams [input] straight into an encrypted file. No plaintext copy is written. */
    fun import(name: String, mimeType: String, input: InputStream, addedAt: Long): VaultEntry {
        val idBytes = VaultCrypto.randomBytes(VaultCrypto.FILE_ID_BYTES)
        val id = idBytes.joinToString("") { "%02x".format(it) }
        store.filesDir.mkdirs()
        val file = File(store.filesDir, id)
        try {
            val size = file.outputStream().buffered().use { VaultCrypto.encryptFile(masterKey(), idBytes, input, it) }
            val entry = VaultEntry(id, name, mimeType, size, addedAt)
            saveIndex(entries() + entry)
            return entry
        } catch (e: Exception) {
            file.delete()
            throw e
        }
    }

    fun export(entry: VaultEntry, output: OutputStream): Long =
        File(store.filesDir, entry.id).inputStream().buffered().use { VaultCrypto.decryptFile(masterKey(), idBytes(entry.id), it, output) }

    /** Decrypts into memory only, for previews. */
    fun readBytes(entry: VaultEntry, limit: Long = MAX_PREVIEW_BYTES): ByteArray {
        if (entry.size > limit) throw IOException("Too large to preview")
        return ByteArrayOutputStream(entry.size.toInt()).also { export(entry, it) }.toByteArray()
    }

    fun delete(entry: VaultEntry) {
        saveIndex(entries().filterNot { it.id == entry.id })
        File(store.filesDir, entry.id).delete()
    }

    /** Overwrites the in-memory key. The JVM may still hold copies the app cannot reach. */
    fun close() {
        key?.fill(0)
        key = null
    }

    companion object {
        const val MAX_PREVIEW_BYTES = 25L * 1024 * 1024
    }
}
