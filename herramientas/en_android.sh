#!/bin/bash
# Instala la app en el Android virtual, marca un radar y revisa lo guardado.
set -eux
S=/tmp/vista; mkdir -p $S
APP=ar.launcherauto.radares
tocar() {
  for i in 1 2 3 4 5; do
    adb shell uiautomator dump /sdcard/v.xml >/dev/null || true
    adb pull /sdcard/v.xml $S/v.xml >/dev/null
    C=$(python3 - "$S/v.xml" "$1" <<'P'
import re,sys
for n in re.findall(r'<node [^>]*>', open(sys.argv[1], encoding='utf-8').read()):
    t=re.search(r' text="([^"]*)"', n)
    if t and sys.argv[2] in t.group(1):
        a,b,c,d=map(int, re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n).groups())
        print((a+c)//2,(b+d)//2); break
P
)
    if [ -n "$C" ]; then adb shell input tap $C; sleep 2; return 0; fi
    sleep 2
  done
  echo "No apareció: $1"; exit 1
}
adb root; adb wait-for-device
adb install app/build/outputs/apk/release/app-release.apk
adb shell pm grant $APP android.permission.ACCESS_FINE_LOCATION
adb shell pm grant $APP android.permission.ACCESS_COARSE_LOCATION
adb shell settings put secure location_mode 3
adb logcat -c
(while true; do adb emu geo fix -61.9688 -33.7456 >/dev/null 2>&1; sleep 1; done) & G=$!
trap 'kill $G; adb logcat -d > /tmp/vista/registro.txt' EXIT
adb shell am start -W -n $APP/.Lista; sleep 3
adb exec-out screencap -p > $S/1-inicio.png
tocar "Agregar radar"; adb exec-out screencap -p > $S/2-lado.png
tocar "los dos lados"; adb exec-out screencap -p > $S/3-velocidad.png
tocar "110"; adb exec-out screencap -p > $S/3b-lugar.png
tocar "Antes:"; adb exec-out screencap -p > $S/3c-metros.png
tocar "Volver"; tocar "Justo donde"; sleep 6; adb exec-out screencap -p > $S/4-lista.png
tocar "Agregar radar"; tocar "Cámara"; tocar "Después:"
adb exec-out screencap -p > $S/4a-despues.png
tocar "toco cuando pase"
adb exec-out screencap -p > $S/4b-ahora.png
tocar "AHORA"; sleep 4
adb exec-out screencap -p > $S/5-dos.png
# El que ya está cargado en Venado: tiene que avisar.
adb shell input swipe 540 1700 540 700; sleep 2
adb exec-out screencap -p > $S/6-internet.png
adb logcat -d | grep -q "FATAL EXCEPTION" && exit 1
kill $G
(while true; do adb emu geo fix -61.9777 -33.7123 >/dev/null 2>&1; sleep 1; done) & G=$!
sleep 6; adb shell input swipe 540 700 540 2000; sleep 1
tocar "Agregar radar"; sleep 2; adb exec-out screencap -p > $S/7-ya-cargado.png
tocar "Cancelar"
adb shell cat /data/data/$APP/files/radares.json | tee $S/radares.json
python3 - $S/radares.json <<'P'
import json,sys
r=json.load(open(sys.argv[1]))["radares"]
assert [x["tipo"] for x in r]==["radar","camara"], r
assert r[0]["limite"]==110 and abs(r[0]["lat"]+33.7456)<.001 and abs(r[0]["lon"]+61.9688)<.001, r
P
! adb logcat -d | grep -A15 "FATAL EXCEPTION"
