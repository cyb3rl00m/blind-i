package io.github.cyb3rl00m.blindi.core.model

/** Manufacturer families BLIND-I has device-specific knowledge for. */
enum class Vendor(val displayName: String) {
    SAMSUNG("Samsung (One UI)"),
    XIAOMI("Xiaomi / Redmi / POCO (HyperOS, MIUI)"),
    GOOGLE("Google Pixel"),
    MOTOROLA("Motorola"),
    OPPO("OPPO / realme / OnePlus (ColorOS)"),
    VIVO("vivo / iQOO (OriginOS, Funtouch OS)"),
    OTHER("Other manufacturer"),
}

enum class PermissionGroup(val label: String, val explanation: String) {
    LOCATION("Location", "Can see where the device is while the app is in use."),
    BACKGROUND_LOCATION("Background location", "Can see where the device is at any time, even when the app is closed."),
    CAMERA("Camera", "Can take photos and record video."),
    MICROPHONE("Microphone", "Can record audio."),
    CONTACTS("Contacts", "Can read and change your contacts and accounts list."),
    SMS("SMS", "Can read, receive or send text messages, including one-time codes."),
    PHONE("Phone", "Can read phone state and number, and make or answer calls."),
    CALL_LOG("Call log", "Can read or change your call history."),
    CALENDAR("Calendar", "Can read or change calendar events."),
    NEARBY_DEVICES("Nearby devices", "Can find and connect to Bluetooth, Wi-Fi and UWB devices nearby."),
    NOTIFICATIONS("Notifications", "Can show notifications."),
    BODY_SENSORS("Body sensors", "Can read heart rate and other body sensors."),
    PHYSICAL_ACTIVITY("Physical activity", "Can detect walking, running and other activity."),
    MEDIA("Photos, videos and files", "Can read photos, videos, audio or shared storage."),
}

data class PermissionGrant(val permission: String, val group: PermissionGroup, val granted: Boolean)

enum class TrackerCategory(val label: String) {
    ADVERTISING("Advertising"),
    ANALYTICS("Analytics"),
    ATTRIBUTION("Attribution / marketing"),
    CRASH_REPORTING("Crash reporting"),
}

/** A known SDK found in an app, with the manifest entries that prove it. */
data class TrackerMatch(val name: String, val category: TrackerCategory, val evidence: List<String>)

enum class RiskClass(val label: String) {
    SAFE_CANDIDATE("Safe candidate"),
    REVIEW("Review recommended"),
    CRITICAL("Critical system component"),
    UNKNOWN("Unknown package"),
    USER_APP("Installed by you"),
}

data class PackageClassification(
    val risk: RiskClass,
    val name: String?,
    val purpose: String,
    val consequence: String,
    /** True when the entry comes from BLIND-I's curated list for this device's manufacturer. */
    val fromCatalog: Boolean,
)

data class InstalledApp(
    val packageName: String,
    val label: String,
    val versionName: String?,
    val isSystem: Boolean,
    val enabled: Boolean,
    /** False when the package was uninstalled for the current user but still exists on the system. */
    val installedForUser: Boolean,
    val installer: String?,
    val requestsInternet: Boolean,
    val sensitivePermissions: List<PermissionGrant>,
    val trackers: List<TrackerMatch>,
    /** VERIFIED when the manifest components could be read; UNKNOWN when the system refused. */
    val trackerScan: Verification,
    val isGoogle: Boolean,
    val classification: PackageClassification,
) {
    val grantedGroups: Set<PermissionGroup>
        get() = sensitivePermissions.filter { it.granted }.mapTo(linkedSetOf()) { it.group }

    val hasProfilingTrackers: Boolean
        get() = trackers.any { it.category != TrackerCategory.CRASH_REPORTING }
}

data class AppInventory(
    val vendor: Vendor,
    val apps: List<InstalledApp>,
    /** False when Android limited package visibility, so the list may be incomplete. */
    val fullVisibility: Boolean,
    val scannedAtEpochMillis: Long,
)
