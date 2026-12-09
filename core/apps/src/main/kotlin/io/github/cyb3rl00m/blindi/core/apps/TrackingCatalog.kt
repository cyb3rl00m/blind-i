package io.github.cyb3rl00m.blindi.core.apps

import io.github.cyb3rl00m.blindi.core.model.InstalledApp
import io.github.cyb3rl00m.blindi.core.model.RiskClass

enum class TrackingKind(val label: String) {
    TELEMETRY("Manufacturer data collection"),
    ADVERTISING("Advertising"),
    PARTNER("Preinstalled partner services"),
    GOOGLE("Google services"),
}

data class TrackingItem(
    val packageName: String,
    val name: String,
    val kind: TrackingKind,
    val why: String,
    val consequence: String,
    /** Google core services break many apps when disabled, so they are never preselected. */
    val expert: Boolean,
) {
    val preselected: Boolean get() = !expert
}

/**
 * Preinstalled packages whose main job is collecting usage data or serving ads, plus Google's
 * core services, which users may choose to disable when going Google-free.
 */
object TrackingCatalog {
    private data class Entry(val name: String, val kind: TrackingKind, val why: String, val consequence: String)

    private val entries: Map<String, Entry> = mapOf(
        "com.miui.analytics" to Entry("MIUI Analytics", TrackingKind.TELEMETRY, "Sends usage statistics to Xiaomi.", "None for you."),
        "com.miui.daemon" to Entry("MIUI daemon", TrackingKind.TELEMETRY, "Collects system and app usage data.", "Some builds use it for performance tuning."),
        "com.miui.msa.global" to Entry("MIUI System Ads", TrackingKind.ADVERTISING, "Shows and personalises ads in system apps.", "Fewer ads."),
        "com.miui.systemAdSolution" to Entry("Xiaomi ad services", TrackingKind.ADVERTISING, "Delivers ads to system apps.", "Fewer ads."),
        "com.miui.android.fashiongallery" to Entry("Wallpaper carousel", TrackingKind.ADVERTISING, "Lock-screen feed with sponsored content.", "The carousel stops."),
        "com.samsung.android.rubin.app" to Entry("Samsung Customization Service", TrackingKind.TELEMETRY, "Profiles your app and usage patterns.", "Fewer personalised suggestions."),
        "com.sec.android.diagmonagent" to Entry("Samsung diagnostic agent", TrackingKind.TELEMETRY, "Sends diagnostic data to Samsung.", "None for you."),
        "com.samsung.android.dqagent" to Entry("Samsung device quality agent", TrackingKind.TELEMETRY, "Collects device quality data.", "None for you."),
        "com.samsung.android.mateagent" to Entry("Galaxy Friends", TrackingKind.ADVERTISING, "Samsung promotions.", "None."),
        "com.nearme.statistics.rom" to Entry("ColorOS usage statistics", TrackingKind.TELEMETRY, "Sends usage statistics to OPPO.", "None for you."),
        "com.heytap.openid" to Entry("HeyTap OpenID", TrackingKind.ADVERTISING, "Device and advertising identifier.", "Some HeyTap sign-ins may fail."),
        "com.facebook.appmanager" to Entry("Facebook App Manager", TrackingKind.PARTNER, "Preinstalled Facebook background service.", "Preinstalled Facebook apps stop updating."),
        "com.facebook.services" to Entry("Facebook Services", TrackingKind.PARTNER, "Preinstalled Facebook background service.", "None if you do not use Facebook apps."),
        "com.facebook.system" to Entry("Facebook App Installer", TrackingKind.PARTNER, "Preinstalled Facebook installer.", "None if you do not use Facebook apps."),
        "com.google.android.feedback" to Entry("Google feedback agent", TrackingKind.TELEMETRY, "Sends app crash and feedback reports to Google.", "None for you."),
        "com.google.android.gms" to Entry(
            "Google Play Services", TrackingKind.GOOGLE,
            "Google's main channel for location history, usage data, advertising ID and account sync.",
            "Push notifications, Google sign-in, maps in apps, contactless payments and many banking apps stop working.",
        ),
        "com.google.android.gsf" to Entry(
            "Google Services Framework", TrackingKind.GOOGLE,
            "Registers the phone with Google and keeps a device ID.", "Play Services and Play Store stop working.",
        ),
        "com.android.vending" to Entry(
            "Google Play Store", TrackingKind.GOOGLE,
            "Reports installed apps and usage to Google.", "Apps from Google Play stop updating; some refuse to start.",
        ),
        "com.google.android.googlequicksearchbox" to Entry(
            "Google app", TrackingKind.GOOGLE,
            "Voice and search history, Discover feed personalisation.", "Search widget, feed and voice search stop.",
        ),
        "com.google.android.as" to Entry(
            "Android System Intelligence", TrackingKind.GOOGLE,
            "On-device processing of screen content and usage for suggestions.", "Live Caption and smart suggestions stop.",
        ),
    )

    /** Google packages BLIND-I lets users disable despite their CRITICAL rating, after an explicit warning. */
    val expertAllowed: Set<String> = entries.filterValues { it.kind == TrackingKind.GOOGLE }.keys

    /** Active tracking packages on this phone. Packages holding a system role are left out. */
    fun scan(apps: List<InstalledApp>): List<TrackingItem> = apps
        .filter { it.enabled && it.installedForUser }
        .mapNotNull { app ->
            val e = entries[app.packageName] ?: return@mapNotNull null
            val expert = e.kind == TrackingKind.GOOGLE
            // A live role (home screen, keyboard, ...) or BLIND-I's own rules make it critical: skip unless it is a Google core service.
            if (app.classification.risk == RiskClass.CRITICAL && !expert) return@mapNotNull null
            if (app.classification.risk == RiskClass.CRITICAL && expert && !app.classification.fromCatalog) return@mapNotNull null
            TrackingItem(app.packageName, e.name, e.kind, e.why, e.consequence, expert)
        }
        .sortedWith(compareBy({ it.expert }, { it.kind.ordinal }, { it.name }))
}
