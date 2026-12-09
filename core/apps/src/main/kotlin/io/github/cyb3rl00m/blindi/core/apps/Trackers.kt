package io.github.cyb3rl00m.blindi.core.apps

import io.github.cyb3rl00m.blindi.core.model.TrackerCategory
import io.github.cyb3rl00m.blindi.core.model.TrackerCategory.ADVERTISING
import io.github.cyb3rl00m.blindi.core.model.TrackerCategory.ANALYTICS
import io.github.cyb3rl00m.blindi.core.model.TrackerCategory.ATTRIBUTION
import io.github.cyb3rl00m.blindi.core.model.TrackerCategory.CRASH_REPORTING
import io.github.cyb3rl00m.blindi.core.model.TrackerMatch

/**
 * A known SDK, recognised by the manifest components and meta-data it registers.
 * Signatures follow the approach of Exodus Privacy: names are matched as package prefixes.
 */
data class TrackerSignature(
    val name: String,
    val category: TrackerCategory,
    val componentPrefixes: List<String>,
    val metaDataKeys: List<String> = emptyList(),
)

object TrackerCatalog {
    val signatures = listOf(
        TrackerSignature(
            "Google AdMob", ADVERTISING, listOf("com.google.android.gms.ads."),
            listOf("com.google.android.gms.ads.APPLICATION_ID"),
        ),
        TrackerSignature(
            "Google Firebase Analytics", ANALYTICS,
            listOf("com.google.firebase.analytics.", "com.google.android.gms.measurement."),
        ),
        TrackerSignature("Google Analytics (legacy)", ANALYTICS, listOf("com.google.android.gms.analytics.")),
        TrackerSignature("Google Crashlytics", CRASH_REPORTING, listOf("com.google.firebase.crashlytics.", "com.crashlytics.")),
        TrackerSignature(
            "Facebook SDK", ANALYTICS,
            listOf("com.facebook.FacebookActivity", "com.facebook.internal.FacebookInitProvider", "com.facebook.CustomTabActivity"),
            listOf("com.facebook.sdk.ApplicationId"),
        ),
        TrackerSignature("Facebook Audience Network", ADVERTISING, listOf("com.facebook.ads.")),
        TrackerSignature("AppsFlyer", ATTRIBUTION, listOf("com.appsflyer.")),
        TrackerSignature("Adjust", ATTRIBUTION, listOf("com.adjust.sdk.")),
        TrackerSignature("Branch", ATTRIBUTION, listOf("io.branch.")),
        TrackerSignature("AppLovin", ADVERTISING, listOf("com.applovin.")),
        TrackerSignature("Unity Ads", ADVERTISING, listOf("com.unity3d.ads.", "com.unity3d.services.")),
        TrackerSignature("ironSource", ADVERTISING, listOf("com.ironsource.")),
        TrackerSignature("Liftoff Vungle", ADVERTISING, listOf("com.vungle.")),
        TrackerSignature("Chartboost", ADVERTISING, listOf("com.chartboost.")),
        TrackerSignature("InMobi", ADVERTISING, listOf("com.inmobi.")),
        TrackerSignature("Pangle (ByteDance)", ADVERTISING, listOf("com.bytedance.sdk.openadsdk.")),
        TrackerSignature("Mintegral", ADVERTISING, listOf("com.mbridge.msdk.")),
        TrackerSignature("Amplitude", ANALYTICS, listOf("com.amplitude.")),
        TrackerSignature("Mixpanel", ANALYTICS, listOf("com.mixpanel.")),
        TrackerSignature("Flurry", ANALYTICS, listOf("com.flurry.")),
        TrackerSignature("AppMetrica (Yandex)", ANALYTICS, listOf("com.yandex.metrica.", "io.appmetrica.")),
        TrackerSignature("Microsoft App Center", ANALYTICS, listOf("com.microsoft.appcenter.")),
        TrackerSignature("OneSignal", ANALYTICS, listOf("com.onesignal.")),
        TrackerSignature("Braze", ANALYTICS, listOf("com.braze.", "com.appboy.")),
        TrackerSignature("CleverTap", ANALYTICS, listOf("com.clevertap.")),
        TrackerSignature("Sentry", CRASH_REPORTING, listOf("io.sentry.")),
        TrackerSignature("Bugsnag", CRASH_REPORTING, listOf("com.bugsnag.")),
    )

    /** Matches manifest components and meta-data keys against the catalog. Every match carries its evidence. */
    fun detect(components: Collection<String>, metaDataKeys: Collection<String>): List<TrackerMatch> =
        signatures.mapNotNull { sig ->
            val evidence = components.filter { c -> sig.componentPrefixes.any { c.startsWith(it) } }
                .map { "Component $it" } +
                metaDataKeys.filter { it in sig.metaDataKeys }.map { "Meta-data $it" }
            if (evidence.isEmpty()) null else TrackerMatch(sig.name, sig.category, evidence.distinct().sorted())
        }
}
