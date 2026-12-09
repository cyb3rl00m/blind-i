package io.github.cyb3rl00m.blindi.core.apps

import io.github.cyb3rl00m.blindi.core.model.AppInventory
import io.github.cyb3rl00m.blindi.core.model.Assessment
import io.github.cyb3rl00m.blindi.core.model.DeviceAudit
import io.github.cyb3rl00m.blindi.core.model.Finding
import io.github.cyb3rl00m.blindi.core.model.RiskClass
import io.github.cyb3rl00m.blindi.core.model.Verification
import kotlin.math.roundToInt

/** One line of the score. Excluded components neither add nor remove points. */
data class ScoreComponent(
    val id: String,
    val name: String,
    val earned: Int,
    val max: Int,
    val included: Boolean,
    val verification: Verification,
    val explanation: String,
)

data class PrivacyScore(val components: List<ScoreComponent>) {
    val earned: Int get() = components.filter { it.included }.sumOf { it.earned }
    val max: Int get() = components.filter { it.included }.sumOf { it.max }

    /** Null when nothing could be evaluated: BLIND-I shows no number rather than an invented one. */
    val value: Int? get() = if (max == 0) null else (100.0 * earned / max).roundToInt()
}

/**
 * Explainable 0–100 score from checks BLIND-I can actually observe.
 * Unknown or unsupported checks are excluded from both points earned and points possible.
 */
object PrivacyScoreCalculator {

    fun calculate(audit: DeviceAudit?, inventory: AppInventory?): PrivacyScore = PrivacyScore(
        listOf(
            fromFinding(audit, "screen_lock", "Screen lock", 15) { f ->
                if (f.assessment == Assessment.GOOD) 15 else 0
            },
            fromFinding(audit, "encryption", "Storage encryption", 10) { f ->
                when (f.assessment) { Assessment.GOOD -> 10; Assessment.WARNING -> 5; Assessment.CRITICAL -> 0; else -> null }
            },
            fromFinding(audit, "security_patch", "Security patch age", 15) { f ->
                when (f.assessment) { Assessment.GOOD -> 15; Assessment.WARNING -> 7; Assessment.CRITICAL -> 0; else -> null }
            },
            debugExposure(audit),
            fromFinding(audit, "private_dns", "Encrypted DNS", 15) { f ->
                when (f.assessment) { Assessment.GOOD -> 15; Assessment.INFO -> 7; Assessment.WARNING -> 0; else -> null }
            },
            googleDependency(inventory),
            trackers(inventory),
            permissions(inventory),
        ),
    )

    private fun excluded(id: String, name: String, max: Int, why: String) =
        ScoreComponent(id, name, 0, max, included = false, Verification.UNKNOWN, why)

    private fun fromFinding(
        audit: DeviceAudit?,
        id: String,
        name: String,
        max: Int,
        points: (Finding) -> Int?,
    ): ScoreComponent {
        val finding = audit?.findings?.firstOrNull { it.id == id }
            ?: return excluded(id, name, max, "No scan result yet.")
        if (finding.verification != Verification.VERIFIED) {
            return excluded(id, name, max, "${finding.value}. Not verifiable on this device, so not counted.")
        }
        val earned = points(finding)
            ?: return excluded(id, name, max, "${finding.value}. Not counted.")
        return ScoreComponent(id, name, earned, max, true, Verification.VERIFIED, finding.value)
    }

    private fun debugExposure(audit: DeviceAudit?): ScoreComponent {
        val dev = audit?.findings?.firstOrNull { it.id == "developer_options" }
        val usb = audit?.findings?.firstOrNull { it.id == "usb_debugging" }
        if (dev == null || usb == null || dev.verification != Verification.VERIFIED || usb.verification != Verification.VERIFIED) {
            return excluded("debugging", "Debugging exposure", 5, "Developer settings could not be read.")
        }
        val earned = when {
            usb.assessment == Assessment.WARNING -> 0
            dev.assessment == Assessment.WARNING -> 3
            else -> 5
        }
        return ScoreComponent(
            "debugging", "Debugging exposure", earned, 5, true, Verification.VERIFIED,
            "Developer options: ${dev.value.lowercase()}. USB debugging: ${usb.value.lowercase()}.",
        )
    }

    private fun googleDependency(inventory: AppInventory?): ScoreComponent {
        val max = 15
        inventory ?: return excluded("google", "Google dependency", max, "No app scan yet.")
        if (inventory.apps.isEmpty()) return excluded("google", "Google dependency", max, "No packages were visible.")
        val active = inventory.apps.filter { it.isGoogle && it.enabled && it.installedForUser }
        val playServices = active.any { it.packageName == "com.google.android.gms" }
        val optional = active.count {
            it.classification.risk == RiskClass.SAFE_CANDIDATE || it.classification.risk == RiskClass.REVIEW
        }
        val earned = (max - (if (playServices) 5 else 0) - optional).coerceAtLeast(0)
        return ScoreComponent(
            "google", "Google dependency", earned, max, true, Verification.DETECTED,
            "Google Play Services ${if (playServices) "active (−5)" else "not active"}; " +
                "$optional optional Google app${if (optional == 1) "" else "s"} active (−1 each).",
        )
    }

    private fun trackers(inventory: AppInventory?): ScoreComponent {
        val max = 15
        inventory ?: return excluded("trackers", "Tracker SDKs", max, "No app scan yet.")
        val scanned = inventory.apps.filter { !it.isSystem && it.trackerScan == Verification.VERIFIED }
        if (scanned.isEmpty()) return excluded("trackers", "Tracker SDKs", max, "No user-installed apps could be scanned.")
        val withTrackers = scanned.count { it.hasProfilingTrackers }
        val earned = (max * (1.0 - withTrackers.toDouble() / scanned.size)).roundToInt()
        return ScoreComponent(
            "trackers", "Tracker SDKs", earned, max, true, Verification.DETECTED,
            "$withTrackers of ${scanned.size} apps you installed contain known advertising or analytics SDKs.",
        )
    }

    private fun permissions(inventory: AppInventory?): ScoreComponent {
        val max = 10
        inventory ?: return excluded("permissions", "Broad permissions", max, "No app scan yet.")
        val userApps = inventory.apps.filter { !it.isSystem && it.installedForUser }
        if (userApps.isEmpty()) return excluded("permissions", "Broad permissions", max, "No user-installed apps.")
        val flagged = userApps.count { SensitivePermissions.excessiveReasons(it).isNotEmpty() }
        val earned = (max * (1.0 - flagged.toDouble() / userApps.size)).roundToInt()
        return ScoreComponent(
            "permissions", "Broad permissions", earned, max, true, Verification.INFERRED,
            "$flagged of ${userApps.size} apps you installed hold SMS, call log, background location or 4+ sensitive permission groups.",
        )
    }
}
