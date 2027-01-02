#!/bin/bash
# Instala la app en el Android virtual, le da una posición y saca fotos. Falla si se cierra.
set -e
V=/tmp/vista
A=salida
if $(ls -d $ANDROID_HOME/build-tools/*/ | tail -1)aapt dump xmltree $A/launcher-telefono.apk AndroidManifest.xml | grep -iE "NOTIFICATION_LISTENER|NotificationListener"; then
  echo "La versión del teléfono no tiene que pedir leer las notificaciones"; exit 1
fi
adb logcat -c
adb install -r $A/launcher-telefono.apk
adb shell pm grant ar.launcherauto android.permission.ACCESS_FINE_LOCATION
# recién prendido, el inicio de Android puede aparecer encima y comerse el arranque
for k in 1 2 3 4; do
  adb shell am start -W -n ar.launcherauto/.Principal; sleep 5
  adb logcat -d | grep -A12 "Process: ar.launcherauto" && exit 1
  adb shell pidof ar.launcherauto && break
  sleep 10
done
adb shell am broadcast -a com.spotify.music.metadatachanged --es track "Tema" --es artist "Prueba" --ei length 200000
adb shell am broadcast -a com.spotify.music.playbackstatechanged --ez playing true --ei playbackPosition 60000
sleep 3
adb exec-out screencap -p > $V/android-telefono.png
adb shell pidof ar.launcherauto
adb logcat -d | grep "Process: ar.launcherauto" && exit 1
adb install -r $A/launcher-estereo.apk
adb shell pm grant ar.launcherauto android.permission.ACCESS_FINE_LOCATION
adb shell pm grant ar.launcherauto android.permission.ACCESS_COARSE_LOCATION
adb shell settings put secure location_mode 3
adb shell settings put secure immersive_mode_confirmations confirmed
adb logcat -c
adb shell cmd notification allow_listener ar.launcherauto/ar.launcherauto.EscuchaMusica || true
adb shell am start -W -n ar.launcherauto/.Principal
sleep 8
# un viaje por GPS, cerca de 40 km/h
# por la calle que corre de sudoeste a nordeste; el emulador no informa el rumbo
for i in $(seq 0 16); do
  adb emu geo fix $(python3 -c "print(-61.9688 + $i * 0.0001 * 1.14, -33.7456 + $i * 0.0001 * 0.33)") 90 8 11 > /dev/null
  sleep 1
done
adb exec-out screencap -p > $V/android-gps.png
T=$(adb shell wm size | tail -1 | sed 's/.*: //')
echo "Pantalla $T"
python3 - <<'P' > /tmp/toques
from PIL import Image
w, h = Image.open('/tmp/vista/android-gps.png').size
e = min(w / 1280, h / 720)
for x, y in ((1222, 44), (1130, 329), (150, 606), (1142, 44), (1062, 44)):
    print(round((w - 1280 * e) / 2 + x * e), round((h - 720 * e) / 2 + y * e))
P
adb shell input tap $(sed -n 1p /tmp/toques); sleep 3
adb exec-out screencap -p > $V/android-ajustes.png
adb shell input keyevent 4; sleep 2
adb shell input tap $(sed -n 2p /tmp/toques); sleep 4
adb exec-out screencap -p > $V/android-apps.png
adb shell input keyevent 4; sleep 2
adb shell input tap $(sed -n 3p /tmp/toques); sleep 3
adb exec-out screencap -p > $V/android-musica.png
adb shell dumpsys gfxinfo ar.launcherauto | grep -E "Total frames|Janky|50th|90th" | tee $V/fluidez.txt || true
adb shell input tap $(sed -n 1p /tmp/toques); sleep 2
adb shell input swipe 500 500 500 150 300; sleep 1
adb exec-out screencap -p > $V/android-ajustes2.png
# busca un texto y lo toca; si no está, baja la lista de a poco
toca() {
  for k in 1 2 3 4 5 6; do
    adb shell uiautomator dump /sdcard/u.xml > /dev/null || true
    adb shell cat /sdcard/u.xml > /tmp/u.xml
    D=$(python3 herramientas/prueba/toca.py /tmp/u.xml "$1")
    if [ -n "$D" ]; then if [ -n "$LARGO" ]; then adb shell input swipe $D $D 1000; else adb shell input tap $D; fi; sleep 2; return 0; fi
    adb shell input swipe 512 420 512 220 400; sleep 1
  done
  echo "No está en pantalla: $1"; return 1
}
(toca 'Elegir el'; toca 'Derecha, medio'; adb exec-out screencap -p > $V/android-iconos.png; adb shell input keyevent 4) || true
adb shell input keyevent 4; sleep 1
# radares: prender, pasar a otra app y acercarse a uno por el sur, a 80 km/h
adb shell am start -W -n ar.launcherauto/.Principal; sleep 3
adb shell input tap $(sed -n 4p /tmp/toques); sleep 6
adb shell am broadcast -a com.nwd.android.ACTION_STATUSBAR_STRING --es extra_string 31℃; sleep 2
adb exec-out screencap -p > $V/android-radares.png
adb shell input keyevent 3; sleep 2
for i in $(seq 0 40); do
  adb emu geo fix -61.977694 "$(python3 -c "print(-33.712083 + (-700 + $i * 22) / 111195)")" 90 8 43 > /dev/null
  sleep 1
done
adb logcat -d -s Radares > $V/radares.txt; cat $V/radares.txt
[ $(grep -c "aviso: " $V/radares.txt) -ge 4 ]
adb logcat -d -s Indicaciones | tee $V/voces.txt
grep -q "radar: radar_500 maxima_60 baja" $V/voces.txt; for m in 300 150 50; do grep -q "radar: faltan_$m" $V/voces.txt; done; [ $(grep -c "pip pip pip" $V/voces.txt) = 1 ]; ! grep -q "No sonó" $V/voces.txt
grep -q "pregunta: .*notificación" $V/radares.txt; adb shell dumpsys notification --noredact | grep -m1 "Sigue ahí"
grep -q "alarma: pasado" $V/radares.txt; grep -q "alarma: fin" $V/radares.txt
adb shell dumpsys activity services ar.launcherauto | grep -m1 "isForeground=true"
# otra vez el mismo radar, con el launcher a la vista: cartel, "ya no está" y no avisa más
adb shell am start -W -n ar.launcherauto/.Principal; sleep 2
for i in $(seq 10 40); do
  adb emu geo fix -61.977694 "$(python3 -c "print(-33.712083 + (-700 + $i * 22) / 111195)")" 90 8 43 > /dev/null
  sleep 1
done
sleep 1; adb exec-out screencap -p > $V/android-sigue.png
toca 'Ya no est'; adb exec-out screencap -p > $V/android-sacado.png; sleep 7
adb logcat -d -s Radares | tail -6 | tee $V/respuesta.txt; grep -q "respuesta: no está" $V/respuesta.txt; grep -q "radares cargados" $V/respuesta.txt
adb logcat -d -s Indicaciones | grep "No sonó" && exit 1
# al volver al frente y pasar a la versión sin mapa, tiene que usar el que ya guardó
adb install -r $A/launcher-estereo-sin-mapa.apk
adb shell am start -W -n ar.launcherauto/.Principal; sleep 6
adb exec-out screencap -p > $V/android-sin-mapa.png
adb shell uiautomator dump /sdcard/u.xml > /dev/null || true; ! adb shell cat /sdcard/u.xml | grep -q "Falta el mapa"
adb shell input tap $(sed -n 1p /tmp/toques); sleep 2
toca 'Buscar act'; sleep 6; adb exec-out screencap -p > $V/android-actualizar.png
adb shell input keyevent 4; sleep 1
# los radares del teléfono: un servidor de mentira en el mismo equipo
adb reverse tcp:47321 tcp:47321
(cd /tmp && mkdir -p srv && echo '{"version":1,"radares":[{"id":"x1","lat":-33.70,"lon":-61.97,"tipo":"radar","limite":40,"rumbo":10}],"desactivados":["osm32382607"]}' > srv/radares.json && echo ok > srv/avisar && echo ok > srv/respuesta && cd srv && timeout 900 python3 -m http.server 47321 > /tmp/srv.log 2>&1) &
adb shell am force-stop ar.launcherauto; adb shell am start -W -n ar.launcherauto/.Principal; sleep 9
adb logcat -d -s Radares | grep -q "llegaron los del teléfono"
sleep 3; grep "GET /respuesta" /tmp/srv.log # y le cuenta al teléfono lo que se contestó
# con los avisos apagados no hay que pedirle nada al teléfono (lo dejaría callado): ni al abrir, ni desde el menú, ni en un viaje
adb shell input tap $(sed -n 4p /tmp/toques); sleep 3
grep "GET /avisar" /tmp/srv.log # al apagarlos, le devuelve la voz al teléfono
pedidos() { grep -c "GET /radares.json" /tmp/srv.log || true; }
ANTES=$(pedidos); [ "$ANTES" -ge 1 ]
adb shell am force-stop ar.launcherauto; adb shell am start -W -n ar.launcherauto/.Principal; sleep 9
adb shell input tap $(sed -n 1p /tmp/toques); sleep 2
toca 'Radares del tel'; sleep 3
adb exec-out screencap -p > $V/android-del-telefono.png
adb shell uiautomator dump /sdcard/u.xml > /dev/null || true; adb shell cat /sdcard/u.xml | grep -q "sigue avisando"
adb shell input keyevent 4; sleep 1
# un viaje, simulado
adb shell input tap $(sed -n 5p /tmp/toques); sleep 3
sleep 5
# guardar dónde está el auto como Casa
adb emu geo fix -61.9777 -33.7121 90 8 0 > /dev/null; sleep 1
toca 'Guardar donde'; adb exec-out screencap -p > $V/android-guardar.png
toca 'Casa'; sleep 1; adb exec-out screencap -p > $V/android-guardados.png
adb shell uiautomator dump /sdcard/u.xml > /dev/null; adb shell cat /sdcard/u.xml | grep -q 'text="Casa&#10;A '
# lejos de ahí, volver a Casa desde los guardados
for i in 1 2 3 4; do adb emu geo fix -61.9650 -33.7300 90 8 0 > /dev/null; sleep 1; done
toca 'Casa&'; sleep 6; adb exec-out screencap -p > $V/android-a-casa.png
adb shell uiautomator dump /sdcard/u.xml > /dev/null; adb shell cat /sdcard/u.xml | grep -qi 'text="empezar"'
toca '[Cc](?:ancelar|ANCELAR)"'; sleep 1
adb shell input tap $(sed -n 5p /tmp/toques); sleep 3
adb shell input tap 512 100; sleep 1; adb shell input text rosario; sleep 8
adb exec-out screencap -p > $V/android-destinos.png
adb logcat -d -s Destino
toca 'Rosario&'; sleep 2; adb shell dumpsys audio | grep -m3 -i 'ar.launcherauto.*GAIN' || true; sleep 6
adb exec-out screencap -p > $V/android-camino.png
toca '[Ss](?:imular|IMULAR)"'; sleep 25
adb exec-out screencap -p > $V/android-viaje.png
# tocar la indicación muestra la próxima maniobra y vuelve sola
adb shell input tap 800 505; sleep 3; adb exec-out screencap -p > $V/android-maniobra.png; sleep 9; adb exec-out screencap -p > $V/android-maniobra-fin.png
adb logcat -d -s Destino Indicaciones | tee $V/viaje.txt
grep -q "asfalto [0-9]* m, tierra" $V/viaje.txt; grep -q "Indicaciones: camino_" $V/viaje.txt; grep -q "empezamos" $V/viaje.txt; ! grep -q "No sonó" $V/viaje.txt
adb shell dumpsys activity services ar.launcherauto | grep -m1 "isForeground=true"
echo "pedidos con avisos prendidos: $ANTES, después de apagarlos: $(pedidos)"; [ "$(pedidos)" -eq "$ANTES" ]
adb shell input tap $(sed -n 4p /tmp/toques); sleep 8
adb emu geo fix -61.9777 -33.7121 90 8 5 > /dev/null; sleep 5
echo "al volver a prenderlos: $(pedidos)"; [ "$(pedidos)" -gt "$ANTES" ]
# GPS: con otra app adelante y los avisos apagados, el auto no lo suelta
adb shell input tap $(sed -n 1p /tmp/toques); sleep 2; toca 'GPS y sat'; sleep 2
adb exec-out screencap -p > $V/android-satelites.png; adb shell input keyevent 4; sleep 1
adb shell input tap $(sed -n 4p /tmp/toques); sleep 2
adb shell am start -a android.settings.SETTINGS > /dev/null; sleep 5
adb shell dumpsys activity services ar.launcherauto | grep -m1 "isForeground=true"
adb shell dumpsys location | grep -m3 "ar.launcherauto"
adb shell am start -W -n ar.launcherauto/.Principal; sleep 3
adb shell input tap $(sed -n 4p /tmp/toques); sleep 2
adb logcat -d -s Antena | tee $V/antena.txt; grep -q "señal a los" $V/antena.txt
# desinstalar una app dejándola apretada en "Todas"
curl -fsSL --retry 5 --retry-all-errors -o /tmp/otra.apk https://github.com/$GITHUB_REPOSITORY/releases/download/radares-v0.1.9/radares.apk
adb install /tmp/otra.apk
adb shell input tap $(sed -n 2p /tmp/toques); sleep 4
LARGO=1 toca 'Radares"'; adb exec-out screencap -p > $V/android-app-opciones.png
toca 'Desinstalar"'; sleep 2; adb exec-out screencap -p > $V/android-app-desinstalar.png
toca '(?:OK|Ok|Aceptar)"'; sleep 4
adb exec-out screencap -p > $V/android-app-despues.png
if adb shell pm list packages | grep -q "ar.launcherauto.radares"; then echo "no se desinstaló"; exit 1; fi
adb shell uiautomator dump /sdcard/u.xml > /dev/null; adb shell cat /sdcard/u.xml | grep -q "Todas las apps"
if adb shell cat /sdcard/u.xml | grep -q 'text="Radares"'; then echo "la lista no se actualizó"; exit 1; fi
LARGO=1 toca 'Settings"'; adb exec-out screencap -p > $V/android-app-sistema.png
adb shell cat /sdcard/u.xml > /dev/null; adb shell input keyevent 4; sleep 1; adb shell input keyevent 4; sleep 1
# el último tema: la app de música se cierra del todo, el launcher lo recuerda, y con play la despierta
adb install musicaprueba/build/outputs/apk/debug/musicaprueba-debug.apk
adb shell am start-foreground-service -n ar.musicaprueba/.Toca; sleep 5
adb exec-out screencap -p > $V/android-musica-suena.png
adb shell am force-stop ar.musicaprueba; sleep 3
adb shell am force-stop ar.launcherauto; adb shell am start -W -n ar.launcherauto/.Principal; sleep 7
adb exec-out screencap -p > $V/android-musica-recordada.png
adb shell input tap 152 553; sleep 6
adb exec-out screencap -p > $V/android-musica-sigue.png
adb logcat -d -s Musica
adb shell dumpsys media_session | grep -A12 "ar.musicaprueba" | grep -q "state=3"
# pedir el destino por voz, con un micrófono de mentira: va directo a Casa y arranca solo
timeout 20 adb shell am start -n ar.musicaprueba/.Dicta --es frase "'llevame a casa'" > /dev/null; sleep 1
adb shell am start -W -n ar.launcherauto/.Principal; sleep 3
for i in 1 2 3 4; do adb emu geo fix -61.9650 -33.7300 90 8 5 > /dev/null; sleep 1; done
F=$(sed -n 5p /tmp/toques); adb shell input swipe $F $F 1000; sleep 4
adb exec-out screencap -p > $V/android-voz.png; sleep 9
adb exec-out screencap -p > $V/android-voz-va.png
adb logcat -d -s Destino Indicaciones | sed -n "/dicho: .casa/,\$p" | tee $V/voz.txt; grep -q "dicho: .casa" $V/voz.txt; grep -q "empezamos" $V/voz.txt
adb shell input tap $F; sleep 2; toca 'Terminar el rec'; sleep 1
adb shell input tap $F; sleep 3; adb exec-out screencap -p > $V/android-microfono.png; adb shell input keyevent 4; sleep 1
# a Rosario por la ruta 33: ofrece cargar, lleva a la estación y después pregunta si seguimos
adb shell input tap $F; sleep 3; adb shell input tap 512 100; sleep 1; adb shell input text rosario; sleep 8
toca 'Rosario&'; sleep 9; toca '(?:Empezar|EMPEZAR)"'; sleep 1; adb exec-out screencap -p > $V/android-estacion.png
toca '(?:Sí, ver cuáles|SÍ, VER CUÁLES)"'; sleep 1; adb exec-out screencap -p > $V/android-estaciones.png
toca '[^"]*a [0-9,]+ (?:k?m|metros)"'; sleep 6
adb logcat -d -s Destino | grep -a "estaci\|parada" | tail -4 | tee $V/estacion.txt; L=$(grep -ao "parada en [-0-9. ]*" $V/estacion.txt | cut -d' ' -f3,4); test -n "$L"
adb exec-out screencap -p > $V/android-parada.png
for i in 1 2 3 4; do adb emu geo fix $L 90 8 9 > /dev/null; sleep 1; done; sleep 3
adb exec-out screencap -p > $V/android-seguimos.png
toca '(?:Seguir|SEGUIR)"'; sleep 7; adb exec-out screencap -p > $V/android-seguimos-va.png
adb shell input tap $F; sleep 2; toca 'Terminar el rec'; sleep 1
for i in 1 2 3; do adb emu geo fix -61.9650 -33.7300 90 8 5 > /dev/null; sleep 1; done
# un destino con mucha tierra en el medio: tiene que preguntar si la evita
adb shell input tap $F; sleep 3; adb shell input tap 512 100; sleep 1; adb shell input text cafferata; sleep 8
toca 'Cafferata&'; sleep 9; adb exec-out screencap -p > $V/android-tierra.png
toca '(?:Evitar tierra|EVITAR TIERRA)"'; sleep 3; adb exec-out screencap -p > $V/android-sin-tierra.png
adb shell uiautomator dump /sdcard/u.xml > /dev/null; adb shell cat /sdcard/u.xml | grep -q "Todo por asfalto"
toca '[Cc](?:ancelar|ANCELAR)"'; sleep 1
# recorridos, y los avisos con sus opciones
adb shell input tap $(sed -n 1p /tmp/toques); sleep 2; toca 'Recorridos"'; sleep 6
adb exec-out screencap -p > $V/android-recorridos.png
adb shell uiautomator dump /sdcard/u.xml > /dev/null; adb shell cat /sdcard/u.xml | grep -q "km/h"
adb shell input keyevent 4; sleep 1
adb shell input tap $(sed -n 1p /tmp/toques); sleep 2; toca 'Avisos de radares'; adb exec-out screencap -p > $V/android-avisos.png
toca 'Volumen de la voz'; toca 'Muy fuerte'; sleep 2; adb shell dumpsys audio | grep -m3 -i "ar.launcherauto.*GAIN" || true; sleep 4
adb shell input keyevent 4; sleep 1
adb logcat -d -s Indicaciones | tail -2; ! adb logcat -d -s Indicaciones | grep "No sonó"
adb shell am force-stop ar.musicaprueba; adb uninstall ar.musicaprueba
# estilos: elegir algunos desde el menú, con el viaje andando, y medir la fluidez de cada uno
estilo() {
  adb shell input tap $(sed -n 1p /tmp/toques); sleep 2
  toca 'Estilo: '; sleep 2
  [ "$2" = lista ] && adb exec-out screencap -p > $V/android-estilos.png
  toca "$1\""; sleep 3
  adb shell dumpsys gfxinfo ar.launcherauto reset > /dev/null; sleep 6
  adb exec-out screencap -p > "$V/android-estilo-$3.png"
  echo "$1: $(adb shell dumpsys gfxinfo ar.launcherauto | grep -E '50th percentile|90th percentile' | tr -s ' \r\n' ' ')" | tee -a $V/fluidez.txt
}
estilo 'Panorámico' lista panoramico
estilo 'Noche' no noche
estilo 'Gran turismo' no gt
estilo 'Cuero acolchado' no cuero
adb shell input tap $(sed -n 1p /tmp/toques); sleep 2
toca 'Color de fondo'; sleep 2; adb exec-out screencap -p > $V/android-fondos.png
toca 'Azul y plata"'; sleep 3; adb exec-out screencap -p > $V/android-cuero-azul.png
adb shell input tap $(sed -n 1p /tmp/toques); sleep 2
toca 'Color de los detalles'; sleep 2; adb shell input keyevent 4; sleep 1
adb shell am force-stop ar.launcherauto; adb shell am start -W -n ar.launcherauto/.Principal; sleep 7
adb exec-out screencap -p > $V/android-recordado.png
! adb logcat -d -s Estilo Letra | grep -E " W | E "
estilo 'Aluminio' no aluminio
adb logcat -d > /tmp/log.txt
grep -E "AndroidRuntime|FATAL" /tmp/log.txt | tee $V/errores.txt || true
adb shell pidof ar.launcherauto
! grep -q "Process: ar.launcherauto" /tmp/log.txt
