#!/usr/bin/env bash
# Run only against the ephemeral API 33 emulator created for this CI job.
set -euo pipefail
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"
test "$GITHUB_ACTIONS" = true
pkg=dk.hduus.homeaudio.mobile
component="$pkg/dk.hduus.homeaudio.MainActivity"
apk=Home-Audio-Player-Android-1.6.5.apk
test -s "$apk"
image='system-images;android-33;google_apis;x86_64'
test -c /dev/kvm
if ! test -w /dev/kvm; then sudo setfacl -m "u:$(id -un):rw" /dev/kvm; fi
sdkmanager 'emulator' 'platform-tools' "$image" >/tmp/install-sdk.log || { tail -c 1000 /tmp/install-sdk.log; exit 1; }
export ANDROID_USER_HOME="$HOME/.android"
export ANDROID_AVD_HOME="$ANDROID_USER_HOME/avd"
mkdir -p "$ANDROID_AVD_HOME"
avdmanager create avd --name test33 --force --package "$image" --device pixel_5 --path "$ANDROID_AVD_HOME/test33.avd" <<< no
if ! test -s "$ANDROID_AVD_HOME/test33.ini"; then
 test -s "$ANDROID_AVD_HOME/test33.avd/config.ini"
 printf 'avd.ini.encoding=UTF-8\npath=%s\ntarget=android-33\n' "$ANDROID_AVD_HOME/test33.avd" > "$ANDROID_AVD_HOME/test33.ini"
fi
emulator -list-avds | grep -Fx test33
adb start-server
emulator -avd test33 -port 5554 -no-boot-anim -no-window -no-snapshot -no-audio -gpu swiftshader_indirect -camera-back none -camera-front none -accel on > /tmp/avd.log 2>&1 &
emu=$!
export ANDROID_SERIAL=emulator-5554
cleanup(){
 if [ "$?" != 0 ]; then
  tail -n 25 /tmp/avd.log
  timeout 6 adb logcat -d -b crash | tail -n 70 || true
  timeout 6 adb logcat -d | grep -E "ANR in|FATAL EXCEPTION|MainActivity" | tail -n 15 || true
 fi
 timeout 5 adb emu kill || true
}
trap cleanup EXIT
for i in $(seq 1 120); do
 kill -0 "$emu"
 if [ "$(timeout 5 adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; then break; fi
 sleep 2
done
test "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1
adb shell input keyevent 82
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
adb shell wm size 1600x1000
adb shell wm density 240
sleep 3
adb logcat -c
launch(){
 echo "Testing $1"
 timeout 30 adb shell am start -W -n "$component" | tee /tmp/start.log
 grep -q 'Status: ok' /tmp/start.log
 sleep 5
 adb shell pidof "$pkg"
 adb shell dumpsys activity activities >/tmp/activity.log
 grep -E 'mResumedActivity|topResumedActivity|ResumedActivity' /tmp/activity.log | grep -F "$pkg"
 timeout 24 adb shell uiautomator dump /sdcard/window.xml
 adb shell cat /sdcard/window.xml >/tmp/home.xml
 grep -oE 'text="[^"]+"' /tmp/home.xml | head -n 25 || true
 grep -q 'Home Audio Player' /tmp/home.xml
 grep -Eq 'NU AFSPILLES|NOW PLAYING|AKTUELLE WIEDERGABE' /tmp/home.xml
 echo "PASS $1"
}
timeout 50 adb install /tmp/official162.apk
adb shell dumpsys package "$pkg" > /tmp/old.txt
grep -F 'versionName=1.6.2' /tmp/old.txt
timeout 50 adb install -r "$apk"
adb shell dumpsys package "$pkg" > /tmp/new.txt
grep -F 'versionName=1.6.5' /tmp/new.txt
launch 'Android 1.6.2 to 1.6.5 in place'
adb shell am force-stop "$pkg"
launch 'cold start after upgrade'
timeout 6 adb logcat -d > /tmp/check.log
if grep -F "ANR in $pkg" /tmp/check.log || grep -F "Process: $pkg," /tmp/check.log; then exit 1; fi
echo 'PASS Android 13 official upgrade'
