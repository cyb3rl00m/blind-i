package io.github.cyb3rl00m.blindi.core.apps

import io.github.cyb3rl00m.blindi.core.model.PackageClassification
import io.github.cyb3rl00m.blindi.core.model.RiskClass
import io.github.cyb3rl00m.blindi.core.model.RiskClass.CRITICAL
import io.github.cyb3rl00m.blindi.core.model.RiskClass.REVIEW
import io.github.cyb3rl00m.blindi.core.model.RiskClass.SAFE_CANDIDATE
import io.github.cyb3rl00m.blindi.core.model.Vendor

/**
 * Curated knowledge about preinstalled packages.
 *
 * Safety rules:
 *  - Manufacturer entries apply only on that manufacturer's devices. There is no universal debloat list.
 *  - Entries with an empty [vendors] set (Google, AOSP and partner apps) apply on every device.
 *  - When unsure, an entry is REVIEW, never SAFE_CANDIDATE.
 *  - Packages that are not listed are UNKNOWN and are never recommended for removal.
 */
data class CatalogEntry(
    val packageName: String,
    val name: String,
    val risk: RiskClass,
    val purpose: String,
    val consequence: String,
    val vendors: Set<Vendor> = emptySet(),
    /** Vendors where this package is part of the core system and must be treated as CRITICAL. */
    val criticalOn: Set<Vendor> = emptySet(),
)

/** Packages currently holding a system role. Disabling them would break basic phone functions. */
data class SystemRoles(
    val launcher: String? = null,
    val dialer: String? = null,
    val sms: String? = null,
    val inputMethod: String? = null,
    val webView: String? = null,
    val deviceAdmins: Set<String> = emptySet(),
)

object PackageCatalog {

    private fun MutableList<CatalogEntry>.add(
        risk: RiskClass,
        pkg: String,
        name: String,
        purpose: String,
        consequence: String,
        vendor: Vendor? = null,
        criticalOn: Set<Vendor> = emptySet(),
    ) {
        add(CatalogEntry(pkg, name, risk, purpose, consequence, setOfNotNull(vendor), criticalOn))
    }

    val entries: List<CatalogEntry> = buildList {
        // ---- Google (present on all devices with Google services) ----
        add(CRITICAL, "com.google.android.gms", "Google Play Services",
            "Push notifications, location, Google sign-in and the integrity checks many banking apps use.",
            "Notifications, maps, sign-in and many third-party apps stop working.")
        add(CRITICAL, "com.google.android.gsf", "Google Services Framework",
            "Device registration and sync for Google services.", "Play Services and Play Store stop working.")
        add(CRITICAL, "com.google.android.webview", "Android System WebView",
            "Shows web content inside apps.", "Many apps show blank screens or crash.")
        add(CRITICAL, "com.google.android.permissioncontroller", "Permission controller",
            "Shows and stores app permission decisions.", "Apps cannot ask for permissions.")
        add(CRITICAL, "com.google.android.packageinstaller", "Package installer",
            "Installs and uninstalls apps.", "No app can be installed or removed.")
        add(CRITICAL, "com.google.android.ext.services", "Android Services Library",
            "Notification ranking and other core services.", "System features misbehave.")
        add(CRITICAL, "com.google.android.cellbroadcastreceiver", "Emergency alerts",
            "Receives government emergency and disaster alerts.", "You stop receiving emergency alerts.")
        add(CRITICAL, "com.google.android.networkstack", "Network stack",
            "Wi-Fi and mobile data connectivity checks.", "Networking breaks.")
        add(CRITICAL, "com.google.android.providers.media.module", "Media storage",
            "Indexes photos, videos and music for every app.", "Gallery, camera and file pickers break.")
        add(CRITICAL, "com.google.android.setupwizard", "Setup wizard",
            "First-start setup and some recovery flows.", "Some devices fail to finish setup after a reset.")
        add(REVIEW, "com.android.vending", "Google Play Store",
            "Installs and updates apps from Google Play.",
            "Play apps stop updating, and apps that check their Play licence may refuse to start. Install another store first.")
        add(REVIEW, "com.google.android.googlequicksearchbox", "Google app",
            "Search bar, Discover feed and voice search.",
            "The search widget and feed stop. On Pixels the home-screen search bar needs it.")
        add(REVIEW, "com.android.chrome", "Google Chrome",
            "Web browser. On some devices it also provides the in-app web view.",
            "Install and set another browser first.")
        add(REVIEW, "com.google.android.apps.messaging", "Google Messages",
            "SMS and RCS messaging.", "If it is your SMS app, choose another first or you will not receive texts.")
        add(REVIEW, "com.google.android.dialer", "Google Phone",
            "Calling app.", "If it is your phone app, choose another first or you cannot make calls.",
            criticalOn = setOf(Vendor.GOOGLE))
        add(REVIEW, "com.google.android.contacts", "Google Contacts",
            "Contacts app.", "Install another contacts app first. Contacts synced to Google stay in your account.")
        add(REVIEW, "com.google.android.inputmethod.latin", "Gboard",
            "Keyboard.", "Install and select another keyboard first or you cannot type.")
        add(REVIEW, "com.google.android.apps.nbu.files", "Files by Google",
            "File manager.", "On some devices it is the only file manager; install another first.")
        add(REVIEW, "com.google.android.apps.wellbeing", "Digital Wellbeing",
            "Screen time, app timers, bedtime and focus modes.", "These features disappear.")
        add(REVIEW, "com.google.android.apps.walletnfcrel", "Google Wallet",
            "Contactless payments, tickets and passes.", "Tap-to-pay and stored passes stop working.")
        add(REVIEW, "com.google.android.projection.gearhead", "Android Auto",
            "Phone integration with car displays.", "Android Auto stops working in your car.")
        add(REVIEW, "com.google.android.apps.safetyhub", "Personal Safety",
            "Car crash detection and emergency sharing.", "These emergency features stop.")
        add(REVIEW, "com.google.android.tts", "Speech Services by Google",
            "Text-to-speech for navigation and accessibility.", "Spoken directions and screen readers may go silent.")
        add(REVIEW, "com.google.android.marvin.talkback", "Android Accessibility Suite",
            "TalkBack, Select to Speak and switch access.", "Keep it if you or anyone using this phone relies on accessibility.")
        add(REVIEW, "com.google.android.as", "Android System Intelligence",
            "Live Caption, smart text selection and on-device suggestions.", "These features stop.")
        add(REVIEW, "com.google.android.apps.turbo", "Device Health Services",
            "Battery estimates and adaptive battery.", "Battery predictions become less accurate.")
        add(REVIEW, "com.google.android.syncadapters.contacts", "Google Contacts Sync",
            "Syncs contacts with your Google account.", "Contacts stop syncing to Google.")
        add(REVIEW, "com.google.android.syncadapters.calendar", "Google Calendar Sync",
            "Syncs calendars with your Google account.", "Calendars stop syncing to Google.")
        add(REVIEW, "com.google.android.partnersetup", "Google Partner Setup",
            "Configures Google apps for your carrier and manufacturer.", "Usually nothing visible.")
        add(REVIEW, "com.google.android.apps.restore", "Data Restore Tool",
            "Restores backups when setting up a phone.", "Restoring from a Google backup during setup fails.")
        add(REVIEW, "com.google.android.apps.subscriptions.red", "Google One",
            "Google account storage and device backup.", "Google One backup stops.")
        add(SAFE_CANDIDATE, "com.google.android.youtube", "YouTube", "Video app.", "YouTube links open in the browser.")
        add(SAFE_CANDIDATE, "com.google.android.apps.youtube.music", "YouTube Music", "Music streaming.", "None beyond the app itself.")
        add(SAFE_CANDIDATE, "com.google.android.videos", "Google TV", "Film and TV store.", "Purchased films play only on other devices.")
        add(SAFE_CANDIDATE, "com.google.android.apps.photos", "Google Photos",
            "Photo gallery and cloud backup.", "Cloud backup stops. Photos already on the device stay in your gallery.")
        add(SAFE_CANDIDATE, "com.google.android.apps.maps", "Google Maps", "Maps and navigation.", "Map links need another maps app.")
        add(SAFE_CANDIDATE, "com.google.android.gm", "Gmail", "Email app.", "Use another mail app for your account.")
        add(SAFE_CANDIDATE, "com.google.android.apps.docs", "Google Drive", "Cloud storage.", "Drive files are reachable from the web only.")
        add(SAFE_CANDIDATE, "com.google.android.apps.tachyon", "Google Meet", "Video calls.", "None beyond the app itself.")
        add(SAFE_CANDIDATE, "com.google.android.apps.magazines", "Google News", "News reader.", "None beyond the app itself.")
        add(SAFE_CANDIDATE, "com.google.android.apps.podcasts", "Google Podcasts", "Podcast player.", "None beyond the app itself.")
        add(SAFE_CANDIDATE, "com.google.android.keep", "Google Keep", "Notes.", "Notes stay in your Google account.")
        add(SAFE_CANDIDATE, "com.google.android.calendar", "Google Calendar", "Calendar app.", "Use another calendar app.")
        add(SAFE_CANDIDATE, "com.google.android.apps.bard", "Google Gemini", "AI assistant.", "None beyond the app itself.")
        add(SAFE_CANDIDATE, "com.google.android.apps.googleassistant", "Google Assistant", "Voice assistant shortcut.", "The assistant shortcut stops.")
        add(SAFE_CANDIDATE, "com.google.ar.core", "Google Play Services for AR", "Augmented reality for apps.", "AR features in apps stop.")
        add(SAFE_CANDIDATE, "com.google.android.apps.chromecast.app", "Google Home", "Smart home and Chromecast setup.", "You cannot set up Google devices from this phone.")
        add(SAFE_CANDIDATE, "com.google.android.apps.fitness", "Google Fit", "Fitness tracking.", "Fitness data stops being recorded.")
        add(SAFE_CANDIDATE, "com.google.android.feedback", "Market Feedback Agent", "Sends app crash feedback to Google.", "None for you.")
        add(SAFE_CANDIDATE, "com.google.android.printservice.recommendation", "Print Service Recommendation", "Suggests printer plugins.", "No printer suggestions.")

        // ---- Android core (all devices) ----
        add(CRITICAL, "android", "Android system", "The operating system itself.", "The phone cannot work.")
        add(CRITICAL, "com.android.systemui", "System UI", "Status bar, notifications and navigation.", "The phone becomes unusable.")
        add(CRITICAL, "com.android.settings", "Settings", "System settings.", "You cannot change settings or undo changes.")
        add(CRITICAL, "com.android.phone", "Phone services", "Mobile network and calls.", "No calls, SMS or mobile data.")
        add(CRITICAL, "com.android.server.telecom", "Telecom", "Call routing.", "No calls, including emergency calls.")
        add(CRITICAL, "com.android.emergency", "Emergency information", "Emergency contacts and medical info.", "Emergency information is unavailable.")
        add(CRITICAL, "com.android.cellbroadcastreceiver", "Emergency alerts", "Government emergency alerts.", "You stop receiving emergency alerts.")
        add(CRITICAL, "com.android.bluetooth", "Bluetooth", "Bluetooth stack.", "Bluetooth stops working.")
        add(CRITICAL, "com.android.nfc", "NFC", "NFC and contactless payments.", "NFC stops working.")
        add(CRITICAL, "com.android.shell", "Shell", "ADB and Shizuku run as this package.", "Shizuku and BLIND-I's restore actions stop working.")
        add(CRITICAL, "com.android.packageinstaller", "Package installer", "Installs and uninstalls apps.", "No app can be installed or removed.")
        add(CRITICAL, "com.android.permissioncontroller", "Permission controller", "App permission decisions.", "Apps cannot ask for permissions.")
        add(CRITICAL, "com.android.keychain", "Key chain", "Certificate storage for Wi-Fi and VPN.", "Secure Wi-Fi and VPN may fail.")
        add(CRITICAL, "com.android.location.fused", "Fused location", "Location for all apps.", "Location stops working.")
        add(REVIEW, "com.android.stk", "SIM toolkit", "Menus provided by your SIM card or carrier.", "Some carrier services stop.")
        add(SAFE_CANDIDATE, "com.android.egg", "Android Easter egg", "Hidden version game.", "None.")
        add(SAFE_CANDIDATE, "com.android.dreams.basic", "Basic screensaver", "Screensaver while charging.", "No screensaver.")
        add(SAFE_CANDIDATE, "com.android.bookmarkprovider", "Bookmark provider", "Legacy browser bookmarks.", "None on current devices.")

        // ---- Partner apps preinstalled by several manufacturers ----
        add(SAFE_CANDIDATE, "com.facebook.appmanager", "Facebook App Manager",
            "Updates preinstalled Facebook apps in the background.", "Preinstalled Facebook apps stop updating themselves.")
        add(SAFE_CANDIDATE, "com.facebook.services", "Facebook Services", "Background services for Facebook apps.", "None if you do not use Facebook apps.")
        add(SAFE_CANDIDATE, "com.facebook.system", "Facebook App Installer", "Installs Facebook apps.", "None if you do not use Facebook apps.")
        add(SAFE_CANDIDATE, "com.facebook.katana", "Facebook (preinstalled)", "Social network app.", "None beyond the app itself.")
        add(SAFE_CANDIDATE, "com.microsoft.skydrive", "OneDrive (preinstalled)", "Microsoft cloud storage.", "None beyond the app itself.")
        add(SAFE_CANDIDATE, "com.netflix.partner.activation", "Netflix activation", "Partner activation for Netflix.", "None.")
        add(SAFE_CANDIDATE, "com.netflix.mediaclient", "Netflix (preinstalled)", "Streaming app.", "None beyond the app itself.")
        add(SAFE_CANDIDATE, "com.linkedin.android", "LinkedIn (preinstalled)", "Social network app.", "None beyond the app itself.")
        add(SAFE_CANDIDATE, "com.spotify.music", "Spotify (preinstalled)", "Music streaming.", "None beyond the app itself.")

        samsung()
        xiaomi()
        motorola()
        oppo()
        vivo()
    }

    private fun MutableList<CatalogEntry>.samsung() {
        val v = Vendor.SAMSUNG
        add(CRITICAL, "com.sec.android.app.launcher", "One UI Home", "Samsung home screen.", "No home screen unless another launcher is set.", v)
        add(CRITICAL, "com.samsung.android.dialer", "Samsung Phone", "Calling app.", "You cannot make calls.", v)
        add(CRITICAL, "com.samsung.android.incallui", "In-call screen", "Screen shown during calls.", "Calls cannot be answered properly.", v)
        add(CRITICAL, "com.samsung.android.app.telephonyui", "Telephony UI", "Mobile network settings.", "Network settings break.", v)
        add(CRITICAL, "com.samsung.android.knox.containercore", "Knox container core", "Secure Folder and work profiles.", "Secure Folder and work profiles break.", v)
        add(CRITICAL, "com.samsung.android.biometrics.app.setting", "Biometrics", "Fingerprint and face unlock.", "Biometric unlock stops.", v)
        add(CRITICAL, "com.samsung.android.authfw", "Authentication framework", "Biometric authentication for apps.", "Biometric sign-in in apps fails.", v)
        add(CRITICAL, "com.wssyncmldm", "Software update", "Downloads system updates.", "Security updates stop.", v)
        add(CRITICAL, "com.sec.android.soagent", "Software update agent", "Checks for system updates.", "Security updates stop.", v)
        add(CRITICAL, "com.samsung.android.emergency", "Emergency mode", "Emergency mode and SOS.", "Emergency features stop.", v)
        add(REVIEW, "com.samsung.android.messaging", "Samsung Messages", "SMS and RCS.", "If it is your SMS app, choose another first.", v)
        add(REVIEW, "com.samsung.android.app.contacts", "Samsung Contacts", "Contacts app.", "Install another contacts app first.", v)
        add(REVIEW, "com.samsung.android.honeyboard", "Samsung Keyboard", "Keyboard.", "Select another keyboard first.", v)
        add(REVIEW, "com.sec.android.gallery3d", "Samsung Gallery", "Photos and videos.", "The camera's preview button may stop working.", v)
        add(REVIEW, "com.sec.android.app.myfiles", "My Files", "File manager.", "Install another file manager first.", v)
        add(REVIEW, "com.samsung.android.app.notes", "Samsung Notes", "Notes.", "Notes stored on the device are hidden until re-enabled.", v)
        add(REVIEW, "com.samsung.android.calendar", "Samsung Calendar", "Calendar.", "Use another calendar app.", v)
        add(REVIEW, "com.samsung.android.fmm", "Find My Mobile", "Locate, lock or wipe a lost phone.", "Anti-theft protection stops.", v)
        add(REVIEW, "com.samsung.knox.securefolder", "Secure Folder", "Separate encrypted space.", "Files inside Secure Folder become inaccessible.", v)
        add(REVIEW, "com.osp.app.signin", "Samsung account", "Samsung sign-in.", "Find My Mobile, Galaxy Store and Samsung Cloud stop.", v)
        add(REVIEW, "com.samsung.android.mobileservice", "Samsung Experience Service", "Shared services for Samsung apps.", "Samsung account features may fail.", v)
        add(REVIEW, "com.sec.android.app.samsungapps", "Galaxy Store", "Updates Samsung apps.", "Samsung apps and some system parts stop updating.", v)
        add(REVIEW, "com.samsung.android.scloud", "Samsung Cloud", "Samsung backup and sync.", "Samsung backup stops.", v)
        add(REVIEW, "com.samsung.android.spay", "Samsung Wallet", "Payments and passes.", "Samsung tap-to-pay stops.", v)
        add(REVIEW, "com.samsung.android.samsungpass", "Samsung Pass", "Password and sign-in manager.", "Saved Samsung Pass logins are unavailable.", v)
        add(REVIEW, "com.samsung.android.app.routines", "Modes and Routines", "Automations.", "Your routines stop running.", v)
        add(REVIEW, "com.samsung.android.app.cocktailbarservice", "Edge panels", "Side panel.", "Edge panels disappear.", v)
        add(REVIEW, "com.samsung.android.forest", "Digital Wellbeing", "Screen time and focus modes.", "These features disappear.", v)
        add(REVIEW, "com.samsung.android.app.sharelive", "Quick Share", "Nearby file sharing.", "Quick Share stops.", v)
        add(REVIEW, "com.samsung.android.app.watchmanager", "Galaxy Wearable", "Galaxy Watch and Buds.", "Wearables cannot be managed.", v)
        add(REVIEW, "com.samsung.android.da.daagent", "Dual Messenger", "Second copies of messaging apps.", "Dual app copies stop.", v)
        add(REVIEW, "com.samsung.android.game.gametools", "Game Booster", "In-game tools.", "Game Booster disappears.", v)
        add(REVIEW, "com.samsung.android.aremoji", "AR Emoji", "Camera AR emoji.", "AR Emoji mode disappears from the camera.", v)
        add(REVIEW, "com.samsung.android.lool", "Device Care", "Battery and storage care.", "Device Care settings disappear.", v)
        add(SAFE_CANDIDATE, "com.samsung.android.bixby.agent", "Bixby Voice", "Voice assistant.", "Bixby stops.", v)
        add(SAFE_CANDIDATE, "com.samsung.android.bixby.wakeup", "Bixby wake-up", "Wake word detection.", "\"Hi Bixby\" stops.", v)
        add(SAFE_CANDIDATE, "com.samsung.android.app.spage", "Samsung Free", "News feed on the home screen.", "The feed page disappears.", v)
        add(SAFE_CANDIDATE, "com.samsung.android.visionintelligence", "Bixby Vision", "Camera recognition.", "Bixby Vision stops.", v)
        add(SAFE_CANDIDATE, "com.samsung.android.app.tips", "Tips", "Usage tips.", "No tips.", v)
        add(SAFE_CANDIDATE, "com.samsung.android.arzone", "AR Zone", "AR camera effects.", "AR Zone disappears.", v)
        add(SAFE_CANDIDATE, "com.samsung.android.ardrawing", "AR Doodle", "AR drawing.", "AR Doodle disappears.", v)
        add(SAFE_CANDIDATE, "com.samsung.android.kidsinstaller", "Samsung Kids installer", "Installs Samsung Kids.", "Samsung Kids cannot be installed.", v)
        add(SAFE_CANDIDATE, "com.sec.android.easyMover", "Smart Switch", "Phone-to-phone transfer.", "Transfer is unavailable until re-enabled.", v)
        add(SAFE_CANDIDATE, "com.samsung.android.smartswitchassistant", "Smart Switch Assistant", "Helper for Smart Switch.", "None outside transfers.", v)
        add(SAFE_CANDIDATE, "com.samsung.android.voc", "Samsung Members", "Community and diagnostics.", "None beyond the app itself.", v)
        add(SAFE_CANDIDATE, "com.samsung.android.game.gamehome", "Game Launcher", "Game library.", "Game Launcher disappears.", v)
        add(SAFE_CANDIDATE, "com.samsung.android.tvplus", "Samsung TV Plus", "Free TV streaming.", "None beyond the app itself.", v)
        add(SAFE_CANDIDATE, "com.samsung.android.app.appsedge", "Apps edge", "Edge panel with apps.", "That panel disappears.", v)
        add(SAFE_CANDIDATE, "com.samsung.android.app.taskedge", "Tasks edge", "Edge panel with shortcuts.", "That panel disappears.", v)
        add(SAFE_CANDIDATE, "com.samsung.android.service.peoplestripe", "People edge", "Edge panel with contacts.", "That panel disappears.", v)
        add(SAFE_CANDIDATE, "com.samsung.android.svoiceime", "Samsung voice input", "Voice typing.", "Samsung voice typing stops.", v)
        add(SAFE_CANDIDATE, "com.sec.android.app.sbrowser", "Samsung Internet", "Web browser.", "Use another browser.", v)
        add(SAFE_CANDIDATE, "com.samsung.android.email.provider", "Samsung Email", "Email app.", "Use another mail app.", v)
        add(SAFE_CANDIDATE, "com.samsung.android.mateagent", "Galaxy Friends", "Samsung promotions.", "None.", v)
        add(SAFE_CANDIDATE, "com.samsung.android.rubin.app", "Customization Service", "Personalised suggestions from your usage patterns.", "Fewer personalised suggestions.", v)
        add(SAFE_CANDIDATE, "com.sec.android.diagmonagent", "Diagnostic monitor agent", "Sends diagnostic data to Samsung.", "None for you.", v)
        add(SAFE_CANDIDATE, "com.samsung.android.dqagent", "Device quality agent", "Collects device quality data for Samsung.", "None for you.", v)
    }

    private fun MutableList<CatalogEntry>.xiaomi() {
        val v = Vendor.XIAOMI
        add(CRITICAL, "com.miui.securitycenter", "Security", "HyperOS/MIUI permission, autostart and cleaner manager.", "Permission management breaks.", v)
        add(CRITICAL, "com.lbe.security.miui", "Permission manager", "Stores HyperOS/MIUI permission decisions.", "Apps cannot receive permissions.", v)
        add(CRITICAL, "com.miui.home", "System launcher", "Home screen.", "No home screen unless another launcher is set.", v)
        add(CRITICAL, "com.android.updater", "System updater", "Downloads system updates.", "Security updates stop.", v)
        add(CRITICAL, "com.miui.powerkeeper", "Battery and performance", "Power management.", "Battery and charging behaviour break.", v)
        add(CRITICAL, "com.miui.securitycore", "Security core", "Second space and app lock.", "Second space and app lock break.", v)
        add(CRITICAL, "com.xiaomi.misettings", "Settings additions", "Parts of the Settings app.", "Settings screens break.", v)
        add(CRITICAL, "com.miui.global.packageinstaller", "Package installer", "Installs apps.", "No app can be installed.", v)
        add(REVIEW, "com.xiaomi.joyose", "Joyose", "Performance and thermal profiles for games.", "Game performance may change.", v)
        add(REVIEW, "com.miui.daemon", "MIUI daemon", "Collects system statistics; some builds use it for performance.", "Usually nothing visible.", v)
        add(REVIEW, "com.miui.weather2", "Weather", "Weather app and widget.", "The weather widget stops.", v)
        add(REVIEW, "com.miui.notes", "Notes", "Notes.", "Notes are hidden until re-enabled.", v)
        add(REVIEW, "com.miui.gallery", "Gallery", "Photos; the camera opens it for previews.", "The camera's preview button may stop working.", v)
        add(REVIEW, "com.android.thememanager", "Themes", "Themes and wallpapers.", "Theme and wallpaper changes may fail.", v)
        add(REVIEW, "com.miui.cloudservice", "Xiaomi Cloud", "Xiaomi backup and sync.", "Xiaomi Cloud backup stops.", v)
        add(REVIEW, "com.xiaomi.finddevice", "Find Device", "Locate or lock a lost phone.", "Anti-theft protection stops.", v)
        add(REVIEW, "com.xiaomi.account", "Xiaomi account", "Xiaomi sign-in.", "Find Device and Xiaomi Cloud stop.", v)
        add(REVIEW, "com.xiaomi.discover", "System apps updater", "Updates Xiaomi system apps.", "Xiaomi apps stop updating.", v)
        add(REVIEW, "com.xiaomi.xmsf", "Xiaomi Service Framework", "Push notifications for Xiaomi apps.", "Xiaomi app notifications may stop.", v)
        add(REVIEW, "com.xiaomi.mi_connect_service", "Xiaomi Interconnectivity", "Connection to other Xiaomi devices.", "Cross-device features stop.", v)
        add(REVIEW, "com.xiaomi.midrop", "ShareMe", "File sharing.", "ShareMe stops.", v)
        add(REVIEW, "com.miui.cleaner", "Cleaner", "Storage cleaner.", "The cleaner disappears.", v)
        add(REVIEW, "com.mi.android.globalFileexplorer", "File Manager", "File manager.", "Install another file manager first.", v)
        add(REVIEW, "com.miui.screenrecorder", "Screen recorder", "Screen recording.", "Screen recording stops.", v)
        add(SAFE_CANDIDATE, "com.miui.analytics", "MIUI Analytics", "Sends usage data to Xiaomi.", "None for you.", v)
        add(SAFE_CANDIDATE, "com.miui.msa.global", "MIUI System Ads", "Shows ads inside system apps.", "Fewer ads.", v)
        add(SAFE_CANDIDATE, "com.miui.systemAdSolution", "Xiaomi ad services", "Ad delivery for system apps.", "Fewer ads.", v)
        add(SAFE_CANDIDATE, "com.xiaomi.mipicks", "GetApps", "Xiaomi app store.", "Apps from GetApps stop updating.", v)
        add(SAFE_CANDIDATE, "com.miui.videoplayer", "Mi Video", "Video player.", "Use another video player.", v)
        add(SAFE_CANDIDATE, "com.miui.player", "Mi Music", "Music player.", "Use another music player.", v)
        add(SAFE_CANDIDATE, "com.mi.globalbrowser", "Mi Browser", "Web browser.", "Use another browser.", v)
        add(SAFE_CANDIDATE, "com.miui.yellowpage", "Yellow Pages", "Business caller ID.", "No business caller ID.", v)
        add(SAFE_CANDIDATE, "com.miui.hybrid", "Quick Apps", "Mini apps.", "None.", v)
        add(SAFE_CANDIDATE, "com.miui.bugreport", "Bug report", "Sends bug reports to Xiaomi.", "None for you.", v)
        add(SAFE_CANDIDATE, "com.miui.miservice", "Services & feedback", "Support and feedback.", "None beyond the app itself.", v)
        add(SAFE_CANDIDATE, "com.xiaomi.glgm", "Games", "Game store.", "None beyond the app itself.", v)
        add(SAFE_CANDIDATE, "com.miui.compass", "Compass", "Compass app.", "None beyond the app itself.", v)
        add(SAFE_CANDIDATE, "com.miui.personalassistant", "App vault", "Widget feed left of the home screen.", "The feed page disappears.", v)
        add(SAFE_CANDIDATE, "com.miui.android.fashiongallery", "Wallpaper carousel", "Lock-screen wallpaper feed with ads.", "The carousel stops.", v)
    }

    private fun MutableList<CatalogEntry>.motorola() {
        val v = Vendor.MOTOROLA
        add(CRITICAL, "com.motorola.ccc.ota", "System updates", "Downloads system updates.", "Security updates stop.", v)
        add(CRITICAL, "com.motorola.launcher3", "Moto launcher", "Home screen.", "No home screen unless another launcher is set.", v)
        add(REVIEW, "com.motorola.moto", "Moto", "Settings for Moto gestures and features.", "Moto feature settings disappear.", v)
        add(REVIEW, "com.motorola.actions", "Moto Actions", "Gestures such as chop for flashlight.", "Moto gestures stop.", v)
        add(REVIEW, "com.motorola.motodisplay", "Peek Display", "Notifications on the lock screen.", "Peek Display stops.", v)
        add(SAFE_CANDIDATE, "com.motorola.gamemode", "Gametime", "Game mode.", "Gametime disappears.", v)
        add(SAFE_CANDIDATE, "com.motorola.genie", "Device Help", "Support and diagnostics.", "None beyond the app itself.", v)
    }

    private fun MutableList<CatalogEntry>.oppo() {
        val v = Vendor.OPPO
        add(CRITICAL, "com.coloros.safecenter", "Security center", "ColorOS permission and startup manager.", "Permission management breaks.", v)
        add(CRITICAL, "com.coloros.securitypermission", "Permission manager", "Stores permission decisions.", "Apps cannot receive permissions.", v)
        add(CRITICAL, "com.oplus.ota", "System update", "Downloads system updates.", "Security updates stop.", v)
        add(REVIEW, "com.heytap.cloud", "HeyTap Cloud", "Backup and sync.", "Cloud backup stops.", v)
        add(REVIEW, "com.heytap.mcs", "HeyTap push", "Notifications for HeyTap apps.", "Those notifications stop.", v)
        add(REVIEW, "com.heytap.openid", "OpenID", "Device and advertising identifier service.", "Some sign-ins may fail.", v)
        add(REVIEW, "com.coloros.weather.service", "Weather service", "Weather data for widgets.", "Weather widgets stop.", v)
        add(REVIEW, "com.coloros.filemanager", "File Manager", "File manager.", "Install another file manager first.", v)
        add(REVIEW, "com.coloros.gallery3d", "Photos", "Gallery; the camera opens it for previews.", "The camera's preview button may stop working.", v)
        add(REVIEW, "com.coloros.phonemanager", "Phone Manager", "Cleaner and security scans.", "These tools disappear.", v)
        add(SAFE_CANDIDATE, "com.heytap.market", "App Market", "OPPO app store.", "Apps from App Market stop updating.", v)
        add(SAFE_CANDIDATE, "com.heytap.browser", "Browser", "Web browser.", "Use another browser.", v)
        add(SAFE_CANDIDATE, "com.coloros.gamespaceui", "Game Space", "Game library and tools.", "Game Space disappears.", v)
        add(SAFE_CANDIDATE, "com.nearme.statistics.rom", "Usage statistics", "Sends usage statistics to the manufacturer.", "None for you.", v)
        add(SAFE_CANDIDATE, "com.coloros.childrenspace", "Kid Space", "Child mode.", "Kid Space disappears.", v)
    }

    private fun MutableList<CatalogEntry>.vivo() {
        val v = Vendor.VIVO
        add(CRITICAL, "com.vivo.permissionmanager", "Permission manager", "Stores permission decisions.", "Apps cannot receive permissions.", v)
        add(CRITICAL, "com.iqoo.secure", "i Manager", "Security, permissions and background management.", "Permission and battery management break.", v)
        add(CRITICAL, "com.bbk.launcher2", "System launcher", "Home screen.", "No home screen unless another launcher is set.", v)
        add(CRITICAL, "com.bbk.updater", "System update", "Downloads system updates.", "Security updates stop.", v)
        add(REVIEW, "com.vivo.easyshare", "EasyShare", "Phone transfer and file sharing.", "EasyShare stops.", v)
        add(REVIEW, "com.vivo.daemonService", "System daemon", "Background system service.", "Some system features may fail.", v)
        add(REVIEW, "com.vivo.gallery", "Albums", "Gallery; the camera opens it for previews.", "The camera's preview button may stop working.", v)
        add(SAFE_CANDIDATE, "com.vivo.appstore", "V-Appstore", "vivo app store.", "Apps from V-Appstore stop updating.", v)
        add(SAFE_CANDIDATE, "com.vivo.browser", "Browser", "Web browser.", "Use another browser.", v)
        add(SAFE_CANDIDATE, "com.vivo.globalsearch", "Global search", "Search page.", "The search page disappears.", v)
    }

    private val byPackage: Map<String, List<CatalogEntry>> = entries.groupBy { it.packageName }

    /** Number of catalog entries that apply on this vendor's devices. */
    fun coverage(vendor: Vendor): Int = entries.count { it.vendors.isEmpty() || vendor in it.vendors }

    fun entryFor(packageName: String, vendor: Vendor): CatalogEntry? =
        byPackage[packageName]?.firstOrNull { it.vendors.isEmpty() || vendor in it.vendors }

    private val corePrefixes = listOf("com.android.providers.", "com.android.server.", "com.android.networkstack", "com.google.android.networkstack")

    /**
     * Classifies one package for this device. Order matters: live system roles and BLIND-I itself
     * are protected before the catalog is consulted.
     */
    fun classify(
        packageName: String,
        isSystem: Boolean,
        vendor: Vendor,
        roles: SystemRoles,
        ownPackage: String,
    ): PackageClassification {
        val role = when (packageName) {
            ownPackage -> "BLIND-I itself"
            roles.launcher -> "your current home screen"
            roles.dialer -> "your current phone app"
            roles.sms -> "your current SMS app"
            roles.inputMethod -> "your current keyboard"
            roles.webView -> "the current system WebView"
            in roles.deviceAdmins -> "an active device administrator"
            else -> null
        }
        val entry = entryFor(packageName, vendor)
        if (role != null) {
            return PackageClassification(
                CRITICAL, entry?.name,
                entry?.purpose ?: "This package is $role.",
                "It is $role. Choose a replacement in Android settings before changing it.",
                fromCatalog = entry != null,
            )
        }
        if (entry != null) {
            val risk = if (vendor in entry.criticalOn) CRITICAL else entry.risk
            return PackageClassification(risk, entry.name, entry.purpose, entry.consequence, fromCatalog = true)
        }
        if (corePrefixes.any { packageName.startsWith(it) }) {
            return PackageClassification(CRITICAL, null, "Core Android component.", "System functions may break.", fromCatalog = false)
        }
        return if (isSystem) {
            PackageClassification(
                RiskClass.UNKNOWN, null,
                "Not in BLIND-I's catalog for this manufacturer.",
                "Unknown. Leave it unless you know exactly what it does.",
                fromCatalog = false,
            )
        } else {
            PackageClassification(
                RiskClass.USER_APP, null,
                "An app installed on this device after setup.",
                "You can uninstall it normally.",
                fromCatalog = false,
            )
        }
    }

    /** Google's package namespace. Used for identification only, never as a reason to remove. */
    fun isGoogle(packageName: String): Boolean =
        packageName.startsWith("com.google.") || packageName == "com.android.vending" || packageName == "com.android.chrome"
}
