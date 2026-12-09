#!/bin/bash
# Walks through BLIND-I and saves a screenshot of each screen to /tmp/shots.
set -x
PKG=io.github.cyb3rl00m.blindi
mkdir -p /tmp/shots
read W H < <(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1 | tr x ' ')

shot() { adb shell screencap -p /sdcard/s.png; adb pull /sdcard/s.png "/tmp/shots/$1.png" >/dev/null; }
up() { adb shell input swipe $((W/2)) $((H*3/4)) $((W/2)) $((H/4)) 500; sleep 1; }

dismiss_anr() {
  xy=$(python3 - <<'PY'
import re, xml.etree.ElementTree as ET
for n in ET.parse('/tmp/ui.xml').iter('node'):
    if n.get('text') == 'Close app':
        a, b, c, d = map(int, re.findall(r'\d+', n.get('bounds'))); print((a + c) // 2, (b + d) // 2); break
PY
)
  [ -n "$xy" ] && adb shell input tap $xy; sleep 2
  adb shell am start -n $PKG/.MainActivity; sleep 2
}

tap_text() {
  for i in 1 2 3 4 5 6; do
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb shell cat /sdcard/ui.xml > /tmp/ui.xml
    xy=$(python3 - "$1" <<'PY'
import re, sys, xml.etree.ElementTree as ET
want = sys.argv[1]
for n in ET.parse('/tmp/ui.xml').iter('node'):
    if (n.get('text') or '') == want or (n.get('content-desc') or '') == want:
        a, b, c, d = map(int, re.findall(r'\d+', n.get('bounds')))
        print((a + c) // 2, (b + d) // 2); break
PY
)
    if [ -n "$xy" ]; then adb shell input tap $xy; return 0; fi
    # A cold emulator's launcher sometimes shows "isn't responding" over the app.
    if grep -q 'text="Close app"' /tmp/ui.xml; then dismiss_anr; continue; fi
    up
  done
  echo "not found: $1"; return 1
}

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb root; sleep 4; adb wait-for-device
adb shell appops set $PKG ACTIVATE_VPN allow
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS
# Clean status bar for screenshots.
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0941
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false

sleep 45 # let the cold emulator settle
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb shell cat /sdcard/ui.xml > /tmp/ui.xml
grep -q 'text="Close app"' /tmp/ui.xml && dismiss_anr
adb shell am start -n $PKG/.MainActivity
sleep 8
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb shell cat /sdcard/ui.xml > /tmp/ui.xml
grep -q 'text="Close app"' /tmp/ui.xml && dismiss_anr && sleep 4
shot 01_welcome
tap_text "Get started"; sleep 2; shot 02_shizuku
for n in 03_permissions 04_appstores 05_restore 06_replace 07_tracking 08_dns 09_profile 10_vpn 11_launcher 12_vault 13_lock 14_protect; do
  tap_text "Continue"; sleep 2; shot $n
done
tap_text "Continue"; sleep 3; shot 15_done
tap_text "Open BLIND-I"; sleep 4; shot 20_home
up; shot 21_home_more
tap_text "Apps"; sleep 3; shot 30_apps_replace
tap_text "Remove"; sleep 3; shot 31_apps_remove
tap_text "Lock"; sleep 3; shot 32_apps_lock
tap_text "Privacy"; sleep 3; shot 40_privacy_dns
tap_text "Protect with AdGuard DNS" && sleep 12; adb shell input swipe $((W/2)) $((H/3)) $((W/2)) $((H*5/6)) 300; sleep 1; shot 41_privacy_dns_on
tap_text "Tracking"; sleep 3; shot 42_privacy_tracking
tap_text "Profile"; sleep 3; shot 43_privacy_profile
tap_text "Permissions"; sleep 4; shot 50_permissions
tap_text "Vault"; sleep 3; shot 60_vault
tap_text "Home"; sleep 2; tap_text "Settings"; sleep 3; shot 70_settings
ls -la /tmp/shots
