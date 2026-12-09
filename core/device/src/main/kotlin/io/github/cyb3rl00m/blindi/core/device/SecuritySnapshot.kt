package io.github.cyb3rl00m.blindi.core.device

import io.github.cyb3rl00m.blindi.core.model.DeviceIdentity

/** Raw values read from the platform. `null` means the value could not be read. */
data class SecuritySnapshot(
    val identity: DeviceIdentity,
    /** Build.VERSION.SECURITY_PATCH, normally "yyyy-MM-dd". */
    val securityPatch: String?,
    /** KeyguardManager.isDeviceSecure: a PIN, pattern or password is set. */
    val deviceSecure: Boolean?,
    val encryption: EncryptionState,
    val developerOptionsEnabled: Boolean?,
    val usbDebuggingEnabled: Boolean?,
    val privateDns: PrivateDnsState,
    val shizukuInstalled: Boolean?,
)

/** Mirrors DevicePolicyManager.getStorageEncryptionStatus(). */
enum class EncryptionState { ACTIVE_PER_USER, ACTIVE, ACTIVE_DEFAULT_KEY, ACTIVATING, INACTIVE, UNSUPPORTED, UNKNOWN }

/** Private DNS state of the currently active network, from LinkProperties. */
sealed interface PrivateDnsState {
    /** Private DNS needs Android 9. */
    data object Unsupported : PrivateDnsState

    data object NoActiveNetwork : PrivateDnsState

    data object Unknown : PrivateDnsState

    data object NotActive : PrivateDnsState

    /** Opportunistic mode: encrypted DNS is used when the network's resolver supports it. */
    data object Automatic : PrivateDnsState

    /** A specific provider hostname is configured. [active] is false when validation failed. */
    data class Strict(val hostname: String, val active: Boolean) : PrivateDnsState
}

fun interface SecuritySnapshotSource {
    fun read(): SecuritySnapshot
}
