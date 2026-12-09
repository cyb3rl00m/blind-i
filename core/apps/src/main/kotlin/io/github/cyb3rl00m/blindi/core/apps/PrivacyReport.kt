package io.github.cyb3rl00m.blindi.core.apps

import io.github.cyb3rl00m.blindi.core.model.AppInventory
import io.github.cyb3rl00m.blindi.core.model.DeviceAudit
import io.github.cyb3rl00m.blindi.core.model.RiskClass

/** Plain Markdown report the user can save. Contains no data that is not shown in the app. */
object PrivacyReport {

    fun markdown(audit: DeviceAudit?, inventory: AppInventory?, generatedAt: String): String = buildString {
        val score = PrivacyScoreCalculator.calculate(audit, inventory)
        appendLine("# BLIND-I privacy report")
        appendLine()
        appendLine("Generated: $generatedAt")
        audit?.device?.let { appendLine("Device: ${it.manufacturer} ${it.model}, Android ${it.androidRelease} (API ${it.sdkInt})") }
        inventory?.let { appendLine("Manufacturer profile: ${it.vendor.displayName}") }
        appendLine()
        appendLine("This report lists what BLIND-I could observe. It is not a guarantee of privacy or security.")
        appendLine()
        appendLine("## Privacy score: ${score.value?.let { "$it / 100" } ?: "not available"}")
        appendLine()
        appendLine("| Check | Points | How known | Detail |")
        appendLine("|---|---|---|---|")
        score.components.forEach { c ->
            val points = if (c.included) "${c.earned} / ${c.max}" else "not counted"
            appendLine("| ${c.name} | $points | ${c.verification.name} | ${c.explanation.md()} |")
        }
        if (audit != null) {
            appendLine()
            appendLine("## Device checks")
            appendLine()
            audit.findings.forEach { appendLine("- **${it.title}**: ${it.value} (${it.verification.name}, ${it.assessment.name})") }
        }
        if (inventory != null) {
            val user = inventory.apps.filter { !it.isSystem && it.installedForUser }
            appendLine()
            appendLine("## Apps")
            appendLine()
            appendLine("- Packages seen: ${inventory.apps.size}${if (inventory.fullVisibility) "" else " (Android limited visibility; list may be incomplete)"}")
            appendLine("- Installed by you: ${user.size}")
            appendLine("- Disabled: ${inventory.apps.count { !it.enabled }}")
            appendLine("- Google packages active: ${inventory.apps.count { it.isGoogle && it.enabled && it.installedForUser }}")
            val safe = inventory.apps.filter {
                it.classification.risk == RiskClass.SAFE_CANDIDATE && it.enabled && it.installedForUser
            }
            appendLine("- Preinstalled apps that are safe candidates for disabling: ${safe.size}")
            val tracked = inventory.apps.filter { it.trackers.isNotEmpty() && it.installedForUser }
            if (tracked.isNotEmpty()) {
                appendLine()
                appendLine("### Apps with known tracker SDKs")
                appendLine()
                tracked.forEach { app -> appendLine("- ${app.label} (`${app.packageName}`): ${app.trackers.joinToString { it.name }}") }
            }
            val broad = user.mapNotNull { app -> SensitivePermissions.excessiveReasons(app).takeIf { it.isNotEmpty() }?.let { app to it } }
            if (broad.isNotEmpty()) {
                appendLine()
                appendLine("### Apps with broad permissions (inferred)")
                appendLine()
                broad.forEach { (app, reasons) -> appendLine("- ${app.label} (`${app.packageName}`): ${reasons.joinToString()}") }
            }
        }
    }

    private fun String.md() = replace("|", "\\|")
}
