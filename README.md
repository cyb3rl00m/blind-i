<p align="center">
  <img src="docs/branding/blindi-logo.png" alt="BLIND-I logo" width="160">
</p>

<h1 align="center">BLIND-I</h1>
<p align="center"><b>Android Privacy &amp; Security Control Center</b><br>Your phone. Your privacy. Your rules.</p>

---

BLIND-I shows what your phone is really doing for your privacy and security, and helps you take control: reduce Google and manufacturer bloat, find trackers, set up encrypted DNS or on-device DNS filtering, switch to open-source apps, and keep private files in an encrypted vault.

It is **an ordinary app**, not a custom ROM. It works without root. [Shizuku](https://shizuku.rikka.app/) unlocks optional system changes (disabling apps, revoking permissions, setting Private DNS); everything else works without it.

> **Status: v0.11.0 beta.** All planned features are implemented and covered by automated tests, but not yet verified on physical phones of every manufacturer. Please report problems with your device model.

## Principles

- No ads, no analytics, no telemetry, no tracking, no accounts, no backend.
- Offline-first. The network is used only for features you start: DNS filtering forwards your allowed lookups to the DNS server you pick, and a blocklist downloads only when you ask.
- Nothing changes on your device without an explanation, a risk rating and your confirmation. Every change is recorded and can be undone from the change history.
- No fabricated scores and no claims of "complete" privacy. Every finding says how BLIND-I knows it: **Verified**, **Detected**, **Inferred**, **Unknown** or **Unsupported**. Unknown checks never count as good.

## Supported phones

Android 8.0 (API 26) and newer. BLIND-I recognises the manufacturer and applies only knowledge that is specific to it:

| Manufacturer | Package catalogue | Settings paths and Shizuku notes |
|---|---|---|
| Samsung (One UI) | ✓ | Auto Blocker, Knox |
| Xiaomi, Redmi, POCO (HyperOS, MIUI) | ✓ | "USB debugging (Security settings)", HyperOS permission layer |
| Google Pixel | ✓ (Google apps; Pixel-critical overrides) | stock |
| Motorola | ✓ | stock |
| OPPO, realme, OnePlus (ColorOS) | ✓ | "Disable permission monitoring" |
| vivo, iQOO (OriginOS, Funtouch OS) | ✓ | ADB restrictions reported as failures |
| Other manufacturers | Google, Android core and partner apps only | generic |

A manufacturer's list is never applied to another manufacturer's phone. Unknown packages are never recommended for removal.

## Features

**First start.** The eye opens, the slash strikes it, and the setup wizard walks you through: Shizuku, BLIND-I's permissions, installs from unknown sources, private app stores (a verified F-Droid install and Aurora Store), a restore point, replacing apps with open-source ones, tracking protection, secure DNS, a privacy profile, a private VPN, a minimalist launcher, the encrypted vault, a PIN or fingerprint lock for BLIND-I and protection against uninstalling. Every step can be skipped and run again later from **Home → ⚙ → Run the setup again**.

Five tabs:

**Home** – live status (secure DNS, Shizuku, F-Droid), explainable privacy score (0–100) that counts only verifiable checks, device summary, privacy report. The gear opens the security audit and settings: BLIND-I lock, removal protection, restore points, change history with undo, what BLIND-I requests, licence.

**Apps**
- *Replace* – apps on this phone with open-source alternatives. **Replace** installs the alternative through F-Droid, makes it the default where Android allows (browser, phone, SMS, keyboard) and then removes the old app: user apps through Android's uninstall dialog, preinstalled apps for your user through Shizuku. Choose another alternative or keep the app.
- *Remove* – the De-Google center: Google and manufacturer apps grouped into safe candidates, review first and keep. Disable, uninstall for the current user and restore, each with confirmation and undo.
- *Lock* – App Lock. Tick apps and choose PIN only or PIN or fingerprint. Locked apps are paused through Shizuku (`pm suspend`) and stopped (`am force-stop`): Android does not start them or keep them in memory until you open them from BLIND-I. They lock again when the screen turns off.
- *All apps* – every package with risk class, permissions, trackers and installer.
- Catalogue, minimalist mode and Shizuku diagnostics.

**Privacy**
- *Secure DNS* – pick a free encrypted DNS service (AdGuard, DNS4EU ad-blocking, Quad9, DNS4EU, NextDNS) and apply it in one tap. With Shizuku and no blocking it is set as Android's Private DNS; otherwise BLIND-I runs a local DNS-over-HTTPS resolver that can also block tracker domains for every app.
- *Tracking* – tracking services on this phone, including manufacturer analytics and Google services, disabled by your choice. Disabling Google Play services is possible but marked as expert: many apps stop working.
- *Profile* – Balanced, Strict and Maximum Privacy plans built for this phone, previewed before anything is applied.
- *VPN* – private VPN apps (Mullvad VPN, Proton VPN) and RethinkDNS, installed from F-Droid or their official sources.
- Tracker SDKs inside apps, blocklists and allowlist, manual Private DNS.

**Permissions** – which apps hold location, background location, camera, microphone, contacts, SMS, phone, call log, calendar, nearby devices, notifications, body sensors, activity and media. Revoke a permission right there with Shizuku, or jump to Android settings.

**Vault** – *Files*, *Photos*, *Notes* and *Hidden apps*, encrypted on the phone with AES-256-GCM. Notes are written inside the vault. Hidden apps are turned off for your user (Shizuku), so they leave the launcher; the list of hidden apps is encrypted too.

**Restore points** – save which apps and system services are installed and turned on, plus Private DNS. Restoring turns back on everything that was active and lists apps to install again; it never removes anything. Export a restore point to keep it off the phone. App data (chats, photos) cannot be included: Android does not let any app read other apps' data.

## Install

1. Download `blindi-<version>.apk` from [Releases](https://github.com/cyb3rl00m/blind-i/releases) and check the `.sha256` file if you like.
2. Open the APK on your phone and allow installs from your browser or file manager when Android asks.

Development builds of every commit are available as the `blindi-debug-apk` artifact of the [Android CI workflow](https://github.com/cyb3rl00m/blind-i/actions/workflows/android.yml). A debug build cannot be updated by a release build or the reverse (different signatures).

More detail: [docs/USER_GUIDE.md](docs/USER_GUIDE.md).

## Shizuku setup (optional)

1. Install Shizuku from [shizuku.rikka.app](https://shizuku.rikka.app/download/).
2. Start it: on Android 11+ with *Wireless debugging* (no computer needed), otherwise with ADB from a computer. Follow the [official guide](https://shizuku.rikka.app/guide/setup/).
3. Manufacturer extras: Samsung – turn off Auto Blocker for USB; Xiaomi/Redmi/POCO – enable "USB debugging (Security settings)"; OPPO/realme/OnePlus – enable "Disable permission monitoring".
4. In BLIND-I tap the Shizuku status on **Home** (or **Apps → Shizuku**) and **Authorise BLIND-I**. The setup wizard shows these steps for your phone.

Shizuku runs with ADB identity, not root, and stops after a reboot unless the phone is rooted.

## Permissions BLIND-I requests

| Permission | Why |
|---|---|
| `QUERY_ALL_PACKAGES` | See every installed app for the inventory, permission audit and tracker scan. |
| `ACCESS_NETWORK_STATE` | Read the Private DNS state of the current network. |
| `INTERNET` | Send DNS lookups to the secure DNS service you chose; download a blocklist or F-Droid when you ask. |
| `REQUEST_INSTALL_PACKAGES` | Install F-Droid after checking its signing certificate. Android asks you first. |
| `REQUEST_DELETE_PACKAGES` | Show Android's uninstall dialog for the old app when you replace it. Android asks you every time. |
| `USE_BIOMETRIC` | Unlock BLIND-I and locked apps with your fingerprint. |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `POST_NOTIFICATIONS` | Keep encrypted DNS running, and relock an opened locked app when the screen turns off. Both show a notification. |
| `BIND_DEVICE_ADMIN` (receiver) | Optional removal protection. BLIND-I asks for no admin policies: it cannot lock, wipe or monitor the phone. |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Ask, during setup, to keep secure DNS running on phones with aggressive battery savers. |

The VPN service, launcher activity and Shizuku provider are protected by system permissions and are inactive until you turn the feature on.

## Uninstall

If removal protection is on, turn it off first: **Home → ⚙ → Protect BLIND-I from removal → Turn off protection** (or Android Settings → Security → Device admin apps). Unlock any locked apps in **Apps → Lock** (untick them and save) so they are not left paused.

## Build from source

Requirements: JDK 17+ and the Android SDK (API 36). Android Studio provides both.

```sh
./gradlew assembleDebug           # app/build/outputs/apk/debug/
./gradlew testDebugUnitTest       # unit, ViewModel, Room, crypto and Robolectric UI tests
./gradlew lintDebug assembleRelease
```

Signed releases are built by `.github/workflows/release.yml` when a `v*` tag is pushed. Signing keys come only from repository secrets (`BLINDI_KEYSTORE_BASE64`, `BLINDI_KEYSTORE_PASSWORD`, `BLINDI_KEY_ALIAS`, `BLINDI_KEY_PASSWORD`).

## Security model

See [SECURITY.md](SECURITY.md), [docs/THREAT_MODEL.md](docs/THREAT_MODEL.md) and [ARCHITECTURE.md](ARCHITECTURE.md). In short: unprivileged reads through public APIs; privileged changes only through a fixed, validated set of Shizuku operations without a shell; vault files encrypted with AES-256-GCM under a key protected by your passphrase and the Android Keystore; no data leaves the device.

## Known limitations

An app cannot see or change everything. It cannot read the bootloader state, cannot intercept the lock-screen PIN (so a system-wide duress PIN is impossible), cannot disable apps without Shizuku or root, and can run only one VPN at a time. Full list with the alternative BLIND-I uses for each: [docs/ANDROID_LIMITATIONS.md](docs/ANDROID_LIMITATIONS.md).

## Contributing

Issues and pull requests are welcome. Please:

- keep the principles above: no analytics, trackers or hidden network calls;
- add catalogue entries only with a source, and mark them REVIEW when unsure;
- keep privileged operations in `core/shizuku`, behind confirmation and history;
- add tests and make sure `./gradlew testDebugUnitTest lintDebug assembleRelease` passes.

## License

BLIND-I is free software, licensed under the **GNU General Public License v3.0** ([LICENSE](LICENSE)). You may use, study, share and modify it; distributed modified versions must stay under GPL-3.0 and include their source code.

Third-party components: Android Jetpack libraries and Dagger/Hilt (Apache-2.0), Shizuku API (MIT). The optional StevenBlack hosts list is downloaded at your request and is MIT-licensed.
