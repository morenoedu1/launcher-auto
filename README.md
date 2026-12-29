# Radares (teléfono)

App chica para marcar radares desde un widget. Va en esta rama, separada del launcher.

- El punto que se guarda es donde estabas al tocar el widget, no donde terminaste de elegir. Después se puede correr unos metros antes o después sobre la dirección en la que ibas.
- `nucleo/Punto.java`: cálculo de posición, sin Android. Se prueba con `herramientas/PruebaPunto.java`.
- `nucleo/Avisador.java`: decide cuándo avisar y qué decir, sin Android; sirve igual para el launcher. Se prueba con `herramientas/PruebaAvisador.java`.
- `Avisos.java`: servicio en segundo plano; apaga el GPS si el teléfono queda quieto.
- `Pregunta.java`: el "¿Sigue ahí?" al pasar. `Estados.java`: desactivados y confirmados.
- `Almacen.java`: guarda `radares.json` en el teléfono.

`assets/osm.json` trae los radares de OpenStreetMap (© colaboradores, ODbL). Para actualizarlos: cambiar algo en `herramientas/osm`, que los baja a `datos-osm`, y correr `para_la_app.py`.

## Para el launcher

Con los avisos prendidos, el teléfono escucha en el puerto 47321 (`nucleo/Servidor.java`), sólo para la red local.
`GET /radares.json` devuelve el formato de abajo más `"desactivados"`: los id que hay que ignorar, propios y `"osm..."`
(el número es el nodo de OpenStreetMap, el primer dato de cada fila de `assets/osm.json`). Otra ruta da 404.
`GET /avisar` termina ese silencio en el acto: para cuando el launcher apaga sus avisos.
`GET /respuesta?estado=E&id=ID` guarda lo que se contestó en el auto: `sigue` confirma, `no` desactiva y `olvidar` vuelve atrás.
Contesta `ok` recién cuando quedó escrito; 400 si el estado o el id no valen, y 500 si no se pudo guardar.
Un pedido respondido de los radares calla al teléfono 11 minutos: el launcher tiene que pedir sólo mientras sus propios avisos estén prendidos.

Formato: `{"version":1,"radares":[{id, lat, lon, tipo, sentido, rumboMarcado, rumbo, limite, creado}]}`.
`rumbo` es hacia dónde van los autos controlados (0 = norte); si falta, vale para los dos lados.
`tipo`: `radar`, `camara` o `pendiente`. Falta: subirlos a la nube para que los lea el launcher.
