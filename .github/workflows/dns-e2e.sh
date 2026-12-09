#!/bin/bash
# Runs inside the emulator job. Prints evidence; fails if no name resolves through the VPN.
set -x
PKG=io.github.cyb3rl00m.blindi
SVC=$PKG/io.github.cyb3rl00m.blindi.core.dnsfilter.DnsFilterVpnService
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb root; sleep 5; adb wait-for-device
adb shell settings get global private_dns_mode
adb shell getprop net.dns1
echo "== without VPN"; adb shell ping -c 1 -W 5 f-droid.org
adb shell appops set $PKG ACTIVATE_VPN allow
adb logcat -c
adb shell am startservice -n $SVC -a io.github.cyb3rl00m.blindi.dns.START
sleep 8
echo "== VPN state"; adb shell dumpsys connectivity | grep -iE "VPN|10.111" | head -20
ok=0
for host in f-droid.org codeberg.org example.org; do
  echo "== resolve $host through VPN"
  adb shell ping -c 1 -W 8 $host && ok=1
done
echo "== logcat"; adb logcat -d | grep -E "BlindiDns|AndroidRuntime|DnsFilter|VpnService|blindi" | tail -60
echo "== restart (as the app does when settings change)"
adb shell am startservice -n $SVC -a io.github.cyb3rl00m.blindi.dns.STOP
adb shell am startservice -n $SVC -a io.github.cyb3rl00m.blindi.dns.START
sleep 6
adb shell dumpsys connectivity | grep -ic "10.111" ; adb shell ping -c 1 -W 8 codeberg.org || echo "after restart: FAILED"
[ $ok = 1 ]
