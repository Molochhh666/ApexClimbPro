#!/usr/bin/env bash
set -euo pipefail

APK="app/build/outputs/apk/debug/app-debug.apk"
PACKAGE="com.apexclimbpro.game"
ACTIVITY="${PACKAGE}/.AndroidLauncher"
SCREENSHOT="/sdcard/apexclimb-smoke.png"

test -s "$APK"
adb wait-for-device
adb logcat -c
adb install -r "$APK"
adb shell am force-stop "$PACKAGE"
adb shell am start -W -n "$ACTIVITY"

for attempt in $(seq 1 30); do
  if adb shell pidof -s "$PACKAGE" >/dev/null 2>&1; then
    break
  fi
  sleep 1
done

if ! adb shell pidof -s "$PACKAGE" >/dev/null 2>&1; then
  adb logcat -d -v time -s AndroidRuntime:E
  echo "ApexClimbPro did not stay alive after launch" >&2
  exit 1
fi

# The menu's center hit area starts the selected run; this checks world creation too.
adb shell input tap 960 540
sleep 6

if ! adb shell pidof -s "$PACKAGE" >/dev/null 2>&1; then
  adb logcat -d -v time -s AndroidRuntime:E
  echo "ApexClimbPro exited after starting gameplay" >&2
  exit 1
fi

adb logcat -d -v time -s AndroidRuntime:E > apexclimb-runtime.log
if grep -E "FATAL EXCEPTION|UnsatisfiedLinkError|dlopen failed" apexclimb-runtime.log; then
  cat apexclimb-runtime.log
  exit 1
fi

adb shell screencap -p "$SCREENSHOT"
adb pull "$SCREENSHOT" apexclimb-smoke.png
test -s apexclimb-smoke.png
echo "ApexClimbPro launch and gameplay smoke test passed."
