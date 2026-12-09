# BLIND-I Threat Model

Covers v0.9.0. Update it with every feature that adds capabilities.

## What BLIND-I protects

1. **The user's trust in its findings.** A wrong "you are safe" is a security failure. Findings state how they are known, unknowns never count as good, and failed changes are never reported as successful.
2. **The phone's working state.** Disabling the wrong package can break calls, emergency alerts, updates or banking apps.
3. **Data BLIND-I stores.** Change history, DNS settings and the vault.
4. **The user's DNS lookups** while DNS filtering is on.

## Adversaries and mitigations

| Adversary | Goal | Mitigation |
|---|---|---|
| Malicious app on the same phone | Read BLIND-I's data, abuse its privileges | Private storage; no exported data providers; VPN and Shizuku components protected by system permissions; privileged code reachable only through Shizuku's binder to BLIND-I's own UserService |
| Crafted package names, permission names, hostnames | Command injection through Shizuku | `ProcessBuilder` with argument lists (no shell); strict regex validation on both sides of the binder; protected-package list; tests with injection strings |
| Malformed DNS packets from apps | Crash or memory corruption in the filter | Bounds-checked parser; malformed packets are dropped; no native code |
| Hostile blocklist file or server | Inject entries or exhaust memory | HTTPS only, redirect to HTTP refused, 40 MB cap, 1,000,000-entry cap, each line validated as a domain name |
| Network observer | Learn browsing habits | Encrypted Private DNS guidance; DNS filtering forwards only allowed lookups; no telemetry. Forwarded lookups are plain DNS to the chosen resolver (documented in the UI) |
| BLIND-I bugs or a wrong catalogue entry | Break the phone | Manufacturer-specific catalogue, REVIEW when unsure, live role protection, CRITICAL never offered, uncertain profile items not preselected, every change reversible and recorded |
| Person with the unlocked phone | Read vault files | Vault locks when its screen closes or the app goes to background; passphrase required; FLAG_SECURE |
| Person with the locked or stolen phone | Read vault files | Android file-based encryption plus vault encryption; see below |
| Attacker with root on the device | Brute-force the vault | Out of full scope; mitigated by a calibrated PBKDF2 cost (lockout counters can be reset with root) |

## Encrypted vault

### Design

- **Master key (MK):** 256 random bits from `SecureRandom`, created with the vault, held in memory only while unlocked and overwritten on lock.
- **Passphrase key:** PBKDF2-HMAC-SHA256(passphrase, 16-byte random salt, N iterations), 256 bits. N is calibrated per device to about one second, never below 210,000; it is stored with the salt.
- **Inner wrapping:** AES-256-GCM(passphrase key, random 96-bit nonce, MK, AAD "blindi-vault-master-v1"). A wrong passphrase fails the GCM tag check.
- **Outer wrapping:** AES-256-GCM with a non-exportable Android Keystore key (`blindi_vault_wrap_v1`, StrongBox when available, otherwise TEE). Copying the vault files off the phone is useless without this key.
- **Files:** each file gets its own 256-bit data key, wrapped by MK (AES-GCM, AAD "dek" + file ID). Contents use the STREAM construction (Hoang–Reyhanitabar–Rogaway–Vizár 2015, as in Tink streaming AEAD and age): 64 KiB chunks, AES-256-GCM, nonce = 7-byte random prefix ‖ 32-bit chunk counter ‖ last-chunk flag, AAD = file ID. Reordering, dropping, truncating or moving chunks between files is detected.
- **Index:** file names, MIME types, sizes and dates are stored in one AES-GCM blob under MK. On disk there are only random IDs.
- **Lockout:** 5 free attempts, then a delay of 30 s doubling per failure up to 24 h, stored next to the vault.
- **Storage:** `noBackupFilesDir/vault`, excluded from all backups and transfers; atomic writes for metadata.
- **No plaintext on disk:** import streams from the content provider into the encrypted file; export streams into the destination the user picked; image previews decrypt into memory.

### Key lifecycle

Create → (unlock → use → lock)* → change passphrase (re-wraps MK; files unchanged) → delete (removes files, metadata and the Keystore key). If the Keystore key disappears (device reset, some lock-screen changes), the vault is reported as unrecoverable, never as a wrong passphrase.

### Limits

- A short PIN is weak against offline guessing once the Keystore layer is bypassed (root or hardware attack). BLIND-I requires at least 8 characters and at least 12 for digits only, and recommends several words.
- Lockout counters are ordinary files; root can reset them.
- The JVM may keep copies of key material and passphrase strings that BLIND-I cannot erase.
- Deleting keys does not guarantee that flash memory is physically overwritten.
- No recovery and no backup by design in v0.9.0: export what you cannot afford to lose.
- The vault does not replace Android's device encryption.

### Duress

A system-wide duress PIN that wipes the phone is impossible for an ordinary app (it cannot intercept the lock screen or factory-reset without device-owner rights) and is marked unsupported. A vault-only duress passphrase (destroying the vault's keys or opening a decoy) is not implemented: it is irreversible and needs a separate security review first.

## Out of scope

- A compromised operating system, kernel or firmware.
- Apps that bypass system DNS or the VPN (hard-coded DNS-over-HTTPS).
- Forensic recovery from flash memory.

## Trust boundaries

```
User ─┬─ BLIND-I UI ── ViewModels ── repositories ─┬─ public Android APIs (unprivileged)
      │                                             ├─ Room / private files / no-backup vault
      │                                             ├─ core/shizuku ── Shizuku ── PrivilegedService (shell or root)
      │                                             ├─ core/dnsfilter ── VPN TUN (DNS only) ── chosen resolver
      │                                             └─ HTTPS blocklist download (on request)
      └─ System settings, F-Droid, Android installer (BLIND-I hands off)
```

Every arrow into Shizuku or the network crosses a trust boundary and gets input validation, user confirmation for changes, and a history record where something changes.
