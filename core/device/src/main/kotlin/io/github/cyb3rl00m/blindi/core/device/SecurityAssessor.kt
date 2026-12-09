package io.github.cyb3rl00m.blindi.core.device

import io.github.cyb3rl00m.blindi.core.model.Assessment
import io.github.cyb3rl00m.blindi.core.model.DeviceIdentity
import io.github.cyb3rl00m.blindi.core.model.Finding
import io.github.cyb3rl00m.blindi.core.model.FindingAction
import io.github.cyb3rl00m.blindi.core.model.Verification
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

/**
 * Turns raw platform values into explained findings. Pure Kotlin so every rule is unit tested.
 *
 * Rule: a value BLIND-I could not read is reported as UNKNOWN with [Assessment.INFO], never as good.
 */
object SecurityAssessor {

    /** Patches up to this age count as current. */
    const val CURRENT_PATCH_MONTHS = 3L

    /** Patches older than this are critical. */
    const val STALE_PATCH_MONTHS = 12L

    fun assess(snapshot: SecuritySnapshot, today: LocalDate): List<Finding> = listOf(
        androidVersion(snapshot.identity),
        securityPatch(snapshot.securityPatch, today),
        screenLock(snapshot.deviceSecure),
        encryption(snapshot.encryption),
        developerOptions(snapshot.developerOptionsEnabled),
        usbDebugging(snapshot.usbDebuggingEnabled),
        privateDns(snapshot.privateDns),
        shizuku(snapshot.shizukuInstalled),
    )

    private fun androidVersion(identity: DeviceIdentity) = Finding(
        id = "android_version",
        title = "Android version",
        value = "Android ${identity.androidRelease} (API ${identity.sdkInt})",
        explanation = "Reported by the system. Whether this version still receives updates depends on " +
            "your manufacturer; the security patch level below is the better signal.",
        verification = Verification.VERIFIED,
        assessment = Assessment.INFO,
    )

    internal fun securityPatch(patch: String?, today: LocalDate): Finding {
        val base = Finding(
            id = "security_patch",
            title = "Security patch level",
            value = "Not reported",
            explanation = "The system did not report a security patch level.",
            verification = Verification.UNKNOWN,
            assessment = Assessment.INFO,
            action = FindingAction.SECURITY_SETTINGS,
        )
        if (patch.isNullOrBlank()) return base
        val date = try {
            LocalDate.parse(patch.trim())
        } catch (e: DateTimeParseException) {
            return base.copy(value = patch, explanation = "The reported patch level is not a date BLIND-I can read.")
        }
        val months = ChronoUnit.MONTHS.between(date, today).coerceAtLeast(0)
        val age = if (months == 0L) "less than a month old" else "$months month${if (months == 1L) "" else "s"} old"
        val assessment = when {
            months <= CURRENT_PATCH_MONTHS -> Assessment.GOOD
            months <= STALE_PATCH_MONTHS -> Assessment.WARNING
            else -> Assessment.CRITICAL
        }
        return base.copy(
            value = "$date ($age)",
            explanation = "Patch dates are set by the manufacturer. BLIND-I treats patches up to " +
                "$CURRENT_PATCH_MONTHS months old as current and older than $STALE_PATCH_MONTHS months as critical. " +
                "Check for system updates in Settings.",
            verification = Verification.VERIFIED,
            assessment = assessment,
        )
    }

    internal fun screenLock(secure: Boolean?) = when (secure) {
        true -> Finding(
            "screen_lock", "Screen lock", "PIN, pattern or password set",
            "A secure lock screen is required for Android's storage encryption to protect your data at rest.",
            Verification.VERIFIED, Assessment.GOOD, FindingAction.SECURITY_SETTINGS,
        )
        false -> Finding(
            "screen_lock", "Screen lock", "No secure lock screen",
            "Without a PIN, pattern or password anyone holding the phone can open it, and storage encryption " +
                "keys are not protected by a secret. Set a screen lock in Security settings.",
            Verification.VERIFIED, Assessment.CRITICAL, FindingAction.SECURITY_SETTINGS,
        )
        null -> Finding(
            "screen_lock", "Screen lock", "Could not be read",
            "The system did not report whether a secure lock screen is set.",
            Verification.UNKNOWN, Assessment.INFO, FindingAction.SECURITY_SETTINGS,
        )
    }

    internal fun encryption(state: EncryptionState): Finding {
        val (value, explanation, assessment) = when (state) {
            EncryptionState.ACTIVE_PER_USER -> Triple(
                "File-based encryption active",
                "Storage is encrypted per user. Its strength depends on your lock screen secret.",
                Assessment.GOOD,
            )
            EncryptionState.ACTIVE -> Triple(
                "Encryption active",
                "Storage is encrypted. Its strength depends on your lock screen secret.",
                Assessment.GOOD,
            )
            EncryptionState.ACTIVE_DEFAULT_KEY -> Triple(
                "Encrypted with a default key",
                "Storage is encrypted, but the key is not protected by a user secret. Setting a screen lock fixes this.",
                Assessment.WARNING,
            )
            EncryptionState.ACTIVATING -> Triple(
                "Encryption in progress",
                "The system reports that encryption is being applied.",
                Assessment.INFO,
            )
            EncryptionState.INACTIVE -> Triple(
                "Not encrypted",
                "The system reports that storage is not encrypted. Data on this device can be read if it is lost.",
                Assessment.CRITICAL,
            )
            EncryptionState.UNSUPPORTED -> Triple(
                "Not supported by this device",
                "The system reports that this device does not support storage encryption.",
                Assessment.CRITICAL,
            )
            EncryptionState.UNKNOWN -> Triple(
                "Could not be read",
                "The system did not report an encryption status.",
                Assessment.INFO,
            )
        }
        val verification = if (state == EncryptionState.UNKNOWN) Verification.UNKNOWN else Verification.VERIFIED
        return Finding("encryption", "Device encryption", value, explanation, verification, assessment, FindingAction.SECURITY_SETTINGS)
    }

    internal fun developerOptions(enabled: Boolean?) = when (enabled) {
        true -> Finding(
            "developer_options", "Developer options", "Enabled",
            "Developer options expose settings that weaken security if changed carelessly. Turn them off when " +
                "you no longer need them. Shizuku setups need them temporarily.",
            Verification.VERIFIED, Assessment.WARNING, FindingAction.DEVELOPER_SETTINGS,
        )
        false -> Finding(
            "developer_options", "Developer options", "Disabled",
            "Developer options are off.",
            Verification.VERIFIED, Assessment.GOOD,
        )
        null -> Finding(
            "developer_options", "Developer options", "Could not be read",
            "The system did not report whether developer options are enabled.",
            Verification.UNKNOWN, Assessment.INFO,
        )
    }

    internal fun usbDebugging(enabled: Boolean?) = when (enabled) {
        true -> Finding(
            "usb_debugging", "USB debugging", "Enabled",
            "A computer you have authorised can install apps and read data over USB. Turn it off when not in use.",
            Verification.VERIFIED, Assessment.WARNING, FindingAction.DEVELOPER_SETTINGS,
        )
        false -> Finding(
            "usb_debugging", "USB debugging", "Disabled",
            "USB debugging is off.",
            Verification.VERIFIED, Assessment.GOOD,
        )
        null -> Finding(
            "usb_debugging", "USB debugging", "Could not be read",
            "The system did not report whether USB debugging is enabled.",
            Verification.UNKNOWN, Assessment.INFO,
        )
    }

    internal fun privateDns(state: PrivateDnsState): Finding {
        val note = " This reflects the current network only."
        return when (state) {
            PrivateDnsState.Unsupported -> Finding(
                "private_dns", "Private DNS", "Requires Android 9",
                "Encrypted system DNS is not available on this Android version.",
                Verification.UNSUPPORTED, Assessment.INFO,
            )
            PrivateDnsState.NoActiveNetwork -> Finding(
                "private_dns", "Private DNS", "No active network",
                "Connect to a network and scan again to check Private DNS.",
                Verification.UNKNOWN, Assessment.INFO, FindingAction.NETWORK_SETTINGS,
            )
            PrivateDnsState.Unknown -> Finding(
                "private_dns", "Private DNS", "Could not be read",
                "The system did not report DNS details for the current network.",
                Verification.UNKNOWN, Assessment.INFO, FindingAction.NETWORK_SETTINGS,
            )
            PrivateDnsState.NotActive -> Finding(
                "private_dns", "Private DNS", "Not active",
                "DNS lookups on this network are not encrypted, so the network operator can see which " +
                    "domains you look up. Set a Private DNS provider in network settings.$note",
                Verification.VERIFIED, Assessment.WARNING, FindingAction.NETWORK_SETTINGS,
            )
            PrivateDnsState.Automatic -> Finding(
                "private_dns", "Private DNS", "Automatic mode, encrypted",
                "DNS is encrypted to your network's own resolver. No privacy-focused provider is configured.$note",
                Verification.VERIFIED, Assessment.INFO, FindingAction.NETWORK_SETTINGS,
            )
            is PrivateDnsState.Strict -> if (state.active) {
                Finding(
                    "private_dns", "Private DNS", state.hostname,
                    "DNS lookups are encrypted to the provider you chose.$note",
                    Verification.VERIFIED, Assessment.GOOD, FindingAction.NETWORK_SETTINGS,
                )
            } else {
                Finding(
                    "private_dns", "Private DNS", "${state.hostname} (not validated)",
                    "A provider is configured but the system has not validated it on this network.$note",
                    Verification.VERIFIED, Assessment.WARNING, FindingAction.NETWORK_SETTINGS,
                )
            }
        }
    }

    internal fun shizuku(installed: Boolean?) = when (installed) {
        true -> Finding(
            "shizuku", "Shizuku", "App installed",
            "Shizuku is present. BLIND-I does not use it yet; authorisation arrives with the Shizuku control center.",
            Verification.DETECTED, Assessment.INFO,
        )
        false -> Finding(
            "shizuku", "Shizuku", "Not installed",
            "BLIND-I works without Shizuku. Shizuku will add optional features such as disabling apps.",
            Verification.DETECTED, Assessment.INFO,
        )
        null -> Finding(
            "shizuku", "Shizuku", "Could not be checked",
            "The package manager did not answer.",
            Verification.UNKNOWN, Assessment.INFO,
        )
    }
}
