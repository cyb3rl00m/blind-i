# What Android Allows — and What BLIND-I Does Instead

BLIND-I is an ordinary app. These limits shape its features; each row lists the closest legitimate alternative BLIND-I implements.

| Wanted | Android reality | BLIND-I's approach |
|---|---|---|
| List every installed app | Android 11+ limits package visibility; `QUERY_ALL_PACKAGES` is restricted on Google Play to apps that need it | BLIND-I declares `QUERY_ALL_PACKAGES` (inventory is its core purpose) and reports when visibility is limited |
| Disable or uninstall system apps | Impossible for normal apps | With Shizuku: `pm disable-user`, `pm uninstall -k --user`, both reversible (`pm enable`, `pm install-existing`). Without: open the app's system page |
| Some packages refuse changes | Knox (Samsung), HyperOS security apps, device admins, OEM protections | Classified CRITICAL or reported as FAILED with the system's message |
| Change Private DNS | Normal apps cannot write global settings; no public intent opens the Private DNS screen | Show the verified state, explain providers, show the menu path for your manufacturer, open network settings; with Shizuku apply after confirmation |
| Private DNS for all networks | `LinkProperties` reflects the active network only | Findings say "current network only" |
| Block trackers system-wide | Only via a VPN; one VPN at a time; user consent required | Optional DNS-only local VPN, never started without consent, status visible, stopped by another VPN |
| Filter with Private DNS on | In hostname mode Android sends DNS straight to the provider, bypassing the VPN's DNS | The filter screen warns and recommends Automatic or Off while filtering |
| Inspect HTTPS traffic | Not possible without a user CA, which most apps ignore | Not done; DNS-level only |
| Revoke another app's permissions | Needs the user or a privileged identity | Open the app's permission page; with Shizuku `pm revoke` after confirmation. HyperOS/MIUI's extra permission layer is not visible to BLIND-I |
| Keep the filter alive in the background | Aggressive battery managers (Xiaomi, OPPO, vivo, some Samsung) may stop services | Guidance and a button to set BLIND-I's battery usage to unrestricted |
| Bootloader lock / verified boot | Not exposed except via hardware key attestation | Marked "not checked" |
| Wireless debugging state | No public API | Marked "not checked" |
| Install apps silently | Not allowed | Handed to F-Droid; Android asks for confirmation |
| Know an alternative's version and permissions without network | Needs current signed repository data | Shown by F-Droid at install time, not guessed |
| Duress PIN that wipes the phone from the lock screen | Apps cannot intercept the lock screen; factory reset needs device-owner rights | Unsupported. Vault-scoped duress is pending a security review |
| Encrypt the whole filesystem | That is Android's file-based encryption | Report its status; encrypt files placed in the vault |
| Change every manufacturer's system UI | Not possible | Optional BLIND-I Home as a normal HOME activity chosen in Android's chooser; never set silently. Some HyperOS gesture features are limited with third-party launchers |
| Shizuku = root | Shizuku usually has ADB (shell) identity and stops after reboot | Each feature states what it needs; connection loss is detected and reported |
| Detect every tracker | Manifest scanning misses SDKs that register no components | Documented in the Trackers screen; DEX scanning is a planned improvement |
