# BLIND-I Threat Model

Status: initial version for Phase 1. Updated with each phase that adds capabilities.

## What BLIND-I protects

1. **The user's trust in BLIND-I's findings.** A wrong "you are safe" is a security failure. Findings must state how they are known, and unknowns must never count as good.
2. **The device's working state.** Disabling the wrong package can break calls, emergency services, updates or banking apps.
3. **Data BLIND-I stores.** Change history now; vault files and keys later.
4. **The user's network activity**, once DNS filtering exists.

## Adversaries and risks

| Adversary | Goal | Mitigation |
|---|---|---|
| Malicious app on the same device | Read BLIND-I's data, abuse its privileges | Private storage, no exported components except the launcher activity, privileged code isolated in one module (Phase 3), no content providers exposing data |
| Network observer | Learn what the user does | No network use in Phase 1; later only user-initiated, HTTPS, with verified metadata |
| Compromised or spoofed app repository | Get a malicious APK installed | Use F-Droid's signed index only, verify signatures, hand installation to Android's PackageInstaller with user confirmation, refuse unverifiable metadata (Phase 6) |
| Malicious package names or metadata | Command injection through Shizuku | Treat all package names as untrusted, validate against the Android package-name grammar, call binder APIs with arguments rather than shell strings (Phase 3/4) |
| Person with physical access to an unlocked phone | Read vault contents | Vault re-locks, passphrase required, screenshot and recents protection (Phase 8) |
| Person with physical access to a locked phone | Offline guessing of the vault passphrase | Memory-hard KDF, Keystore-bound key, lockout. A short PIN alone is weak against offline guessing; the user is told this (Phase 8) |
| BLIND-I itself (bugs) | Break the device or overstate safety | Curated, device-aware package classification; no automatic changes; reversible operation history; tests for every assessment rule |

## Out of scope

- A compromised Android OS, kernel or firmware. BLIND-I runs on top of the OS and trusts it.
- Forensic recovery from flash storage. Deleting keys does not guarantee physical erasure.
- Protection of traffic from apps that bypass system DNS or the VPN.
- System-wide duress PIN or remote wipe; see docs/ANDROID_LIMITATIONS.md.

## Trust boundaries

```
User ─┬─ BLIND-I UI ── ViewModels ── repositories ─┬─ public Android APIs (unprivileged)
      │                                             ├─ Room (private storage)
      │                                             ├─ core/shizuku ── Shizuku service (ADB/root identity)   [Phase 3]
      │                                             └─ core/network ── F-Droid index, blocklists (HTTPS)     [Phase 5/6]
      └─ System settings screens (BLIND-I hands off, never acts directly)
```

Every arrow into Shizuku or the network crosses a trust boundary and gets input validation, explicit user confirmation for changes, and a history record.
