#!/bin/bash
set -euo pipefail
mkdir -p screenshots
export PATH="$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"
sudo chmod 666 /dev/kvm
sdkmanager "system-images;android-34;default;x86_64" > /dev/null
echo no | avdmanager create avd -n zhilly -k "system-images;android-34;default;x86_64" --device pixel_5 --force
emulator -avd zhilly -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect > /tmp/emulator.log 2>&1 &
trap 'adb logcat -b crash -d || true; tail -20 /tmp/emulator.log; adb emu kill || true' EXIT
timeout 120 adb wait-for-device
for i in {1..100}; do
    if adb shell getprop sys.boot_completed | grep -q 1; then break; fi
    sleep 2
done
adb shell input keyevent 82
adb install Zhilly.apk
adb shell am start -W -n dev.dotch.zhilly/.MainActivity
sleep 3
snapshot(){
    adb exec-out screencap -p > "screenshots/$1.png"
    adb shell uiautomator dump /sdcard/screen.xml
    adb exec-out cat /sdcard/screen.xml > /tmp/view.xml
    grep -q "$2" /tmp/view.xml
}
tap(){
    read -r x y < <(python3 - "$1" <<'PY'
import sys,re,xml.etree.ElementTree as ET
node=next(n for n in ET.parse('/tmp/view.xml').iter() if n.get('text','').startswith(sys.argv[1]))
l,t,r,b=map(int,re.findall(r'\d+',node.get('bounds')))
print((l+r)//2,(t+b)//2)
PY
)
    adb shell input tap "$x" "$y"
    sleep 1
}
snapshot home Ayarlar
tap Ayarlar
snapshot settings "Göz teması"
tap "Göz teması"
snapshot themes "matrix"
tap matrix
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
sleep 2
snapshot landscape "Gönder"
tap Notlar
snapshot notes "Kaydet"
adb shell input keyevent 4
adb shell pidof dev.dotch.zhilly
