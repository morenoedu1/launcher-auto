"""Lo que el mapa no trae: peajes, más caminos de tierra y los que no dicen de qué son.

Uso: python armar_superficie.py caminos.osm.pbf salida.bin

Va aparte del mapa para no tener que bajarlo de nuevo. Formato (big-endian): 'LSU1', cantidad de peajes y sus
x, y en i32; después dos filtros de Bloom (tierra, sin datos), cada uno con su largo en bytes y los bytes. La clave es
cada tramo entre dos puntos seguidos de una calle.
"""
import struct
import sys

import numpy as np

UNI = 200000
VUELTAS, BITS = 11, 18  # se confunde en uno de cada seis mil
YA = {"unpaved", "dirt", "ground", "earth", "gravel", "fine_gravel", "sand", "grass", "mud", "compacted", "pebblestone"}  # los que ya marca el mapa
TIERRA = YA | {"clay", "soil", "rock", "stone", "tierra", "ripio", "dirt/sand", "salt", "woodchips"}
DUDOSAS = {"secondary", "tertiary", "unclassified", "residential", "road", "living_street"}
AUTOS = DUDOSAS | {"motorway", "trunk", "primary", "motorway_link", "trunk_link", "primary_link", "secondary_link", "tertiary_link"}
CASA = 2000  # 0,01 grados


def mezclar(a):
    """Igual que en Superficie.java. a: n x 4 (x, y, x, y)."""
    a = a.astype(np.uint64)
    p, q = a[:, 0] << np.uint64(26) | a[:, 1], a[:, 2] << np.uint64(26) | a[:, 3]
    h = np.minimum(p, q) * np.uint64(0x9E3779B97F4A7C15) ^ np.maximum(p, q) * np.uint64(0xC2B2AE3D27D4EB4F)
    h = (h ^ h >> np.uint64(30)) * np.uint64(0xBF58476D1CE4E5B9)
    h = (h ^ h >> np.uint64(27)) * np.uint64(0x94D049BB133111EB)
    return h ^ h >> np.uint64(31)


def filtro(tramos):
    n = max(1024, len(tramos) * BITS // 8 + 1)
    b = np.zeros(n * 8, np.uint8)
    if len(tramos):
        h = mezclar(np.asarray(tramos, np.int64))
        u, v = h & np.uint64(0xFFFFFFFF), h >> np.uint64(32) | np.uint64(1)
        for i in range(VUELTAS):
            b[(u + np.uint64(i) * v & np.uint64(0xFFFFFFFF)) % np.uint64(n * 8)] = 1
    return struct.pack(">I", n) + np.packbits(b, bitorder="little").tobytes()


def escribir(salida, peajes, tierra, dudosos):
    with open(salida, "wb") as f:
        f.write(b"LSU1" + struct.pack(">I", len(peajes)) + b"".join(struct.pack(">2i", *p) for p in peajes))
        f.write(filtro(tierra))
        f.write(filtro(dudosos))


def superficie(t):
    """'t' tierra que el mapa no marca, 'y' tierra que ya marca, 'd' no se sabe, '' asfalto."""
    s = (t.get("surface") or "").strip().lower()
    if s in YA:
        return "y"
    if any(q.strip() in TIERRA for q in s.split(";")):
        return "t"
    if s:
        return ""
    if t.get("tracktype") in ("grade2", "grade3", "grade4", "grade5"):
        return "t"
    if t.get("highway") not in DUDOSAS or t.get("lit") == "yes" or t.get("sidewalk") not in (None, "no", "none"):
        return ""
    v = "".join(c for c in (t.get("maxspeed") or "") if c.isdigit())
    return "" if v and int(v) >= 90 else "d"


def principal(entrada, salida):
    import osmium

    peajes, tierra, dudosos, barrio, km = [], [], [], {}, {}

    class Lector(osmium.SimpleHandler):
        def node(self, n):
            if n.tags.get("barrier") == "toll_booth" or n.tags.get("highway") in ("toll_gantry", "toll_booth"):
                peajes.append((round((n.location.lon + 180) * UNI), round((n.location.lat + 90) * UNI)))

        def way(self, w):
            h = w.tags.get("highway")
            if h not in AUTOS:
                return
            p = [(round((n.lon + 180) * UNI), round((n.lat + 90) * UNI)) for n in w.nodes if n.location.valid()]
            if h in ("residential", "living_street"):
                for c in {(x // CASA, y // CASA) for x, y in p}:
                    barrio[c] = barrio.get(c, 0) + 1
            q = superficie(w.tags)
            l = sum(np.hypot((a[0] - b[0]) * .46, (a[1] - b[1]) * .556) for a, b in zip(p, p[1:])) / 1000
            km[h, q] = km.get((h, q), 0) + l
            if q in ("t", "d"):
                (tierra if q == "t" else dudosos).extend((*a, *b) for a, b in zip(p, p[1:]) if a != b)

    Lector().apply_file(entrada, locations=True, idx="flex_mem")
    # en las ciudades no hace falta avisar que falta el dato
    antes = len(dudosos)
    dudosos = [t for t in dudosos if barrio.get((t[0] // CASA, t[1] // CASA), 0) < 8]
    escribir(salida, peajes, tierra, dudosos)
    for (h, q), l in sorted(km.items()):
        print(f"{h:16} {dict(t='tierra (nueva)', y='tierra (ya marcada)', d='sin datos').get(q, 'asfalto'):20} {l:9.0f} km")
    print(f"{len(peajes)} cabinas de peaje, {len(tierra)} tramos más de tierra, {len(dudosos)} sin datos fuera de las ciudades (de {antes})")
    if len(peajes) < 50 or len(dudosos) < 1000:
        sys.exit("Faltan datos: algo falló al leer el mapa")


if __name__ == "__main__":
    principal(*sys.argv[1:3])
