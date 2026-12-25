"""Arma los fondos, las muestras y la tabla de colores de cada estilo del launcher.

Se corre a mano cuando cambia un estilo: python3 herramientas/estilos.py carpeta_de_muestras [estilo.color ... | nada]
La carpeta tiene las pantallas que dibuja herramientas/prueba/Muestras.java, para hacer las miniaturas.
"""
import colorsys
import io
import os
import re
import sys

sys.path.insert(0, os.path.dirname(__file__))
import estilos_base as B
from estilos_base import D
from PIL import Image
from playwright.sync_api import sync_playwright

SALIDA = "app/src/main/assets/estilos"
X0, Y0, AN, AL = -180, -40, 1640, 800  # con margen, para pantallas más anchas o más altas que 16:9


def rgb(c): return tuple(int(c[i:i + 2], 16) for i in (1, 3, 5))
def hexa(t): return "#%02x%02x%02x" % tuple(max(0, min(255, round(v))) for v in t)


def tenir(c, tono, sat, luz=1.0):
    """El mismo claro u oscuro, con otro tono (0 a 360)."""
    h, l, s = colorsys.rgb_to_hls(*(v / 255 for v in rgb(c)))
    return hexa(v * 255 for v in colorsys.hls_to_rgb(tono / 360, min(1, l * luz), sat))


def pal(s): return ["#" + c for c in s.split()]


# suelo, verde, agua, calle, avenida, huella, pared, paredLado, techo, letra, borde, flecha
PAL = {
    "carbono": pal("25282C 27362C 1E3443 4A5057 6B737C 34393F 15171A 1C1F23 3A3F46 F0F2F4 15171A A9B0B8"),
    "gt": pal("EFE8D8 CBD3AE AFC7CC CDBE9F B09A72 DDD2B9 BFB296 CDC1A6 F9F4E8 4A3A26 FBF7ED 8A7550"),
    "gtn": pal("2B211A 2C3422 24383E 55432F 8A6E49 3B2E23 150F0B 1D1610 44352A FBF3E2 150F0B C7B08C"),
    "panoramico": pal("E8ECF0 C2DDB9 9FC9E8 B3BDC9 94A3B5 CFD6DE ABB5C2 C1CAD5 F7F9FB 2C3B4E FBFCFD 5F7390"),
    "panoramicon": pal("1C2229 22362B 1B3A52 46525E 667585 303942 12161B 191E24 333C46 F2F5F8 12161B A3B1BF"),
    "noche": pal("0C1115 12241B 0F2733 3A444E 5C6A77 1C2329 05070A 0B0F13 202932 FFFFFF 05070A 93A1AE"),
    "atardecer": pal("3A2440 4A3650 6A4A78 7A5570 A87284 4A2F4E 24152C 2E1B36 55395A FFF1E2 2A1833 E0AFA6"),
    "plano": pal("0F3D6E 16497C 1C5A92 5F93C4 A9CBEA 1B5085 0C3460 11406F 1D578F FFFFFF 0F3D6E CFE3F5"),
    "cuero": pal("2A2426 2C3428 243844 54494B 84757A 3A3234 171314 1F1A1B 453B3D FBEFE2 171314 C2AEB0"),
    "marmol": pal("1B2A25 24402F 1F4048 3C5249 7D8F82 2A3C35 0C1613 12201B 2F453D F6EFD9 0C1613 B9C6B4"),
    "estrellas": pal("111A33 163038 173A5E 2F4068 5570A8 1D294A 080D1C 0C1328 22315A F2F5FF 080D1C A4B6E0"),
    "ciudad": pal("17161D 1E2B25 1A2F40 3D3A48 6E6880 25232E 0A0A0F 100F16 2C2A37 FFF6EA 0A0A0F B6AFC4"),
    "carta": pal("EBDDBB CFCB9C 9FC1BE C9B07C A5854E DBC99F B79F6E C9B384 F6ECD2 3E2A17 F6ECD2 836638"),
}


def pal_tono(base, tono, sat):
    """Todo el mapa de otro tono, menos lo verde, el agua y las letras."""
    return [c if i == 9 or i in (1, 2) and base != "atardecer" else tenir(c, tono, sat) for i, c in enumerate(PAL[base])]


def marmol(tono, sat, claro=1.0):
    r, g, b = (list(map(float, m.split())) for m in re.findall(r'tableValues="([^"]+)"', D["marmol"].defs))
    n = [rgb(tenir(hexa((x * 255, y * 255, z * 255)), tono, sat, claro)) for x, y, z in zip(r, g, b)]
    o = {}
    for canal, orig in enumerate(re.findall(r'tableValues="[^"]+"', D["marmol"].defs)):
        o[orig] = 'tableValues="' + " ".join("%.3f" % (c[canal] / 255) for c in n) + '"'
    return o


def tonos(colores, tono, sat, luz=1.0): return {c: tenir(c, tono, sat, luz) for c in colores.split()}


CARB = "#15171a #3a3f45 #1a1d20 #0d0f11 #24282c #0b0c0e"
MARF = "#0c1a15 #04100c"
ESTF = "#050817 #122250 #31497f #5b6d9c #0a1128 #101a38 #070c1c #8c96dd #080d1c"
CIUF = "#0b0b14 #241a2b #0e0c14 #121019 #0b0b11"
CIEF = "#2b2350 #6d3a6e #d0605f #ffb066 #ffd892".split()
SIEF = "#a94f63 #733a5b #45264a #271733".split()


def cielo(cinco, cuatro, panel, sol, borde, detalle):
    o = dict(zip(CIEF, cinco.split()))
    o.update(zip(SIEF, cuatro.split()))
    o.update({"#24142f": panel, "#fff0c0": sol[0], "#ffcf80": sol[1], "#ffe2b0": sol[1], "#ffd9b0": borde, "#5a3a55": tenir(panel, 0, 0, 2), "#FFB35C": detalle})
    return o


# por estilo: nombre, familia de letra, y colores. Cada color: id, nombre, reemplazos, paleta, detalle, extra
E = [
    ("carbono", "Carbono", [
        ("negro", "Negro", {}, PAL["carbono"], "#E5483D", {}),
        ("azul", "Azul", tonos(CARB, 215, .5, 1.1), pal_tono("carbono", 215, .3), "#4DA3FF", {}),
        ("rojo", "Rojo", tonos(CARB, 355, .5, 1.05), pal_tono("carbono", 355, .16), "#FF6257", {}),
        ("verde", "Verde", tonos(CARB, 150, .4, 1.05), pal_tono("carbono", 150, .16), "#7ED957", {}),
        ("violeta", "Violeta", tonos(CARB, 270, .4, 1.1), pal_tono("carbono", 270, .2), "#B48CFF", {})]),
    ("gt", "Gran turismo", [
        ("crema", "Caoba y cuero crema", {}, PAL["gt"], "#9C3B26", {"noche": "crema-n"}),
        ("suela", "Caoba y cuero suela", {"#d9c7a4": "#c08a55", "#c9b48c": "#a87443", "#8a5a34": "#f0d6ae", "#6d4526": "#5b3416"}, PAL["gt"], "#9C3B26", {"noche": "suela-n", "arriba": "#2a1608", "arribaS": "#3d2312", "ok": "#24400f"}),
        ("bordo", "Caoba y cuero bordó", {"#d9c7a4": "#7a2633", "#c9b48c": "#5c1a25", "#8a5a34": "#e6c79a", "#6d4526": "#3a0f16"}, PAL["gt"], "#9C3B26", {"noche": "bordo-n", "arriba": "#FBF3E2", "arribaS": "#EBDCC0", "ok": "#D3F5B8"}),
        ("negro", "Caoba y cuero negro", {"#d9c7a4": "#3b3632", "#c9b48c": "#272320", "#8a5a34": "#d9b27c", "#6d4526": "#14110f"}, PAL["gt"], "#9C3B26", {"noche": "negro-n", "arriba": "#FBF3E2", "arribaS": "#EBDCC0", "ok": "#D3F5B8"}),
        ("crema-n", "", {"#d9c7a4": "#5f5442", "#c9b48c": "#463c2e", "#8a5a34": "#c9a873", "#6d4526": "#2a2116"}, PAL["gtn"], "#E07A4F", {"arriba": "#FBF3E2", "arribaS": "#EBDCC0", "ok": "#D3F5B8"}),
        ("suela-n", "", {"#d9c7a4": "#5e4027", "#c9b48c": "#432c19", "#8a5a34": "#d9b27c", "#6d4526": "#2a1a0d"}, PAL["gtn"], "#E07A4F", {"arriba": "#FBF3E2", "arribaS": "#EBDCC0", "ok": "#D3F5B8"}),
        ("bordo-n", "", "bordo", PAL["gtn"], "#E07A4F", {"arriba": "#FBF3E2", "arribaS": "#EBDCC0", "ok": "#D3F5B8"}),
        ("negro-n", "", "negro", PAL["gtn"], "#E07A4F", {"arriba": "#FBF3E2", "arribaS": "#EBDCC0", "ok": "#D3F5B8"})]),
    ("panoramico", "Panorámico", [
        ("claro", "Claro de día, oscuro de noche", {}, PAL["panoramico"], "#2F7DE1", {"noche": "oscuro"}),
        ("oscuro", "Siempre oscuro", {"#f4f7fa": "#0d1116", "#ffffff": "#10151b", "#fff": "#5a6673", "#8fa0b0": "#8a98a6", "#17212C": "#0a0d11", "fill-opacity=\".86\"": "fill-opacity=\".78\""}, PAL["panoramicon"], "#4DA3FF",
         {"tinta": "#F2F5F8", "suave": "#A9B5C0", "arriba": "#F2F5F8", "arribaS": "#A9B5C0", "ok": "#8BE0AB", "perIco": "#F2F5F8", "perFondo": "#10151b"})]),
    ("noche", "Noche", [
        ("negro", "Negro", {}, PAL["noche"], "#35C4B5", {}),
        ("azul", "Azul noche", {"#000": "#06102a", "#2a3238": "#263a66", "#333c43": "#2f4576"}, pal_tono("noche", 222, .5), "#6FB1FF", {}),
        ("verde", "Verde bosque", {"#000": "#04170f", "#2a3238": "#1f4a38", "#333c43": "#28594a"}, pal_tono("noche", 155, .35), "#7ED9A0", {}),
        ("bordo", "Bordó", {"#000": "#1d060c", "#2a3238": "#552330", "#333c43": "#64303d"}, pal_tono("noche", 348, .32), "#FF9A7A", {}),
        ("gris", "Gris", {"#000": "#1b1d20", "#2a3238": "#43484e", "#333c43": "#50565d"}, pal_tono("noche", 215, .08), "#FFCA7B", {"claro": 1.5})]),
    ("plano", "Plano técnico", [
        ("azul", "Azul", {}, PAL["plano"], "#FFD75E", {}),
        ("verde", "Verde", {"#0F3D6E": "#0F4A3C", "#0c3563": "#0b3f33", "#D6E8F8": "#D8F5EA"}, pal("0F4A3C 165645 1C6A72 5FAA93 A9E0CC 1B5F4E 0B382E 104336 1D6A57 FFFFFF 0F4A3C CFF3E6"), "#FFD75E", {"suave": "#A9E0CC"}),
        ("negro", "Negro", {"#0F3D6E": "#1D1F22", "#0c3563": "#15171a", "#D6E8F8": "#E4E6E8"}, pal("1D1F22 262A28 26323A 6A6F75 B9BEC4 303338 121315 191B1D 34383D FFFFFF 1D1F22 DDE1E5"), "#FFD75E", {"suave": "#B9BEC4"}),
        ("bordo", "Bordó", {"#0F3D6E": "#551B2C", "#0c3563": "#471524", "#D6E8F8": "#FBE3EA"}, pal("551B2C 5C2A32 4A3550 A0647A E0B4C2 672638 3F1120 4A1626 74304A FFFFFF 551B2C F5DCE4"), "#FFD75E", {"suave": "#E0B4C2"}),
        ("violeta", "Violeta", {"#0F3D6E": "#3A2A6B", "#0c3563": "#31235d", "#D6E8F8": "#E9E3FB"}, pal("3A2A6B 3B3A66 38508A 8574C0 C9BDF0 4A3882 2C1F55 352662 503E8C FFFFFF 3A2A6B E4DCFA"), "#FFD75E", {"suave": "#C9BDF0"})]),
    ("atardecer", "Atardecer", [
        ("atardecer", "Atardecer", {}, PAL["atardecer"], "#FFB35C", {}),
        ("amanecer", "Amanecer", cielo("#3a5f96 #7f9fc8 #e8b9b0 #ffd9a8 #fff0cf", "#8a93b0 #5f7395 #3e5573 #283c55", "#1d3048", ("#fffbe6", "#ffe9b0"), "#fff0d8", "#FFC97A"), pal_tono("atardecer", 212, .32), "#FFC97A", {}),
        ("noche", "Noche con luna", cielo("#050817 #0e1738 #1b2a56 #33477c #4d6296", "#26345c #1a2647 #101a33 #0a1122", "#0a1024", ("#f4f7ff", "#a9bce8"), "#c9d6f5", "#AFC8FF"), pal_tono("atardecer", 225, .38), "#AFC8FF", {}),
        ("tormenta", "Tormenta", cielo("#23292f #3f4a53 #6c7a83 #a6b0b0 #d2d2c2", "#5e6c70 #46545a #303c43 #1f282e", "#1a2126", ("#f3f1dc", "#c9cdbf"), "#dfe4df", "#FFD166"), pal_tono("atardecer", 200, .13), "#FFD166", {})]),
    ("cuero", "Cuero acolchado", [
        ("bordo", "Bordó", {}, PAL["cuero"], "#D9B27C", {}),
        ("azul", "Azul y plata", {'#a02c3c': '#3c5f9c', '#741a28': '#213d70', '#2e070e': '#0a1530', '#d99a7c': '#c3cede', '#f6e3c0': '#ffffff', '#9c7743': '#858c95', '#efd3a0': '#e6eaee', '#7d5c30': '#5b626a', '#dcbb84': '#c4cad1', '#D9B27C': '#C9CED6'}, pal_tono("cuero", 220, .13), "#C9CED6", {}),
        ("suela", "Suela", {'#a02c3c': '#c98246', '#741a28': '#965425', '#2e070e': '#46230a', '#d99a7c': '#f7dcb4'}, pal_tono("cuero", 28, .13), "#E3A862", {}),
        ("negro", "Negro y oro", {'#a02c3c': '#4a4a4c', '#741a28': '#2a2a2c', '#2e070e': '#0a0a0b', '#d99a7c': '#D9B27C'}, pal_tono("cuero", 0, 0), "#D9B27C", {}),
        ("verde", "Verde inglés", {'#a02c3c': '#2f6b4c', '#741a28': '#17462f', '#2e070e': '#061a10', '#d99a7c': '#d9cf9c'}, pal_tono("cuero", 150, .12), "#D9B27C", {}),
        ("gris", "Gris", {'#a02c3c': '#8c9096', '#741a28': '#666a70', '#2e070e': '#2c2f33', '#d99a7c': '#f0f0f0', '#f6e3c0': '#ffffff', '#9c7743': '#858c95', '#efd3a0': '#e6eaee', '#7d5c30': '#5b626a', '#dcbb84': '#c4cad1', '#D9B27C': '#D5D9DE'}, pal_tono("cuero", 215, .06), "#FF8A4A", {})]),
    ("marmol", "Mármol y latón", [
        ("verde", "Verde", {}, PAL["marmol"], "#D8B45C", {}),
        ("negro", "Negro", {**marmol(40, .05, .62), **tonos(MARF, 0, 0, .8)}, pal_tono("marmol", 40, .04), "#D8B45C", {"suave": "#C9C4B8"}),
        ("azul", "Azul", {**marmol(218, .5), **tonos(MARF, 218, .5)}, pal_tono("marmol", 218, .3), "#D8B45C", {"suave": "#BCC7DA"}),
        ("bordo", "Bordó", {**marmol(350, .45), **tonos(MARF, 350, .45)}, pal_tono("marmol", 350, .2), "#D8B45C", {"suave": "#DCC3C4"})]),
    ("estrellas", "Cielo estrellado", [
        ("azul", "Azul", {}, PAL["estrellas"], "#9FC4FF", {}),
        ("violeta", "Violeta", {**tonos(ESTF, 268, .45), "#9FC4FF": "#CDB0FF", "#dbe7ff": "#eadfff"}, pal_tono("estrellas", 265, .38), "#CDB0FF", {"suave": "#C6B8E0"}),
        ("verde", "Aurora verde", {**tonos(ESTF, 170, .5), "#9FC4FF": "#8FF0C8", "#dbe7ff": "#dcfff0"}, pal_tono("estrellas", 172, .4), "#8FF0C8", {"suave": "#A9D6C8"}),
        ("negro", "Negro", {**tonos(ESTF, 220, .1, .6), "#9FC4FF": "#D5DAE4", "#dbe7ff": "#ffffff"}, pal_tono("estrellas", 220, .08), "#D5DAE4", {"suave": "#B4B9C4"})]),
    ("ciudad", "Luces de ciudad", [
        ("calida", "Cálidas", {}, PAL["ciudad"], "#FFB45C", {}),
        ("fria", "Frías", {**tonos(CIUF, 215, .4), "#ffb45c": "#5ab8ff", "#ff8a4a": "#4a7dff", "#ffd9a0": "#a8e4ff", "#ff5a5a": "#38d6c8", "#5ab0ff": "#8f8cff", "#ffe9c9": "#e2f6ff"}, pal_tono("ciudad", 215, .22), "#7CC8FF", {"suave": "#C6D3E0"}),
        ("rosa", "Violetas", {**tonos(CIUF, 292, .35), "#ffb45c": "#ff6ec7", "#ff8a4a": "#c35cff", "#ffd9a0": "#ffb3e6", "#ff5a5a": "#ff4d8d", "#5ab0ff": "#6f7bff", "#ffe9c9": "#f3d9ff"}, pal_tono("ciudad", 290, .18), "#FF9ADB", {"suave": "#E0C9DE"})]),
    ("carta", "Carta antigua", [
        ("sepia", "Pergamino", {}, PAL["carta"], "#A8322A", {"noche": "oscura"}),
        ("azul", "Tinta azul", {"#5a3c1e": "#22406b", "#e9d6ab": "#e6dfca", "#f3e6c6": "#f4efe0", "#A8322A": "#A8322A"}, pal("ECE6D6 CDD3B4 A5C4D2 B9BFC6 7F92AC DAD6C8 A9B0B8 C0C4C6 F8F5EC 1F3352 F8F5EC 4C658A"), "#B5452F", {"noche": "oscura", "tinta": "#1b2f4e", "suave": "#4a607f", "arriba": "#1b2f4e", "arribaS": "#3a5070", "perIco": "#1b2f4e", "disco": "#1b2f4e", "perFondo": "#f4efe0", "discoFondo": "#f4efe0"}),
        ("oscura", "Pergamino oscuro", {"#e9d6ab": "#3a2b1b", "#f3e6c6": "#2a1e12", "#5a3c1e": "#b98f55", "#A8322A": "#E07A4F"}, pal("2E2317 2F3520 253A3C 5A4729 93733F 3F3120 171009 20170D 4A3A24 F6E8C8 171009 CDAE76"), "#E07A4F",
         {"tinta": "#F3E3C0", "suave": "#C9AF82", "arriba": "#F3E3C0", "arribaS": "#D6BE94", "ok": "#C5DFA0", "perIco": "#F3E3C0", "disco": "#F3E3C0", "perFondo": "#2a1e12", "discoFondo": "#2a1e12"})]),
]

# familia: 0 Roboto con números técnicos, 1 DM Sans, 2 Crimson, 3 Mono, 4 sólo Roboto
# modo: 1 la perilla encendida se llena, 2 se marca el borde. vel: radio y ancho del arco de velocidad (0 no hay)
# cartel: fondo de la flecha ("a" detalle, "" nada) y radio; tam: número de velocidad, y su altura
C = {
    "carbono": dict(familia=0, modo=2, disco="#FFFFFF", discoFondo="#0b0c0e", perFondo="#1c1f22", vel=(309, 8), cartel=("a", 8), tam=50, vy=628, barra="a"),
    "gt": dict(familia=2, modo=1, disco="#3d2412", discoFondo="#f7f0df", perFondo="#f7f0df", vel=(0, 0), cartel=("#f7f0df", 10), tam=44, vy=624, barra="#E8D9B5"),
    "panoramico": dict(familia=4, modo=1, disco="#FFFFFF", discoFondo="#17212C", perFondo="#ffffff", vel=(0, 0), cartel=("a", 20), tam=52, vy=630, barra="a"),
    "noche": dict(familia=1, modo=2, disco="#FFFFFF", discoFondo="#000000", perFondo="#000000", vel=(0, 0), cartel=("", 0), tam=72, vy=652, barra="a"),
    "plano": dict(familia=3, modo=2, disco="#FFFFFF", discoFondo="#0F3D6E", perFondo="#0c3563", vel=(313.5, 5), cartel=("#0c3563", 0), tam=52, vy=628, barra="a"),
    "atardecer": dict(familia=1, modo=1, disco="#FFFFFF", discoFondo="#24142f", perFondo="#24142f", vel=(309, 5), cartel=("a", 37), tam=48, vy=628, barra="a"),
    "cuero": dict(familia=1, modo=1, disco="#FBEFE2", discoFondo="#1a1415", perFondo="#201a1b", vel=(0, 0), cartel=("a", 14), tam=46, vy=625, barra="a"),
    "marmol": dict(familia=1, modo=1, disco="#F8F2DF", discoFondo="#0c1a15", perFondo="#0c1a15", vel=(0, 0), cartel=("a", 6), tam=46, vy=625, barra="a"),
    "estrellas": dict(familia=1, modo=1, disco="#FFFFFF", discoFondo="#0a1128", perFondo="#0a1128", vel=(0, 0), cartel=("a", 37), tam=48, vy=628, barra="a"),
    "ciudad": dict(familia=4, modo=1, disco="#FFFFFF", discoFondo="#0b0b11", perFondo="#121019", vel=(314, 9), cartel=("a", 20), tam=48, vy=627, barra="a"),
    "carta": dict(familia=2, modo=1, disco="#3E2A17", discoFondo="#f3e6c6", perFondo="#f3e6c6", vel=(0, 0), cartel=("a", 0), tam=48, vy=625, barra="a"),
}
CAMPOS = "estilo color nombreEstilo nombreColor oculto noche fondo frente fx fy fw fh familia modo tinta suave arriba arribaS ok detalle perIco perFondo disco discoFondo velR velW cartel cartelR tam vy barra radioTapa mapa".split()


def cambiar(s, m):
    # de una sola pasada, para que un color ya cambiado no vuelva a cambiar
    if not m: return s
    x = re.compile("|".join(re.escape(k) + (r"(?![0-9a-fA-F])" if k[0] == "#" else "") for k in sorted(m, key=len, reverse=True)))
    return x.sub(lambda q: m[q[0]], s)


def sin_texto(s): return re.sub(r"<text.*?</text>", "", s)


def ancho_total(s):
    s = s.replace('<rect width="1280" height="720"', f'<rect x="{X0}" y="{Y0}" width="{AN}" height="{AL}"')
    return re.sub(r'<rect width="1280" height="(8\d)"', lambda m: f'<rect x="{X0}" y="{Y0}" width="{AN}" height="{int(m[1]) - Y0}"', s)


def pagina(cuerpo, defs, vb, w, h):
    return f'<style>body{{margin:0;background:transparent}}svg{{display:block}}</style><svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="{vb}"><defs>{B.FILTROS}{defs}</defs>{cuerpo}</svg>'


def capas(e):
    t = D[e]
    mapa = sin_texto(re.sub(r'<g (?:clip-path="url\(#cm\)"|mask="url\(#mk\)")><image[^>]*/></g>', "", t.mapa))
    perillas = "".join(t.perilla(x, 44, 0) for x in (1062, 1142, 1222))
    velo = sin_texto(t.velo)
    if e == "panoramico":
        return "", ancho_total(re.sub(r"<image[^>]*/>", "", t.fondo)) + re.sub(r'<g clip-path="url\(#cp\)"><g filter="url\(#blur9\)">.*?</g></g>', "", t.paneles).replace("fill-opacity='.8'", 'fill-opacity=".86"') + velo + perillas, (X0, Y0, AN, AL)
    if e == "noche":
        # el mapa se funde con el fondo: un velo con el centro transparente
        velo = '<mask id="mv"><rect width="1280" height="720" fill="#fff"/><circle cx="640" cy="360" r="352" fill="url(#esf2)"/></mask><rect x="286" y="0" width="708" height="720" fill="#000" mask="url(#mv)"/>' + velo
        return ancho_total(t.fondo) + t.paneles + perillas, velo, (286, 0, 708, 720)
    if e == "carbono": mapa = mapa.replace('<circle cx="640" cy="360" r="299" fill="url(#vin)"/>', "")
    return ancho_total(t.fondo) + t.paneles + mapa + perillas, velo, (550, 560, 180, 160)


def main():
    mapas, solo = sys.argv[1], sys.argv[2:]
    os.makedirs(SALIDA, exist_ok=True)
    B.FILTROS += '<radialGradient id="esf2"><stop offset=".78" stop-color="#000"/><stop offset="1" stop-color="#fff"/></radialGradient>'
    filas = []
    with sync_playwright() as p:
        nav = p.chromium.launch()
        pg = nav.new_page(viewport={"width": AN, "height": AL})

        def foto(html, w, h, escala=1):
            pg.set_viewport_size({"width": round(w * escala), "height": round(h * escala)})
            pg.set_content(html, wait_until="load")
            return Image.open(io.BytesIO(pg.screenshot(omit_background=True, clip={"x": 0, "y": 0, "width": round(w * escala), "height": round(h * escala)}))).convert("RGBA")

        for e, nombre, colores in E:
            fondo, frente, (fx, fy, fw, fh) = capas(e)
            cambios = {c[0]: c[2] for c in colores}
            for cid, cnombre, m, paleta, detalle, extra in colores:
                igual = m if isinstance(m, str) else None  # mismo dibujo que otro color
                m = cambios[igual] if igual else m
                t, c = D[e], C[e]
                clave = f"{e}-{igual or cid}"
                v = dict(estilo=e, color=cid, nombreEstilo=nombre, nombreColor=cnombre, oculto=int(not cnombre), noche=extra.get("noche", ""), fondo=clave if fondo else "", frente=clave + "-f",
                         fx=fx, fy=fy, fw=fw, fh=fh, familia=c["familia"], modo=c["modo"], tinta=t.tinta, suave=t.suave, arriba=getattr(t, "arriba", t.tinta), arribaS=getattr(t, "arribaS", t.suave), ok=t.ok,
                         detalle=detalle, perIco=t.perIco, perFondo=c["perFondo"], disco=c["disco"], discoFondo=c["discoFondo"], velR=c["vel"][0], velW=c["vel"][1], cartel=c["cartel"][0], cartelR=c["cartel"][1],
                         tam=c["tam"], vy=c["vy"], barra=c["barra"], radioTapa=t.radioTapa)
                for k in ("perFondo", "discoFondo", "cartel", "suave"): v[k] = cambiar(v[k], m)
                if e == "noche": v["ok"] = detalle
                if e == "noche" and "#000" in m: v["discoFondo"] = v["perFondo"] = m["#000"]
                v.update({k: x for k, x in extra.items() if k in v})
                k = extra.get("claro", 1)
                v["mapa"] = " ".join(hexa(a * (k if i not in (1, 2, 9) else 1) for a in rgb(q))[1:] for i, q in enumerate(paleta))
                filas.append("|".join(str(v[k]) for k in CAMPOS))
                if solo and f"{e}.{cid}" not in solo and e not in solo: continue
                if not igual:
                    d = cambiar(t.defs, m)
                    if fondo: foto(pagina(cambiar(fondo, m), d, f"{X0} {Y0} {AN} {AL}", AN, AL), AN, AL).convert("RGB").save(f"{SALIDA}/{clave}.webp", quality=84, method=6)
                    s = 1 if fw > 1000 else 1.5
                    foto(pagina(cambiar(frente, m), d, f"{fx} {fy} {fw} {fh}", round(fw * s), round(fh * s)), fw, fh, s).save(f"{SALIDA}/{clave}-f.webp", quality=88, method=6)
                print(clave, flush=True)
        nav.close()
    # las muestras para elegir salen de la pantalla dibujada por el motor: ver Muestras.java
    for f in os.listdir(mapas) if os.path.isdir(mapas) else ():
        Image.open(f"{mapas}/{f}").convert("RGB").resize((320, 180), Image.LANCZOS).save(f"{SALIDA}/muestra-{f[:-4]}.webp", quality=80, method=6)
    with open(SALIDA + "/tabla.txt", "w") as f:
        f.write("|".join(CAMPOS) + "\n" + "\n".join(filas) + "\n")


if __name__ == "__main__":
    main()
