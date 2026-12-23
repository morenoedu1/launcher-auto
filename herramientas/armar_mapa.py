"""Convierte calles de OpenStreetMap en el archivo compacto que lee la app.

Uso: python armar_mapa.py calles.osm.pbf salida.bin

Formato (big-endian): 'LAM1', cantidad, claves[u32], posiciones[u32], largos[u32]
y después cada cuadro comprimido con zlib. Unidad de coordenadas: 1/200000 de grado.
"""
import struct
import sys
import zlib

UNI = 200000
LADO = 4000  # 0,02 grados
COLS = 18000
CLASES = {}
for i, g in enumerate([
    ("motorway", "trunk"), ("primary",), ("secondary",), ("tertiary",),
    ("residential", "unclassified", "living_street", "road", "pedestrian"),
    ("motorway_link", "trunk_link", "primary_link", "secondary_link", "tertiary_link"),
    ("service",), ("track",),
]):
    for n in g:
        CLASES[n] = i


def unidades(lon, lat):
    return round((lon + 180) * UNI), round((lat + 90) * UNI)


def varint(n, o):
    while n > 127:
        o.append(n & 127 | 128)
        n >>= 7
    o.append(n)


def zz(n, o):
    varint(n * 2 if n >= 0 else -n * 2 - 1, o)


class Mapa:
    def __init__(self):
        self.cuadros = {}

    def calle(self, clase, nombre, mano, pts):
        """Reparte una calle entre los cuadros que toca, en tramos contiguos."""
        p = [pts[0]] if pts else []
        for q in pts[1:]:
            if q != p[-1]:
                p.append(q)
        abiertos = {}
        for i in range(len(p) - 1):
            (ax, ay), (bx, by) = p[i], p[i + 1]
            toca = {
                y * COLS + x
                for x in range(min(ax, bx) // LADO, max(ax, bx) // LADO + 1)
                for y in range(min(ay, by) // LADO, max(ay, by) // LADO + 1)
            }
            for k in [k for k in abiertos if k not in toca]:
                self._guardar(k, clase, nombre, mano, p[abiertos.pop(k):i + 1])
            for k in toca:
                abiertos.setdefault(k, i)
        for k, d in abiertos.items():
            self._guardar(k, clase, nombre, mano, p[d:])

    def _guardar(self, k, clase, nombre, mano, pts):
        nombres, datos = self.cuadros.setdefault(k, ({}, []))
        n = nombres.setdefault(nombre, len(nombres) + 1) if nombre else 0
        o = bytearray()
        o.append(clase | (8 if mano else 0))
        varint(n, o)
        varint(len(pts), o)
        x, y = k % COLS * LADO, k // COLS * LADO
        for a, b in pts:
            zz(a - x, o)
            zz(b - y, o)
            x, y = a, b
        datos.append(bytes(o))

    def escribir(self, ruta):
        claves = sorted(self.cuadros)
        pos, largos, cuerpo = [], [], bytearray()
        base = 8 + 12 * len(claves)
        for k in claves:
            nombres, datos = self.cuadros[k]
            o = bytearray()
            varint(len(nombres), o)
            for n in nombres:
                b = n.encode()
                varint(len(b), o)
                o += b
            varint(len(datos), o)
            for d in datos:
                o += d
            z = zlib.compress(bytes(o), 9)
            pos.append(base + len(cuerpo))
            largos.append(len(z))
            cuerpo += z
        with open(ruta, "wb") as f:
            f.write(b"LAM1" + struct.pack(">I", len(claves)))
            for v in (claves, pos, largos):
                f.write(struct.pack(f">{len(v)}I", *v))
            f.write(cuerpo)
        return len(claves)


def principal(entrada, salida):
    import osmium

    m = Mapa()

    class Lector(osmium.SimpleHandler):
        n = 0

        def way(self, w):
            t = w.tags
            clase = CLASES.get(t.get("highway"))
            if clase is None or t.get("area") == "yes":
                return
            if clase == 6 and t.get("service") in ("driveway", "parking_aisle"):
                return
            nombre = t.get("name") or t.get("ref") or ""
            if clase <= 1 and t.get("ref"):
                nombre = t.get("name") or "Ruta " + t.get("ref")
            for largo, corto in (("Avenida ", "Av. "), ("Boulevard ", "Bv. "), ("Bulevar ", "Bv. "), ("Intendente ", "Int. "), ("Presidente ", "Pte. "), ("General ", "Gral. ")):
                nombre = nombre.replace(largo, corto)
            pts = [unidades(n.lon, n.lat) for n in w.nodes if n.location.valid()]
            if len(pts) > 1:
                m.calle(clase, nombre, t.get("oneway") == "yes", pts)
                self.n += 1

    l = Lector()
    l.apply_file(entrada, locations=True, idx="flex_mem")
    c = m.escribir(salida)
    print(f"{l.n} calles en {c} cuadros")
    if l.n < 100000:
        sys.exit("Muy pocas calles: algo falló al leer el mapa")


if __name__ == "__main__":
    principal(*sys.argv[1:3])
