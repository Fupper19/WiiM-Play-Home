#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
set -euo pipefail
app=dk.hduus.homeaudio.tv.airtest
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
adb shell am start -W -n "$app/dk.hduus.homeaudio.MainActivity"
sleep 4
adb shell uiautomator dump /sdcard/home.xml
adb pull /sdcard/home.xml /tmp/home.xml
python3 - <<'PY'
import re, subprocess, xml.etree.ElementTree as ET
nodes=list(ET.parse('/tmp/home.xml').iter('node'))
print([n.get('text') for n in nodes if n.get('text')][:25])
btn=next(n for n in nodes if 'AirPlay' in n.get('text',''))
x1,y1,x2,y2=map(int,re.findall('[0-9]+',btn.get('bounds')))
subprocess.run(['adb','shell','input','tap',str((x1+x2)//2),str((y1+y2)//2)],check=True)
PY
sleep 8
adb shell uiautomator dump /sdcard/receiver.xml || true
adb pull /sdcard/receiver.xml /tmp/receiver.xml || true
adb logcat -d -b crash | tail -65
python3 - <<'PY'
import xml.etree.ElementTree as ET
texts=[n.get('text') for n in ET.parse('/tmp/receiver.xml').iter('node') if n.get('text')]
print(texts)
assert any('Klar til iPhone' in t or 'Ready for iPhone' in t for t in texts)
PY
adb shell dumpsys nsd | grep -iE "_raop|_airplay" | head -6 || true
adb shell input keyevent KEYCODE_BACK
sleep 3
adb logcat -d -b crash | tail -35
adb shell dumpsys activity activities > /tmp/activities
grep -i "resumed.*MainActivity" /tmp/activities | head -2
