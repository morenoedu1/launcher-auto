"""Saca de OpenStreetMap los radares de la Argentina y las rutas cerca de Venado Tuerto (para revisar en un mapa)."""
import json, sys
import osmium

radares_pbf, zona_pbf, salida = sys.argv[1:4]
LAT, LON = -33.7456, -61.9688

class Relaciones(osmium.SimpleHandler):
    def __init__(self):
        super().__init__()
        self.por_nodo = {}
    def relation(self, r):
        if r.tags.get("type") != "enforcement":
            return
        t = dict(r.tags)
        for m in r.members:
            if m.type == "n" and m.role == "device":
                self.por_nodo.setdefault(m.ref, []).append(t)

class Nodos(osmium.SimpleHandler):
    def __init__(self, rel):
        super().__init__()
        self.rel, self.lista = rel, []
    def node(self, n):
        t = dict(n.tags)
        if t.get("highway") != "speed_camera" and n.id not in self.rel:
            return
        self.lista.append({"id": n.id, "lat": round(n.location.lat, 6), "lon": round(n.location.lon, 6),
                           "fecha": n.timestamp.strftime("%Y-%m-%d"), "tags": t, "relaciones": self.rel.get(n.id, [])})

class Zona(osmium.SimpleHandler):
    def __init__(self):
        super().__init__()
        self.rutas, self.lugares = [], []
    def node(self, n):
        if n.tags.get("place") in ("city", "town", "village") and "name" in n.tags:
            self.lugares.append([n.tags["place"], n.tags["name"], round(n.location.lat, 4), round(n.location.lon, 4)])
    def way(self, w):
        k = w.tags.get("highway")
        p = [[round(n.lat, 4 if k != "residential" else 5), round(n.lon, 4 if k != "residential" else 5)] for n in w.nodes if n.location.valid()]
        if len(p) < 2:
            return
        if k in ("motorway", "trunk", "primary", "secondary") or (abs(p[0][0] - LAT) < .06 and abs(p[0][1] - LON) < .07):
            self.rutas.append([k, w.tags.get("ref", ""), p])

r = Relaciones(); r.apply_file(radares_pbf)
n = Nodos(r.por_nodo); n.apply_file(radares_pbf)
z = Zona(); z.apply_file(zona_pbf, locations=True)
json.dump(n.lista, open(salida + "/radares.json", "w"), ensure_ascii=False, indent=0)
json.dump({"rutas": z.rutas, "lugares": z.lugares}, open(salida + "/zona.json", "w"), ensure_ascii=False, separators=(",", ":"))
print(len(n.lista), "radares,", len(z.rutas), "tramos")
