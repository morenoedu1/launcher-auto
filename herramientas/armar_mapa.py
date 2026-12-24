"""Convierte calles, edificios, plazas y agua de OpenStreetMap en el archivo compacto que lee la app.

Uso: python armar_mapa.py calles.osm.pbf salida.bin

El archivo es un paquete: 'LAP1' y cuatro pares (posición, largo) en u32: mapa fino, red de rutas
principales en cuadros grandes, giros prohibidos y lugares.

Cada mapa (big-endian): 'LAM3', lado del cuadro, cantidad, claves[u32], posiciones[u32], largos[u32]
y después cada cuadro comprimido con zlib. Unidad de coordenadas: 1/200000 de grado.
"""
import re
import struct
import sys
import zlib

UNI = 200000
LADO = 4000  # 0,02 grados
LADO_RUTAS = 20000
MANO, SIN_AUTO, ROTONDA, TIERRA = 8, 16, 32, 64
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


def recortar(p, x0, y0, x1, y1):
    """Recorta un polígono a un rectángulo (Sutherland-Hodgman)."""
    for eje, lim, signo in ((0, x0, 1), (0, x1, -1), (1, y0, 1), (1, y1, -1)):
        r = []
        for i, b in enumerate(p):
            a = p[i - 1]
            da, db = (a[eje] - lim) * signo, (b[eje] - lim) * signo
            if (da >= 0) != (db >= 0):
                t = da / (da - db)
                r.append((round(a[0] + t * (b[0] - a[0])), round(a[1] + t * (b[1] - a[1]))))
            if db >= 0:
                r.append(b)
        p = r
        if len(p) < 3:
            return []
    return p


def limpiar(p):
    """Saca puntos repetidos o casi alineados y deja el giro antihorario."""
    q = []
    for a in p:
        if not q or a != q[-1]:
            q.append(a)
    while len(q) > 1 and q[0] == q[-1]:
        q.pop()
    i = 0
    while len(q) > 3 and i < len(q):
        (ax, ay), (bx, by), (cx, cy) = q[i - 1], q[i], q[(i + 1) % len(q)]
        l = ((cx - ax) ** 2 + (cy - ay) ** 2) ** 0.5
        if abs((bx - ax) * (cy - ay) - (by - ay) * (cx - ax)) <= 0.7 * l:
            q.pop(i)
        else:
            i += 1
    area = sum(q[i - 1][0] * q[i][1] - q[i][0] * q[i - 1][1] for i in range(len(q)))
    if len(q) < 3 or area == 0:
        return []
    return q if area > 0 else q[::-1]


def varint(n, o):
    while n > 127:
        o.append(n & 127 | 128)
        n >>= 7
    o.append(n)


def zz(n, o):
    varint(n * 2 if n >= 0 else -n * 2 - 1, o)


class Mapa:
    def __init__(self, lado=LADO):
        self.lado = lado
        self.cols = 360 * UNI // lado
        self.cuadros = {}

    def calle(self, marca, nombre, pts):
        """Reparte una calle entre los cuadros que toca, en tramos contiguos."""
        p = [pts[0]] if pts else []
        for q in pts[1:]:
            if q != p[-1]:
                p.append(q)
        abiertos = {}
        for i in range(len(p) - 1):
            (ax, ay), (bx, by) = p[i], p[i + 1]
            toca = {
                y * self.cols + x
                for x in range(min(ax, bx) // self.lado, max(ax, bx) // self.lado + 1)
                for y in range(min(ay, by) // self.lado, max(ay, by) // self.lado + 1)
            }
            for k in [k for k in abiertos if k not in toca]:
                self._guardar(k, marca, nombre, p[abiertos.pop(k):i + 1])
            for k in toca:
                abiertos.setdefault(k, i)
        for k, d in abiertos.items():
            self._guardar(k, marca, nombre, p[d:])

    def area(self, tipo, altura, pts):
        """tipo: 0 edificio (con altura en metros), 1 verde, 2 agua."""
        p = limpiar(pts)
        if not p:
            return
        xs, ys = [a[0] for a in p], [a[1] for a in p]
        if tipo == 0:
            self._area((sum(ys) // len(p)) // self.lado * self.cols + (sum(xs) // len(p)) // self.lado, tipo, altura, p)
            return
        cx = range(min(xs) // self.lado, max(xs) // self.lado + 1)
        cy = range(min(ys) // self.lado, max(ys) // self.lado + 1)
        if len(cx) * len(cy) > 4000:
            return
        for j in cy:
            tira = p if len(cy) == 1 else recortar(p, min(xs), j * self.lado - 2, max(xs), (j + 1) * self.lado + 2)
            for i in cx if tira else ():
                q = tira if len(cx) == 1 else limpiar(recortar(tira, i * self.lado - 2, j * self.lado - 2, (i + 1) * self.lado + 2, (j + 1) * self.lado + 2))
                if len(q) > 2:
                    self._area(j * self.cols + i, tipo, 0, q)

    def _area(self, k, tipo, altura, pts):
        o = bytearray([tipo, altura])
        self._puntos(k, pts, o)
        self.cuadros.setdefault(k, ({}, [], []))[2].append(bytes(o))

    def _puntos(self, k, pts, o):
        varint(len(pts), o)
        x, y = k % self.cols * self.lado, k // self.cols * self.lado
        for a, b in pts:
            zz(a - x, o)
            zz(b - y, o)
            x, y = a, b

    def _guardar(self, k, marca, nombre, pts):
        nombres, datos, _ = self.cuadros.setdefault(k, ({}, [], []))
        n = nombres.setdefault(nombre, len(nombres) + 1) if nombre else 0
        o = bytearray()
        o.append(marca)
        varint(n, o)
        self._puntos(k, pts, o)
        datos.append(bytes(o))

    def bytes(self):
        claves = sorted(self.cuadros)
        pos, largos, cuerpo = [], [], bytearray()
        base = 12 + 12 * len(claves)
        for k in claves:
            nombres, datos, areas = self.cuadros[k]
            o = bytearray()
            varint(len(nombres), o)
            for n in nombres:
                b = n.encode()
                varint(len(b), o)
                o += b
            varint(len(datos), o)
            for d in datos:
                o += d
            varint(len(areas), o)
            for d in areas:
                o += d
            z = zlib.compress(bytes(o), 9)
            pos.append(base + len(cuerpo))
            largos.append(len(z))
            cuerpo += z
        f = bytearray(b"LAM3" + struct.pack(">II", self.lado, len(claves)))
        for v in (claves, pos, largos):
            f += struct.pack(f">{len(v)}I", *v)
        return bytes(f + cuerpo)


def empaquetar(ruta, *partes):
    pos = 4 + 8 * len(partes)
    cabeza = bytearray(b"LAP1")
    for p in partes:
        cabeza += struct.pack(">II", pos, len(p))
        pos += len(p)
    with open(ruta, "wb") as f:
        f.write(cabeza)
        for p in partes:
            f.write(p)


CIUDADES = {"city": "a", "town": "b", "village": "c", "hamlet": "d", "suburb": "e", "neighbourhood": "e"}
SITIOS = {
    "amenity": {"fuel": "Estación de servicio", "hospital": "Hospital", "clinic": "Clínica", "police": "Policía", "restaurant": "Restaurante", "fast_food": "Comida",
                "cafe": "Café", "bar": "Bar", "bank": "Banco", "pharmacy": "Farmacia", "university": "Universidad", "school": "Escuela", "college": "Instituto",
                "bus_station": "Terminal", "theatre": "Teatro", "cinema": "Cine", "place_of_worship": "Iglesia", "townhall": "Municipalidad", "courthouse": "Tribunales",
                "marketplace": "Mercado", "casino": "Casino", "events_venue": "Salón"},
    "tourism": {"hotel": "Hotel", "motel": "Motel", "hostel": "Hostel", "camp_site": "Camping", "attraction": "Atracción", "museum": "Museo", "theme_park": "Parque", "zoo": "Zoológico"},
    "shop": {"supermarket": "Supermercado", "mall": "Shopping", "car_repair": "Taller", "car": "Concesionaria", "hardware": "Ferretería", "tyres": "Gomería"},
    "leisure": {"stadium": "Estadio", "sports_centre": "Club", "track": "Pista", "park": "Parque", "golf_course": "Golf", "water_park": "Parque acuático"},
    "aeroway": {"aerodrome": "Aeropuerto"},
    "highway": {"motorway_junction": "Salida", "services": "Parador", "toll_booth": "Peaje"},
}


def lugar(t):
    """(tipo, rubro) de un lugar buscable, o None."""
    if t.get("place") in CIUDADES:
        return CIUDADES[t.get("place")], ""
    for k, v in SITIOS.items():
        if t.get(k) in v:
            return "p", v[t.get(k)]
    if t.get("sport") in ("karting", "motor"):
        return "p", "Circuito"
    return None


def principal(entrada, salida):
    import osmium

    m, rutas = Mapa(), Mapa(LADO_RUTAS)

    # primera vuelta: qué giros están prohibidos, y qué calles hacen falta para ubicarlos
    prohibidos, tramos, vias = [], {}, {}

    class Giros(osmium.SimpleHandler):
        def relation(self, rel):
            q = rel.tags.get("restriction") or rel.tags.get("restriction:motorcar") or ""
            if not q.startswith(("no_", "only_")) or "motorcar" in rel.tags.get("except", ""):
                return
            d = {x.role: x for x in rel.members if x.role in ("from", "via", "to")}
            if len(d) == 3 and d["via"].type == "n" and d["from"].type == d["to"].type == "w":
                prohibidos.append((q.startswith("only_"), d["from"].ref, d["via"].ref, d["to"].ref))
                tramos[d["from"].ref] = tramos[d["to"].ref] = None

    Giros().apply_file(entrada)
    lugares = []

    class Lector(osmium.SimpleHandler):
        n = e = v = 0

        def node(self, w):
            q = lugar(w.tags)
            if q and w.tags.get("name"):
                self.lugar(q, w.tags.get("name"), w.location.lon, w.location.lat)

        def lugar(self, q, nombre, lon, lat):
            x, y = unidades(lon, lat)
            lugares.append((q[0], " ".join(nombre.split()), q[1], x, y))

        def way(self, w):
            t = w.tags
            clase = CLASES.get(t.get("highway"))
            if clase is None or t.get("area") == "yes":
                return
            if clase == 6 and t.get("service") in ("driveway", "parking_aisle"):
                return
            nombre = t.get("name") or t.get("ref") or ""
            if clase <= 1 and t.get("ref"):
                q = re.match(r"(RN|RP)[A-Z]*\s*0*(\d+)", t.get("ref"))
                nombre = t.get("name") or ((("Ruta " if q[1] == "RN" else "Ruta provincial ") + q[2]) if q else "Ruta " + t.get("ref").split(";")[0])
            for largo, corto in (("Avenida ", "Av. "), ("Boulevard ", "Bv. "), ("Bulevar ", "Bv. "), ("Intendente ", "Int. "), ("Presidente ", "Pte. "), ("General ", "Gral. ")):
                nombre = nombre.replace(largo, corto)
            pts = [unidades(n.lon, n.lat) for n in w.nodes if n.location.valid()]
            if w.id in tramos:
                tramos[w.id] = [(n.ref, unidades(n.lon, n.lat)) for n in w.nodes if n.location.valid()]
            if len(pts) > 1:
                mano = t.get("oneway") or ("yes" if t.get("junction") == "roundabout" else "no")
                marca = clase
                if mano in ("yes", "1", "-1"):
                    marca |= MANO
                if t.get("highway") == "pedestrian" or (t.get("motorcar") or t.get("motor_vehicle") or t.get("vehicle") or t.get("access")) in ("no", "private", "forestry", "agricultural"):
                    marca |= SIN_AUTO
                if t.get("junction") in ("roundabout", "circular"):
                    marca |= ROTONDA
                if t.get("surface") in ("unpaved", "dirt", "ground", "earth", "gravel", "fine_gravel", "sand", "grass", "mud", "compacted", "pebblestone"):
                    marca |= TIERRA
                pts = pts[::-1] if mano == "-1" else pts
                m.calle(marca, nombre, pts)
                if clase <= 3 or clase == 5:
                    rutas.calle(marca, nombre, pts)
                self.n += 1

        def area(self, a):
            t = a.tags
            altura = 0
            q = lugar(t)
            if q and t.get("name"):
                for anillo in a.outer_rings():
                    c = [(n.lon, n.lat) for n in anillo]
                    self.lugar(q, t.get("name"), sum(x for x, _ in c) / len(c), sum(y for _, y in c) / len(c))
                    break
            if t.get("building") and t.get("building") != "no":
                tipo = 0
                try:
                    altura = float(t.get("height", "").replace("m", "")) if t.get("height") else float(t.get("building:levels", "")) * 3.2
                except ValueError:
                    altura = 3 + a.orig_id() % 4 * 0.7
                altura = max(3, min(250, round(altura)))
            elif t.get("leisure") in ("park", "garden", "pitch", "golf_course") or t.get("landuse") in (
                "grass", "forest", "cemetery", "recreation_ground", "village_green") or t.get("natural") == "wood":
                tipo = 1
            elif t.get("natural") == "water" or t.get("leisure") == "swimming_pool" or t.get("waterway") == "riverbank":
                tipo = 2
            else:
                return
            for anillo in a.outer_rings():
                m.area(tipo, altura, [unidades(n.lon, n.lat) for n in anillo])
            if tipo:
                self.v += 1
            else:
                self.e += 1

    l = Lector()
    l.apply_file(entrada, locations=True, idx="flex_mem")
    giros = bytearray()
    g = 0
    for solo, de, por, a in prohibidos:
        d, h = tramos[de] or [], tramos[a] or []
        i = next((k for k, q in enumerate(d) if q[0] == por), None)
        j = next((k for k, q in enumerate(h) if q[0] == por), None)
        if i is None or j is None or (0 < i < len(d) - 1) or (0 < j < len(h) - 1):
            continue
        # vecino distinto del cruce, por si dos puntos cayeron en el mismo lugar
        v = d[i][1]
        x = next((q[1] for q in (d[::-1] if i else d) if q[1] != v), None)
        y = next((q[1] for q in (h[::-1] if j else h) if q[1] != v), None)
        if x and y:
            giros += struct.pack(">7i", 1 if solo else 0, *v, *x, *y)
            g += 1
    lugares.sort()
    texto = "\n".join("\t".join(map(str, q)) for q in lugares).encode()
    empaquetar(salida, m.bytes(), rutas.bytes(), zlib.compress(bytes(giros), 9), zlib.compress(texto, 9))
    print(f"{l.n} calles, {l.e} edificios y {l.v} zonas verdes o de agua en {len(m.cuadros)} cuadros")
    print(f"{len(rutas.cuadros)} cuadros de rutas, {g} giros prohibidos y {len(lugares)} lugares")
    if l.n < 100000:
        sys.exit("Muy pocas calles: algo falló al leer el mapa")


if __name__ == "__main__":
    principal(*sys.argv[1:3])
