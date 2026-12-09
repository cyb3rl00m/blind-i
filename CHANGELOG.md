# Changelog

## 0.11.0 – 2026-12-09 (beta)

- Fixed: setup wizard text was black on black.
- Fixed: tab underline is centred under its label.
- Fixed: Replace now removes the old app. Android 9+ ignored the uninstall request without `REQUEST_DELETE_PACKAGES`; the flow also continues by itself after F-Droid and the default-app screen.
- Fixed: Secure DNS could fail to start after the VPN permission dialog (Android refused to start the service from the background). It now starts when BLIND-I is back in front, runs as a foreground service, reloads without a stop/start race, warns when the provider is unreachable, and reverts Private DNS when the network blocks DNS-over-TLS.
- Aurora Store next to F-Droid.
- Restore points with export and import.
- Lock BLIND-I with PIN or fingerprint.
- App Lock: locked apps are suspended and force-stopped through Shizuku until unlocked.
- Optional removal protection (device admin without policies).

## 0.10.0 – 2026-12-09 (beta)

- Launch animation: the eye opens, the slash strikes it, the eye closes and the app opens.
- First-run setup wizard with animated slides: Shizuku, permissions, unknown sources, verified F-Droid install, app replacement, tracking protection, secure DNS, privacy profile, VPN, launcher, vault.
- Navigation: five tabs (Home, Apps, Privacy, Permissions, Vault) with animated transitions; hub screens removed.
- Secure DNS: free presets (AdGuard, DNS4EU, Quad9, NextDNS) applied in one tap; on-device resolver uses DNS-over-HTTPS (HTTP/2). Mullvad DNS removed: the service was discontinued.
- Replace flow: install the alternative via F-Droid, set it as default, remove the old app.
- Tracking protection covering manufacturer analytics and, as expert items, Google services.
- Permissions tab with inline revoke via Shizuku.
- Vault: photos, encrypted notes and hidden apps.

## 0.9.0 – 2026-12-09 (beta)

- Device scanner, permission audit, tracker detection, explainable privacy score and report.
- Shizuku integration with a fixed, validated set of privileged operations.
- De-Google center with manufacturer-specific package catalogue, verified changes, history and undo.
- Private DNS guidance and apply; local DNS-filtering VPN with blocklists and allowlist.
- Open-source alternatives catalogue with F-Droid handoff and comparison.
- Minimalist mode with optional text-only home screen.
- Encrypted file vault.
- Balanced, Strict and Maximum Privacy profiles with change preview.
- R8 release build, signed release workflow, GPL-3.0 licence.

## 0.1.0 – 2026-12-09

- Application foundation: theme, navigation, launcher icon, basic device security audit, Room database.
