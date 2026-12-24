#!/bin/bash
# Instala la versión anterior y la actualiza con el botón, bajando de GitHub sin cuenta.
set -e
V=/tmp/act
NUEVA=$(sed -n 1p $V/versiones | tr -d v)
version() { adb shell dumpsys package ar.launcherauto | grep -m1 versionName | tr -d ' \r' | cut -d= -f2; }
foto() { adb exec-out screencap -p > $V/$1.png; }
mirar() { adb shell uiautomator dump /sdcard/u.xml > /dev/null 2>&1 || true; adb shell cat /sdcard/u.xml > $V/u.xml; }
toca() {
  mirar
  P=$(python3 herramientas/prueba/toca.py $V/u.xml "$1")
  [ -n "$P" ] || { echo "No está en pantalla: $1"; foto falla; adb logcat -d -s Actualizar; exit 1; }
  adb shell input tap $P; sleep 2
}
adb install $V/anterior.apk
adb shell pm grant ar.launcherauto android.permission.ACCESS_FINE_LOCATION
adb shell pm grant ar.launcherauto android.permission.ACCESS_COARSE_LOCATION
adb shell appops set ar.launcherauto REQUEST_INSTALL_PACKAGES allow
adb shell settings put secure immersive_mode_confirmations confirmed
VIEJA=$(version); echo "instalada $VIEJA, publicada $NUEVA"; [ "$VIEJA" != "$NUEVA" ]
adb shell am start -W -n ar.launcherauto/.Principal; sleep 12
foto inicio
adb shell input tap $((1222 * 1024 / 1280)) $((44 * 600 / 720)); sleep 2
adb shell input swipe 500 500 500 100 300; sleep 1
# si ya la encontró solo, el botón dice "Actualizar a la versión"
toca '(?:Buscar act|Actualizar a la)'; sleep 8; foto encontrada
toca '(?:Actualizar|ACTUALIZAR)"'
for i in $(seq 1 40); do sleep 3; mirar; grep -q 'com.android.packageinstaller' $V/u.xml && break; done
foto confirmar
toca '(?:Install|INSTALL|Update|UPDATE)"'; sleep 15
echo "quedó $(version)"; [ "$(version)" = "$NUEVA" ]
adb shell am start -W -n ar.launcherauto/.Principal; sleep 8; foto final
mirar
if grep -q "Falta el mapa" $V/u.xml; then echo "se perdió el mapa"; exit 1; fi
if adb logcat -d | grep -q "Process: ar.launcherauto"; then echo "se cerró"; exit 1; fi
