#!/usr/bin/env bash
# Opens every tab of the app on a running emulator, twice, and fails when it crashes, stops answering or a tab does
# not open; then once more with only the liquid glass switched on.  Usage: open-every-tab.sh APK [PICTURE_FOLDER] [SECONDS_PER_TAB]
set -euo pipefail
APK="$1"; PICTURES="${2:-tab-pictures}"; WAIT="${3:-5}"
ADB="${ADB:-adb}"; APP=com.aistudio.familytravelplanner.pvmkyb
mkdir -p "$PICTURES"

device() { "$ADB" shell "$@" | tr -d '\r'; }
problems() { "$ADB" logcat -d | grep -E "FATAL EXCEPTION|ANR in $APP|Fatal signal" -A 25 || true; }
# The words on the screen. The tool waits for a still screen, so it may need a few tries while something moves.
words() {
  local try
  for try in 1 2 3 4 5 6; do
    device rm -f /sdcard/words.xml
    if device uiautomator dump /sdcard/words.xml 2>&1 | grep -q dumped; then
      device cat /sdcard/words.xml | grep -oE '(text|content-desc)="[^"]+"' | sort -u
      return 0
    fi
    sleep 2
  done
  echo "unreadable"
}

# Where a button with one of these words is: "x y", or nothing while it is not on the screen.
button() {
  device cat /sdcard/words.xml 2>/dev/null | tr '>' '\n' | grep -E "text=\"($1)\"" | tail -n 1 |
    sed -nE 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/p' |
    awk '{print int(($1+$3)/2), int(($2+$4)/2)}' || true
}
# A new installation first asks who is travelling; its last button starts the app.
welcome() {
  local at
  for _ in $(seq 60); do
    words > /dev/null
    at="$(button "Start .*|旅をはじめる.*")"
    # shellcheck disable=SC2086
    [ -z "$at" ] || { device input tap $at; return 0; }
    at="$(button "Next|次へ")"
    # shellcheck disable=SC2086
    if [ -n "$at" ]; then device input tap $at; else device input swipe 540 1700 540 700 300; fi
    sleep 3
  done
  echo "::error::The welcome could not be finished."; exit 1
}

"$ADB" wait-for-device
device wm size 1080x2280 >/dev/null; device wm density 420 >/dev/null
"$ADB" uninstall "$APP" >/dev/null 2>&1 || true
"$ADB" install "$APK" | tail -n 1
# Questions of the system would lie over the tabs.
for permission in POST_NOTIFICATIONS ACCESS_COARSE_LOCATION ACCESS_FINE_LOCATION; do
  device pm grant "$APP" "android.permission.$permission"
done
"$ADB" logcat -c
device am start -W -n "$APP/com.example.MainActivity" | grep -E "Status|TotalTime" || true
for _ in $(seq 90); do words | grep -q 'text="STEP ' && break; sleep 2; done
welcome
sleep "$((WAIT * 2))"
PID="$(device pidof "$APP" || true)"
[ -n "$PID" ] || { problems; echo "::error::The app did not start."; exit 1; }

# open_tabs NAME ROUNDS: the seven tabs of the bar, starting in the middle so that each tap changes the tab.
open_tabs() {
  local name="$1" rounds="$2" seen round x now found mark different last="" try
  seen="$(mktemp)"
  for round in $(seq "$rounds"); do
    for x in 685 257 399 542 827 970 114; do
      device input tap "$x" 2175
      sleep "$WAIT"
      now="$(device pidof "$APP" || true)"
      "$ADB" exec-out screencap -p > "$PICTURES/${name}${round}_x${x}.png" || true
      found="$(problems)"
      if [ "$now" != "$PID" ] || [ -n "$found" ]; then
        echo "$found"; echo "::error::The app crashed or stopped answering at x=$x in $name $round."; exit 1
      fi
      if [ "$round" = 1 ]; then
        # A slow emulator may still show the tab before.
        for try in 1 2 3; do
          words > "$PICTURES/${name}_x${x}.txt"
          mark="$(md5sum < "$PICTURES/${name}_x${x}.txt" | cut -c1-8)"
          [ "$mark" = "$last" ] || break
          sleep "$WAIT"
        done
        last="$mark"
        echo "$mark" >> "$seen"; echo "$name x=$x words $mark"
      fi
    done
  done
  different="$(sort -u "$seen" | wc -l)"
  echo "$name: $different different screens, no crash"
  [ "$different" -eq 7 ] || { echo "::error::Only $different of 7 tabs opened in $name."; exit 1; }
}

open_tabs round 2

# Liquid glass alone, the setting that draws the most. The settings file is a list of entries where the last one of
# a name counts, so one more entry chooses the style: ui_style = LIQUID.
"$ADB" root >/dev/null 2>&1 || true
"$ADB" wait-for-device
FILE="/data/data/$APP/files/datastore/travel_expressive_settings.preferences_pb"
if ! device "test -w $FILE && echo yes" | grep -q yes; then
  echo "::warning::The settings cannot be changed on this device; the liquid glass was not opened."; exit 0
fi
device am force-stop "$APP"
device "printf '\\012\\024\\012\\010ui_style\\022\\010\\052\\006LIQUID' >> $FILE"
device am start -W -n "$APP/com.example.MainActivity" | grep -E "Status|TotalTime" || true
sleep "$((WAIT * 3))"
PID="$(device pidof "$APP" || true)"
[ -n "$PID" ] || { problems; echo "::error::The app did not start with the liquid glass."; exit 1; }
open_tabs liquid 1
