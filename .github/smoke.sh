#!/usr/bin/env bash
APK=app/build/outputs/apk/debug/app-debug.apk
enc() { sed ':a;N;$!ba;s/%/%25/g;s/\r//g;s/\n/%0A/g'; }
adb install -r "$APK"
adb logcat -c
adb shell am start -W -n com.sonu.assistant/.MainActivity
sleep 12
PID=$(adb shell pidof com.sonu.assistant | tr -d '\r')
adb logcat -d > full.txt
grep -n -A30 'FATAL EXCEPTION' full.txt | head -70 > crash.txt
if [ -z "$PID" ] || [ -s crash.txt ]; then
  echo "::error title=SONU crashed on launch::$( (cat crash.txt; echo ----; grep -i 'sonu' full.txt | tail -25) | head -c 7000 | enc )"
  exit 1
fi
echo "::notice title=SONU launched fine::pid=$PID"
