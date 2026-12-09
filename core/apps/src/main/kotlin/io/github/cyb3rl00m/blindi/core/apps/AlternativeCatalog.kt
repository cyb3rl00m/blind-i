package io.github.cyb3rl00m.blindi.core.apps

import io.github.cyb3rl00m.blindi.core.model.InstalledApp

enum class DistributionSource(val label: String) {
    FDROID("F-Droid (main repository)"),
    OFFICIAL_SITE("Developer's website"),
}

/**
 * An app BLIND-I suggests. Only facts that change rarely are stored (licence, repository, source);
 * versions and permissions are shown by the trusted store at install time rather than guessed here.
 */
data class OpenSourceApp(
    val name: String,
    val packageName: String,
    val category: String,
    val description: String,
    val developer: String,
    val license: String,
    /** False for source-available licences that are not OSI-approved open source. */
    val openSource: Boolean,
    val repository: String,
    val source: DistributionSource,
    val privacyNote: String,
) {
    val storePage: String
        get() = if (source == DistributionSource.FDROID) "https://f-droid.org/packages/$packageName/" else repository
}

data class Replacement(val category: String, val proprietary: Set<String>, val alternatives: List<String>)

data class Suggestion(val installed: InstalledApp, val replacement: Replacement, val alternatives: List<OpenSourceApp>)

object AlternativeCatalog {
    private const val FOSSIFY = "Fossify (community fork of Simple Mobile Tools)"
    private const val FOSSIFY_NOTE = "No ads or trackers; works offline; no internet permission for most Fossify apps."

    val apps: List<OpenSourceApp> = listOf(
        OpenSourceApp(
            "F-Droid", "org.fdroid.fdroid", "App store",
            "Catalogue of free and open-source apps, built from source and signed by F-Droid.",
            "F-Droid Limited and contributors", "GPL-3.0-or-later", true,
            "https://gitlab.com/fdroid/fdroidclient", DistributionSource.OFFICIAL_SITE,
            "Flags apps with anti-features such as tracking or ads. Download it from f-droid.org.",
        ),
        OpenSourceApp(
            "Aurora Store", "com.aurora.store", "App store",
            "Open-source client for Google Play, usable without a Google account.",
            "Rahul Patel (AuroraOSS)", "GPL-3.0-or-later", true,
            "https://gitlab.com/AuroraOSS/AuroraStore", DistributionSource.FDROID,
            "The client is open source; the apps it downloads from Google Play usually are not.",
        ),
        OpenSourceApp("Fossify Gallery", "org.fossify.gallery", "Gallery", "Photo and video gallery with editor.", FOSSIFY, "GPL-3.0", true,
            "https://github.com/FossifyOrg/Gallery", DistributionSource.FDROID, FOSSIFY_NOTE),
        OpenSourceApp("Fossify Phone", "org.fossify.phone", "Phone", "Dialer with call history and blocking.", FOSSIFY, "GPL-3.0", true,
            "https://github.com/FossifyOrg/Phone", DistributionSource.FDROID, FOSSIFY_NOTE),
        OpenSourceApp("Fossify Contacts", "org.fossify.contacts", "Contacts", "Contacts manager.", FOSSIFY, "GPL-3.0", true,
            "https://github.com/FossifyOrg/Contacts", DistributionSource.FDROID, FOSSIFY_NOTE),
        OpenSourceApp("Fossify Messages", "org.fossify.messages", "Messages", "SMS and MMS app. No RCS.", FOSSIFY, "GPL-3.0", true,
            "https://github.com/FossifyOrg/Messages", DistributionSource.FDROID, FOSSIFY_NOTE),
        OpenSourceApp("Fossify Calendar", "org.fossify.calendar", "Calendar", "Calendar with optional CalDAV sync.", FOSSIFY, "GPL-3.0", true,
            "https://github.com/FossifyOrg/Calendar", DistributionSource.FDROID, FOSSIFY_NOTE),
        OpenSourceApp("Fossify File Manager", "org.fossify.filemanager", "Files", "Simple file manager.", FOSSIFY, "GPL-3.0", true,
            "https://github.com/FossifyOrg/File-Manager", DistributionSource.FDROID, FOSSIFY_NOTE),
        OpenSourceApp("Fossify Notes", "org.fossify.notes", "Notes", "Plain notes and checklists.", FOSSIFY, "GPL-3.0", true,
            "https://github.com/FossifyOrg/Notes", DistributionSource.FDROID, FOSSIFY_NOTE),
        OpenSourceApp("Fossify Music Player", "org.fossify.musicplayer", "Music", "Player for music stored on the device.", FOSSIFY, "GPL-3.0", true,
            "https://github.com/FossifyOrg/Music-Player", DistributionSource.FDROID, FOSSIFY_NOTE),
        OpenSourceApp("Fossify Clock", "org.fossify.clock", "Clock", "Alarm, timer and stopwatch.", FOSSIFY, "GPL-3.0", true,
            "https://github.com/FossifyOrg/Clock", DistributionSource.FDROID, FOSSIFY_NOTE),
        OpenSourceApp(
            "Material Files", "me.zhanghai.android.files", "Files", "Full-featured file manager with archive, FTP and SMB support.",
            "Hai Zhang", "GPL-3.0-only", true, "https://github.com/zhanghai/MaterialFiles", DistributionSource.FDROID,
            "No ads or tracking.",
        ),
        OpenSourceApp(
            "Organic Maps", "app.organicmaps", "Maps", "Offline maps and navigation based on OpenStreetMap.",
            "Organic Maps contributors", "Apache-2.0", true, "https://github.com/organicmaps/organicmaps", DistributionSource.FDROID,
            "Works offline after downloading maps; no account and no location history.",
        ),
        OpenSourceApp(
            "NewPipe", "org.schabi.newpipe", "Video", "YouTube client without Google services or an account.",
            "Team NewPipe", "GPL-3.0-or-later", true, "https://github.com/TeamNewPipe/NewPipe", DistributionSource.FDROID,
            "No Google account or Play Services. It can break briefly when YouTube changes and is updated quickly.",
        ),
        OpenSourceApp(
            "Fennec F-Droid", "org.mozilla.fennec_fdroid", "Browser", "Firefox built by F-Droid, with telemetry disabled.",
            "Mozilla, packaged for F-Droid", "MPL-2.0", true, "https://gitlab.com/relan/fennecbuild", DistributionSource.FDROID,
            "Supports extensions such as uBlock Origin.",
        ),
        OpenSourceApp(
            "HeliBoard", "helium314.keyboard", "Keyboard", "Keyboard without internet access, with glide typing via an optional library.",
            "Helium314 and contributors", "GPL-3.0-only", true, "https://github.com/Helium314/HeliBoard", DistributionSource.FDROID,
            "No internet permission: typed text cannot leave the device.",
        ),
        OpenSourceApp(
            "FUTO Keyboard", "org.futo.inputmethod.latin", "Keyboard", "Offline keyboard with swipe typing and offline voice input.",
            "FUTO", "FUTO Source First License", false, "https://keyboard.futo.org", DistributionSource.OFFICIAL_SITE,
            "Source-available, not open source: the licence restricts commercial use. Works offline.",
        ),
        OpenSourceApp(
            "Thunderbird", "net.thunderbird.android", "Email", "Email app for any IMAP account.",
            "MZLA Technologies (Thunderbird)", "Apache-2.0", true, "https://github.com/thunderbird/thunderbird-android",
            DistributionSource.FDROID, "No ads; works with any provider.",
        ),
        OpenSourceApp(
            "AntennaPod", "de.danoeh.antennapod", "Podcasts", "Podcast player and manager.",
            "AntennaPod contributors", "GPL-3.0-or-later", true, "https://github.com/AntennaPod/AntennaPod", DistributionSource.FDROID,
            "No account required; subscriptions stay on the device.",
        ),
        OpenSourceApp(
            "Breezy Weather", "org.breezyweather", "Weather", "Weather app with many selectable data sources.",
            "Breezy Weather contributors", "LGPL-3.0-only", true, "https://github.com/breezy-weather/breezy-weather", DistributionSource.FDROID,
            "You choose which weather source receives your location.",
        ),
        OpenSourceApp(
            "Open Camera", "net.sourceforge.opencamera", "Camera", "Camera with manual controls, no ads and no network access.",
            "Mark Harman", "GPL-3.0-or-later", true, "https://sourceforge.net/projects/opencamera/", DistributionSource.FDROID,
            "No internet permission. Photo quality can be lower than the stock camera's processing.",
        ),
        OpenSourceApp(
            "Proton VPN", "ch.protonvpn.android", "VPN", "VPN with a free plan without data limits; NetShield blocks ads and trackers.",
            "Proton AG, Switzerland", "GPL-3.0-or-later", true, "https://github.com/ProtonVPN/android-app", DistributionSource.FDROID,
            "Free plan available. Independently audited no-logs policy.",
        ),
        OpenSourceApp(
            "Mullvad VPN", "net.mullvad.mullvadvpn", "VPN", "Paid VPN (about €5 a month) that needs no email or personal data.",
            "Mullvad VPN AB, Sweden", "GPL-3.0-or-later", true, "https://github.com/mullvad/mullvadvpn-app", DistributionSource.FDROID,
            "Account is a random number; pay with cash or crypto if you like. Built-in DNS content blocking.",
        ),
        OpenSourceApp(
            "RethinkDNS", "com.celzero.bravedns", "VPN", "Free firewall and encrypted DNS that runs on the phone.",
            "Celzero", "Apache-2.0", true, "https://github.com/celzero/rethink-app", DistributionSource.FDROID,
            "Blocks trackers per app; can forward to WireGuard servers you choose.",
        ),
        OpenSourceApp(
            "Olauncher", "app.olauncher", "Launcher", "Minimal text-only home screen.",
            "Tanuj M.", "GPL-3.0-only", true, "https://github.com/tanujnotes/Olauncher", DistributionSource.FDROID,
            "No ads or tracking.",
        ),
        OpenSourceApp(
            "Arcticons", "com.donnnno.arcticons", "Icons", "Monochrome line-art icon pack.",
            "Donnnno and contributors", "GPL-3.0-only", true, "https://github.com/Arcticons-Team/Arcticons", DistributionSource.FDROID,
            "Icons only; needs a launcher that supports icon packs.",
        ),
    )

    val replacements: List<Replacement> = listOf(
        Replacement("Gallery", setOf("com.google.android.apps.photos", "com.sec.android.gallery3d", "com.miui.gallery", "com.coloros.gallery3d", "com.vivo.gallery"), listOf("org.fossify.gallery")),
        Replacement("Phone", setOf("com.google.android.dialer", "com.samsung.android.dialer"), listOf("org.fossify.phone")),
        Replacement("Contacts", setOf("com.google.android.contacts", "com.samsung.android.app.contacts"), listOf("org.fossify.contacts")),
        Replacement("Messages", setOf("com.google.android.apps.messaging", "com.samsung.android.messaging"), listOf("org.fossify.messages")),
        Replacement("Calendar", setOf("com.google.android.calendar", "com.samsung.android.calendar"), listOf("org.fossify.calendar")),
        Replacement(
            "Browser",
            setOf("com.android.chrome", "com.sec.android.app.sbrowser", "com.mi.globalbrowser", "com.heytap.browser", "com.vivo.browser"),
            listOf("org.mozilla.fennec_fdroid"),
        ),
        Replacement("Maps", setOf("com.google.android.apps.maps"), listOf("app.organicmaps")),
        Replacement("YouTube", setOf("com.google.android.youtube"), listOf("org.schabi.newpipe")),
        Replacement(
            "App store",
            setOf("com.android.vending", "com.sec.android.app.samsungapps", "com.xiaomi.mipicks", "com.heytap.market", "com.vivo.appstore"),
            listOf("org.fdroid.fdroid", "com.aurora.store"),
        ),
        Replacement("Keyboard", setOf("com.google.android.inputmethod.latin", "com.samsung.android.honeyboard"), listOf("helium314.keyboard", "org.futo.inputmethod.latin")),
        Replacement(
            "Files",
            setOf("com.google.android.apps.nbu.files", "com.sec.android.app.myfiles", "com.mi.android.globalFileexplorer", "com.coloros.filemanager"),
            listOf("me.zhanghai.android.files", "org.fossify.filemanager"),
        ),
        Replacement("Email", setOf("com.google.android.gm", "com.samsung.android.email.provider"), listOf("net.thunderbird.android")),
        Replacement("Notes", setOf("com.google.android.keep", "com.samsung.android.app.notes", "com.miui.notes"), listOf("org.fossify.notes")),
        Replacement("Music", setOf("com.miui.player"), listOf("org.fossify.musicplayer")),
        Replacement("Podcasts", setOf("com.google.android.apps.podcasts"), listOf("de.danoeh.antennapod")),
        Replacement("Weather", setOf("com.miui.weather2"), listOf("org.breezyweather")),
        Replacement(
            "Camera",
            setOf("com.sec.android.app.camera", "com.android.camera", "com.google.android.GoogleCamera", "com.oplus.camera"),
            listOf("net.sourceforge.opencamera"),
        ),
    )

    private val byPackage = apps.associateBy { it.packageName }

    fun app(packageName: String): OpenSourceApp? = byPackage[packageName]

    fun replacementFor(packageName: String): Replacement? = replacements.firstOrNull { packageName in it.proprietary }

    /** Every catalogue app of a category, for "choose a different alternative". */
    fun inCategory(category: String): List<OpenSourceApp> = apps.filter { it.category == category }

    val vpnApps: List<OpenSourceApp> get() = inCategory("VPN")

    /** "Google Photos detected → Fossify Gallery", for active apps on this device. */
    fun suggestions(installed: List<InstalledApp>): List<Suggestion> =
        installed.filter { it.enabled && it.installedForUser }.mapNotNull { app ->
            replacementFor(app.packageName)?.let { r -> Suggestion(app, r, r.alternatives.mapNotNull(byPackage::get)) }
        }

    /** Packages of F-Droid and compatible clients that handle f-droid.org links. */
    val fdroidClients = listOf("org.fdroid.fdroid", "org.fdroid.basic", "com.looker.droidify", "com.machiav3lli.fdroid")
}
