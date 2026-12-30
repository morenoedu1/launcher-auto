"""Hace las campanitas de los avisos. Uso: campanas.py carpeta"""
import sys
import wave

import numpy as np

HZ = 44100


def toque(nota, fuerza=1., largo=1.1, caida=.34):
    """Un golpe suave: entra en 25 milésimas en vez de arrancar de golpe, y se apaga solo."""
    t = np.arange(int(HZ * largo)) / HZ
    s = np.zeros_like(t)
    for multiplo, volumen, dura in ((1, 1, 1), (1.003, .35, 1), (2, .3, .6), (3.01, .1, .35), (4.17, .035, .2)):
        s += volumen * np.sin(2 * np.pi * nota * multiplo * t) * np.exp(-t / (caida * dura))
    entra = np.clip(t / .025, 0, 1)
    sale = np.clip((largo - t) / .08, 0, 1)
    return fuerza * s * (.5 - .5 * np.cos(np.pi * entra)) * sale


def sumar(golpes):
    s = np.zeros(max(int(a * HZ) + len(g) for a, g in golpes))
    for a, g in golpes:
        i = int(a * HZ)
        s[i:i + len(g)] += g
    return s


def guardar(archivo, s, pico=.8):
    with wave.open(archivo, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(HZ)
        w.writeframes((s / np.abs(s).max() * pico * 32767).astype("<i2").tobytes())


if __name__ == "__main__":
    MI, SOL, DO = 659.26, 783.99, 1046.5
    aca = sys.argv[1]
    guardar(aca + "/campana1.wav", sumar([(0, toque(SOL, .7, .9, .26)), (.17, toque(DO, 1, .9, .3))]))
    guardar(aca + "/campana2.wav", sumar([(k * .55 + a, toque(n, f, .9, .26)) for k in range(2) for a, n, f in ((0, SOL, .7), (.17, DO, 1))]))
    guardar(aca + "/campana3.wav", sumar([(k * .55 + a, toque(n, f, .9, .26)) for k in range(3) for a, n, f in ((0, SOL, .7), (.17, DO, 1))]))
    guardar(aca + "/campana_pasado.wav", toque(DO, 1, .8, .22))
    guardar(aca + "/pip.wav", sumar([(k * .2, toque(DO * 1.335, 1, .17, .12)) for k in range(3)]), .95)
