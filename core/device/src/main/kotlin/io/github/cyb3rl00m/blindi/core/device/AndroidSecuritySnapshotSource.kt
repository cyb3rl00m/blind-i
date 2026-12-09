package io.github.cyb3rl00m.blindi.core.device

import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Build
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.cyb3rl00m.blindi.core.model.DeviceIdentity
import javax.inject.Inject

/**
 * Reads device facts through public, unprivileged Android APIs only.
 * Each read fails independently: one SecurityException must not hide the other findings.
 */
class AndroidSecuritySnapshotSource @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : SecuritySnapshotSource {

    override fun read() = SecuritySnapshot(
        identity = DeviceIdentity(
            manufacturer = Build.MANUFACTURER.orEmpty(),
            model = Build.MODEL.orEmpty(),
            androidRelease = Build.VERSION.RELEASE.orEmpty(),
            sdkInt = Build.VERSION.SDK_INT,
        ),
        securityPatch = Build.VERSION.SECURITY_PATCH,
        deviceSecure = safely { context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure },
        encryption = safely { encryptionState() } ?: EncryptionState.UNKNOWN,
        developerOptionsEnabled = safely { globalFlag(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED) },
        usbDebuggingEnabled = safely { globalFlag(Settings.Global.ADB_ENABLED) },
        privateDns = safely { privateDns() } ?: PrivateDnsState.Unknown,
        shizukuInstalled = safely { isInstalled(SHIZUKU_PACKAGE) },
    )

    private fun encryptionState(): EncryptionState {
        val dpm = context.getSystemService(DevicePolicyManager::class.java) ?: return EncryptionState.UNKNOWN
        return when (dpm.storageEncryptionStatus) {
            DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE_PER_USER -> EncryptionState.ACTIVE_PER_USER
            DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE -> EncryptionState.ACTIVE
            DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE_DEFAULT_KEY -> EncryptionState.ACTIVE_DEFAULT_KEY
            // Deprecated in API 31 but still returned by older full-disk-encryption devices (minSdk 26).
            @Suppress("DEPRECATION")
            DevicePolicyManager.ENCRYPTION_STATUS_ACTIVATING -> EncryptionState.ACTIVATING
            DevicePolicyManager.ENCRYPTION_STATUS_INACTIVE -> EncryptionState.INACTIVE
            DevicePolicyManager.ENCRYPTION_STATUS_UNSUPPORTED -> EncryptionState.UNSUPPORTED
            else -> EncryptionState.UNKNOWN
        }
    }

    private fun globalFlag(name: String): Boolean? =
        when (Settings.Global.getInt(context.contentResolver, name, -1)) {
            -1 -> null
            0 -> false
            else -> true
        }

    private fun privateDns(): PrivateDnsState {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return PrivateDnsState.Unsupported
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return PrivateDnsState.Unknown
        val network = cm.activeNetwork ?: return PrivateDnsState.NoActiveNetwork
        val link = cm.getLinkProperties(network) ?: return PrivateDnsState.Unknown
        val host = link.privateDnsServerName
        return when {
            !host.isNullOrBlank() -> PrivateDnsState.Strict(host, link.isPrivateDnsActive)
            link.isPrivateDnsActive -> PrivateDnsState.Automatic
            else -> PrivateDnsState.NotActive
        }
    }

    private fun isInstalled(packageName: String): Boolean = try {
        val pm = context.packageManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(packageName, 0)
        }
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    private inline fun <T> safely(block: () -> T?): T? = try {
        block()
    } catch (e: SecurityException) {
        null
    } catch (e: RuntimeException) {
        null
    }

    companion object {
        /** Declared in this module's manifest <queries> so package visibility allows the lookup. */
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    }
}
