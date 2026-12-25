package ar.launcherauto.motor;

/** Dibuja la pantalla con un Estilo: los botones y la música quedan donde siempre, cambia cómo se ven. */
final class Vestido {
    static final float CX = 640;

    private Vestido() { }

    /** Lo que no se mueve. En los estilos con el mapa entero va por encima del mapa. */
    static void fondo(Lienzo g, Motor m, Estilo e) {
        g.familia(e.familia);
        g.imagen(e.entero() ? e.frente : e.fondo, -180, -40, 1640, 800);
        for (int i = 0; i < 6; i++) {
            float x = Motor.BOTON[i][0], y = Motor.BOTON[i][1];
            if (m.nombres[i] == null) {
                g.raya(x - 17, y - 18, x + 17, y - 18, 3.6f, e.tinta);
                g.raya(x, y - 35, x, y - 1, 3.6f, e.tinta);
                g.texto("Elegir app", x, y + 44, 21, true, 1, e.tinta);
                continue;
            }
            if (m.contorno[i] >= 0) Iconos.dibujar(g, m.contorno[i], m.nombres[i], x, y - 18, 64, e.tinta);
            else g.icono(i, x, y - 18, 74);
            g.texto(Motor.corto(g, m.nombres[i], 21, 190), x, y + 44, 21, true, 1, e.tinta);
        }
        float x = Motor.BOTON[6][0], y = Motor.BOTON[6][1];
        for (int i = -1; i < 2; i++) {
            g.raya(x - 11.5f, y + i * 8, x + 11.5f, y + i * 8, 2, e.perIco);
            g.ovalo(x + (i == 0 ? -4 : 5), y + i * 8, 3.4f, 3.4f, e.perIco);
        }
        g.familia(0);
    }

    static void frente(Lienzo g, Motor m, Estilo e, Guia guia) {
        g.familia(e.familia);
        if (!e.entero()) g.imagen(e.frente, e.fx, e.fy, e.fw, e.fh);
        int a = m.detalle;
        if (e.velR > 0 && guia.vel > .5) g.arco(CX, 360, e.velR, e.velW, 135, (float) (270 * Math.min(1, guia.vel / 140)), a);
        g.tecno(String.valueOf(Math.round(guia.vel)), CX, e.vy, e.tam, 1, e.disco);
        g.texto("km/h", CX, e.vy + e.tam * .5f + 7, 15, true, 1, Estilo.legible(Motor.mezcla(a, 0xFFFFFFFF, .15), e.discoFondo, e.disco));

        perilla(g, m, e, Motor.IR_X, 24, m.nav != null);
        perilla(g, m, e, Motor.RADAR_X, Iconos.RADAR, m.radares);
        if (!m.radares) {
            float x = Motor.RADAR_X, y = Motor.RADAR_Y;
            g.raya(x - 12, y + 13, x + 12, y - 13, 5.5f, e.perFondo);
            g.raya(x - 12, y + 13, x + 12, y - 13, 2.4f, e.perIco);
        }
        musica(g, m, e);
        abajo(g, m, e, guia);
        g.familia(0);
    }

    private static void perilla(Lienzo g, Motor m, Estilo e, float x, int icono, boolean si) {
        float y = Motor.RADAR_Y;
        int c = e.perIco;
        if (si && e.modo == 1) {
            g.ovalo(x, y, 24.5f, 24.5f, m.detalle);
            c = Estilo.encima(m.detalle);
        } else if (si) {
            g.arco(x, y, 26, 3, 0, 360, m.detalle);
            c = Estilo.legible(m.detalle, e.perFondo, e.perIco);
        }
        Iconos.dibujar(g, icono, "", x + (icono == Iconos.RADAR ? 1 : 0), y + (icono == 24 ? 1 : 0), 29, c);
    }

    /** x de los tres botones de la música. */
    static final float[] MUSICA = {174, 242, 310};

    private static void musica(Lienzo g, Motor m, Estilo e) {
        g.empezar();
        redondo(g, 50, 600, 86, 86, e.radioTapa);
        g.recortarTrazo();
        boolean hay = g.tapa(50, 600, 86, 86);
        if (!hay) {
            g.caja(50, 600, 86, 86, 0, e.discoFondo);
            Iconos.dibujar(g, 2, "", 92, 643, 44, e.disco);
        }
        g.volver();
        g.texto(Motor.corto(g, m.cancion == null ? "Música" : m.cancion, 20, 218), 152, 612, 20, true, 0, e.tinta);
        g.texto(Motor.corto(g, m.artista, 16, 236), 152, 636, 16, false, 0, e.suave);
        float y = 667;
        salto(g, MUSICA[0], y, -1, e.tinta);
        salto(g, MUSICA[2], y, 1, e.tinta);
        if (m.sonando) {
            g.caja(MUSICA[1] - 11, y - 14, 8, 28, 1.5f, e.tinta);
            g.caja(MUSICA[1] + 3, y - 14, 8, 28, 1.5f, e.tinta);
        } else {
            g.empezar();
            g.mover(MUSICA[1] - 11, y - 15); g.linea(MUSICA[1] + 14, y); g.linea(MUSICA[1] - 11, y + 15); g.cerrar();
            g.pintar(e.tinta);
        }
        if (m.avance >= 0) {
            g.raya(52, 694, 398, 694, 3.5f, e.suave & 0xFFFFFF | 0x55000000);
            g.raya(52, 694, (float) (52 + 346 * Math.min(1, m.avance)), 694, 3.5f, e.barra == Estilo.DETALLE ? m.detalle : e.barra);
        }
    }

    private static void salto(Lienzo g, float x, float y, int s, int c) {
        g.empezar();
        g.mover(x - s * 11, y - 12); g.linea(x + s * 8, y); g.linea(x - s * 11, y + 12); g.cerrar();
        g.pintar(c);
        g.raya(x + s * 11, y - 11, x + s * 11, y + 11, 3.6f, c);
    }

    private static void redondo(Lienzo g, float x, float y, float w, float h, float r) {
        g.mover(x + r, y);
        for (int k = 0; k < 4; k++) {
            float cx = k == 0 || k == 1 ? x + w - r : x + r, cy = k == 1 || k == 2 ? y + h - r : y + r;
            for (int i = 0; i <= 8; i++) {
                double a = Math.PI / 2 * (k - 1 + i / 8.);
                g.linea((float) (cx + r * Math.cos(a)), (float) (cy + r * Math.sin(a)));
            }
        }
        g.cerrar();
    }

    private static void abajo(Lienzo g, Motor m, Estilo e, Guia guia) {
        if (m.aviso != null) { g.texto(m.aviso, 1230, 644, 22, true, 2, e.tinta); return; }
        float x = 934, y = 646;
        Navegador n = m.nav;
        if (n != null) {
            Ruta.Maniobra q = n.proxima();
            int f = e.cartel == Estilo.DETALLE ? m.detalle : e.cartel, c = f >>> 24 < 9 ? m.detalle : e.cartel == Estilo.DETALLE ? Estilo.encima(f) : Estilo.legible(m.detalle, f, Estilo.encima(f));
            if (f >>> 24 > 8) g.caja(x - 37, y - 37, 74, 74, e.cartelR, f);
            Motor.giro(g, q, x, y, 52, c);
            g.tecno(Motor.distancia(Math.max(0, q.s - n.s)), 1230, 616, 32, 2, e.tinta);
            g.texto(Motor.corto(g, m.que(n, q), 21, 236), 1230, 649, 21, true, 2, e.tinta);
            g.texto(Motor.corto(g, m.radarCerca != null ? m.radar() : m.llegada(n), 18, 214), 1192, 680, 18, m.radarCerca != null, 2, m.radarCerca != null ? e.tinta : e.suave);
            m.parlante(g, 1213, 680, e.tinta);
            return;
        }
        g.texto(m.donde(), 1230, 606, 16, false, 2, e.suave);
        if (guia.nombre != null) g.texto(Motor.corto(g, guia.nombre, 27, 236), 1230, 632, 27, true, 2, e.tinta);
        if (m.radarCerca != null) {
            Iconos.dibujar(g, Iconos.RADAR, "", x, y, 48, e.tinta);
            g.texto(Motor.corto(g, m.radar(), 19, 250), 1230, 661, 19, true, 2, e.tinta);
        } else {
            if (guia.proxima != null) {
                String d = " a " + Motor.distancia(guia.distProxima);
                g.texto(Motor.corto(g, guia.proxima, 18, 250 - g.ancho(d, 18, true)) + d, 1230, 661, 18, true, 2, e.tinta);
            }
            brujula(g, m, e, x, y, guia.rumbo);
        }
        g.texto(m.hacia(), 1230, 686, 16, false, 2, e.suave);
    }

    private static void brujula(Lienzo g, Motor m, Estilo e, float x, float y, double rumbo) {
        g.ovalo(x, y, 33, 33, e.discoFondo);
        g.arco(x, y, 33, 1.6f, 0, 360, e.suave);
        double n = -rumbo;
        int norte = Estilo.legible(m.detalle, e.discoFondo, e.disco), sur = Motor.mezcla(e.discoFondo, e.disco, .55);
        for (int i = 0; i < 12; i++) {
            double a = n + i * Math.PI / 6;
            float s = (float) Math.sin(a), c = (float) -Math.cos(a), d = i % 3 == 0 ? 23 : 26;
            g.raya(x + s * d, y + c * d, x + s * 28, y + c * 28, i % 3 == 0 ? 2.2f : 1.3f, i == 0 ? norte : sur);
        }
        for (int i = 0; i < 2; i++) {
            float s = (float) Math.sin(n) * (i == 0 ? 1 : -1), c = (float) -Math.cos(n) * (i == 0 ? 1 : -1);
            g.empezar();
            g.mover(x + s * 19, y + c * 19); g.linea(x - c * 5.5f, y + s * 5.5f); g.linea(x + c * 5.5f, y - s * 5.5f); g.cerrar();
            g.pintar(i == 0 ? norte : sur);
        }
    }

    static void resaltar(Lienzo g, Motor m, Estilo e) {
        int luz = Tablero.luz(e.tinta) < .5 ? 0x26000000 : 0x2EFFFFFF, i = m.apretado;
        if (i == Motor.AJUSTES || i == Motor.RADARES || i == Motor.DESTINO) {
            if (i != Motor.DESTINO) g.ovalo(i == Motor.AJUSTES ? 1222 : Motor.RADAR_X, 44, 28, 28, luz);
        } else if (i >= Motor.ANTERIOR && i < Motor.CANCION) g.ovalo(MUSICA[i - Motor.ANTERIOR], 667, 30, 26, luz);
        else if (i < 6) g.ovalo(Motor.BOTON[i][0], Motor.BOTON[i][1], 74, 70, luz);
    }
}
