#!/usr/bin/env bash
# Opens every tab of the app on a running emulator, twice, and fails when it crashes, stops answering or a tab does
# not open; then once more with only the liquid glass switched on.  Usage: open-every-tab.sh APK [PICTURE_FOLDER] [SECONDS_PER_TAB]
# APP_LOCALE=ja-JP opens it in Japanese.
set -euo pipefail
APK="$1"; PICTURES="${2:-tab-pictures}"; WAIT="${3:-5}"
ADB="${ADB:-adb}"; APP=com.aistudio.familytravelplanner.pvmkyb
mkdir -p "$PICTURES"

device() { "$ADB" shell "$@" | tr -d '\r'; }
problems() { "$ADB" logcat -d | grep -E "FATAL EXCEPTION|ANR in $APP|Fatal signal" -A 25 || true; }
# Stops at once when the emulator itself is gone, which is not the app's doing.
alive() { "$ADB" get-state >/dev/null 2>&1 || { echo "::error::The emulator is gone."; exit 1; }; }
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
    alive
    words > /dev/null
    at="$(button "Start .*|旅をはじめる.*")"
    # shellcheck disable=SC2086
    [ -z "$at" ] || { device input tap $at; return 0; }
    at="$(button "Next|次へ進む")"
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
if [ "${APP_LOCALE:-}" = ja-JP ]; then device cmd locale set-app-locales "$APP" --user 0 --locales ja-JP; fi
"$ADB" logcat -c
device am start -W -n "$APP/com.example.MainActivity" | grep -E "Status|TotalTime" || true
for _ in $(seq 90); do alive; words | grep -q 'text="STEP ' && break; sleep 2; done
welcome
sleep "$((WAIT * 2))"
PID="$(device pidof "$APP" || true)"
[ -n "$PID" ] || { problems; echo "::error::The app did not start."; exit 1; }

# Where a tab of the bar is: "x y", or nothing while it is not there. The chosen tab is wider than the others, so
# every tap moves the rest; the bar is the lowest thing on the screen that has the name.
tab() {
  device cat /sdcard/words.xml 2>/dev/null | tr '>' '\n' | grep -F -e "text=\"$1\"" -e "content-desc=\"$1\"" |
    sed -nE 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/p' |
    awk '{y=int(($2+$4)/2); if (y > 1950 && y >= low) {low=y; at=int(($1+$3)/2) " " y}} END {print at}' || true
}
TABS=("Wallet &amp; Log" "Home" "Itinerary" "Family &amp; Safety" "Food &amp; Gear" "Share &amp; Lab" "AI Agent")
if [ "${APP_LOCALE:-}" = ja-JP ]; then TABS=("財布・思い出" "ホーム" "行程・移動" "家族・安全" "食・持ち物" "共有・ラボ" "AI旅ナビ"); fi

# open_tabs NAME ROUNDS: the seven tabs of the bar, each found by its name. The first is not the one already open.
open_tabs() {
  local name="$1" rounds="$2" seen round number at now found mark different last="" try file
  for round in $(seq "$rounds"); do
    seen="$(mktemp)"
    words > /dev/null
    for number in "${!TABS[@]}"; do
      alive
      at=""
      for try in 1 2 3 4 5; do
        at="$(tab "${TABS[$number]}")"
        [ -z "$at" ] || break
        sleep 2; words > /dev/null
      done
      [ -n "$at" ] || { echo "::error::The tab ${TABS[$number]} is not on the screen in $name $round."; exit 1; }
      # shellcheck disable=SC2086
      device input tap $at
      sleep "$WAIT"
      file="$PICTURES/${name}${round}_tab$((number + 1))"
      now="$(device pidof "$APP" || true)"
      "$ADB" exec-out screencap -p > "$file.png" || true
      found="$(problems)"
      if [ "$now" != "$PID" ] || [ -n "$found" ]; then
        echo "$found"; echo "::error::The app crashed or stopped answering at ${TABS[$number]} in $name $round."; exit 1
      fi
      # A slow emulator may still show the tab before.
      for try in 1 2 3; do
        words > "$file.txt"
        mark="$(md5sum < "$file.txt" | cut -c1-8)"
        [ "$mark" = "$last" ] || break
        sleep "$WAIT"
      done
      last="$mark"
      echo "$mark" >> "$seen"; echo "$name $round, ${TABS[$number]} at $at: words $mark"
    done
    different="$(sort -u "$seen" | wc -l)"
    echo "$name $round: $different different screens, no crash"
    [ "$different" -eq 7 ] || { echo "::error::Only $different of 7 tabs opened in $name $round."; exit 1; }
  done
}

words > /dev/null
"$ADB" root >/dev/null 2>&1 || true
"$ADB" wait-for-device
FILE="/data/data/$APP/files/datastore/travel_expressive_settings.preferences_pb"
if ! device "test -w $FILE && echo yes" | grep -q yes; then
  echo "::warning::The settings cannot be changed on this device; the liquid glass was not opened."; exit 0
fi
device am force-stop "$APP"
device wm size 540x1140; device wm density 210
device "printf '\\012\\024\\012\\010ui_style\\022\\010\\052\\006LIQUID' >> $FILE"
device am start -W -n "$APP/com.example.MainActivity" | grep -E "Status|TotalTime" || true
sleep "$((WAIT * 3))"
PID="$(device pidof "$APP" || true)"
[ -n "$PID" ] || { problems; echo "::error::The app did not start with the liquid glass."; exit 1; }

# How long the picture of each tab takes, on a graphics chip made of software: a quarter of the dots, so that it keeps up.
X=(325 56 183 230 294 425 484)
for turn in 1 2 3; do for number in "${!TABS[@]}"; do
  device input tap "${X[$number]}" 1024; sleep 4
  device dumpsys gfxinfo "$APP" reset >/dev/null
  for _ in 1 2 3; do device input swipe 270 800 270 300 700; device input swipe 270 300 270 800 700; done
  sleep 2
  device dumpsys gfxinfo "$APP" > /tmp/gfx.txt || true
  echo "WEIGH $turn ${TABS[$number]}: $(grep -E 'Total frames|percentile' /tmp/gfx.txt | sed -E 's/percentile/p/; s/Total frames rendered/frames/' | tr '\n' ' ')"
  [ "$turn" != 1 ] || "$ADB" exec-out screencap -p > "$PICTURES/weigh_$number.png" || true
  problems | grep Reason || true; "$ADB" logcat -c
done; done
