# Security Policy

## Reporting a vulnerability

Please report security issues privately through GitHub's **Report a vulnerability** button on the repository's Security tab, not in a public issue. Include the BLIND-I version, Android version and steps to reproduce.

## Security rules for the codebase

These apply to every change:

1. No hardcoded credentials, secrets or private keys.
2. PINs and passphrases are never stored in plaintext.
3. No logging of sensitive user data or file contents.
4. No execution of remote commands; no downloading of unverified APKs; no trust in unverified repository metadata.
5. Package names, repository metadata and any downloaded content are untrusted input. They are never concatenated into shell commands.
6. Every permission has a documented purpose.
7. No Accessibility Service shortcuts for privileged actions, and no bypassing of Android security restrictions.
8. No silent destructive operations. Every device change has an explanation, a risk rating, explicit confirmation, a history record and restore guidance.
9. An operation that failed is reported as failed.
10. No analytics, telemetry or hidden network communication. Diagnostics only with explicit consent.
11. Deprecated APIs only with a documented reason.

## Current security posture (v0.1.0)

| Area | State |
|---|---|
| Permissions | `ACCESS_NETWORK_STATE` only (to read Private DNS state). No `INTERNET`. |
| Device changes | None. BLIND-I only reads state and opens system settings screens. |
| Package visibility | Only Shizuku's package is declared in `<queries>`. |
| Local data | Room database in private app storage; holds only BLIND-I's own change history (empty in this version). |
| Backups | Disabled (`allowBackup=false`); data-extraction rules exclude all data from cloud backup and device transfer. |
| Privileged access | None. Shizuku integration (Phase 3) will live in its own module with reviewed, allow-listed operations. |

## Planned: vault cryptography

The vault is designed and reviewed before it is built (Phase 8). Requirements: authenticated encryption (AES-256-GCM via a maintained library such as Google Tink or the platform's `javax.crypto` with Android Keystore keys), a memory-hard key derivation function for the passphrase, unique salts and nonces, no plaintext temporary files, no custom algorithms, exclusion from backups, and screenshot protection. The design and threat model will be added to `docs/THREAT_MODEL.md` and reviewed before the vault is called production-ready.
