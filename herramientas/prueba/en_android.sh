#!/bin/bash
# Instala la app en el Android virtual, le da una posición y saca fotos. Falla si se cierra.
set -e
V=/tmp/vista
adb install -r app/build/outputs/apk/release/app-release.apk
adb shell pm grant ar.launcherauto android.permission.ACCESS_FINE_LOCATION
adb shell pm grant ar.launcherauto android.permission.ACCESS_COARSE_LOCATION
adb shell settings put secure location_mode 3
adb shell settings put secure immersive_mode_confirmations confirmed
adb logcat -c
adb shell am start -W -n ar.launcherauto/.Principal
sleep 8
# un viaje de verdad por GPS: hacia el norte, cerca de 40 km/h
for i in $(seq 0 14); do
  adb emu geo fix -61.9688 "$(python3 -c "print(-33.7456 + $i * 0.0001)")" 90 8 22 > /dev/null
  sleep 1
done
adb exec-out screencap -p > $V/android-gps.png
T=$(adb shell wm size | tail -1 | sed 's/.*: //')
echo "Pantalla $T"
python3 - <<'P' > /tmp/toques
from PIL import Image
w, h = Image.open('/tmp/vista/android-gps.png').size
e = min(w / 1280, h / 720)
for x, y in ((1214, 146), (1160, 360)):
    print(round((w - 1280 * e) / 2 + x * e), round((h - 720 * e) / 2 + y * e))
P
adb shell input tap $(sed -n 1p /tmp/toques); sleep 3
adb exec-out screencap -p > $V/android-ajustes.png
adb shell input keyevent 4; sleep 2
adb shell input tap $(sed -n 2p /tmp/toques); sleep 4
adb exec-out screencap -p > $V/android-apps.png
adb shell input keyevent 4; sleep 2
adb shell dumpsys gfxinfo ar.launcherauto | grep -E "Total frames|Janky|50th|90th" | tee $V/fluidez.txt || true
adb logcat -d > /tmp/log.txt
grep -E "AndroidRuntime|FATAL" /tmp/log.txt | tee $V/errores.txt || true
adb shell pidof ar.launcherauto
! grep -q "FATAL EXCEPTION" /tmp/log.txt
