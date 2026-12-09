# BLIND-I Roadmap

A feature is **done** only when its logic, error handling and tests work, not when its screen exists. Every phase below passed CI (build, unit tests, lint, R8 release build).

| Phase | Scope | Status |
|---|---|---|
| 0 | Repository inspection, technical plan, documentation | Done |
| 1 | Application foundation | Done |
| 2 | Device scanner and privacy dashboard | Done |
| 3 | Shizuku integration | Done |
| 4 | De-Google center | Done |
| 5 | Tracker defense | Done |
| 6 | Open-source app center | Done |
| 7 | Minimalist mode | Done |
| 8 | Security center and vault | Done — independent security review pending |
| 9 | Privacy profiles and reporting | Done |
| 10 | Final quality and release | v0.9.0 beta — device testing pending |
| 11 | Setup wizard, navigation redesign, secure DNS presets, replace flow, vault notes and hidden apps | v0.10.0 beta |

## What each phase delivered

**1 – Foundation.** Multi-module Gradle project, Compose + Material 3 with the BLIND-I palette, adaptive and monochrome launcher icon traced from the logo, five-tab navigation, Room database.

**2 – Scanner and dashboard.** App inventory via `QUERY_ALL_PACKAGES`; permission audit for 14 sensitive groups; tracker SDK detection from manifest components and meta-data (27 signatures); Google identification by namespace (never a removal reason); explainable 0–100 score that excludes unverifiable checks; Markdown report.

**3 – Shizuku.** Official Shizuku API 13.1.5; status (not installed, not running, outdated, needs permission, denied, ready with uid); permission requested only on user tap; Shizuku UserService exposing six fixed operations that run `pm`/`settings` as argument lists, never through a shell; strict input validation and a protected-package list; binder-death handling.

**4 – De-Google center.** Curated catalogue for Google, Android core, partner apps and Samsung, Xiaomi/Redmi/POCO, Motorola, OPPO/realme/OnePlus and vivo/iQOO, applied only on matching devices; live system-role protection (home, phone, SMS, keyboard, WebView, device admins); disable / enable / uninstall for user (data kept) / restore; result verified against Android after each change; operation history with undo.

**5 – Tracker defense.** Private DNS screen with AdGuard, Mullvad, NextDNS, Quad9, per-manufacturer menu path and Shizuku apply with verification; local DNS-filtering `VpnService` that routes only a virtual DNS address, answers blocked names with NXDOMAIN, forwards the rest to Quad9, Mullvad or AdGuard; built-in list, file import, HTTPS download (StevenBlack), allowlist; in-memory statistics only. (Mullvad DNS was removed in phase 11 after the service was discontinued.)

**6 – Open-source app center.** 23 catalogue apps with licence, repository, source and privacy notes (source-available apps labelled as such); 16 replacement mappings across manufacturers; suggestions from the inventory; side-by-side comparison; installation handed to F-Droid (or a compatible client), never a direct APK download.

**7 – Minimalist mode.** Optional text-only HOME activity, disabled until enabled and chosen in Android's own chooser; favourites, hidden apps, search; greyscale and notification guidance; links to Olauncher and Arcticons.

**8 – Vault.** AES-256-GCM STREAM file encryption, per-file keys, encrypted index (no plaintext names), master key wrapped by a calibrated PBKDF2-HMAC-SHA256 key (≥210,000 iterations) and a non-exportable Keystore key (StrongBox when available), lockout with exponential delay, FLAG_SECURE, lock on leave/background, in-memory previews, export, passphrase change, delete. Design: docs/THREAT_MODEL.md.

**9 – Profiles and reporting.** Balanced, Strict and Maximum Privacy plans built from the device's own classification; preview grouped into reversible, uncertain, manual and unsupported; uncertain items never preselected; explicit confirmation; per-item results; history and report.

**11 – Guided setup.** Launch animation; 12-slide setup wizard; five tabs (Home, Apps, Privacy, Permissions, Vault); one-tap secure DNS presets with DNS-over-HTTPS; replace flow (F-Droid install, default app, removal); tracking protection including Google services as expert items; inline permission revoke; vault photos, notes and hidden apps.

**10 – Release.** R8-shrunk release build in CI; tag-triggered signed release workflow with signature verification and SHA-256; release notes; user guide.

## Open items

- **Physical-device verification** on Samsung, Xiaomi/Redmi, Pixel, Motorola, OPPO and vivo, especially Shizuku operations and DNS filtering under manufacturer battery managers.
- **Independent security review of the vault** before calling it production-ready.
- **Duress passphrase for the vault**: design only after that review (see threat model). System-wide duress PIN stays unsupported.
- **Toolchain upgrade**: CI lint reports AGP 9.5, Kotlin 2.5, Compose BOM 2026.12, Hilt 2.61 as newer stable versions. AGP 9 removes the `kotlin-android` plugin and enables targetSdk 37; do it as one dedicated change.
- **Translations**: move user-visible strings to resources (German and Bulgarian first).
- **Encrypted vault backup** that can be restored on another phone (needs a passphrase-only key path; part of the security review).
- **Tracker detection from DEX code** (Exodus-style class scanning) to catch SDKs that register no manifest components.
