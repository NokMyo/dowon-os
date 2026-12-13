#!/usr/bin/env bash
set -euo pipefail
pkg=com.soojong.os.home
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb logcat -c
adb shell am start -W -n "$pkg/.MainActivity"
sleep 10
adb shell pidof "$pkg"
adb shell dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity' | grep "$pkg"
adb shell input keyevent KEYCODE_DPAD_RIGHT
sleep 3
adb shell pidof "$pkg"
adb shell dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity' | grep "$pkg"
adb logcat -d -s AndroidRuntime:E > crash.log
cat crash.log
if grep -q "Process: $pkg," crash.log; then exit 1; fi
