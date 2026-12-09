# What Android Allows — and What BLIND-I Does Instead

BLIND-I is an ordinary app. These are the limits that shape its features, with the closest legitimate alternative for each.

| Wanted | Android reality | BLIND-I's approach |
|---|---|---|
| List every installed app | Since Android 11, apps see only packages they declare or that match intent queries. `QUERY_ALL_PACKAGES` is restricted on Google Play to apps whose core purpose needs it. | Phase 2: request `QUERY_ALL_PACKAGES` with a stated reason (inventory is the core purpose of a privacy auditor; BLIND-I is not distributed via Google Play by default). With Shizuku, read the full list through the package manager service. The UI states which method was used. |
| Disable or uninstall system apps | Not possible for normal apps. | With Shizuku (ADB identity): disable / uninstall for the current user, both reversible. Without Shizuku: open the app's system info page. |
| Change Private DNS | Normal apps cannot write `Settings.Global`. There is no public intent to the Private DNS screen. | Show the current state (verified via `LinkProperties`), explain providers, open network settings. With Shizuku, `WRITE_SECURE_SETTINGS` can be granted to set it after confirmation (Phase 5). |
| Read Private DNS for all networks | `LinkProperties` reflects the active network only. | Findings say "current network only". |
| Block trackers system-wide | Only via a VPN; Android allows one active VPN at a time, and the user must consent. | Optional local DNS-filtering `VpnService`, never started without consent, status always visible, no traffic leaves the device (Phase 5). |
| Inspect HTTPS traffic | Not possible without installing a user CA, which most apps ignore. | Not done. DNS-level filtering only. |
| Revoke another app's permissions | Needs user interaction or a privileged identity. | Open the app's permission page. With Shizuku, revoke runtime permissions after confirmation. |
| Bootloader lock / verified boot state | Not exposed to apps except through hardware key attestation. | Marked "not checked". Key attestation may be investigated later. |
| Wireless debugging state | No public API. | Marked "not checked"; Shizuku diagnostics in Phase 3. |
| Duress PIN that wipes the phone from the lock screen | Apps cannot intercept the system lock screen PIN. Factory reset needs device-owner / device-admin rights not available to a normal install. | System-wide duress PIN is **unsupported**. Investigated instead: a duress passphrase that destroys only the vault's keys, or a decoy vault, after a separate security review. Key deletion does not guarantee physical overwriting of flash memory. |
| Encrypt the whole filesystem | That is Android's file-based encryption. | BLIND-I reports its status and encrypts only files placed in its vault. |
| Change the system UI of every manufacturer | Not possible for an app. | Optional minimalist launcher as a normal HOME activity, chosen by the user through Android's launcher picker. Never set silently. |
| Shizuku = root | Shizuku usually runs with ADB (shell) identity, which is less than root. It stops after reboot unless restarted. | Every privileged feature states whether it needs Shizuku, root, or neither, and handles connection loss. |
