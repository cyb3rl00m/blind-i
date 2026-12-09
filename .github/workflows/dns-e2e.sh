#!/bin/bash
# Runs inside the emulator job. Drives BLIND-I's real UI: Privacy tab -> "Protect with ...",
# then checks that a normal name resolves and a tracker name is blocked through the on-device DNS.
set -x
PKG=io.github.cyb3rl00m.blindi

# Tap the centre of the first UI node whose text starts with $1, scrolling down up to 6 times.
tap_text() {
  for i in 1 2 3 4 5 6 7; do
    adb shell uiautomator dump /sdcard/ui.xml
    adb shell cat /sdcard/ui.xml > /tmp/ui.xml
    echo "visible: $(grep -oE 'text="[^"]+"' /tmp/ui.xml | head -25 | tr '\n' ' ')"
    xy=$(python3 - "$1" <<'PY'
import re, sys, xml.etree.ElementTree as ET
want = sys.argv[1]
for n in ET.parse('/tmp/ui.xml').iter('node'):
    if (n.get('text') or '').startswith(want) or (n.get('content-desc') or '').startswith(want):
        a, b, c, d = map(int, re.findall(r'\d+', n.get('bounds')))
        print((a + c) // 2, (b + d) // 2); break
PY
)
    if [ -n "$xy" ]; then adb shell input tap $xy; return 0; fi
    adb shell input swipe 540 1600 540 700 300; sleep 1
  done
  echo "not found: $1"; return 1
}

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb root; sleep 5; adb wait-for-device
# VPN consent pre-granted, as if the user tapped OK once; Android's dialog then returns OK by itself.
adb shell appops set $PKG ACTIVATE_VPN allow
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS
# Skip the setup wizard.
printf '<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map><boolean name="done" value="true" /></map>\n' > /tmp/setup.xml
adb push /tmp/setup.xml /data/local/tmp/setup.xml
adb shell run-as $PKG sh -c 'mkdir -p shared_prefs && cp /data/local/tmp/setup.xml shared_prefs/setup.xml && ls -l shared_prefs && cat shared_prefs/setup.xml'
adb logcat -c
adb shell am start -W -n $PKG/.MainActivity
sleep 6
tap_text "Privacy" && sleep 2
tap_text "Protect with" && sleep 15
adb shell screencap -p /sdcard/after.png; adb pull /sdcard/after.png /tmp/after.png
echo "== VPN interface"; adb shell ip addr | grep -A2 tun
echo "== normal name"; adb shell ping -c 1 -W 10 f-droid.org; normal=$?
echo "== tracker name (expect unknown host)"; adb shell ping -c 1 -W 10 doubleclick.net; tracker=$?
echo "== logcat"; adb logcat -d | grep -iE "BlindiDns|AndroidRuntime|FATAL|not allowed to start" | tail -60
# ping exits 2 when the name does not resolve; 0 or 1 (ICMP blocked on CI) means it resolved.
echo "normal=$normal tracker=$tracker"
[ $normal != 2 ] && [ $tracker = 2 ]
