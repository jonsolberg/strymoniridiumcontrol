#!/usr/bin/env bash
# Installs the APK on the emulator, walks through the screens and captures screenshots + logcat.
set -x
mkdir -p shots
APKSIGNER=$(ls "$ANDROID_HOME"/build-tools/*/apksigner | sort -V | tail -1)
"$APKSIGNER" verify --print-certs app/build/outputs/apk/release/app-release.apk > shots/signature.txt 2>&1 || true
adb shell settings put global hide_error_dialogs 1
sleep 25
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS
adb install -r app/build/outputs/apk/release/app-release.apk
adb logcat -c
adb shell am start -n se.jonsolberg.iridium/.MainActivity
sleep 8
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS
sleep 1
shot() { timeout 20 adb exec-out screencap -p > "shots/$1.png"; }
SIZE=$(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1)
W=${SIZE%x*}; H=${SIZE#*x}
NAVY=$((H - H * 7 / 100))
shot 01-pedal
# turn a knob: drag DRIVE upwards
adb shell input swipe $((W * 18 / 100)) $((H * 40 / 100)) $((W * 18 / 100)) $((H * 30 / 100)) 400
sleep 1
shot 02-pedal-drive-turned
for k in 1 2 3; do adb shell input swipe $((W / 2)) $((H * 70 / 100)) $((W / 2)) $((H * 53 / 100)) 1500; sleep 2; done
shot 03-pedal-scrolled
adb shell input tap $((W * 3 / 8)) $NAVY
sleep 2
shot 04-presets
adb shell input tap $((W * 5 / 8)) $NAVY
sleep 2
shot 05-settings
adb shell input tap $((W * 7 / 8)) $NAVY
sleep 2
shot 07-about
adb shell input tap $((W / 8)) $NAVY
sleep 1
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
sleep 3
shot 06-landscape
adb shell settings put system user_rotation 0
sleep 3
bash .github/scripts/demo.sh || true
adb logcat -d > shots/logcat.txt
adb logcat -d | grep -E "AndroidRuntime|FATAL" > shots/crashes.txt || true
exit 0
