#!/bin/bash
# Runs inside the emulator job. Fails unless a normal name resolves and a tracker name is blocked
# through BLIND-I's on-device encrypted DNS.
set -x
PKG=io.github.cyb3rl00m.blindi
SVC=$PKG/io.github.cyb3rl00m.blindi.core.dnsfilter.DnsFilterVpnService
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb root; sleep 5; adb wait-for-device
adb shell settings get global private_dns_mode
adb shell appops set $PKG ACTIVATE_VPN allow
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS
# The app must be in the foreground to start its service, as when the user taps the button.
adb shell am start -W -n $PKG/.MainActivity
sleep 5
adb logcat -c
adb shell am start-foreground-service -n $SVC -a io.github.cyb3rl00m.blindi.dns.START
sleep 10
echo "== VPN interface"; adb shell dumpsys connectivity | grep -oE "InterfaceName: tun[0-9]+[^}]{0,200}" | head -3
echo "== normal name"; adb shell ping -c 1 -W 10 f-droid.org; normal=$?
echo "== tracker name (expect unknown host)"; adb shell ping -c 1 -W 10 doubleclick.net; tracker=$?
echo "== consent"; adb shell appops get $PKG ACTIVATE_VPN
echo "== service"; adb shell dumpsys activity services $PKG | head -30
echo "== logcat"; adb logcat -d | grep -iE "BlindiDns|AndroidRuntime|FATAL|Vpn" | tail -80
echo "== restart"
adb shell am start-foreground-service -n $SVC -a io.github.cyb3rl00m.blindi.dns.START
sleep 8
adb shell ping -c 1 -W 10 codeberg.org; restarted=$?
# ping exits 2 when the name does not resolve; 0 or 1 (ICMP blocked on CI) means it resolved.
echo "normal=$normal tracker=$tracker restarted=$restarted"
[ $normal != 2 ] && [ $tracker = 2 ] && [ $restarted != 2 ]
