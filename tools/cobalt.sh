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
adb shell appops set com.essa.cobalticons REQUEST_INSTALL_PACKAGES allow
adb shell input swipe 540 1900 540 300 400; sleep 3
for f in white colored; do
  tap "all my apps: $f"; sleep 20; shot 2-$f-ask; tap "^(Install|Update)\\|"; sleep 12; shot 3-$f-done
  adb shell am start -W -n com.essa.cobalticons/com.essa.sunseticons.MainActivity; sleep 3; adb shell input swipe 540 1900 540 300 400; sleep 3
done
for f in white color; do adb pull "$(adb shell pm path com.essa.cobaltpack.$f | head -1 | cut -d: -f2 | tr -d '\r')" screens/$f.apk; done
AAPT=$(ls -d $ANDROID_HOME/build-tools/*/ | tail -1); $AAPT/apksigner verify --print-certs screens/white.apk > screens/sign.txt 2>&1; $AAPT/aapt dump xmltree screens/white.apk res/xml/appfilter.xml | head -30 >> screens/sign.txt 2>&1
adb shell dumpsys appwidget | grep -iE "cobalticons" | head -20 > screens/widgets.txt
adb shell dumpsys jobscheduler com.essa.cobalticons | grep -iE "cobalticons|Periodic|satisfied" | head -20 > screens/jobs.txt
adb logcat -d | grep -E "E AndroidRuntime|Cobalt|RemoteViews|AppWidgetHostView" | tail -60 > screens/log.txt
exit 0
