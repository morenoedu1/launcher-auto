# Radares (teléfono)

App chica para marcar radares desde un widget. Va en esta rama, separada del launcher.

- El punto que se guarda es donde estabas al tocar el widget, no donde terminaste de elegir. Si ya lo habías pasado se corre para atrás, y si no llegaste se marca con "¡AHORA!".
- `nucleo/Punto.java`: cálculo de posición, sin Android. Se prueba con `herramientas/PruebaPunto.java`.
- `Almacen.java`: guarda `radares.json` en el teléfono.

Formato: `{"version":1,"radares":[{id, lat, lon, tipo, sentido, rumboMarcado, rumbo, limite, creado}]}`.
`rumbo` es hacia dónde van los autos controlados (0 = norte); si falta, vale para los dos lados.
`tipo`: `radar`, `camara` o `pendiente`. Falta: subirlos a la nube para que los lea el launcher.
