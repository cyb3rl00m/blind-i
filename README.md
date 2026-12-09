<p align="center">
  <img src="docs/branding/blindi-logo.png" alt="BLIND-I logo" width="160">
</p>

<h1 align="center">BLIND-I</h1>
<p align="center"><b>Android Privacy &amp; Security Control Center</b><br>Your phone. Your privacy. Your rules.</p>

---

BLIND-I is an Android app that shows you what your phone is really doing for your privacy and security, and helps you take control: reduce Google dependence, find trackers, set up encrypted DNS, replace proprietary apps with open-source ones and keep private files in an encrypted vault.

It is **an ordinary app**, not a custom ROM. It works without root. [Shizuku](https://shizuku.rikka.app/) will unlock optional extra features, but it is never required.

> **Status: early development (v0.1.0, Phase 1).** The app installs and runs, and its security checks are real. Most features are still planned. See [ROADMAP.md](ROADMAP.md).

## Principles

- No ads, no analytics, no telemetry, no tracking, no accounts.
- Offline-first. The current build does not even request the `INTERNET` permission.
- Nothing changes on your device without an explanation and your confirmation.
- Every change is recorded and, where possible, reversible.
- No fabricated scores and no claims of "complete" privacy. Every finding says how BLIND-I knows it: **Verified**, **Detected**, **Inferred**, **Unknown** or **Unsupported**.

## What works today (Phase 1)

| Area | Status |
|---|---|
| App shell, dark BLIND-I theme, launcher icon, 5-tab navigation | Working |
| Device audit: Android version, security patch age, screen lock, storage encryption, developer options, USB debugging, Private DNS on the current network, Shizuku presence | Working, from public Android APIs |
| Dashboard: summary of checks, items that need attention, rescan | Working |
| Security: every check with explanation and a button to the matching system settings | Working |
| Settings: permissions BLIND-I requests, backup status, change history, about | Working |
| Privacy score | Planned (Phase 2). The dashboard shows no number until it can be justified. |
| Privacy and Apps tabs | List the planned features and their phase. No fake controls. |

## Planned features

Permission audit and app inventory · Shizuku control center · De-Google center with safe disable/restore and change history · Tracker detection and Private DNS guidance · optional local DNS filtering · open-source app catalog with F-Droid · minimalist mode · encrypted vault · privacy profiles. Details and order: [ROADMAP.md](ROADMAP.md).

## Supported Android versions

Android 8.0 (API 26) and newer. Some checks need newer versions (Private DNS needs Android 9); the app says so when a check is unavailable.

## Install

1. Open the latest successful run of the [Android CI workflow](https://github.com/cyb3rl00m/blind-i/actions/workflows/android.yml).
2. Download the `blindi-debug-apk` artifact and unzip it.
3. Install the APK on your phone (allow installs from your browser or file manager when Android asks).

Signed release builds come with Phase 10.

## Shizuku setup

Not needed yet. BLIND-I only checks whether the Shizuku app is installed. Connection and authorisation arrive in Phase 3, with setup instructions here.

## Build from source

Requirements: JDK 17 or newer and the Android SDK (API 36). Android Studio provides both.

```sh
./gradlew assembleDebug           # app/build/outputs/apk/debug/
./gradlew testDebugUnitTest       # unit, ViewModel, Room and Robolectric UI tests
./gradlew lintDebug
```

## Security model

BLIND-I reads device state through public, unprivileged APIs and never changes system settings itself; it opens the relevant system screen instead. Its own data stays in private app storage and is excluded from Android backups and device transfers. See [SECURITY.md](SECURITY.md), [docs/THREAT_MODEL.md](docs/THREAT_MODEL.md) and [ARCHITECTURE.md](ARCHITECTURE.md).

## Known limitations

An ordinary Android app cannot see everything. It cannot read the bootloader state, cannot change Private DNS on its own, cannot list every installed app without a declared reason, and cannot intercept the lock screen. The full list, with the closest legitimate alternative for each, is in [docs/ANDROID_LIMITATIONS.md](docs/ANDROID_LIMITATIONS.md).

## Contributing

Issues and pull requests are welcome. Please:

- keep the principles above: no analytics, trackers or hidden network calls;
- keep privileged and destructive operations behind an explicit explanation and confirmation;
- add tests for new logic and make sure `./gradlew testDebugUnitTest lintDebug` passes;
- never present a value as verified unless a platform API reported it.

## License

**Not chosen yet.** Until the repository owner adds a license, all rights are reserved by the owner. A copyleft license such as GPL-3.0 is common for privacy tools and is accepted by F-Droid; the choice will be recorded here and in a `LICENSE` file.

Third-party components: Android Jetpack libraries and Dagger/Hilt (Apache-2.0). Shizuku API (MIT) will be added in Phase 3.
