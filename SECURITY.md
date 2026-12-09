# Security Policy

## Reporting a vulnerability

Please report security issues privately through GitHub's **Report a vulnerability** button on the repository's Security tab, not in a public issue. Include the BLIND-I version, phone model, Android version and steps to reproduce.

## Security rules for the codebase

1. No hardcoded credentials, secrets or private keys. Release signing keys exist only as CI secrets.
2. PINs and passphrases are never stored; only a salted, key-derived, authenticated wrapping of the vault key is.
3. No logging of sensitive user data, file contents or visited domains. DNS statistics live in memory only.
4. No execution of remote or arbitrary commands. Privileged operations are a fixed list built by `PrivilegedCommands`.
5. No downloading of APK files. Installation is handed to F-Droid or the developer's site.
6. Package names, permission names, hostnames, blocklists, DNS packets and imported files are untrusted input and are validated.
7. Every permission has a documented purpose (README).
8. No Accessibility Service, no hidden-API bypass, no circumvention of Android security restrictions.
9. No silent destructive operations: explanation, risk rating, explicit confirmation, history record, undo or restore guidance.
10. Failed or unverified operations are reported as such.
11. No analytics, telemetry or hidden network communication.

## Current security posture (v0.9.0)

| Area | State |
|---|---|
| Permissions | `QUERY_ALL_PACKAGES`, `ACCESS_NETWORK_STATE`, `INTERNET` (user-started features only). |
| Exported components | Launcher activity; Shizuku provider (requires `INTERACT_ACROSS_USERS_FULL`); VPN service (requires `BIND_VPN_SERVICE`, not exported); BLIND-I Home activity (disabled by default). |
| Privileged access | Only via Shizuku, only six operations, refused for protected packages (Android core, telephony, Play Services, Shizuku, BLIND-I). |
| Network | DNS forwarding to the chosen resolver while filtering; one HTTPS download per user request. Nothing else. |
| Local data | Room change history; vault in `noBackupFilesDir`; settings in private SharedPreferences. |
| Backups | `allowBackup=false`, full-backup disabled, data-extraction rules exclude everything. |
| Screenshots | Blocked (FLAG_SECURE) on vault screens. |
| Release build | R8 minification and resource shrinking; APK signature verified in CI. |

## Vault cryptography (summary)

Authenticated encryption with AES-256-GCM using platform providers; STREAM construction for files; per-file data keys; PBKDF2-HMAC-SHA256 with a per-device calibrated iteration count (minimum 210,000) and 16-byte random salts; master key additionally wrapped by an AES-256-GCM key in Android Keystore (StrongBox when available). Full design and threat model: [docs/THREAT_MODEL.md](docs/THREAT_MODEL.md). The vault has not yet had an independent review.
