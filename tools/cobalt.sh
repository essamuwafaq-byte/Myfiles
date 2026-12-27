#!/usr/bin/env bash
# Runs the app in an emulator with the OnePlus 13's screen, adds both widgets and takes pictures.
set -x
mkdir -p screens
shot() { adb exec-out screencap -p > screens/$1.png; }
# Taps the first button whose text or description matches $1.
tap() {
  for n in 1 2 3; do
    adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml screens/u.xml >/dev/null 2>&1
    P=$(python3 - "$1" <<'P'
import re,sys
s=open('screens/u.xml',encoding='utf-8').read()
for m in re.finditer(r'<node[^>]*>',s):
    n=m.group(0);t=re.search(r' text="([^"]*)"',n).group(1)+'|'+re.search(r'content-desc="([^"]*)"',n).group(1)
    if re.search(sys.argv[1],t,re.I):
        a=list(map(int,re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n).groups()));print((a[0]+a[2])//2,(a[1]+a[3])//2);break
P
)
    [ -n "$P" ] && { adb shell input tap $P; return 0; }
    sleep 2
  done
  echo "no match: $1"; return 1
}
adb shell wm size 1080x2376; adb shell wm density 420
adb shell settings put global window_animation_scale 0
adb install -r dist/cobalt-icons.apk
adb shell setprop persist.sys.timezone Asia/Baghdad; adb root; sleep 3; adb shell setprop persist.sys.timezone Asia/Baghdad
sleep 60
adb shell settings put global hide_error_dialogs 1; adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS
for k in 1 2 3; do tap '^Wait\|' ; sleep 10; done
adb shell am start -W -n com.essa.cobalticons/com.essa.sunseticons.MainActivity; sleep 10
shot 1-app
tap "Set the wallpaper"; sleep 6
tap "Add the clock"; sleep 4; tap "^Allow\\|"; sleep 6; tap "^Add( to home screen| automatically)?\\|"; sleep 4
adb shell am start -W -n com.essa.cobalticons/com.essa.sunseticons.MainActivity; sleep 4; adb shell input swipe 540 1900 540 300 400; sleep 3; shot 2-app-bottom
tap "Choose the apps"; sleep 3; shot 3-choose
for a in "^Chrome" "^Gmail" "^Maps" "^Settings"; do tap "$a"; adb shell input swipe 540 1300 540 1000 300; sleep 1; done; shot 3b-chosen; tap "^Save"; sleep 6
tap "Add the app icons"; sleep 4; tap "^Add( to home screen| automatically)?\\|"; sleep 4
adb shell input keyevent KEYCODE_HOME; sleep 6; shot 4-home; adb shell input swipe 950 1000 150 1000 200; sleep 3; shot 4b-home2
adb shell dumpsys battery unplug; adb shell dumpsys battery set level 62
adb shell am start -W -n com.essa.cobalticons/com.essa.sunseticons.MainActivity; sleep 4; adb shell input swipe 540 1900 540 300 400; sleep 2; tap "App icons: white"; sleep 3; shot 5-app-colored
adb shell input keyevent KEYCODE_HOME; sleep 4; shot 6-home-colored
tap "^Maps\\|"; sleep 8; shot 7-opened; adb shell dumpsys activity activities | grep -m2 -i resumed > screens/opened.txt
adb shell dumpsys appwidget | grep -iE "cobalticons" | head -20 > screens/widgets.txt
adb shell dumpsys jobscheduler com.essa.cobalticons | grep -iE "cobalticons|Periodic|satisfied" | head -20 > screens/jobs.txt
adb logcat -d | grep -E "E AndroidRuntime|Cobalt|RemoteViews|AppWidgetHostView" | tail -60 > screens/log.txt
exit 0
