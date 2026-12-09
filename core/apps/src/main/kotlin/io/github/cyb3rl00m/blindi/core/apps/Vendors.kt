package io.github.cyb3rl00m.blindi.core.apps

import io.github.cyb3rl00m.blindi.core.model.Vendor

object Vendors {
    /** Maps Build.MANUFACTURER / Build.BRAND to a vendor family. Sub-brands share their parent's system software. */
    fun detect(manufacturer: String, brand: String): Vendor {
        val names = listOf(manufacturer, brand).map { it.trim().lowercase() }
        fun any(vararg keys: String) = names.any { name -> keys.any { name == it || name.startsWith(it) } }
        return when {
            any("samsung") -> Vendor.SAMSUNG
            any("xiaomi", "redmi", "poco") -> Vendor.XIAOMI
            any("google") -> Vendor.GOOGLE
            any("motorola") -> Vendor.MOTOROLA
            any("oppo", "realme", "oneplus") -> Vendor.OPPO
            any("vivo", "iqoo") -> Vendor.VIVO
            else -> Vendor.OTHER
        }
    }

    /** Where the Private DNS setting usually lives. Menu names vary slightly between OS versions. */
    fun privateDnsPath(vendor: Vendor): String = when (vendor) {
        Vendor.SAMSUNG -> "Settings → Connections → More connection settings → Private DNS"
        Vendor.XIAOMI -> "Settings → Connection & sharing → Private DNS"
        Vendor.GOOGLE, Vendor.MOTOROLA -> "Settings → Network & internet → Private DNS"
        Vendor.OPPO -> "Settings → Connection & sharing → Private DNS"
        Vendor.VIVO -> "Settings → Other network & connections → Private DNS"
        Vendor.OTHER -> "Settings → Network (or Connections) → Private DNS. Search Settings for \"Private DNS\" if you cannot find it."
    }

    /** Where to tap seven times to unlock Developer options. */
    fun developerOptionsPath(vendor: Vendor): String = when (vendor) {
        Vendor.SAMSUNG -> "Settings → About phone → Software information → tap Build number 7 times"
        Vendor.XIAOMI -> "Settings → About phone → tap OS version (HyperOS) or MIUI version 7 times"
        Vendor.GOOGLE, Vendor.MOTOROLA -> "Settings → About phone → tap Build number 7 times"
        Vendor.OPPO -> "Settings → About device → Version → tap Build number 7 times"
        Vendor.VIVO -> "Settings → About phone → tap Software version 7 times"
        Vendor.OTHER -> "Settings → About phone → tap Build number 7 times (search Settings for \"Build number\")"
    }

    /** Manufacturer quirks that affect Shizuku and ADB-level changes. */
    fun shizukuNotes(vendor: Vendor): String = when (vendor) {
        Vendor.SAMSUNG ->
            "One UI 6+: turn off Auto Blocker (Settings → Security and privacy) before starting Shizuku over USB. " +
                "Wireless debugging works without a computer on Android 11+. Knox-protected packages may refuse to be disabled."
        Vendor.XIAOMI ->
            "HyperOS/MIUI: in Developer options also enable \"USB debugging (Security settings)\". It needs a SIM and a " +
                "Xiaomi account. Without it, permission and settings changes fail. HyperOS adds its own permission layer on top of Android's."
        Vendor.GOOGLE, Vendor.MOTOROLA ->
            "Stock Android behaviour: start Shizuku with Wireless debugging (Android 11+) or ADB. Shizuku stops after a reboot."
        Vendor.OPPO ->
            "ColorOS: in Developer options enable \"Disable permission monitoring\" so permission changes over ADB are allowed."
        Vendor.VIVO ->
            "OriginOS/Funtouch OS: some versions restrict permission and settings changes over ADB. BLIND-I reports such changes as failed."
        Vendor.OTHER ->
            "Start Shizuku with Wireless debugging (Android 11+) or ADB. Manufacturer restrictions may block some changes; failures are reported."
    }
}
