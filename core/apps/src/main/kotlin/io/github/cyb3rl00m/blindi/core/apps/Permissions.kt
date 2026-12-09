package io.github.cyb3rl00m.blindi.core.apps

import io.github.cyb3rl00m.blindi.core.model.InstalledApp
import io.github.cyb3rl00m.blindi.core.model.PermissionGroup

object SensitivePermissions {
    val groups: Map<String, PermissionGroup> = buildMap {
        fun put(group: PermissionGroup, vararg names: String) = names.forEach { put("android.permission.$it", group) }
        put(PermissionGroup.LOCATION, "ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION")
        put(PermissionGroup.BACKGROUND_LOCATION, "ACCESS_BACKGROUND_LOCATION")
        put(PermissionGroup.CAMERA, "CAMERA")
        put(PermissionGroup.MICROPHONE, "RECORD_AUDIO")
        put(PermissionGroup.CONTACTS, "READ_CONTACTS", "WRITE_CONTACTS", "GET_ACCOUNTS")
        put(PermissionGroup.SMS, "READ_SMS", "SEND_SMS", "RECEIVE_SMS", "RECEIVE_MMS", "RECEIVE_WAP_PUSH")
        put(
            PermissionGroup.PHONE,
            "READ_PHONE_STATE", "READ_PHONE_NUMBERS", "CALL_PHONE", "ANSWER_PHONE_CALLS", "ADD_VOICEMAIL", "USE_SIP",
        )
        put(PermissionGroup.CALL_LOG, "READ_CALL_LOG", "WRITE_CALL_LOG", "PROCESS_OUTGOING_CALLS")
        put(PermissionGroup.CALENDAR, "READ_CALENDAR", "WRITE_CALENDAR")
        put(
            PermissionGroup.NEARBY_DEVICES,
            "BLUETOOTH_SCAN", "BLUETOOTH_CONNECT", "BLUETOOTH_ADVERTISE", "NEARBY_WIFI_DEVICES", "UWB_RANGING",
        )
        put(PermissionGroup.NOTIFICATIONS, "POST_NOTIFICATIONS")
        put(PermissionGroup.BODY_SENSORS, "BODY_SENSORS", "BODY_SENSORS_BACKGROUND")
        put(PermissionGroup.PHYSICAL_ACTIVITY, "ACTIVITY_RECOGNITION")
        put(
            PermissionGroup.MEDIA,
            "READ_EXTERNAL_STORAGE", "WRITE_EXTERNAL_STORAGE", "READ_MEDIA_IMAGES", "READ_MEDIA_VIDEO", "READ_MEDIA_AUDIO",
            "READ_MEDIA_VISUAL_USER_SELECTED",
        )
    }

    /** Groups whose access to private data is most sensitive. */
    private val highImpact = setOf(PermissionGroup.SMS, PermissionGroup.CALL_LOG, PermissionGroup.BACKGROUND_LOCATION)

    /** Number of granted sensitive groups at which an app installed by the user is flagged for review. */
    const val BROAD_ACCESS_THRESHOLD = 4

    /**
     * Inferred judgement: reasons an app *you installed* may have more access than it needs.
     * Preinstalled apps are excluded: their access is part of the system and is reviewed in the De-Google center.
     * An empty list means no reason was found, not that the app is harmless.
     */
    fun excessiveReasons(app: InstalledApp): List<String> {
        if (app.isSystem) return emptyList()
        val granted = app.grantedGroups
        val reasons = mutableListOf<String>()
        granted.filter { it in highImpact }.forEach { reasons += "${it.label} granted" }
        if (granted.size >= BROAD_ACCESS_THRESHOLD) reasons += "${granted.size} sensitive permission groups granted"
        return reasons
    }
}
