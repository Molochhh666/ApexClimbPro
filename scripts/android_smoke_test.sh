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

# Resolve the active display size and normalize it to the game's landscape layout.
DISPLAY_SIZE="$(adb shell wm size | awk -F': ' '/Override size/ {size=$2} /Physical size/ && size=="" {size=$2} END {print size}' | tr -d '\r')"
if [[ ! "$DISPLAY_SIZE" =~ ^[0-9]+x[0-9]+$ ]]; then
  echo "Could not determine emulator display size: $DISPLAY_SIZE" >&2
  exit 1
fi
WIDTH="${DISPLAY_SIZE%x*}"
HEIGHT="${DISPLAY_SIZE#*x}"
if (( WIDTH < HEIGHT )); then
  TMP="$WIDTH"
  WIDTH="$HEIGHT"
  HEIGHT="$TMP"
fi

# The centre of the menu's start hit area launches the selected run.
adb shell input tap "$((WIDTH / 2))" "$((HEIGHT / 2))"
sleep 2

# Hold throttle, then brake. This exercises touch controls and live Box2D updates.
SCALE="$(awk -v h="$HEIGHT" 'BEGIN {s=h/720; if(s<0.85)s=0.85; printf "%.4f",s}')"
CONTROL_Y_FROM_BOTTOM="$(awk -v s="$SCALE" 'BEGIN {printf "%d",51*s}')"
CONTROL_Y="$((HEIGHT - CONTROL_Y_FROM_BOTTOM))"
THROTTLE_X="$(awk -v w="$WIDTH" 'BEGIN {printf "%d",w*0.865}')"
BRAKE_X="$(awk -v w="$WIDTH" 'BEGIN {printf "%d",w*0.135}')"
adb shell input swipe "$THROTTLE_X" "$CONTROL_Y" "$THROTTLE_X" "$CONTROL_Y" 3500
adb shell input swipe "$BRAKE_X" "$CONTROL_Y" "$BRAKE_X" "$CONTROL_Y" 800
sleep 2

if ! adb shell pidof -s "$PACKAGE" >/dev/null 2>&1; then
  adb logcat -d -v time -s AndroidRuntime:E
  echo "ApexClimbPro exited during pedal-control gameplay" >&2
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
echo "ApexClimbPro launch, throttle, brake and gameplay smoke test passed."
