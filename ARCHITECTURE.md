# BLIND-I Architecture

Clean Architecture with MVVM, split into Gradle modules so platform access, privileged code, security code and UI stay separate and auditable.

## Modules

```
app                  Application, MainActivity (splash → setup → app), five-tab navigation, launcher icon, backup rules
core/model           Pure Kotlin domain types (findings, apps, vendors, history)
core/ui              Theme, shared composables, cards, segmented tabs, launch animation, confirmation dialog, intent helpers
core/device          Unprivileged device security reads + pure assessment rules
core/apps            App inventory, OEM package catalogue, trackers, score, report,
                     package operations, alternatives catalogue, profile planner
core/shizuku         Everything privileged: Shizuku client, AIDL, UserService, command builder
core/dnsfilter       Secure DNS presets, local DNS-over-HTTPS VpnService, DNS packet handling, blocklists
core/vault           Vault cryptography, storage, Keystore wrapper, session holder
core/database        Room: operation history
core/flows           Panels shared by the setup wizard and the tabs: Shizuku, F-Droid install,
                     replace flow, tracking, secure DNS, profile, VPN, launcher, vault setup,
                     PIN/biometric lock, App Lock (suspend + force-stop via Shizuku), restore points,
                     device admin
feature/dashboard    Home, score, report
feature/privacy      Privacy tab, profiles, permission audit (Permissions tab), trackers, Private DNS, blocklists
feature/apps         Apps tab, app list/detail, De-Google center, alternatives, Shizuku screen
feature/minimalist   Optional HOME activity and minimalist guidance
feature/security     Security audit
feature/vault        Vault tab: files, photos, notes, hidden apps
feature/settings     Self-report, change history with undo, licence, re-run setup
feature/onboarding   First-run setup wizard
```

Dependency direction: `app → feature/* → core/*`. Feature modules never depend on each other; the app module wires cross-feature navigation through callbacks.

## Key flows

**Scan.** `AndroidSecuritySnapshotSource` and `AndroidAppInventorySource` read the platform; each read fails independently. Pure objects (`SecurityAssessor`, `AppAnalyzer`, `PackageCatalog`, `TrackerCatalog`, `PrivacyScoreCalculator`) turn raw values into findings, classifications and the score. Singleton repositories expose `StateFlow`s that every screen shares.

**Package change.** UI → `PackageActionsViewModel` → `PackageOperations` (refuses destructive actions on CRITICAL packages) → `PrivilegedGateway` (`ShizukuManager`) → Shizuku UserService `PrivilegedService` → `PrivilegedCommands` (validated argument list) → `ProcessBuilder`. Afterwards the inventory is re-read and the result is recorded as SUCCESS, UNVERIFIED or FAILED. Undo maps DISABLE→ENABLE and UNINSTALL_USER→RESTORE.

**DNS filtering.** `VpnService.prepare` consent → `DnsFilterVpnService` builds a TUN with one /32 route to the virtual DNS server `10.111.222.2`. Packets are parsed by `DnsPacket` (bounds-checked IPv4/UDP/DNS), matched by `DomainMatcher` (suffix match, allowlist wins), answered with NXDOMAIN or forwarded to the chosen preset over DNS-over-HTTPS (OkHttp, HTTP/2). BLIND-I excludes itself from its own VPN, so its DoH requests leave directly. A failed lookup is answered with SERVFAIL.

**Vault.** See docs/THREAT_MODEL.md. `VaultStore` (files, meta, lockout) and `VaultCrypto` (primitives) are plain Kotlin and tested on the JVM with a fake key wrapper; `KeystoreKeyWrapper` is the Android layer.

## Design rules enforced in code and tests

- Unknown or unsupported values are INFO, never GOOD; the score excludes them.
- Manufacturer catalogue entries apply only to that manufacturer; unlisted system packages are UNKNOWN.
- Live system-role holders and BLIND-I itself are CRITICAL regardless of the catalogue.
- No privileged API accepts free-form commands; package, permission and hostname inputs are validated twice (app side and service side).
- A command that exits 0 but leaves Android in the old state is UNVERIFIED, not success.
- No plaintext vault data touches disk; names live in the encrypted index.

## Key decisions

| Decision | Reason |
|---|---|
| Shizuku UserService running `pm`/`settings` | Stable, documented CLIs; avoids hidden-API reflection and any hidden-API bypass |
| HttpsURLConnection for the single blocklist download | No extra dependency for one user-initiated GET |
| F-Droid handoff instead of own APK downloader | F-Droid verifies its signed index and APK signatures; BLIND-I never handles APKs |
| PBKDF2 (platform) + Keystore wrap instead of Argon2 library | Audited platform primitives only; the Keystore layer forces guessing onto the device, where lockout applies |
| SharedPreferences for small settings, Room for history | Avoids a schema migration for simple key-value data |
| AGP 8.13.2 / Gradle 8.14.3 / Kotlin 2.2.21 / KSP 2.2.21-2.0.4 | Well-tested combination; AGP 9 migration tracked in ROADMAP |
| Robolectric for UI and Room tests | Runs in CI without an emulator |

## Testing

`./gradlew testDebugUnitTest` runs JVM and Robolectric tests for: assessment rules, repositories, vendor detection, catalogue safety rules, tracker detection, permission heuristics, score, report, package operations (verification, refusal, undo), Shizuku command validation and injection attempts, DNS packet parsing/answers, blocklist parsing and matching, vault crypto (chunk boundaries, tampering, truncation, wrong key, wrong entry), lockout, passphrase policy, profile planner safety, launcher lists, ViewModels and navigation.
