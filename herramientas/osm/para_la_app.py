"""Pasa datos-osm/radares.json a la lista que lleva la app: [id, lat, lon, "radar" | "camara", límite o 0]."""
import json

salida = []
for r in json.load(open("datos-osm/radares.json", encoding="utf-8")):
    control = ";".join(t.get("enforcement", "") for t in r["relaciones"])
    velocidad = r["tags"].get("highway") == "speed_camera" or "maxspeed" in control or "average_speed" in control
    # Quedan afuera los puestos policiales, peajes y controles de acceso.
    if not velocidad and not any(k in control for k in ("traffic_signals", "red_light")):
        continue
    limite = 0
    for t in [r["tags"]] + r["relaciones"]:
        if velocidad and t.get("maxspeed", "").isdigit():
            limite = int(t["maxspeed"])
            break
    salida.append([r["id"], r["lat"], r["lon"], "radar" if velocidad else "camara", limite])
with open("app/src/main/assets/osm.json", "w") as f:
    f.write("[" + ",\n".join(json.dumps(x) for x in salida) + "]\n")
print(len(salida), sum(x[3] == "radar" for x in salida))
