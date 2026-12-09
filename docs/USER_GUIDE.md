# BLIND-I User Guide

## First start

After the launch animation, the setup wizard opens. Each slide does one thing and can be skipped:

1. **Shizuku** – install and start it with the steps for your phone, then allow BLIND-I.
2. **Permissions** – what BLIND-I asks for and why.
3. **Unknown sources** – allow BLIND-I to install apps, so it can install F-Droid.
4. **F-Droid** – downloaded from f-droid.org and installed only if its signing certificate matches.
5. **Replace apps** – open-source alternatives for apps on this phone (see *Replacing apps*).
6. **Tracking protection** – tracking services found on this phone, ticked if they are safe to disable.
7. **Secure DNS** – pick a free encrypted DNS service.
8. **Privacy profile** – Balanced, Strict or Maximum Privacy.
9. **VPN** – a private VPN app such as Mullvad VPN or Proton VPN.
10. **Launcher** – optional minimalist home screen.
11. **Vault** – create the encrypted vault.

Run it again any time from **Home → ⚙ → Run the setup again**.

The app has five tabs: **Home**, **Apps**, **Privacy**, **Permissions** and **Vault**. The gear on Home opens the security audit and settings.

BLIND-I scans the phone the first time you open it. Nothing leaves the device. The **Home** tab then shows:

- **Privacy score** – points from checks BLIND-I could verify. Tap *How this score is calculated* to see every point and what was not counted. Save the full report as Markdown from there.
- **Device checks** that need attention, with buttons to the right Android settings screen.
- **Apps** – how many of your apps contain trackers or hold broad permissions.

Tap **Scan again** after changing settings.

## Reading the tags

| Tag | Meaning |
|---|---|
| VERIFIED | Reported by a public Android API |
| DETECTED | Observed indirectly, for example an installed package |
| INFERRED | BLIND-I's judgement from rules; may be wrong |
| UNKNOWN | BLIND-I tried and could not read it |
| UNSUPPORTED | Not available on this phone or Android version |

## Reducing Google and manufacturer apps

1. Set up Shizuku (README → Shizuku setup).
2. Open **Apps → Remove**. Start with *safe candidates*.
3. Tap an app, read *What it is* and *If disabled or removed*, then tap **Disable**.
4. If something stops working: **Home → ⚙ → Change history → Undo**, or Android Settings → Apps → the app → Enable.

*Uninstall for this user* hides the app more completely but keeps its data; **Restore** brings it back. A factory reset restores everything.

BLIND-I never offers changes to critical components (telephony, emergency alerts, your current home screen, phone, SMS and keyboard apps). Google Play services and Google Play Store can be disabled only from **Privacy → Tracking**, after you confirm that you understand many apps will stop working.

## Tracking protection

**Privacy → Tracking** lists the tracking services found on this phone: manufacturer analytics and advertising services (Xiaomi, Samsung, OPPO and others), preinstalled Facebook services, Google feedback and, as expert items, Google services. Safe items are ticked; tick or untick, then **Disable selected**. **Reset advertising ID** opens Android's setting. Every change is in the history.

## Privacy profiles

**Privacy → Profile** builds a plan for your phone:

- *Balanced* – disables manufacturer and partner bloat rated safe, sets Quad9 Private DNS, suggests a few alternatives.
- *Strict* – also optional Google apps, AdGuard DNS with ad and tracker blocking, all permission reviews and alternatives.
- *Maximum Privacy* – also apps rated *review first* (not preselected; tick each one deliberately) and security settings fixes.

Check the list, tap **Review and apply**, read the summary and confirm. Results appear below; each change is in the history.

## Secure DNS

**Privacy → Secure DNS**: pick a service and tap **Protect with …**.

| Service | Blocks ads and trackers |
|---|---|
| AdGuard DNS (default) | Yes |
| DNS4EU ad-blocking | Yes |
| Quad9 | Malware only |
| DNS4EU | Malware only |
| NextDNS | No (unconfigured) |

- With Shizuku and *Block trackers on this phone* off, BLIND-I sets Android's Private DNS to the service. Nothing else runs.
- Otherwise BLIND-I starts a local VPN that handles only DNS: it sends lookups to the service over DNS-over-HTTPS and can block tracker domains for every app. Allow the VPN request. If an app breaks, allow its domain under **Blocklists and allowlist**. On Xiaomi, OPPO, vivo and some Samsung phones set BLIND-I's battery usage to *Unrestricted*.
- Android runs one VPN at a time. To use Mullvad VPN or Proton VPN, use their own DNS options instead.

## Replacing apps

**Apps → Replace** shows apps on this phone that have an open-source alternative. For each one:

1. **Replace** opens the alternative in F-Droid; install it there.
2. For a browser, phone, messaging or keyboard app, BLIND-I asks Android to make the new app the default.
3. BLIND-I removes the old app after you confirm: apps you installed through Android's uninstall dialog, preinstalled apps for your user through Shizuku (data kept, restorable from the history).

Tap **Other options** for a different alternative, or **Keep** to leave the app. The full catalogue is under **Apps → Catalogue**.

## Minimalist mode

**Apps → Minimalist mode → Text-only home screen** makes *BLIND-I Home* available. Tap **Choose default home app** and pick it. Long-press an app in *All apps* to add it to the home screen or hide it. To switch back, choose your old launcher in the same chooser.

## Permissions

The **Permissions** tab lists apps with broad access, then each permission with the number of apps that hold it. Tap a permission to see the apps. With Shizuku tap **Revoke**; without it, **Manage** opens the app's Android settings.

## Encrypted vault

**Vault** tab

1. Create a passphrase of several words. There is no recovery.
2. **Files** and **Photos**: add items; BLIND-I offers to delete the unencrypted originals afterwards. **View** images inside the vault, **Export** to save a decrypted copy, **Delete** to remove.
3. **Notes**: write notes inside the vault. They are never stored unencrypted.
4. **Hidden apps** (Shizuku): **Hide** turns an app off for your user, so it disappears from the home screen and app drawer and cannot run. Its data stays. **Unhide** brings it back. The list of hidden apps is encrypted in the vault; hiding is not recorded in the change history.

The vault locks when you leave it. After five wrong passphrases you must wait, starting at 30 seconds. If the phone is reset, vault files cannot be recovered.

## Troubleshooting

| Problem | What to do |
|---|---|
| Shizuku shows "not running" | Start Shizuku again (it stops after every reboot) |
| A change shows FAILED | The manufacturer blocks it; the message shows Android's reason. See the Shizuku notes for your phone |
| A change shows UNVERIFIED | The command ran but Android did not report the new state; scan again |
| Websites stop loading | Pick another service in Secure DNS, turn off blocking, or set Private DNS to Automatic |
| F-Droid install refused | The downloaded file did not match F-Droid's signing certificate, or *Install unknown apps* is off for BLIND-I |
| Vault says the key is lost | The phone's secure key was removed (reset); the files cannot be recovered |
