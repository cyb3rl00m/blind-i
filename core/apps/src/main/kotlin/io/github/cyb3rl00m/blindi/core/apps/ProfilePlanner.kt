package io.github.cyb3rl00m.blindi.core.apps

import io.github.cyb3rl00m.blindi.core.model.AppInventory
import io.github.cyb3rl00m.blindi.core.model.Assessment
import io.github.cyb3rl00m.blindi.core.model.DeviceAudit
import io.github.cyb3rl00m.blindi.core.model.InstalledApp
import io.github.cyb3rl00m.blindi.core.model.RiskClass

enum class PrivacyProfile(val title: String, val summary: String) {
    BALANCED("Balanced", "Stronger privacy, keeps Google apps and almost all features."),
    STRICT("Strict", "Removes optional Google and manufacturer apps and filters trackers. Some convenience is lost."),
    MAXIMUM("Maximum Privacy", "Everything this device allows without breaking core functions. Several features will stop."),
}

enum class Reversibility(val label: String) {
    REVERSIBLE("Reversible"),
    UNCERTAIN("Reversible, but side effects are uncertain"),
}

sealed interface PlanAction {
    /** BLIND-I can apply this itself (with Shizuku). */
    data class DisablePackage(val packageName: String) : PlanAction
    data class SetPrivateDns(val hostname: String) : PlanAction

    /** The user does this; BLIND-I explains and links to the right screen. */
    data class Manual(val where: ManualTarget, val packageName: String? = null) : PlanAction
}

enum class ManualTarget { APP_PERMISSIONS, DNS_FILTER, SECURITY_SETTINGS, DEVELOPER_SETTINGS, ALTERNATIVE }

data class PlanItem(
    val id: String,
    val title: String,
    val detail: String,
    val affects: String,
    val action: PlanAction,
    val reversibility: Reversibility,
    /** Null when supported; otherwise why BLIND-I cannot apply it on this device right now. */
    val unsupportedReason: String? = null,
    /** Selected by default in the preview. Uncertain changes are never preselected. */
    val preselected: Boolean = true,
) {
    val automatic: Boolean get() = action !is PlanAction.Manual
}

data class ProfilePlan(val profile: PrivacyProfile, val items: List<PlanItem>) {
    val changes get() = items.filter { it.automatic && it.unsupportedReason == null }
    val manual get() = items.filter { !it.automatic }
    val unsupported get() = items.filter { it.automatic && it.unsupportedReason != null }
}

/**
 * Builds a device-specific plan. It only proposes packages that the catalog rates for this
 * manufacturer and that hold no live system role, never CRITICAL or UNKNOWN packages, and it never
 * applies anything itself.
 */
object ProfilePlanner {

    fun plan(
        profile: PrivacyProfile,
        inventory: AppInventory,
        audit: DeviceAudit?,
        shizukuReady: Boolean,
        sdkInt: Int,
    ): ProfilePlan {
        val items = mutableListOf<PlanItem>()
        val needShizuku = if (shizukuReady) null else "Needs Shizuku. Set it up in Apps → Shizuku, or do it in Android settings."
        val active = inventory.apps.filter { it.isSystem && it.enabled && it.installedForUser }

        fun disable(app: InstalledApp, uncertain: Boolean) = PlanItem(
            id = "disable:${app.packageName}",
            title = "Disable ${app.classification.name ?: app.label}",
            detail = app.classification.purpose,
            affects = app.classification.consequence,
            action = PlanAction.DisablePackage(app.packageName),
            reversibility = if (uncertain) Reversibility.UNCERTAIN else Reversibility.REVERSIBLE,
            unsupportedReason = needShizuku,
            preselected = !uncertain,
        )

        val safe = active.filter { it.classification.risk == RiskClass.SAFE_CANDIDATE && it.classification.fromCatalog }
        val review = active.filter { it.classification.risk == RiskClass.REVIEW && it.classification.fromCatalog }
        when (profile) {
            PrivacyProfile.BALANCED -> safe.filter { !it.isGoogle }.forEach { items += disable(it, uncertain = false) }
            PrivacyProfile.STRICT -> safe.forEach { items += disable(it, uncertain = false) }
            PrivacyProfile.MAXIMUM -> {
                safe.forEach { items += disable(it, uncertain = false) }
                review.forEach { items += disable(it, uncertain = true) }
            }
        }

        val dnsHost = when (profile) {
            PrivacyProfile.BALANCED -> "dns.quad9.net"
            PrivacyProfile.STRICT, PrivacyProfile.MAXIMUM -> "base.dns.mullvad.net"
        }
        val currentDns = audit?.findings?.firstOrNull { it.id == "private_dns" }?.value
        if (currentDns == null || !currentDns.contains(dnsHost)) {
            items += PlanItem(
                id = "dns", title = "Set Private DNS to $dnsHost",
                detail = if (profile == PrivacyProfile.BALANCED) "Encrypted DNS that also blocks known malicious domains."
                else "Encrypted DNS that blocks ads, trackers and malware.",
                affects = "Domain lookups go to this provider. Some public Wi-Fi blocks encrypted DNS.",
                action = PlanAction.SetPrivateDns(dnsHost),
                reversibility = Reversibility.REVERSIBLE,
                unsupportedReason = if (sdkInt < 28) "Private DNS needs Android 9." else needShizuku,
            )
        }

        if (profile != PrivacyProfile.BALANCED) {
            items += PlanItem(
                "filter", "Consider local DNS filtering",
                "Blocks tracker domains on the device. Use it instead of a hostname Private DNS, not together with it.",
                "Uses Android's single VPN slot.", PlanAction.Manual(ManualTarget.DNS_FILTER), Reversibility.REVERSIBLE,
            )
        }

        val flagged = inventory.apps.filter { SensitivePermissions.excessiveReasons(it).isNotEmpty() }
        val toReview = if (profile == PrivacyProfile.BALANCED) flagged.filter { app -> app.grantedGroups.any { it.name == "BACKGROUND_LOCATION" || it.name == "SMS" || it.name == "CALL_LOG" } } else flagged
        toReview.forEach { app ->
            items += PlanItem(
                "perm:${app.packageName}", "Review permissions of ${app.label}",
                SensitivePermissions.excessiveReasons(app).joinToString(), "The app may lose features that need these permissions.",
                PlanAction.Manual(ManualTarget.APP_PERMISSIONS, app.packageName), Reversibility.REVERSIBLE,
            )
        }

        AlternativeCatalog.suggestions(inventory.apps).let { s -> if (profile == PrivacyProfile.BALANCED) s.take(3) else s }.forEach { s ->
            items += PlanItem(
                "alt:${s.installed.packageName}", "Try ${s.alternatives.firstOrNull()?.name ?: "an alternative"} instead of ${s.installed.label}",
                "Open-source ${s.replacement.category.lowercase()} app.", "Nothing changes until you install it and choose it.",
                PlanAction.Manual(ManualTarget.ALTERNATIVE, s.alternatives.firstOrNull()?.packageName), Reversibility.REVERSIBLE,
            )
        }

        if (profile == PrivacyProfile.MAXIMUM && audit != null) {
            audit.findings.filter { it.assessment == Assessment.WARNING || it.assessment == Assessment.CRITICAL }
                .filter { it.id in setOf("screen_lock", "developer_options", "usb_debugging", "encryption", "security_patch") }
                .forEach { f ->
                    items += PlanItem(
                        "sec:${f.id}", "Fix: ${f.title} (${f.value})", f.explanation, "Security settings only.",
                        PlanAction.Manual(if (f.id == "developer_options" || f.id == "usb_debugging") ManualTarget.DEVELOPER_SETTINGS else ManualTarget.SECURITY_SETTINGS),
                        Reversibility.REVERSIBLE,
                    )
                }
        }
        return ProfilePlan(profile, items)
    }
}
