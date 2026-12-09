# BLIND-I Roadmap

A feature is **done** only when its logic, error handling and tests work, not when its screen exists.

| Phase | Scope | Status |
|---|---|---|
| 0 | Repository inspection, technical plan, documentation | Done |
| 1 | Application foundation | Done — CI green, 19 tests passing, 0 lint errors |
| 2 | Device scanner and privacy dashboard | Next |
| 3 | Shizuku integration | Planned |
| 4 | De-Google center | Planned |
| 5 | Tracker defense | Planned |
| 6 | Open-source app center | Planned |
| 7 | Minimalist mode | Planned |
| 8 | Security center and vault | Planned |
| 9 | Privacy profiles and reporting | Planned |
| 10 | Final quality and release | Planned |

## Phase 0 — Inspection and plan (done)

- Repository was empty; started a new project.
- Build environment: this development session cannot reach Maven Central or Google Maven, so **GitHub Actions is the build machine** (`.github/workflows/android.yml`). Every push builds, runs unit tests and lint, and uploads a debug APK.
- Documentation: README, PROJECT_SPEC, ARCHITECTURE, SECURITY, docs/THREAT_MODEL, docs/ANDROID_LIMITATIONS.

## Phase 1 — Foundation (done)

- [x] Multi-module Gradle project (Kotlin DSL, version catalog)
- [x] Kotlin, Jetpack Compose, Material 3 with the BLIND-I palette, dark only
- [x] Launcher icon (adaptive + monochrome) traced from the supplied logo; launcher name `BLINDI`
- [x] Bottom navigation: Home, Privacy, Apps, Security, Settings
- [x] Device security audit from public APIs, each finding tagged with how it is known
- [x] Dashboard: summary, items needing attention, rescan, honest "score not yet calculated" panel
- [x] Security screen: all checks, explanations, buttons to system settings, list of what is *not* checked
- [x] Settings: requested permissions and backup status read from the installed package, change history, about
- [x] Room database with the operation-history table (written to from Phase 4)
- [x] Tests: assessor rules, repository, ViewModel, Room, Robolectric navigation
- [x] Backups disabled; data excluded from cloud backup and device transfer
- [ ] Verified on a physical device (needs the owner: install the CI APK)

## Phase 2 — Device scanner and privacy dashboard (next)

- App inventory through a justified package-visibility strategy (see docs/ANDROID_LIMITATIONS.md)
- Permission audit: location, camera, microphone, contacts, SMS, phone, nearby devices, notifications, background location
- Google package identification (by signing certificate and curated package list, never by name substring)
- Explainable privacy score: only verified checks count, every point shown
- Privacy report screen

## Later phases

See PROJECT_SPEC.md sections 5 and 10 for the full requirements of Phases 3–10.

## Technical follow-ups

- Migrate the toolchain. CI lint (Dec 2026) reports newer stable versions: AGP 9.5.3, Kotlin 2.5.0,
  Compose BOM 2026.12.00, Hilt 2.61, Room 2.8.5, Lifecycle 2.11.1, Navigation 2.10.2, core-ktx 1.19.1.
  AGP 9 has built-in Kotlin (drop the `kotlin-android` plugin) and is needed for targetSdk 37.
  Do it as one dedicated change with a green CI run before Phase 2 grows the codebase.
- Move user-visible strings to resources for translation (German and Bulgarian are natural first languages).
- Commit the generated Room schema (`core/database/schemas/`) from the first successful build.
