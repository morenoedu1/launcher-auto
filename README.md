# Launcher del auto

App Android para la pantalla del auto (Allwinner K2501, Android 10): mapa redondo con el auto visto de atrás,
edificios en relieve, zoom según la velocidad, tablero de cuero y aluminio con colores a elección y controles de música. Usa el GPS del equipo y las calles de toda la Argentina
guardadas en el instalador, sin internet.

## Instalar

En **Releases**, bajá `launcher-telefono.apk` para el teléfono o `launcher-estereo.apk` para la pantalla del auto, y abrilo. Cada versión nueva se instala encima de la anterior.

## Cómo está armado

- `app/.../motor`: mapa, seguimiento del auto y dibujo. No depende de Android.
- `app/.../`: pantalla, GPS, botones y ajustes.
- `herramientas/armar_mapa.py`: convierte OpenStreetMap en `calles.bin`.
- `herramientas/prueba`: dibuja la pantalla en una PC para revisarla.
- `.github/workflows/instalador.yml`: arma el mapa y el instalador. Para actualizar las calles, correlo a mano con "Volver a bajar el mapa".

`app/pruebas.keystore` es una clave sólo de pruebas, para uso propio.

Calles: © colaboradores de [OpenStreetMap](https://www.openstreetmap.org/copyright), licencia ODbL.
