"""Graba las indicaciones con Piper (voz argentina). Uso: voces.py modelo.onnx carpeta

Sólo graba las que faltan: para cambiar una que ya está, hay que darle otro nombre.
De cada frase hace varias tomas, las escucha con Whisper y se queda con la que mejor se entiende."""
import difflib
import os
import re
import subprocess
import sys
import unicodedata
import wave

import whisper
from piper import PiperVoice, SynthesisConfig

CENTENAS = {100: "ciento", 200: "doscientos", 300: "trescientos", 400: "cuatrocientos", 500: "quinientos"}
DECENAS = {0: "", 10: "diez", 20: "veinte", 30: "treinta", 40: "cuarenta", 50: "cincuenta", 60: "sesenta", 70: "setenta", 80: "ochenta", 90: "noventa"}


def letras(n):
    if n in (1, 100, 1000):
        return {1: "un", 100: "cien", 1000: "mil"}[n]
    return f"{CENTENAS.get(n // 100 * 100, '')} {DECENAS[n % 100]}".strip()


# varias maneras de decirlo: gana la que mejor sale
FRASES = {
    "empezamos": ["Empezamos el viaje.", "Listo, empezamos."],
    "llegaste": ["Ya llegaste a destino.", "Llegamos a destino.", "Estás en tu destino."],
    "recalculando": ["Buscando otro camino."],
    "y_despues": ["Y después,"],
    "en_1000": ["En un kilómetro,"],
    "en_500": ["En quinientos metros,"],
    "en_300": ["En trescientos metros,"],
    "en_200": ["En doscientos metros,"],
    "en_100": ["En cien metros,"],
    "derecha": ["Doblá a la derecha."],
    "izquierda": ["Doblá a la izquierda."],
    "mantener_derecha": ["Mantenete a la derecha."],
    "mantener_izquierda": ["Mantenete a la izquierda."],
    "vuelta_u": ["Pegá la vuelta.", "Volvé para atrás.", "Da la vuelta."],
    "destino": ["Está tu destino.", "Llegás a destino.", "Llegamos a destino."],
    **{f"rotonda_{i + 1}": [f"En la rotonda, tomá la {n} salida.", f"Tomá la {n} salida de la rotonda.", f"Rotonda, {n} salida."]
       for i, n in enumerate(("primera", "segunda", "tercera", "cuarta", "quinta", "sexta"))},
    # cómo es el camino, antes de salir
    "camino_asfalto": ["El camino es todo de asfalto.", "Es todo asfalto."],
    "camino_tierra": ["Atención, el camino tiene partes de tierra.", "Atención, hay partes de tierra en el camino."],
    "camino_dudoso": ["Atención, puede haber partes de tierra.", "Puede haber partes de tierra en el camino."],
    "camino_peajes": ["Hay peajes en el camino.", "También hay peajes."],
    "camino_radares": ["Hay radares en el camino.", "También hay radares en el camino.", "Y también hay radares."],
    "buscar_estacion": ["¿Querés buscar una estación de servicio en el camino?", "¿Buscamos una estación de servicio en el camino?"],
    "evitar_tierra": ["¿Querés evitar los caminos de tierra?", "¿Evitamos los caminos de tierra?"],
    "sigue_radar": ["¿El radar sigue ahí?", "¿Sigue ahí el radar?", "¿Todavía está el radar?"],
    "sigue_camara": ["¿Sigue ahí la cámara?", "¿La cámara sigue ahí?"],
    # avisos de radares
    "prendidos": ["Avisos de radares prendidos.", "Avisos de radar prendidos.", "Radares prendidos."],
    "baja": ["Bajá la velocidad."],
    **{f"radar_{n}": [f"Control de radar a {letras(n)} metros.", f"Aviso de radar, a {letras(n)} metros.", f"Hay un radar a {letras(n)} metros.", f"Control de velocidad a {letras(n)} metros."] for n in range(50, 550, 50)},
    # cortas, para que entren justas: el primer aviso ya dijo que es un radar
    **{f"faltan_{n}": [f"A {letras(n)} metros.", f"Faltan {letras(n)} metros.", f"{letras(n).capitalize()} metros."] for n in range(50, 550, 50)},
    **{f"camara_{n}": [f"Cámara a {letras(n)} metros.", f"Hay una cámara a {letras(n)} metros."] for n in range(50, 550, 50)},
    **{f"maxima_{n}": [f"Máxima, {letras(n)}.", f"La máxima es {letras(n)}."] for n in range(20, 140, 10)},
}
NUMEROS = {str(n): letras(n) for n in [1, 1000, *range(10, 510, 10)]}
CORTE = "silenceremove=start_periods=1:start_threshold=-50dB"


def llano(s):
    s = unicodedata.normalize("NFD", s.lower())
    s = re.sub(r"[^a-z0-9 ]", "", "".join(c for c in s if not unicodedata.combining(c)))
    return " ".join(NUMEROS.get(p, p) for p in s.split())


if __name__ == "__main__":
    voz = PiperVoice.load(sys.argv[1])
    oido = whisper.load_model("small")
    for n, textos in FRASES.items():
        if os.path.exists(f"{sys.argv[2]}/{n}.ogg"):
            continue
        mejor = -1
        for toma in range(24):
            t = textos[toma % len(textos)]
            with wave.open("/tmp/f.wav", "wb") as w:
                voz.synthesize_wav(t, w, syn_config=SynthesisConfig(length_scale=1.05 + .05 * (toma % 4), noise_scale=.3 + .1 * (toma % 5), noise_w_scale=.5))
            subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", "/tmp/f.wav", "-af", f"{CORTE},areverse,{CORTE},areverse,adelay=30,loudnorm=I=-15:TP=-1.5:LRA=7",
                            "-ar", "24000", "-ac", "1", "-c:a", "libvorbis", "-q:a", "3", "/tmp/f.ogg"], check=True)
            oyo = oido.transcribe("/tmp/f.ogg", language="es", fp16=False)["text"]
            p = difflib.SequenceMatcher(None, llano(t), llano(oyo)).ratio()
            # a esta voz le cuesta la erre del comienzo: si no se entiende "radar", esa toma no sirve
            if "radar" in t.lower() and "radar" not in llano(oyo).split():
                p -= .3
            if p > mejor:
                mejor, que = p, f"{t} -> {oyo.strip()}"
                subprocess.run(["cp", "/tmp/f.ogg", f"{sys.argv[2]}/{n}.ogg"], check=True)
            if mejor > .97 and toma >= 1:
                break
        print("VOZ", n, round(mejor, 2), que, flush=True)
