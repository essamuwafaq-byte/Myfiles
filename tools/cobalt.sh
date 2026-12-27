#!/usr/bin/env bash
# Opens the preview app in an emulator and takes a picture of each icon style.
set -x
mkdir -p screens
shot() { adb exec-out screencap -p > screens/$1.png; }
adb shell wm size 1080x2376; adb shell wm density 420
adb install -r dist/cobalt-preview.apk
sleep 50
adb shell settings put global hide_error_dialogs 1; adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS
adb shell am start -W -n com.essa.cobalticons/com.essa.sunseticons.PreviewActivity; sleep 15; shot 1-one-color
adb shell input swipe 540 1900 540 300 400; sleep 3; shot 2-all-one-color
adb shell input tap 540 2200; sleep 2; shot 3-all-ringed
adb shell input tap 850 2200; sleep 2; shot 4-all-original
adb logcat -d | grep -E "E AndroidRuntime|Cobalt" | tail -40 > screens/log.txt; echo none > screens/widgets.txt
exit 0
