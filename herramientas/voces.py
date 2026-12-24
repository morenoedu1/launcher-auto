"""Graba las indicaciones con Piper (voz argentina). Uso: voces.py modelo.onnx carpeta

De cada frase hace varias tomas, las escucha con Whisper y se queda con la que mejor se entiende."""
import difflib
import re
import subprocess
import sys
import unicodedata
import wave

import whisper
from piper import PiperVoice, SynthesisConfig

# varias maneras de decirlo: gana la que mejor sale
FRASES = {
    "empezamos": ["Empezamos el viaje.", "Listo, empezamos."],
    "llegaste": ["Llegaste a destino.", "Llegamos a destino."],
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
}
NUMEROS = {"1000": "mil", "500": "quinientos", "300": "trescientos", "200": "doscientos", "100": "cien", "1": "un"}
CORTE = "silenceremove=start_periods=1:start_threshold=-50dB"


def llano(s):
    s = unicodedata.normalize("NFD", s.lower())
    s = re.sub(r"[^a-z0-9 ]", "", "".join(c for c in s if not unicodedata.combining(c)))
    return " ".join(NUMEROS.get(p, p) for p in s.split())


if __name__ == "__main__":
    voz = PiperVoice.load(sys.argv[1])
    oido = whisper.load_model("small")
    for n, textos in FRASES.items():
        mejor = -1
        for toma in range(12):
            t = textos[toma % len(textos)]
            with wave.open("/tmp/f.wav", "wb") as w:
                voz.synthesize_wav(t, w, syn_config=SynthesisConfig(length_scale=1.05 + .05 * (toma % 4), noise_scale=.3 + .1 * (toma % 5), noise_w_scale=.5))
            subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", "/tmp/f.wav", "-af", f"{CORTE},areverse,{CORTE},areverse,adelay=30,loudnorm=I=-15:TP=-1.5:LRA=7",
                            "-ar", "24000", "-ac", "1", "-c:a", "libvorbis", "-q:a", "3", "/tmp/f.ogg"], check=True)
            oyo = oido.transcribe("/tmp/f.ogg", language="es", fp16=False)["text"]
            p = difflib.SequenceMatcher(None, llano(t), llano(oyo)).ratio()
            if p > mejor:
                mejor, que = p, f"{t} -> {oyo.strip()}"
                subprocess.run(["cp", "/tmp/f.ogg", f"{sys.argv[2]}/{n}.ogg"], check=True)
            if mejor > .97 and toma >= 3:
                break
        print("VOZ", n, round(mejor, 2), que, flush=True)
