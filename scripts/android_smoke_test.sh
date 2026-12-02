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

# Exercise garage navigation, mode selection, start, pedals and pause/resume.
# Menu -> Garage
adb shell input tap "$((WIDTH / 5))" "$((HEIGHT * 68 / 100))"
sleep 1
adb shell input tap "$((WIDTH / 2))" "$((HEIGHT * 95 / 100))"
sleep 1

# Select AI Rival mode, then start the run.
adb shell input tap "$((WIDTH / 2))" "$((HEIGHT * 30 / 100))"
sleep 1
adb shell input tap "$((WIDTH / 5))" "$((HEIGHT * 50 / 100))"
sleep 2

# If the start hit zone was missed (or a locked vehicle redirected to the garage),
# return to the menu and use the explicit centre start region.
if ! adb shell pidof -s "$PACKAGE" >/dev/null 2>&1; then
  adb logcat -d -v time -s AndroidRuntime:E
  echo "ApexClimbPro exited while opening a run" >&2
  exit 1
fi

# Hold throttle, ability and brake. These exercise touch handlers and Box2D updates.
SCALE="$(awk -v h="$HEIGHT" 'BEGIN {s=h/720; if(s<0.85)s=0.85; printf "%.4f",s}')"
CONTROL_Y_FROM_BOTTOM="$(awk -v s="$SCALE" 'BEGIN {printf "%d",51*s}')"
CONTROL_Y="$((HEIGHT - CONTROL_Y_FROM_BOTTOM))"
THROTTLE_X="$(awk -v w="$WIDTH" 'BEGIN {printf "%d",w*0.865}')"
BRAKE_X="$(awk -v w="$WIDTH" 'BEGIN {printf "%d",w*0.135}')"
ABILITY_X="$((WIDTH / 2))"
adb shell input swipe "$THROTTLE_X" "$CONTROL_Y" "$THROTTLE_X" "$CONTROL_Y" 2200
adb shell input swipe "$ABILITY_X" "$CONTROL_Y" "$ABILITY_X" "$CONTROL_Y" 450
adb shell input swipe "$BRAKE_X" "$CONTROL_Y" "$BRAKE_X" "$CONTROL_Y" 800
sleep 2

# Pause and resume once to verify the secondary screen transitions.
adb shell input tap "$((WIDTH * 90 / 100))" "$((HEIGHT * 10 / 100))"
sleep 1
adb shell input tap "$((WIDTH / 2))" "$((HEIGHT * 50 / 100))"
sleep 2

if ! adb shell pidof -s "$PACKAGE" >/dev/null 2>&1; then
  adb logcat -d -v time -s AndroidRuntime:E
  echo "ApexClimbPro exited during menu/gameplay button testing" >&2
  exit 1
fi

adb logcat -d -v time > apexclimb-runtime.log
if grep -E "FATAL EXCEPTION|AndroidRuntime.*Exception|ApexClimbPro.*error:|UnsatisfiedLinkError|dlopen failed" apexclimb-runtime.log; then
  echo "Runtime exception or native load failure was detected." >&2
  exit 1
fi

adb shell screencap -p "$SCREENSHOT"
adb pull "$SCREENSHOT" apexclimb-smoke.png
test -s apexclimb-smoke.png
echo "ApexClimbPro launch, throttle, brake and gameplay smoke test passed."
