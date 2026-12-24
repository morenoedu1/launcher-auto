"""Graba las indicaciones con Piper (voz argentina). Uso: voces.py modelo.onnx carpeta"""
import subprocess
import sys
import wave

from piper import PiperVoice

ACCIONES = {
    "derecha": "doblá a la derecha.", "izquierda": "doblá a la izquierda.",
    "mantener_derecha": "mantenete a la derecha.", "mantener_izquierda": "mantenete a la izquierda.",
    "vuelta_u": "pegá la vuelta en u.", "destino": "vas a llegar a destino.",
}
FRASES = {
    "empezamos": "Empezamos el recorrido.", "llegaste": "Llegaste a destino.", "recalculando": "Buscando otro camino.", "y_despues": "y después,",
    "en_1000": "En un kilómetro,", "en_500": "En quinientos metros,", "en_300": "En trescientos metros,", "en_200": "En doscientos metros,", "en_100": "En cien metros,",
    **ACCIONES,
    **{f"rotonda_{i + 1}": f"en la rotonda, tomá la {n} salida." for i, n in enumerate(("primera", "segunda", "tercera", "cuarta", "quinta", "sexta"))},
}

if __name__ == "__main__":
    voz = PiperVoice.load(sys.argv[1])
    for n, t in FRASES.items():
        with wave.open("/tmp/f.wav", "wb") as w:
            voz.synthesize_wav(t, w)
        corte = "silenceremove=start_periods=1:start_threshold=-45dB"
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", "/tmp/f.wav", "-af", f"{corte},areverse,{corte},areverse,adelay=30,loudnorm=I=-15:TP=-1.5:LRA=7",
                        "-ar", "24000", "-ac", "1", "-c:a", "libvorbis", "-q:a", "3", f"{sys.argv[2]}/{n}.ogg"], check=True)
