# BLIND-I Architecture

Clean Architecture with MVVM, split into Gradle modules so that platform access, security code and UI stay separate and auditable.

## Modules

```
app                  Application, MainActivity, navigation, launcher icon, manifest
core/model           Pure Kotlin domain types: Finding, Verification, Assessment, DeviceAudit, OperationRecord
core/ui              Theme (palette, type, shapes) and shared composables
core/device          Unprivileged Android platform access + pure assessment rules
core/database        Room database and repositories
feature/dashboard    Home screen
feature/security     Security audit screen
feature/settings     Settings, app self-report, change history
```

Planned modules, created when they get real code: `core/shizuku` (all privileged calls, Phase 3), `core/network` (Phase 5/6), `core/security` and `feature/vault` (Phase 8), `feature/degoogle`, `feature/trackers`, `feature/appcatalog`, `feature/minimalist`.

Dependency direction: `app → feature/* → core/*`. Feature modules never depend on each other. `core/model` depends on nothing.

## Data flow of a scan

```
AndroidSecuritySnapshotSource      reads platform APIs, each read isolated; failures become null
        │ SecuritySnapshot (raw values)
        ▼
SecurityAssessor (pure Kotlin)     turns values into Findings with explanation, Verification, Assessment
        │ List<Finding>
        ▼
DefaultDeviceAuditRepository       singleton; serialises scans; keeps last real audit on failure
        │ StateFlow<AuditState>
        ▼
Dashboard / Security ViewModels    thin; trigger first scan, expose state
        ▼
Compose screens
```

Rules enforced in code and tests:

- A value that could not be read is `UNKNOWN` with assessment `INFO`. It never counts as good (`SecurityAssessorTest.unreadableValues_neverEarnAGoodAssessment`).
- A failed scan reports an error and keeps the previous real audit. It never fills in data.
- BLIND-I does not change system settings itself in Phase 1. Findings link to the system screen.

## Key decisions

| Decision | Reason |
|---|---|
| Hilt for DI, KSP for code generation | Standard, maintained, compile-time checked |
| Room for local data | Operation history must survive restarts and be queryable |
| String routes in Navigation Compose | Avoids adding the serialization plugin for five fixed routes |
| Custom vector nav icons | Consistent minimalist stroke style; avoids the large icons library |
| No `INTERNET` permission yet | The strongest proof that nothing leaves the device |
| `allowBackup=false` and data-extraction rules excluding everything | Future vault keys and history must not leave the device through backups |
| minSdk 26 | Covers almost all active devices; `java.time` and adaptive icons available. Newer features are gated per check |
| AGP 8.13.2 / Gradle 8.14.3 / Kotlin 2.2.21 / KSP 2.2.21-2.0.4 | A well-tested combination. AGP 9.x is newer but changes Kotlin integration; migration is a tracked follow-up |
| Robolectric for UI and Room tests | Runs in CI without an emulator |

## Testing

`./gradlew testDebugUnitTest` runs:

- `core/device`: assessor rules and repository behaviour (pure JVM)
- `core/database`: Room repository (Robolectric)
- `feature/dashboard`: ViewModel scan behaviour
- `app`: Hilt + Compose navigation and Settings content (Robolectric)

Instrumented tests on real devices are added with Shizuku in Phase 3.
