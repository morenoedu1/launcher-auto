"""Escribe el centro del texto buscado en una pantalla de uiautomator. Uso: toca.py pantalla.xml expresión"""
import re
import sys

m = re.search(r'text="' + sys.argv[2] + r'[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)', open(sys.argv[1]).read())
if m:
    a = list(map(int, m.groups()))
    print((a[0] + a[2]) // 2, (a[1] + a[3]) // 2)
