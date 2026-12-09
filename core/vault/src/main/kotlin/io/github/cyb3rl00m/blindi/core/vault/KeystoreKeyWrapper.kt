package io.github.cyb3rl00m.blindi.core.vault

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * AES-256-GCM key kept in Android Keystore (StrongBox when the device has it). The key never
 * leaves secure hardware, so a copy of the vault files alone cannot be attacked off the device.
 */
class KeystoreKeyWrapper(private val alias: String = ALIAS) : KeyWrapper {
    private val keyStore: KeyStore by lazy { KeyStore.getInstance(PROVIDER).apply { load(null) } }

    private fun key(): SecretKey =
        (keyStore.getKey(alias, null) as? SecretKey) ?: generate(strongBox = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)

    private fun generate(strongBox: Boolean): SecretKey {
        val spec = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .apply { if (strongBox && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) setIsStrongBoxBacked(true) }
            .build()
        return try {
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).apply { init(spec) }.generateKey()
        } catch (e: Exception) {
            // StrongBoxUnavailableException or vendor-specific failures: fall back to the TEE-backed Keystore.
            if (strongBox) generate(strongBox = false) else throw e
        }
    }

    override fun wrap(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        return cipher.iv + cipher.doFinal(plain)
    }

    override fun unwrap(blob: ByteArray): ByteArray {
        val key = keyStore.getKey(alias, null) as? SecretKey ?: throw IllegalStateException("Vault key missing")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, blob.copyOf(12))) }
        return cipher.doFinal(blob, 12, blob.size - 12)
    }

    override fun destroy() {
        if (keyStore.containsAlias(alias)) keyStore.deleteEntry(alias)
    }

    companion object {
        private const val PROVIDER = "AndroidKeyStore"
        private const val ALIAS = "blindi_vault_wrap_v1"
    }
}

/** Holds the unlocked session so every vault screen shares it, and so it can be locked from anywhere. */
@Singleton
class VaultSessionHolder @Inject constructor() {
    private val _session = MutableStateFlow<VaultSession?>(null)
    val session: StateFlow<VaultSession?> = _session.asStateFlow()

    fun set(session: VaultSession) {
        _session.value?.close()
        _session.value = session
    }

    fun lock() {
        _session.value?.close()
        _session.value = null
    }
}

@Module
@InstallIn(SingletonComponent::class)
object VaultModule {
    /** noBackupFilesDir is never included in backups, in addition to the app's backup rules. */
    @Provides
    @Singleton
    fun provideVaultStore(@ApplicationContext context: Context): VaultStore =
        VaultStore(File(context.noBackupFilesDir, "vault"), KeystoreKeyWrapper(), iterations = VaultStore.AUTO_ITERATIONS)
}
