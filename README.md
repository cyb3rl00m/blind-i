<p align="center">
  <img src="docs/branding/blindi-logo.png" alt="BLIND-I logo" width="160">
</p>

<h1 align="center">BLIND-I</h1>
<p align="center"><b>Android Privacy &amp; Security Control Center</b><br>Your phone. Your privacy. Your rules.</p>

---

BLIND-I shows what your phone is really doing for your privacy and security, and helps you take control: reduce Google and manufacturer bloat, find trackers, set up encrypted DNS or on-device DNS filtering, switch to open-source apps, and keep private files in an encrypted vault.

It is **an ordinary app**, not a custom ROM. It works without root. [Shizuku](https://shizuku.rikka.app/) unlocks optional system changes (disabling apps, revoking permissions, setting Private DNS); everything else works without it.

> **Status: v0.9.0 beta.** All planned features are implemented and covered by automated tests, but not yet verified on physical phones of every manufacturer. Please report problems with your device model.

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

**Home** – explainable privacy score (0–100) that counts only verifiable checks and shows every point; device summary; apps with trackers or broad permissions; Markdown privacy report.

**Privacy**
- *Privacy profiles* – Balanced, Strict and Maximum Privacy plans built for this phone, previewed as reversible, uncertain, manual and unsupported items before anything is applied.
- *Permission audit* – which apps hold location, background location, camera, microphone, contacts, SMS, phone, call log, calendar, nearby devices, notifications, body sensors, activity and media.
- *Trackers* – known advertising, analytics, attribution and crash-reporting SDKs (AdMob, Firebase Analytics, Facebook, AppsFlyer, Adjust, AppLovin, Unity Ads and 20 more) with the manifest evidence.
- *Private DNS* – current state, AdGuard, Mullvad, NextDNS and Quad9 explained, the exact menu path for your phone, and one-tap apply with Shizuku.
- *DNS filtering* – optional local VPN that answers only DNS: blocks tracker domains for every app, built-in list plus imported or downloaded hosts lists, allowlist, live counters.

**Apps**
- *Installed apps* – every package with risk class, permissions, trackers, installer; search and filters.
- *De-Google center* – Google and manufacturer apps grouped into safe candidates, review first and keep. Disable, enable, uninstall for the current user and restore via Shizuku, each with confirmation and undo.
- *Open-source alternatives* – "Google Photos detected → Fossify Gallery", side-by-side comparison, licence and source; installation is handed to F-Droid.
- *Minimalist mode* – optional text-only home screen (BLIND-I Home), greyscale and notification guidance.
- *Shizuku* – status, authorisation, diagnostics and manufacturer notes.

**Security** – audit of Android version, patch age, screen lock, encryption, developer options, USB debugging, Private DNS and Shizuku, with links to the right settings; **encrypted vault** for selected files.

**Settings** – what BLIND-I itself requests (read from its installed package), backup status, change history with undo, licence.

## Install

1. Download `blindi-<version>.apk` from [Releases](https://github.com/cyb3rl00m/blind-i/releases) and check the `.sha256` file if you like.
2. Open the APK on your phone and allow installs from your browser or file manager when Android asks.

Development builds of every commit are available as the `blindi-debug-apk` artifact of the [Android CI workflow](https://github.com/cyb3rl00m/blind-i/actions/workflows/android.yml). A debug build cannot be updated by a release build or the reverse (different signatures).

More detail: [docs/USER_GUIDE.md](docs/USER_GUIDE.md).

## Shizuku setup (optional)

1. Install Shizuku from [shizuku.rikka.app](https://shizuku.rikka.app/download/).
2. Start it: on Android 11+ with *Wireless debugging* (no computer needed), otherwise with ADB from a computer. Follow the [official guide](https://shizuku.rikka.app/guide/setup/).
3. Manufacturer extras: Samsung – turn off Auto Blocker for USB; Xiaomi/Redmi/POCO – enable "USB debugging (Security settings)"; OPPO/realme/OnePlus – enable "Disable permission monitoring".
4. In BLIND-I open **Apps → Shizuku → Authorise BLIND-I**.

Shizuku runs with ADB identity, not root, and stops after a reboot unless the phone is rooted.

## Permissions BLIND-I requests

| Permission | Why |
|---|---|
| `QUERY_ALL_PACKAGES` | See every installed app for the inventory, permission audit and tracker scan. |
| `ACCESS_NETWORK_STATE` | Read the Private DNS state of the current network. |
| `INTERNET` | Forward allowed DNS lookups while DNS filtering is on; download a blocklist when you ask. |

The VPN service, launcher activity and Shizuku provider are protected by system permissions and are inactive until you turn the feature on.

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
