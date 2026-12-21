#!/bin/bash
set -euo pipefail
mkdir -p screenshots
export PATH="$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"
sudo chmod 666 /dev/kvm
sudo apt-get update -qq
sudo apt-get install -y --no-install-recommends libpulse0 libgl1 libnss3 libxcomposite1 libxcursor1 libxi6 libxtst6 libxrandr2 libxkbcommon0 libxkbcommon-x11-0 libxcb-cursor0 libxdamage1
sdkmanager --install "emulator" "platform-tools" "system-images;android-34;default;x86_64" >/dev/null
export ANDROID_AVD_HOME="$HOME/.android/avd"
mkdir -p "$ANDROID_AVD_HOME"
avd_path="$ANDROID_AVD_HOME/zhilly.avd"
echo no | avdmanager create avd -n zhilly -k "system-images;android-34;default;x86_64" --device pixel_5 --path "$avd_path" --force
test -s "$avd_path/config.ini"
printf 'avd.ini.encoding=UTF-8\npath=%s\ntarget=android-34\n' "$avd_path" > "$ANDROID_AVD_HOME/zhilly.ini"
adb start-server
emulator -list-avds
cleanup(){
    grep -E "ERROR|Boot completed" /tmp/emulator.log || true
    timeout 5 adb logcat -b crash -d || true
    timeout 5 adb emu kill || true
}
trap cleanup EXIT
booted=false
for gpu in swiftshader software; do
    emulator @zhilly -port 5554 -no-window -no-audio -no-boot-anim -no-snapshot -gpu "$gpu" -camera-back none -camera-front none -memory 2048 -cores 2 >>/tmp/emulator.log 2>&1 &
    pid=$!
    for i in {1..65}; do
        if ! kill -0 "$pid" 2>/dev/null; then tail -30 /tmp/emulator.log; break; fi
        if timeout 3 adb shell getprop sys.boot_completed 2>/dev/null | grep -q 1; then booted=true;break; fi
        sleep 2
    done
    if "$booted"; then break; fi
    kill "$pid" 2>/dev/null || true
    sleep 2
done
"$booted" || exit 1
timeout 40 adb shell 'until pm path android >/dev/null; do sleep 1; done'
adb shell wm dismiss-keyguard
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb install Zhilly.apk
adb shell am start -W -n dev.dotch.zhilly.v2/dev.dotch.zhilly.MainActivity
sleep 3
snapshot(){
    adb exec-out screencap -p > "screenshots/$1.png"
    adb shell uiautomator dump /sdcard/screen.xml
    adb exec-out cat /sdcard/screen.xml > /tmp/view.xml
    grep -q "$2" /tmp/view.xml || { cat /tmp/view.xml; exit 1; }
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
tap Gör
snapshot vision "Kamerayla"
adb shell input keyevent 4
sleep 1
snapshot aftervision Telefon
tap Telefon
snapshot phone "Feneri"
adb shell input keyevent 4
sleep 1
snapshot afterphone Çevir
tap Çevir
snapshot languages "İngilizce"
adb shell input keyevent 4
sleep 1
snapshot afterlang Ada
tap Ada
snapshot island "Yüzen asistan"
adb shell input keyevent 4
sleep 1
snapshot main Ayarlar
tap Ayarlar
snapshot settings "Göz teması"
tap "Göz teması"
snapshot themes "matrix"
tap matrix
snapshot matrix Ayarlar
tap Ayarlar
snapshot settings2 "Masaüstü"
tap "Masaüstü"
sleep 2
adb shell uiautomator dump /sdcard/screen.xml
adb exec-out cat /sdcard/screen.xml > /tmp/view.xml
if grep -q 'immersive_cling' /tmp/view.xml; then tap "GOT IT"; fi
sleep 1
adb exec-out screencap -p > screenshots/desk.png
adb shell input swipe 520 1070 520 1070 1000
sleep 1
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
sleep 2
snapshot landscape "Gönder"
tap Notlar
snapshot notes "KAYDET"
adb shell input keyevent 4
adb shell pidof dev.dotch.zhilly.v2
adb shell pm grant dev.dotch.zhilly.v2 android.permission.RECORD_AUDIO
adb shell pm grant dev.dotch.zhilly.v2 android.permission.POST_NOTIFICATIONS
adb shell appops set dev.dotch.zhilly.v2 SYSTEM_ALERT_WINDOW allow
adb shell settings put system user_rotation 0
sleep 2
snapshot normal Ada
tap Ada
snapshot open "Sadece ada"
tap "Sadece ada"
snapshot confirm "android:id/button1"
tap "$(python3 -c 'import xml.etree.ElementTree as E; print(next(n.get("text") for n in E.parse("/tmp/view.xml").iter() if n.get("resource-id")=="android:id/button1"))')"
adb shell input keyevent 3
sleep 2
adb exec-out screencap -p > screenshots/bubble.png
adb shell dumpsys activity services dev.dotch.zhilly.v2 > /tmp/service.txt
grep -q 'zhilly.Island' /tmp/service.txt || { cat /tmp/service.txt; exit 1; }
adb shell pidof dev.dotch.zhilly.v2
