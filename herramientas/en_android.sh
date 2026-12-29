#!/bin/bash
# Instala la app en el Android virtual, marca un radar y revisa lo guardado.
set -eux
S=/tmp/vista; mkdir -p $S
APP=ar.launcherauto.radares
# A veces Android contesta "failed to clear the 'main' log": se prueba de nuevo.
limpiar() { for i in 1 2 3 4 5; do adb logcat -c && return 0; sleep 1; done; return 1; }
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
limpiar
(while true; do adb emu geo fix -61.9688 -33.7456 >/dev/null 2>&1; sleep 1; done) & G=$!
trap 'kill $G || true; adb logcat -d > /tmp/vista/registro.txt' EXIT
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
# Viaje de prueba: 25 m/s hacia el norte, con otra app adelante, hasta el radar de Venado (máxima 60).
kill $G
adb shell input swipe 540 700 540 2000; sleep 1
tocar "Avisos por voz"; sleep 2; adb exec-out screencap -p > $S/8-prendido.png
adb shell input keyevent HOME; sleep 1
viaje() {
  limpiar
  adb emu geo fix -61.977694 -33.7300 >/dev/null; sleep 3
  python3 - <<'P'
import subprocess,time
t=time.time()
while (s:=time.time()-t) < 42:
    subprocess.run(["adb","emu","geo","fix","-61.977694",f"{-33.712083+(25*s-900)/111195:.6f}"],stdout=subprocess.DEVNULL)
    time.sleep(max(0,1-(time.time()-t-s)))
P
}
viaje
adb exec-out screencap -p > $S/10-pregunta-notificacion.png
adb shell cmd statusbar expand-notifications; sleep 2; adb exec-out screencap -p > $S/9-notificacion.png
adb shell cmd statusbar collapse; sleep 1
adb logcat -d -s Radares | tee $S/avisos.txt
grep -q 'pregunta: ¿Sigue ahí el radar?' $S/avisos.txt
sed -n 's/.* aviso: //p' $S/avisos.txt > $S/dicho.txt
diff - $S/dicho.txt <<'P'
Radar a 500 metros. Máxima 60. Bajá la velocidad.
Radar a 200 metros. Máxima 60. Bajá la velocidad.
Bajá la velocidad. Máxima 60. Radar a 50 metros.
P
# Otra vuelta, ahora con el cartel: contesto que ya no está.
adb shell appops set $APP SYSTEM_ALERT_WINDOW allow; sleep 12
viaje
adb exec-out screencap -p > $S/11-cartel.png
adb shell input tap 800 1925; sleep 1
adb exec-out screencap -p > $S/12-desactivado.png
adb logcat -d -s Radares | tee -a $S/avisos.txt | grep -q 'respuesta: no está'
sleep 8
viaje
if adb logcat -d -s Radares | tee -a $S/avisos.txt | grep 'aviso:'; then echo "Avisó uno desactivado"; exit 1; fi
adb shell am start -W -n $APP/.Lista; sleep 2
adb shell input swipe 540 1700 540 500; sleep 2; adb exec-out screencap -p > $S/13-lista.png
adb shell input swipe 540 500 540 2000; sleep 1; adb shell input swipe 540 500 540 2000; sleep 1
# El launcher pide los radares. El de Venado quedó desactivado, y acá marqué dos propios.
adb forward tcp:47321 tcp:47321
URL=http://127.0.0.1:47321
adb shell cat /data/data/$APP/files/radares.json > $S/guardado.json
curl -sS -m 10 -o $S/servido.json -w '%{http_code}' $URL/radares.json | grep -qx 200
python3 - $S/guardado.json $S/servido.json <<'P'
import json,sys
g,s=(json.load(open(x)) for x in sys.argv[1:])
d=s.pop("desactivados")
assert s==g and len(g["radares"])==2, (g,s)
assert len(d)==1 and d[0].startswith("osm"), d
P
curl -sS -m 10 -o /dev/null -w '%{http_code}' $URL/otra | grep -qx 404
# Vuelvo a activar el de Venado y paso: ahora no tiene que sonar.
adb shell am force-stop $APP
adb shell rm /data/data/$APP/shared_prefs/estados.xml
adb shell am start -W -n $APP/.Lista; sleep 4
curl -sS -m 10 $URL/radares.json | grep -q '"desactivados":\[\]'
adb shell input keyevent HOME; sleep 1; adb shell am start -W -n $APP/.Lista; sleep 2
adb exec-out screencap -p > $S/14-callado.png
adb shell input keyevent HOME
viaje
adb logcat -d -s Radares > $S/callado.txt; cat $S/callado.txt
[ "$(grep -c ' callado: .*50 metros\|callado: .*00 metros' $S/callado.txt)" = 3 ]
# /avisar corta el silencio en el acto, con el ajuste prendido.
curl -sS -m 10 -o /dev/null $URL/radares.json
curl -sS -m 10 -o /dev/null -w '%{http_code}' $URL/avisar | grep -qx 200
sleep 20
viaje
adb logcat -d -s Radares > $S/avisar.txt; cat $S/avisar.txt
[ "$(grep -c ' aviso: ' $S/avisar.txt)" = 3 ]
if grep 'callado:' $S/avisar.txt; then echo "Siguió callado después de /avisar"; exit 1; fi
# Contesto en el auto: "no" lo desactiva, aguanta un cierre, y "sigue" y "olvidar" lo devuelven.
VENADO=$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["desactivados"][0])' $S/servido.json)
contestar() { [ "$(curl -sS -0 -m 10 "$URL/respuesta?estado=$1&id=$VENADO")" = ok ]; }
apagado() { curl -sS -m 10 $URL/radares.json | grep -q "\"desactivados\":\[\"$VENADO\"\]"; }
ninguno() { curl -sS -m 10 $URL/radares.json | grep -q '"desactivados":\[\]'; }
contestar no; apagado
contestar sigue; ninguno
contestar no; adb shell am force-stop $APP
adb shell am start -W -n $APP/.Lista; sleep 4; apagado
curl -sS -m 10 -o /dev/null $URL/avisar
adb shell input keyevent HOME
viaje
adb logcat -d -s Radares > $S/respuesta.txt; cat $S/respuesta.txt
if grep -E 'aviso:|callado:|pregunta:' $S/respuesta.txt; then echo "Avisó uno desactivado desde el auto"; exit 1; fi
contestar olvidar; ninguno
# Con el ajuste apagado, suena aunque el estéreo haya pedido.
adb shell am start -W -n $APP/.Lista; sleep 2; tocar "Callarse si"
adb shell input keyevent HOME; sleep 20
curl -sS -m 10 -o /dev/null $URL/radares.json
viaje
adb logcat -d -s Radares > $S/suena.txt; cat $S/suena.txt
[ "$(grep -c ' aviso: ' $S/suena.txt)" = 3 ]
if grep 'callado:' $S/suena.txt; then echo "Se calló con el ajuste apagado"; exit 1; fi
adb shell am start -W -n $APP/.Lista; sleep 2
adb shell input swipe 540 500 540 2000; sleep 1; tocar "Avisos por voz"; sleep 2
anda() { adb shell dumpsys activity services $APP | grep -q "ServiceRecord.*Avisos"; }
if anda; then echo "No se apagó"; exit 1; fi
if curl -sS -m 5 -o /dev/null $URL/radares.json; then echo "El servidor siguió prendido"; exit 1; fi
# Con el permiso "todo el tiempo", después de actualizar la app se prende sola.
tocar "Avisos por voz"; anda
adb shell pm grant $APP android.permission.ACCESS_BACKGROUND_LOCATION
adb shell input keyevent HOME
adb install -r app/build/outputs/apk/release/app-release.apk; sleep 8
anda
if adb logcat -d | grep -A15 "FATAL EXCEPTION"; then exit 1; fi
