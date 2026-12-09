package io.github.cyb3rl00m.blindi.core.vault

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Vault cryptography built only from platform primitives (AES-256-GCM, PBKDF2-HMAC-SHA256,
 * SecureRandom). No custom algorithms. File contents use the STREAM construction
 * (Hoang, Reyhanitabar, Rogaway, Vizár 2015), the same scheme used by Tink's streaming AEAD
 * and by age: a fresh key per file, a random nonce prefix, a chunk counter and a last-chunk flag,
 * so chunks cannot be reordered, dropped or truncated without detection.
 * See docs/THREAT_MODEL.md, section "Encrypted vault".
 */
object VaultCrypto {
    const val KEY_BYTES = 32
    const val SALT_BYTES = 16
    const val FILE_ID_BYTES = 16
    const val CHUNK = 64 * 1024
    private const val NONCE = 12
    private const val TAG = 16
    private const val PREFIX = 7
    private val MAGIC = byteArrayOf('B'.code.toByte(), 'L'.code.toByte(), 'V'.code.toByte(), '1'.code.toByte())
    private const val VERSION = 1

    private val random = SecureRandom()

    fun randomBytes(n: Int) = ByteArray(n).also { random.nextBytes(it) }

    fun derive(passphrase: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(passphrase, salt, iterations, KEY_BYTES * 8)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    /**
     * Picks a PBKDF2 iteration count that takes about [targetMs] on this phone, never below the
     * floor. Slow phones get a slower unlock rather than weaker protection.
     */
    fun calibrateIterations(targetMs: Long = 1_000, floor: Int = 210_000, ceiling: Int = 2_000_000): Int {
        val probe = 20_000
        val start = System.nanoTime()
        derive("calibration".toCharArray(), ByteArray(SALT_BYTES), probe)
        val elapsedMs = ((System.nanoTime() - start) / 1_000_000).coerceAtLeast(1)
        return (probe * targetMs / elapsedMs).coerceIn(floor.toLong(), ceiling.toLong()).toInt()
    }

    private fun gcm(mode: Int, key: ByteArray, nonce: ByteArray, aad: ByteArray): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG * 8, nonce))
            updateAAD(aad)
        }

    /** nonce || ciphertext+tag, with a random nonce. */
    fun seal(key: ByteArray, plain: ByteArray, aad: ByteArray): ByteArray {
        val nonce = randomBytes(NONCE)
        return nonce + gcm(Cipher.ENCRYPT_MODE, key, nonce, aad).doFinal(plain)
    }

    /** Throws javax.crypto.AEADBadTagException if the key is wrong or the data was changed. */
    fun open(key: ByteArray, blob: ByteArray, aad: ByteArray): ByteArray {
        if (blob.size < NONCE + TAG) throw IOException("Ciphertext too short")
        return gcm(Cipher.DECRYPT_MODE, key, blob.copyOf(NONCE), aad).doFinal(blob, NONCE, blob.size - NONCE)
    }

    private fun chunkNonce(prefix: ByteArray, counter: Int, last: Boolean): ByteArray {
        val n = prefix.copyOf(NONCE)
        n[7] = (counter ushr 24).toByte(); n[8] = (counter ushr 16).toByte(); n[9] = (counter ushr 8).toByte(); n[10] = counter.toByte()
        n[11] = if (last) 1 else 0
        return n
    }

    private fun readFully(input: InputStream, size: Int): ByteArray {
        val buf = ByteArray(size)
        var off = 0
        while (off < size) {
            val r = input.read(buf, off, size - off)
            if (r < 0) break
            off += r
        }
        return if (off == size) buf else buf.copyOf(off)
    }

    /** Encrypts [input] to [output]; returns the number of plaintext bytes. */
    fun encryptFile(masterKey: ByteArray, fileId: ByteArray, input: InputStream, output: OutputStream): Long {
        require(fileId.size == FILE_ID_BYTES)
        val dek = randomBytes(KEY_BYTES)
        try {
            val wrapped = seal(masterKey, dek, "dek".toByteArray() + fileId)
            val prefix = randomBytes(PREFIX)
            output.write(MAGIC); output.write(VERSION); output.write(fileId)
            output.write(wrapped.size ushr 8); output.write(wrapped.size and 0xFF); output.write(wrapped)
            output.write(prefix)
            var total = 0L
            var counter = 0
            var current = readFully(input, CHUNK)
            while (true) {
                val next = if (current.size == CHUNK) readFully(input, CHUNK) else ByteArray(0)
                val last = next.isEmpty()
                output.write(gcm(Cipher.ENCRYPT_MODE, dek, chunkNonce(prefix, counter, last), fileId).doFinal(current))
                total += current.size
                if (last) return total
                current = next
                counter++
            }
        } finally {
            dek.fill(0)
        }
    }

    /** Decrypts a vault file. Throws if it was modified, truncated or belongs to another entry. */
    fun decryptFile(masterKey: ByteArray, fileId: ByteArray, input: InputStream, output: OutputStream): Long {
        val header = readFully(input, MAGIC.size + 1 + FILE_ID_BYTES + 2)
        if (header.size < MAGIC.size + 1 + FILE_ID_BYTES + 2 || !header.copyOf(MAGIC.size).contentEquals(MAGIC)) throw IOException("Not a vault file")
        if (header[MAGIC.size].toInt() != VERSION) throw IOException("Unsupported vault file version")
        if (!header.copyOfRange(5, 5 + FILE_ID_BYTES).contentEquals(fileId)) throw IOException("File does not belong to this entry")
        val wrappedLength = ((header[21].toInt() and 0xFF) shl 8) or (header[22].toInt() and 0xFF)
        val dek = open(masterKey, readFully(input, wrappedLength), "dek".toByteArray() + fileId)
        try {
            val prefix = readFully(input, PREFIX)
            if (prefix.size != PREFIX) throw IOException("Truncated vault file")
            var total = 0L
            var counter = 0
            var current = readFully(input, CHUNK + TAG)
            while (true) {
                if (current.size < TAG) throw IOException("Truncated vault file")
                val next = if (current.size == CHUNK + TAG) readFully(input, CHUNK + TAG) else ByteArray(0)
                val last = next.isEmpty()
                val plain = gcm(Cipher.DECRYPT_MODE, dek, chunkNonce(prefix, counter, last), fileId).doFinal(current)
                output.write(plain)
                total += plain.size
                plain.fill(0)
                if (last) return total
                current = next
                counter++
            }
        } finally {
            dek.fill(0)
        }
    }
}
