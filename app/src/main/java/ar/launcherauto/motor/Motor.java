package ar.launcherauto.motor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Dibuja la pantalla completa del launcher. No depende de Android, así se puede probar aparte. */
public final class Motor {
    static final float ALTO_BOTON = 158;
    public static final float[][] BOTON = new float[7][2];
    public static final int AJUSTES = 6, ANTERIOR = 7, PAUSA = 8, SIGUIENTE = 9, CANCION = 10, RADARES = 11, DESTINO = 12, SILENCIO = 13, VER = 14;
    static final float RADAR_X = 1142, RADAR_Y = 44, IR_X = 1062;
    /** El camino en marcha, o null. */
    public volatile Navegador nav;
    /** 0 en silencio, hasta 3. */
    public int volumen = 2;
    /** Qué pasa con el camino: "Buscando el camino…", o null. */
    public volatile String aviso;
    private static final float CX = 640, CY = 360, R = 299, AUTO_Y = 470;
    /** Cuánto se ve del mapa hacia cada lado del centro. */
    private float rx = R, ry = R;
    /** Cómo se ve la pantalla, o null para el aluminio de siempre. estiloNoche: el que lo reemplaza de noche, o null. */
    private volatile Estilo estilo, estiloNoche;

    public void vestir(Estilo e, Estilo deNoche) {
        estilo = e;
        estiloNoche = deNoche;
        vestido = e != null;
    }

    /** El que corresponde ahora. */
    public Estilo estilo() { return deNoche && estiloNoche != null ? estiloNoche : estilo; }

    /** Con el mapa de fondo, lo fijo se dibuja después del mapa. */
    public boolean entero() { return estilo != null && estilo.entero(); }

    private int color(int i, int normal) {
        Estilo e = estilo, n = estiloNoche;
        return e == null ? normal : n == null ? e.mapa[i] : mezcla(e.mapa[i], n.mapa[i], noche);
    }

    static {
        for (int i = 0; i < 6; i++) {
            float y = Tablero.Y0 + ALTO_BOTON * (i % 3 + .5f), x = Tablero.centro(y);
            BOTON[i][0] = i < 3 ? x : 2 * CX - x;
            BOTON[i][1] = y;
        }
        BOTON[6][0] = 1222;
        BOTON[6][1] = 44;
    }

    public int auto = 0xFF17335F, detalle = 0xFFF5A623, costura = 0xFFF5A623, cuero = 0xFF24262A, metal = 0xFFA9AFB6;
    /** Mapa oscuro y tablero más tenue. El paso de uno a otro es gradual en el mapa. */
    public boolean deNoche;
    private double noche = -1;
    /** Ícono de contorno de cada botón, o -1 para el original de la app. */
    public final int[] contorno = {-1, -1, -1, -1, -1, -1};
    public boolean relieve = true;
    public double lejania = 1;
    public String[] nombres = new String[6];
    public String hora = "", dia = "", fecha = "", estado = "";
    /** Grados afuera, o null si el auto no los informa. */
    public Integer temperatura;
    /** El radar que viene: {metros, máxima o 0, 1 si es cámara, 1 si voy pasado}, o null. */
    public double[] radarCerca;
    /** Hay una versión nueva para instalar. */
    public boolean hayNueva;
    public int colorEstado = 0xFFFFCA7B;
    public boolean internet;
    /** Todos los radares, para el mapa: {x, y, máxima o 0, 1 si es cámara}. */
    public volatile List<double[]> senales = new ArrayList<>();
    /** Estaciones de servicio, para el mapa. */
    public volatile List<Estacion> estaciones = new ArrayList<>();
    /** Avisos de radares prendidos. */
    public boolean radares;
    /** Botón apretado, o -1. */
    public int apretado = -1;
    // música
    public String cancion, artista = "";
    public boolean sonando;
    public double avance = -1;

    private final Mapa mapa;
    private final Guia guia;
    private double alto = 260, campo, kx;
    private double sR, cR, sP, cP, atras;

    public Motor(Mapa m, Guia g) { mapa = m; guia = g; }

    public static int mezcla(int a, int b, double t) {
        int r = 0xFF;
        for (int i = 16; i >= 0; i -= 8) r = r << 8 | (int) Math.round((a >> i & 255) * (1 - t) + (b >> i & 255) * t);
        return r;
    }

    int tintaMetal() { return Tablero.luz(metal) > .5 ? 0xFF14171B : 0xFFF6F7F9; }

    /** Si se está mostrando un camino, cambia lo que hace el panel de abajo. */
    static volatile boolean conCamino;
    private static volatile boolean vestido;

    public static int tocar(float x, float y) {
        if (x > 1182 && y < 88) return AJUSTES;
        if (x > 1102 && y < 88) return RADARES;
        if (x > 1016 && y < 88) return DESTINO;
        boolean der = x > CX;
        float u = der ? 2 * CX - x : x;
        if (u > Tablero.orilla(y, 0) || u < 10) return -1;
        if (y >= Tablero.Y0 && y < Tablero.Y1) return (int) ((y - Tablero.Y0) / ALTO_BOTON) + (der ? 3 : 0);
        if (y < Tablero.Z0) return -1;
        if (der) return !conCamino ? DESTINO : x > 1150 && y > 655 ? SILENCIO : VER;
        if (vestido) return y < 646 || u < 142 || u > 352 ? CANCION : u < 208 ? ANTERIOR : u < 276 ? PAUSA : SIGUIENTE;
        return y < 636 ? CANCION : u < 136 ? ANTERIOR : u < 236 ? PAUSA : u < 350 ? SIGUIENTE : CANCION;
    }

    /** Lo que no se mueve: cuero, costuras, aluminio y botones. x0..x1 e y0..y1 es lo visible. */
    public void fondo(Lienzo g, float x0, float y0, float x1, float y1) {
        Estilo e = estilo();
        if (e == null) Tablero.fondo(g, this, x0, y0, x1, y1);
        else Vestido.fondo(g, this, e);
    }

    static String corto(Lienzo g, String s, float tam, float max) {
        if (g.ancho(s, tam, true) <= max) return s;
        while (s.length() > 1 && g.ancho(s + "…", tam, true) > max) s = s.substring(0, s.length() - 1);
        return s.trim() + "…";
    }

    /** Altura de la cámara en metros según la velocidad. */
    static double altura(double v) {
        double[][] z = {{0, 230}, {36, 230}, {44, 320}, {60, 345}, {80, 600}, {90, 1300}, {100, 2200}, {130, 2800}};
        for (int i = 1; i < z.length; i++)
            if (v <= z[i][0]) return z[i - 1][1] + (z[i][1] - z[i - 1][1]) * (v - z[i - 1][0]) / (z[i][0] - z[i - 1][0]);
        return 2800;
    }

    /** Cuánto mira la cámara hacia abajo, en grados: en ruta se acuesta para ver más adelante. */
    static double caida(double v) { return 52 - 12 * Math.max(0, Math.min(1, (v - 86) / 16)); }

    // ---- cámara ----
    private static final double F = 1100;
    /** Hacia dónde mira la cámara: normalmente, el auto. pie: a qué altura de la pantalla queda ese punto. */
    private double camX, camY, camR, inclina = Math.toRadians(52), pie = AUTO_Y;
    private double altoAuto = 260, inclinaAuto = Math.toRadians(52);

    // ---- mirar la próxima maniobra ----
    private volatile Ruta.Maniobra mira;
    private Navegador miraDe;
    private double miraResta, miraAlto;

    /** Lleva el mapa a la próxima maniobra unos segundos, o lo devuelve al auto. */
    public void mirar() {
        Navegador n = nav;
        if (mira != null || n == null || n.llego) { mira = null; return; }
        miraDe = n;
        miraResta = 9;
        miraAlto = 0;
        mira = n.proxima();
    }

    public boolean mirando() { return mira != null; }

    private static final String[] ACCION = {"doblá a la derecha", "doblá a la izquierda", "mantenete a la derecha", "mantenete a la izquierda", "pegá la vuelta", "rotonda", "llegás a destino"};

    private void apuntar(double dt) {
        altoAuto += (Math.min(3200, altura(guia.vel) * lejania) - altoAuto) * Math.min(1, dt * 1.4);
        double caida = caida(guia.vel);
        inclinaAuto += (Math.toRadians(entero() ? Math.max(44, caida) : caida) - inclinaAuto) * Math.min(1, dt * 1.4);
        Ruta.Maniobra m = mira;
        if (m != null) {
            miraResta -= dt;
            if (miraResta <= 0 || nav != miraDe || miraDe.llego || miraDe.proxima() != m) m = mira = null;
        }
        if (m == null) {
            if (pie != AUTO_Y) reloj = 0;
            camX = guia.x;
            camY = guia.y;
            camR = guia.rumbo;
            alto = altoAuto;
            inclina = inclinaAuto;
            pie = AUTO_Y;
            return;
        }
        Ruta r = miraDe.ruta;
        double[] p = r.punto(m.s);
        double meta = m.tipo == Ruta.ROTONDA || r.calle[r.indice(Math.max(0, m.s - 1)) + 1].clase < 2 ? 420 : 280;
        if (miraAlto == 0) { miraAlto = meta * 2.2; reloj = 0; }
        miraAlto += (meta - miraAlto) * Math.min(1, dt * 2.5);
        camX = p[0];
        camY = p[1];
        camR = r.punto(Math.max(0, m.s - 25))[2];
        alto = miraAlto;
        inclina = Math.toRadians(62);
        pie = CY + 25;
    }

    /** Un cartel parado en el punto exacto de cada radar, con la máxima. */
    private void senales(Lienzo g) {
        List<float[]> l = new ArrayList<>();
        float r = alto > 1500 ? 17 : alto > 700 ? 20 : 25;
        for (double[] s : senales) {
            double x = mx(s[0]), y = my(s[1]);
            if (Math.abs(x) > alto * 3.2 || Math.abs(y) > alto * 3.2 || x * sR + y * cR < -atras * .8) continue;
            ver(x, y, 0);
            if (Math.hypot((sx - CX) / rx, (sy - CY) / ry) < 1.05) l.add(new float[]{sx, sy, (float) s[2], (float) s[3]});
        }
        l.sort((a, b) -> Float.compare(b[1], a[1])); // si se tapan, queda el más cercano
        List<float[]> van = new ArrayList<>();
        for (float[] a : l) {
            boolean libre = true;
            for (float[] b : van) if (Math.hypot(a[0] - b[0], a[1] - b[1]) < r * 1.5) libre = false;
            if (libre) van.add(a);
        }
        surtidores(g, van, Math.max(r, 22));
        for (int i = van.size() - 1; i >= 0; i--) {
            float[] a = van.get(i);
            float x = a[0], y = a[1] - r * 2.3f;
            g.ovalo(x, a[1], r * .5f, r * .26f, 0x66000000);
            g.raya(x, a[1], x, y, r * .22f, 0xFF14171B);
            g.ovalo(x, a[1], r * .2f, r * .15f, 0xFFD8232A);
            g.ovalo(x, y, r + 2, r + 2, 0xFF14171B);
            g.ovalo(x, y, r, r, 0xFFD8232A);
            g.ovalo(x, y, r * .76f, r * .76f, 0xFFFFFFFF);
            if (a[2] > 0) g.texto("" + (int) a[2], x, y, r * (a[2] > 99 ? .78f : 1), true, 1, 0xFF14171B);
            else Iconos.dibujar(g, Iconos.RADAR, "", x, y, r * 1.1f, 0xFF14171B);
        }
    }

    /** Estaciones de servicio: un surtidor y la marca. Si no entran todas, quedan las más cercanas; los radares van primero. */
    private void surtidores(Lienzo g, List<float[]> radares, float r) {
        if (alto > 1000 && campo < .3) return; // de lejos, en la ciudad serían un amontonamiento
        List<Object[]> l = new ArrayList<>();
        for (Estacion e : estaciones) {
            double x = mx(e.x), y = my(e.y);
            if (Math.abs(x) > alto * 3 || Math.abs(y) > alto * 3 || x * sR + y * cR < -atras * .5) continue;
            ver(x, y, 0);
            if (Math.hypot((sx - CX) / rx, (sy - CY) / ry) < .97) l.add(new Object[]{sx, sy, e.marca});
        }
        l.sort((a, b) -> Float.compare((float) b[1], (float) a[1]));
        List<float[]> van = new ArrayList<>();
        float h = r * 1.25f, t = r * .78f;
        for (Object[] a : l) {
            String s = (String) a[2];
            float w = h + (s.isEmpty() ? 0 : g.ancho(s, t, true) + r * .5f), x = (float) a[0] - w / 2, y = (float) a[1] - h - r * .45f;
            boolean libre = true;
            for (float[] b : van) if (x < b[0] + b[2] + 4 && b[0] < x + w + 4 && y < b[1] + h + 4 && b[1] < y + h + 4) libre = false;
            for (float[] b : radares) if (b[0] + r > x && b[0] - r < x + w && b[1] > y && b[1] - r * 3.4f < y + h) libre = false;
            if (!libre) continue;
            van.add(new float[]{x, y, w});
            g.raya((float) a[0], (float) a[1], (float) a[0], y + h, r * .16f, 0xFF0F4C3A);
            g.caja(x - 1.5f, y - 1.5f, w + 3, h + 3, h * .3f, 0xFFFFFFFF);
            g.caja(x, y, w, h, h * .26f, 0xFF12694F);
            Iconos.dibujar(g, Iconos.COMBUSTIBLE, "", x + h / 2, y + h / 2, h * .72f, 0xFFFFFFFF);
            if (!s.isEmpty()) g.texto(s, x + h * .96f, y + h / 2, t, true, 0, 0xFFFFFFFF);
            if (van.size() >= 12) break;
        }
    }

    /** La flecha pintada sobre la calle, y qué hay que hacer. */
    private void maniobra(Lienzo g) {
        Ruta.Maniobra m = mira;
        if (m == null) return;
        Ruta r = miraDe.ruta;
        if (m.tipo != Ruta.LLEGADA) {
            double fin = m.s + 26;
            if (m.tipo == Ruta.ROTONDA) {
                int i = r.indice(m.s) + 1;
                while (i < r.x.length - 1 && r.calle[i].rotonda) i++;
                fin = r.metros[i - 1] + 26;
            }
            fin = Math.min(r.largo(), fin);
            double w = Math.max(1.8, 4.2 / escala);
            for (int capa = 0; capa < 2; capa++) {
                double a = capa == 0 ? w * 1.7 : w;
                g.empezar();
                double[] q = r.punto(Math.max(0, m.s - 30));
                for (double s = Math.max(0, m.s - 30) + 2; s <= fin; s += 2) {
                    double[] b = r.punto(s);
                    double ax = mx(q[0]), ay = my(q[1]), bx = mx(b[0]), by = my(b[1]), l = Math.hypot(bx - ax, by - ay);
                    if (l > 0) {
                        double nx = (by - ay) / l * a, ny = -(bx - ax) / l * a;
                        ver(ax - nx, ay - ny, 0); t[0] = sx; t[1] = sy;
                        ver(bx - nx, by - ny, 0); t[2] = sx; t[3] = sy;
                        ver(bx + nx, by + ny, 0); t[4] = sx; t[5] = sy;
                        ver(ax + nx, ay + ny, 0); t[6] = sx; t[7] = sy;
                        cuatro(g);
                        redondel(g, bx, by, a);
                    }
                    q = b;
                }
                // la punta
                double px = mx(q[0]), py = my(q[1]), si = Math.sin(q[2]), co = Math.cos(q[2]), e = a * 2.6, atrasa = capa == 0 ? w * .9 : 0;
                double[][] v = {{-atrasa, e}, {w * 5 + atrasa * 1.3, 0}, {-atrasa, -e}};
                for (int i = 0; i < 3; i++) {
                    ver(px + si * v[i][0] - co * v[i][1], py + co * v[i][0] + si * v[i][1], 0);
                    if (i == 0) g.mover(sx, sy); else g.linea(sx, sy);
                }
                g.cerrar();
                g.pintar(capa == 0 ? 0xFF14171B : 0xFFFFFFFF);
            }
        }
        if (Math.hypot(mx(guia.x), my(guia.y)) < alto) { // el auto, si entra
            ver(mx(guia.x), my(guia.y), 0);
            g.ovalo(sx, sy, 13, 13, 0xFFFFFFFF);
            g.ovalo(sx, sy, 9, 9, auto);
        }
        String s = "En " + distancia(miraDe.hasta(m)) + ", " + (m.tipo == Ruta.ROTONDA ? "rotonda, salida " + m.salida : ACCION[m.tipo]);
        float w = g.ancho(s, 21, true) + 36;
        g.caja(CX - w / 2, 126, w, 42, 21, 0xEE14171B);
        g.texto(s, CX, 147, 21, true, 1, 0xFFFFFFFF);
    }


    private float sx, sy;

    /** Punto del mundo, en metros respecto del auto, a la pantalla. */
    private void ver(double mx, double my, double z) {
        double f = mx * sR + my * cR + atras, h = alto - z, q = f * cP + h * sP;
        if (q < 5) q = 5;
        sx = (float) (CX + F * (mx * cR - my * sR) / q);
        sy = (float) (CY - F * (f * sP - h * cP) / q);
    }

    private double mx(double x) { return (x - camX) * kx; }
    private double my(double y) { return (y - camY) * Guia.KY; }

    private final float[] t = new float[8];

    private void cuatro(Lienzo g) {
        float a = Math.min(Math.min(t[0], t[2]), Math.min(t[4], t[6])), b = Math.max(Math.max(t[0], t[2]), Math.max(t[4], t[6]));
        float c = Math.min(Math.min(t[1], t[3]), Math.min(t[5], t[7])), d = Math.max(Math.max(t[1], t[3]), Math.max(t[5], t[7]));
        if (b < CX - rx || a > CX + rx || d < CY - ry || c > CY + ry) return;
        g.mover(t[0], t[1]);
        for (int i = 2; i < 8; i += 2) g.linea(t[i], t[i + 1]);
        g.cerrar();
    }

    private void cinta(Lienzo g, Calle c, double w) {
        double ax = mx(c.x[0]), ay = my(c.y[0]);
        redondel(g, ax, ay, w);
        for (int i = 1; i < c.x.length; i++) {
            double bx = mx(c.x[i]), by = my(c.y[i]), l = Math.hypot(bx - ax, by - ay);
            if (l > 0) {
                double nx = (by - ay) / l * w, ny = -(bx - ax) / l * w;
                ver(ax - nx, ay - ny, 0); t[0] = sx; t[1] = sy;
                ver(bx - nx, by - ny, 0); t[2] = sx; t[3] = sy;
                ver(bx + nx, by + ny, 0); t[4] = sx; t[5] = sy;
                ver(ax + nx, ay + ny, 0); t[6] = sx; t[7] = sy;
                cuatro(g);
            }
            redondel(g, bx, by, w);
            ax = bx;
            ay = by;
        }
    }

    private void redondel(Lienzo g, double x, double y, double w) {
        if (w * escala < 2.5) return;
        ver(x, y, 0);
        if (sx < CX - R - 40 || sx > CX + R + 40 || sy < CY - R - 40 || sy > CY + R + 40) return;
        for (int i = 0; i < 8; i++) {
            ver(x + w * Math.sin(i * Math.PI / 4), y + w * Math.cos(i * Math.PI / 4), 0);
            if (i == 0) g.mover(sx, sy); else g.linea(sx, sy);
        }
        g.cerrar();
    }

    /** Píxeles por metro donde está el auto. */
    private double escala;
    private static final double[] ANCHO = {9, 7.5, 7, 6.5, 5, 4.5, 2.4, 2.6};

    private double ancho(int clase) {
        double min = alto > 800 ? new double[]{9, 7.5, 5, 4, 2, 3, 0, 1.5}[clase] : new double[]{13, 13, 12.5, 12, 11, 8, 3, 3}[clase];
        return Math.max(ANCHO[clase], min / escala);
    }

    private int tinte(int dia, int noc) { return mezcla(dia, noc, noche); }

    private void poligono(Lienzo g, Mapa.Area a, double z, double dx, double dy) {
        for (int i = 0; i < a.x.length; i++) {
            ver(mx(a.x[i]) + dx, my(a.y[i]) + dy, z);
            if (i == 0) g.mover(sx, sy); else g.linea(sx, sy);
        }
        g.cerrar();
    }

    /** Paredes que miran a la cámara. lado 0: las de frente; 1: las de costado. */
    private void paredes(Lienzo g, Mapa.Area a, int lado) {
        int n = a.x.length;
        double ex = -sR * atras, ey = -cR * atras;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            double ax = mx(a.x[i]), ay = my(a.y[i]), bx = mx(a.x[j]), by = my(a.y[j]), nx = by - ay, ny = ax - bx;
            if (nx * (ex - ax) + ny * (ey - ay) <= 0) continue;
            double frente = -(nx * sR + ny * cR), costado = Math.abs(nx * cR - ny * sR);
            if (frente > costado != (lado == 0)) continue;
            ver(ax, ay, 0); t[0] = sx; t[1] = sy;
            ver(bx, by, 0); t[2] = sx; t[3] = sy;
            ver(bx, by, a.altura); t[4] = sx; t[5] = sy;
            ver(ax, ay, a.altura); t[6] = sx; t[7] = sy;
            cuatro(g);
        }
    }

    /** Un cuadro completo encima del fondo. */
    public void cuadro(Lienzo g, double dt) {
        mapa(g, dt);
        frente(g);
    }

    public void mapa(Lienzo g, double dt) {
        Estilo e = estilo();
        boolean entero = e != null && e.entero();
        rx = entero ? 840 : e != null && e.fw > 600 ? 352 : R;
        ry = entero ? 420 : rx;
        double meta = deNoche ? 1 : 0;
        noche = noche < 0 ? meta : noche + Math.max(-dt / 2, Math.min(dt / 2, meta - noche));
        if (nav != null) nav.entre(dt);
        apuntar(dt);
        kx = 111320 / Mapa.UNI * Math.cos(Math.toRadians(camY / Mapa.UNI - 90));
        double p = inclina - Math.atan((pie - CY) / F);
        sP = Math.sin(p);
        cP = Math.cos(p);
        atras = alto / Math.tan(inclina);
        escala = F * Math.sin(inclina) / alto;
        sR = Math.sin(camR);
        cR = Math.cos(camR);

        if (!entero) g.recortarCirculo(CX, CY, rx);
        dibujarMapa(g, dt);
        luces(dt);
        if (mira == null) dibujarAuto(g);
        senales(g); // encima del auto: a alta velocidad lo taparía justo antes de llegar
        if (mira != null) maniobra(g);
        if (rx == R) for (int i = 0; i < 5; i++) g.arco(CX, CY, R - 2 - i * 3, 5, 0, 360, (40 - i * 8) << 24);
        if (!entero) g.volver();
    }

    public void frente(Lienzo g) {
        Estilo e = estilo();
        conCamino = nav != null;
        if (e != null) {
            Vestido.frente(g, this, e, guia);
            g.familia(e.familia);
            int estadoC = colorEstado != 0xFF8BE0AB ? Tablero.luz(e.ok) < .5 ? 0xFF8A4B00 : colorEstado : e.ok;
            cabecera(g, e.arriba, e.arribaS, estadoC, internet ? e.ok : e.arribaS);
            g.familia(0);
            if (apretado >= 0) Vestido.resaltar(g, this, e);
            return;
        }
        g.arco(CX, CY, 304, 6, 135, 270, mezcla(0xFF0B0D10, detalle, .22));
        if (guia.vel > .5) g.arco(CX, CY, 304, 6, 135, (float) (270 * Math.min(1, guia.vel / 140)), detalle);
        velocidad(g);
        cabecera(g, 0xFFF6F7F9, 0xFFD5D8DD, colorEstado, internet ? 0xFF8BE0AB : 0xFFB0AEA8);
        radar(g);
        ir(g);
        musica(g);
        ubicacion(g);
        if (apretado >= 0) resaltar(g);
    }

    /** Hora, fecha, temperatura, internet y GPS. */
    private void cabecera(Lienzo g, int tinta, int suave, int cEstado, int ci) {
        g.tecno(hora, 34, 46, 62, 0, tinta);
        float x = 34 + g.anchoTecno(hora, 62) + 20;
        g.tecno(dia, x, 32, 23, 0, tinta);
        g.tecno(fecha, x, 59, 18, 0, suave);
        if (temperatura != null) {
            x += Math.max(g.anchoTecno(dia, 23), g.anchoTecno(fecha, 18)) + 30;
            // termómetro
            int t = temperatura <= 8 ? 0xFF7CC4FF : temperatura >= 28 ? 0xFFFF8A5C : 0xFFFFCA7B;
            g.raya(x, 31, x, 54, 11, mezcla(tinta, 0xFF888888, .12));
            g.ovalo(x, 58, 9, 9, mezcla(tinta, 0xFF888888, .12));
            g.raya(x, 31, x, 54, 6.5f, 0xFF14171B);
            g.ovalo(x, 58, 6, 6, t);
            g.raya(x, (float) (52 - Math.max(0, Math.min(1, (temperatura + 5) / 45.0)) * 18), x, 58, 4, t);
            g.tecno(temperatura + "°", x + 17, 46, 34, 0, tinta);
        }
        g.texto(estado, 1018, 45, 20, true, 2, cEstado);
        x = 1018 - g.ancho(estado, 20, true) - 32;
        for (int i = 0; i < 3; i++) g.arco(x, 54, 6 + i * 7, 3.2f, 225, 90, ci);
        g.ovalo(x, 53, 2.8f, 2.8f, ci);
        if (!internet) g.raya(x - 12, 57, x + 12, 32, 3, 0xFFFF7A6E);
        if (hayNueva) {
            g.ovalo(BOTON[6][0] + 21, BOTON[6][1] - 21, 9, 9, 0xFF14171B);
            g.ovalo(BOTON[6][0] + 21, BOTON[6][1] - 21, 7, 7, 0xFFFF6257);
        }
    }

    private void velocidad(Lienzo g) {
        float y = 632;
        g.ovalo(CX, y + 4, 65, 65, 0x66000000);
        g.ovalo(CX, y, 62, 62, mezcla(metal, 0xFFFFFFFF, .45));
        g.ovalo(CX, y + 1, 59.5f, 59.5f, mezcla(metal, 0xFF000000, .35));
        g.ovalo(CX, y, 57, 57, 0xFF0F1115);
        g.tecno(guia.velocidad(), CX, y - 8, 56, 1, 0xFFFFFFFF);
        g.texto("km/h", CX, y + 30, 18, true, 1, mezcla(detalle, 0xFFFFFFFF, .35));
    }

    /** El botón de los avisos: encendido se ilumina con el color de los detalles. */
    private void radar(Lienzo g) {
        float x = RADAR_X, y = RADAR_Y;
        if (radares) {
            g.ovalo(x, y, 24, 24, 0xFF14171B);
            g.arco(x, y, 24, 3, 0, 360, detalle);
            Iconos.dibujar(g, Iconos.RADAR, "", x + 1, y, 30, mezcla(detalle, 0xFFFFFFFF, .25));
        } else {
            Iconos.dibujar(g, Iconos.RADAR, "", x + 1, y, 30, tintaMetal());
            g.raya(x - 13, y + 14, x + 13, y - 14, 6, metal);
            g.raya(x - 13, y + 14, x + 13, y - 14, 3, tintaMetal());
        }
    }

    /** El botón para elegir a dónde ir. */
    private void ir(Lienzo g) {
        boolean si = nav != null;
        if (si) {
            g.ovalo(IR_X, RADAR_Y, 24, 24, 0xFF14171B);
            g.arco(IR_X, RADAR_Y, 24, 3, 0, 360, detalle);
        }
        Iconos.dibujar(g, 24, "", IR_X, RADAR_Y + 1, 30, si ? mezcla(detalle, 0xFFFFFFFF, .25) : tintaMetal());
    }

    private void resaltar(Lienzo g) {
        int luz = Tablero.luz(metal) > .5 ? 0x33000000 : 0x33FFFFFF;
        if (apretado == AJUSTES) { g.ovalo(BOTON[6][0], BOTON[6][1], 29, 29, luz); return; }
        if (apretado == DESTINO || apretado == SILENCIO) return;
        if (apretado == RADARES) { g.ovalo(RADAR_X, RADAR_Y, 29, 29, luz); return; }
        if (apretado >= ANTERIOR) {
            if (apretado < CANCION) g.ovalo(90 + (apretado - ANTERIOR) * 100, 662, 28, 28, 0x55FFFFFF);
            return;
        }
        int f = apretado % 3;
        float a = Tablero.Y0 + f * ALTO_BOTON;
        Tablero.trazar(g, Tablero.placa(apretado > 2, a + (f == 0 ? 0 : 2), a + ALTO_BOTON - (f == 2 ? 0 : 2), -Tablero.BISEL));
        g.pintar(luz);
    }

    private void musica(Lienzo g) {
        int tinta = tintaMetal();
        Tablero.trazar(g, Tablero.placa(false, Tablero.Z0, Tablero.Z1, -Tablero.BISEL));
        g.recortarTrazo();
        boolean hay = g.tapa(Tablero.AFUERA, Tablero.Z0, 420, Tablero.Z1 - Tablero.Z0);
        if (hay) {
            g.caja(Tablero.AFUERA, Tablero.Z0, 480, 122, 0, 0x73000000);
            tinta = 0xFFFFFFFF;
        }
        g.volver();
        g.texto(corto(g, cancion == null ? "Música" : cancion, 23, 288), 54, 606, 23, true, 0, tinta);
        g.texto(corto(g, artista, 18, 300), 54, 630, 18, false, 0, tinta);
        float y = 662;
        flecha(g, 92, y, -1, tinta);
        flecha(g, 288, y, 1, tinta);
        if (sonando) {
            g.caja(178, y - 16, 9, 32, 2, tinta);
            g.caja(193, y - 16, 9, 32, 2, tinta);
        } else {
            g.empezar();
            g.mover(179, y - 18); g.linea(207, y); g.linea(179, y + 18); g.cerrar();
            g.pintar(tinta);
        }
        if (avance >= 0) {
            g.raya(56, 692, 420, 692, 4, 0x66FFFFFF);
            float q = (float) (56 + 364 * Math.min(1, avance));
            g.raya(56, 692, q, 692, 4, detalle);
            g.ovalo(q, 692, 6, 6, 0xFFFFFFFF);
        }
    }

    private static void flecha(Lienzo g, float x, float y, int s, int c) {
        g.empezar();
        for (int i = -1; i < 1; i++) {
            float a = x + s * (i * 16 + 6);
            // mismo sentido de giro para los dos lados
            g.mover(a - s * 8, y - 13); g.linea(a + s * 9, y); g.linea(a - s * 8, y + 13); g.cerrar();
        }
        g.pintar(c);
        g.raya(x + s * 18, y - 12, x + s * 18, y + 12, 4, c);
    }

    private static final String[] RUMBOS = {"norte", "noreste", "este", "sudeste", "sur", "sudoeste", "oeste", "noroeste"};

    private void ubicacion(Lienzo g) {
        int tinta = tintaMetal(), suave = mezcla(tinta, metal, .18);
        if (aviso != null) {
            g.texto(aviso, 1224, 640, 22, true, 2, tinta);
            return;
        }
        if (nav != null) { camino(g, nav, tinta, suave); return; }
        g.texto(donde(), 1224, 602, 17, false, 2, suave);
        if (guia.nombre != null) g.texto(corto(g, guia.nombre, 30, 290), 1224, 631, 30, true, 2, tinta);
        if (radarCerca != null) {
            Iconos.dibujar(g, Iconos.RADAR, "", 916, 662, 48, tinta);
            g.texto(radar(), 1224, 664, 21, true, 2, tinta);
        } else {
            if (guia.proxima != null) {
                String d = " a " + distancia(guia.distProxima);
                g.texto(corto(g, guia.proxima, 20, 262 - g.ancho(d, 20, true)) + d, 1224, 661, 20, true, 2, tinta);
            }
            brujula(g, 916, 660);
        }
        g.texto(hacia(), 1224, 686, 17, false, 2, suave);
    }

    String donde() { return guia.nombre != null ? "Vas por" : guia.actual != null ? "Calle sin nombre" : guia.hayPosicion ? "Fuera de la calle" : "Esperando al GPS"; }

    String hacia() { return "Hacia el " + RUMBOS[Math.floorMod((int) Math.round(Math.toDegrees(guia.rumbo) / 45), 8)]; }

    String que(Navegador n, Ruta.Maniobra m) { return m.tipo == Ruta.LLEGADA ? n.ruta.destino : m.nombre != null ? m.nombre : m.tipo == Ruta.ROTONDA ? "Salida " + m.salida : ""; }

    /** A qué hora se llega y cuánto falta. */
    String llegada(Navegador n) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.add(java.util.Calendar.SECOND, (int) n.segundos());
        return String.format(java.util.Locale.ROOT, "%d:%02d", c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE)) + " · " + distancia(n.falta());
    }

    String radar() {
        return (radarCerca[2] > 0 ? "Cámara a " : "Radar a ") + distancia(radarCerca[0]) + (radarCerca[1] > 0 ? " · máx. " + (int) radarCerca[1] : "");
    }

    /** Próximo giro, cuánto falta y a qué hora se llega. */
    private void camino(Lienzo g, Navegador n, int tinta, int suave) {
        Ruta.Maniobra m = n.proxima();
        g.caja(884, 616, 74, 74, 16, 0xFF14171B);
        giro(g, m, 921, 653, 52, mezcla(detalle, 0xFFFFFFFF, .2));
        g.tecno(distancia(n.hasta(m)), 1224, 610, 32, 2, tinta);
        g.texto(corto(g, que(n, m), 22, 250), 1224, 643, 22, true, 2, tinta);
        g.texto(radarCerca != null ? radar() : llegada(n), 1186, 678, 19, radarCerca != null, 2, radarCerca != null ? tinta : suave);
        parlante(g, 1207, 678, tinta);
    }

    /** Tocarlo silencia las indicaciones. */
    void parlante(Lienzo g, float x, float y, int tinta) {
        g.empezar();
        g.mover(x - 9, y - 4); g.linea(x - 4, y - 4); g.linea(x + 2, y - 10); g.linea(x + 2, y + 10); g.linea(x - 4, y + 4); g.linea(x - 9, y + 4); g.cerrar();
        g.pintar(tinta);
        if (volumen == 0) {
            g.raya(x + 7, y - 5, x + 16, y + 5, 2.6f, tinta);
            g.raya(x + 16, y - 5, x + 7, y + 5, 2.6f, tinta);
        } else for (int i = 0; i < volumen; i++) g.arco(x + 2, y, 6 + i * 5, 2.2f, -42, 84, tinta);
    }

    /** Flecha de la maniobra. */
    static void giro(Lienzo g, Ruta.Maniobra m, float x, float y, float l, int c) {
        float e = l / 48, w = 5.2f * e;
        int d = m.tipo == Ruta.IZQUIERDA || m.tipo == Ruta.MANTENER_I ? -1 : 1;
        switch (m.tipo) {
            case Ruta.DERECHA: case Ruta.IZQUIERDA:
                g.raya(x - d * 11 * e, y + 19 * e, x - d * 11 * e, y - 1 * e, w, c);
                g.arco(x - d * 3 * e, y - 1 * e, 8 * e, w, d > 0 ? 180 : 270, 90, c);
                g.raya(x - d * 3 * e, y - 9 * e, x + d * 14 * e, y - 9 * e, w, c);
                punta(g, x + d * 21 * e, y - 9 * e, d, 0, 11 * e, c);
                break;
            case Ruta.MANTENER_D: case Ruta.MANTENER_I:
                g.raya(x - d * 5 * e, y + 19 * e, x - d * 5 * e, y + 3 * e, w, c);
                g.raya(x - d * 5 * e, y + 3 * e, x + d * 8 * e, y - 12 * e, w, c);
                punta(g, x + d * 13 * e, y - 18 * e, d * .66f, -.75f, 11 * e, c);
                break;
            case Ruta.EN_U:
                g.raya(x + 11 * e, y + 19 * e, x + 11 * e, y - 5 * e, w, c);
                g.arco(x, y - 5 * e, 11 * e, w, 180, 180, c);
                g.raya(x - 11 * e, y - 5 * e, x - 11 * e, y + 7 * e, w, c);
                punta(g, x - 11 * e, y + 15 * e, 0, 1, 11 * e, c);
                break;
            case Ruta.ROTONDA:
                g.arco(x, y - 2 * e, 17 * e, w * .8f, 0, 360, c);
                g.tecno(String.valueOf(m.salida), x, y - 2 * e, 22 * e, 1, c);
                break;
            default:
                // bandera
                g.raya(x - 10 * e, y + 19 * e, x - 10 * e, y - 17 * e, w * .8f, c);
                g.empezar();
                g.mover(x - 9 * e, y - 18 * e); g.linea(x + 16 * e, y - 11 * e); g.linea(x - 9 * e, y - 2 * e); g.cerrar();
                g.pintar(c);
        }
    }

    private static void punta(Lienzo g, float x, float y, float dx, float dy, float l, int c) {
        g.empezar();
        g.mover(x, y);
        g.linea(x - dx * l - dy * l * .85f, y - dy * l + dx * l * .85f);
        g.linea(x - dx * l + dy * l * .85f, y - dy * l - dx * l * .85f);
        g.cerrar();
        g.pintar(c);
    }

    /** Brújula: la aguja de color marca siempre el norte. */
    private void brujula(Lienzo g, float x, float y) {
        g.ovalo(x, y + 2, 33, 33, 0x60000000);
        g.ovalo(x, y, 32, 32, mezcla(metal, 0xFFFFFFFF, .5));
        g.ovalo(x, y, 29.5f, 29.5f, 0xFF14171B);
        double n = -guia.rumbo;
        for (int i = 0; i < 12; i++) {
            double a = n + i * Math.PI / 6;
            float s = (float) Math.sin(a), c = (float) -Math.cos(a), d = i % 3 == 0 ? 21 : 24;
            g.raya(x + s * d, y + c * d, x + s * 26, y + c * 26, i % 3 == 0 ? 2.4f : 1.4f, i == 0 ? detalle : 0xFF9AA1A9);
        }
        for (int i = 0; i < 2; i++) {
            float s = (float) Math.sin(n) * (i == 0 ? 1 : -1), c = (float) -Math.cos(n) * (i == 0 ? 1 : -1);
            g.empezar();
            g.mover(x + s * 18, y + c * 18); g.linea(x - c * 5.5f, y + s * 5.5f); g.linea(x + c * 5.5f, y - s * 5.5f); g.cerrar();
            g.pintar(i == 0 ? detalle : 0xFFC9CED4);
        }
        g.ovalo(x, y, 2.6f, 2.6f, 0xFF14171B);
    }

    public static String distancia(double m) {
        return m < 1000 ? (m < 100 ? Math.round(m / 5) * 5 : Math.round(m / 10) * 10) + " m" : String.format(java.util.Locale.GERMANY, "%.1f km", m / 1000);
    }

    // ---- mapa ----
    private void dibujarMapa(Lienzo g, double dt) {
        // el pedazo de suelo que entra en la pantalla: se pide sólo eso
        double p = Math.atan2(sP, cP), arriba = Math.max(.2, p - Math.atan(ry / F)), lejos = alto / Math.tan(arriba) - atras, detras = Math.max(0, atras - alto / Math.tan(p + Math.atan(ry / F)));
        double largo = (lejos + detras) / 2 + 60, medio = (lejos - detras) / 2, costado = Math.min(alto * 1.5 + 120, rx / F * alto / Math.sin(arriba) + 60);
        double qx = camX + sR * medio / kx, qy = camY + cR * medio / Guia.KY;
        double lx = (Math.abs(sR) * largo + Math.abs(cR) * costado) / kx, ly = (Math.abs(cR) * largo + Math.abs(sR) * costado) / Guia.KY;
        // que no pida más cuadros de los que se guardan
        double sobra = (2 * lx / mapa.LADO + 1) * (2 * ly / mapa.LADO + 1) / 34;
        if (sobra > 1) { lx /= Math.sqrt(sobra); ly /= Math.sqrt(sobra); }
        List<Calle> cs = mapa.cerca(qx, qy, lx, ly);
        List<Mapa.Area> as = alto < 1000 ? mapa.areas(qx, qy, lx, ly) : new ArrayList<Mapa.Area>();
        int urbanas = 0;
        double k3 = 260 / kx, k4 = 260 / Guia.KY;
        for (Calle c : cs)
            if (c.clase == 4 && c.nombre != null && c.x1 > camX - k3 && c.x0 < camX + k3 && c.y1 > camY - k4 && c.y0 < camY + k4) urbanas++;
        campo += ((urbanas < 3 ? 1 : 0) - campo) * Math.min(1, dt * .8);
        g.caja(CX - rx, CY - ry, 2 * rx, 2 * ry, 0, color(0, tinte(mezcla(0xFFE6EBF2, 0xFFE3EBD9, campo), mezcla(0xFF20262D, 0xFF222B24, campo))));

        // lo que se ve, sin repetir el cálculo en cada capa
        List<Mapa.Area> casas = new ArrayList<>();
        for (int tipo = 1; tipo < 3; tipo++) {
            boolean algo = false;
            for (Mapa.Area a : as) {
                if (a.tipo != tipo || !visible(a)) continue;
                if (!algo) { g.empezar(); algo = true; }
                poligono(g, a, 0, 0, 0);
            }
            if (algo) g.pintar(tipo == 1 ? color(1, tinte(0xFFC4DFBE, 0xFF26402E)) : color(2, tinte(0xFFA5CBEA, 0xFF1D3E57)));
        }
        if (alto < 760) for (Mapa.Area a : as) if (a.tipo == 0 && visible(a)) casas.add(a);

        int chica = color(3, tinte(0xFFABB9CB, 0xFF46525E)), grande = color(4, tinte(0xFF8FA2BC, 0xFF5F6E7D)), huella = color(5, tinte(mezcla(0xFFC9D1DB, 0xFFCFC9AE, campo), 0xFF353E47));
        for (int capa = 0; capa < 3; capa++) {
            g.empezar();
            for (Calle c : cs) {
                int q = c.clase >= 6 ? 0 : c.clase >= 3 ? 1 : 2;
                if (q != capa || c.clase == 6 && alto > 400 || c.clase == 4 && alto > 1500 && campo < .5) continue;
                cinta(g, c, ancho(c.clase));
            }
            g.pintar(capa == 0 ? huella : capa == 1 ? chica : grande);
        }

        Navegador n = nav;
        if (n != null) trazarCamino(g, n);
        if (!casas.isEmpty()) {
            if (relieve) {
                g.empezar();
                for (Mapa.Area a : casas) poligono(g, a, 0, a.altura * .55, -a.altura * .4);
                g.pintar(Tablero.luz(color(0, tinte(0xFFE6EBF2, 0xFF20262D))) < .5 ? 0x66000000 : 0x2A2A3A55);
                g.empezar();
                for (Mapa.Area a : casas) paredes(g, a, 1);
                g.pintar(color(6, tinte(0xFFA9B4C4, 0xFF14181D)));
                g.empezar();
                for (Mapa.Area a : casas) paredes(g, a, 0);
                g.pintar(color(7, tinte(0xFFBFC9D6, 0xFF1B2026)));
            }
            g.empezar();
            for (Mapa.Area a : casas) poligono(g, a, relieve ? a.altura : 0, 0, 0);
            g.pintar(relieve ? color(8, tinte(0xFFF4F6F9, 0xFF343D47)) : color(8, tinte(0xFFD5DCE6, 0xFF2B333B)));
        }
        nombres(g, cs, dt);
        if (alto < 420) manos(g, cs);
        for (Cartel k : puestos) g.textoGirado(k.n, k.px, k.py, k.ang, LETRA, color(9, tinte(0xFF33445A, 0xFFF0F3F7)), color(10, tinte(0xFFF8FAFC, 0xFF161B21)));
    }

    private void trazarCamino(Lienzo g, Navegador n) {
        Ruta r = n.ruta;
        double donde = mira != null ? mira.s : n.s, hasta = donde + alto * 3.2 + 200;
        int i0 = r.indice(Math.max(0, donde - alto * (mira != null ? 2 : 1) - 60)), i1 = Math.min(r.x.length - 1, r.indice(hasta) + 1);
        for (int capa = 0; capa < 2; capa++) {
            g.empezar();
            double w = Math.max(3.4, 7 / escala) * (capa == 0 ? 1.45 : 1), ax = mx(r.x[i0]), ay = my(r.y[i0]);
            for (int i = i0 + 1; i <= i1; i++) {
                double bx = mx(r.x[i]), by = my(r.y[i]), l = Math.hypot(bx - ax, by - ay);
                if (l > 0 && Math.min(Math.hypot(ax, ay), Math.hypot(bx, by)) - l < alto * 2.8 + 200) {
                    double nx = (by - ay) / l * w, ny = -(bx - ax) / l * w;
                    ver(ax - nx, ay - ny, 0); t[0] = sx; t[1] = sy;
                    ver(bx - nx, by - ny, 0); t[2] = sx; t[3] = sy;
                    ver(bx + nx, by + ny, 0); t[4] = sx; t[5] = sy;
                    ver(ax + nx, ay + ny, 0); t[6] = sx; t[7] = sy;
                    cuatro(g);
                    redondel(g, bx, by, w);
                }
                ax = bx;
                ay = by;
            }
            g.pintar(capa == 0 ? mezcla(detalle, 0xFF000000, .45) : detalle);
        }
        double[] f = r.punto(r.largo());
        double x = mx(f[0]), y = my(f[1]);
        if (Math.hypot(x, y) < alto * 2.8) {
            ver(x, y, 0);
            g.ovalo(sx, sy, 15, 11, 0xFF14171B);
            g.ovalo(sx, sy, 10, 7, detalle);
        }
    }

    private boolean visible(Mapa.Area a) {
        float x0 = 1e9f, x1 = -1e9f, y0 = 1e9f, y1 = -1e9f;
        for (int i = 0; i < 4; i++) {
            ver(mx((i & 1) == 0 ? a.x0 : a.x1), my(i < 2 ? a.y0 : a.y1), 0);
            x0 = Math.min(x0, sx); x1 = Math.max(x1, sx); y0 = Math.min(y0, sy); y1 = Math.max(y1, sy);
        }
        float m = 6 + (float) (a.altura * escala * 1.4);
        return x1 > CX - rx - m && x0 < CX + rx + m && y1 > CY - ry - m && y0 < CY + ry + m;
    }

    /** Flechas del sentido de circulación. */
    private void manos(Lienzo g, List<Calle> cs) {
        g.empezar();
        double u = 9 / escala;
        for (Calle c : cs) {
            if (!c.manoUnica || c.clase > 4) continue;
            for (int i = 1; i < c.x.length; i++) {
                double ax = mx(c.x[i - 1]), ay = my(c.y[i - 1]), dx = mx(c.x[i]) - ax, dy = my(c.y[i]) - ay, l = Math.hypot(dx, dy);
                if (l < 28) continue;
                dx /= l;
                dy /= l;
                int n = Math.max(1, (int) (l / 75));
                for (int k = 0; k < n; k++) {
                    double s = l * (k + .5) / n, x = ax + dx * s, y = ay + dy * s;
                    ver(x, y, 0);
                    if (Math.hypot(sx - CX, sy - CY) > R - 8 || mira == null && Math.abs(sx - CX) < 80 && Math.abs(sy - AUTO_Y) < 80 || tapado(sx, sy, 24)) continue;
                    double[] f = {-1, .16, .1, .16, .1, .55, 1, 0, .1, -.55, .1, -.16, -1, -.16};
                    for (int q = 0; q < f.length; q += 2) {
                        double a = f[q] * u, b = f[q + 1] * u;
                        ver(x + dx * a - dy * b, y + dy * a + dx * b, 0);
                        if (q == 0) g.mover(sx, sy); else g.linea(sx, sy);
                    }
                    g.cerrar();
                }
            }
        }
        g.pintar(color(11, tinte(0xFF5F7390, 0xFFA3B1BF)));
    }

    // ---- nombres, escritos a lo largo de cada calle ----
    private static final float LETRA = 22;

    private static final class Cartel {
        String n;
        double x, y, dx, dy; // lugar (unidades) y dirección de la calle (metros)
        boolean vuelta;
        float px, py, ang, w;
    }

    private final List<Cartel> puestos = new ArrayList<>();
    private double reloj;

    /** Ubica el cartel en la pantalla. Falso si no entra. */
    private boolean ubicar(Cartel k, boolean nuevo) {
        double x = mx(k.x), y = my(k.y), q = 12 / escala;
        ver(x - k.dx * q, y - k.dy * q, 0);
        float ax = sx, ay = sy;
        ver(x + k.dx * q, y + k.dy * q, 0);
        double a = Math.toDegrees(Math.atan2(sy - ay, sx - ax));
        k.px = (sx + ax) / 2;
        k.py = (sy + ay) / 2;
        if (nuevo) k.vuelta = Math.abs(a) > 90;
        double b = k.vuelta ? (a > 0 ? a - 180 : a + 180) : a;
        // margen para que un nombre casi vertical no se dé vuelta a cada rato
        if (Math.abs(b) > 104) { k.vuelta = !k.vuelta; b = a > 0 ? (k.vuelta ? a - 180 : a) : (k.vuelta ? a + 180 : a); }
        k.ang = (float) b;
        double c = Math.cos(Math.toRadians(b)), s = Math.sin(Math.toRadians(b));
        for (int i = -1; i < 2; i++) {
            double ex = k.px + c * k.w / 2 * i, ey = k.py + s * k.w / 2 * i;
            if (Math.hypot(ex - CX, ey - CY) > R - 14 || Math.hypot(ex - CX, ey - 632) < 80 || mira != null && ey < 182) return false;
        }
        if (mira == null) for (float d = -k.w / 2; d <= k.w / 2; d += 10)
            if (Math.abs(k.px + c * d - CX) < 72 && Math.abs(k.py + s * d - AUTO_Y) < 74) return false;
        return true;
    }

    private static boolean choca(Cartel a, Cartel b) {
        if (Math.hypot(a.px - b.px, a.py - b.py) > (a.w + b.w) / 2 + 26) return false;
        double c = Math.cos(Math.toRadians(a.ang)), s = Math.sin(Math.toRadians(a.ang));
        for (float d = -a.w / 2; ; d += 12) {
            if (cerca(b, a.px + c * d, a.py + s * d, 27)) return true;
            if (d > a.w / 2) return false;
        }
    }

    private static boolean cerca(Cartel b, double x, double y, double r) {
        double c = Math.cos(Math.toRadians(b.ang)), s = Math.sin(Math.toRadians(b.ang));
        double u = (x - b.px) * c + (y - b.py) * s, v = -(x - b.px) * s + (y - b.py) * c;
        return Math.abs(v) < r && Math.abs(u) < b.w / 2 + r * .6;
    }

    private boolean tapado(double x, double y, double r) {
        for (Cartel k : puestos) if (cerca(k, x, y, r)) return true;
        return false;
    }

    private void nombres(Lienzo g, List<Calle> cs, double dt) {
        for (int i = puestos.size() - 1; i >= 0; i--) if (!ubicar(puestos.get(i), false)) puestos.remove(i);
        for (int i = puestos.size() - 1; i > 0; i--)
            for (int j = 0; j < i; j++) if (choca(puestos.get(i), puestos.get(j))) { puestos.remove(i); break; }
        reloj -= dt;
        if (reloj > 0) return;
        reloj = .3;
        Map<String, List<float[]>> tramos = new HashMap<>();
        List<Object[]> cand = new ArrayList<>();
        for (Calle c : cs) {
            if (c.nombre == null || c.clase > 5 || c.clase > 2 && alto > 1000) continue;
            List<float[]> l = tramos.get(c.nombre);
            if (l == null) tramos.put(c.nombre, l = new ArrayList<>());
            for (int i = 1; i < c.x.length; i++) {
                ver(mx(c.x[i - 1]), my(c.y[i - 1]), 0);
                float ax = sx, ay = sy;
                ver(mx(c.x[i]), my(c.y[i]), 0);
                if (Math.max(ax, sx) < CX - R || Math.min(ax, sx) > CX + R || Math.max(ay, sy) < CY - R || Math.min(ay, sy) > CY + R) continue;
                l.add(new float[]{ax, ay, sx, sy});
                double dx = (c.x[i] - c.x[i - 1]) * kx, dy = (c.y[i] - c.y[i - 1]) * Guia.KY, m = Math.hypot(dx, dy);
                if (m == 0) continue;
                int n = (int) Math.min(40, Math.hypot(sx - ax, sy - ay) / 26) + 1;
                for (int q = 0; q < n; q++) {
                    Cartel k = new Cartel();
                    double u = (q + .5) / n;
                    k.n = c.nombre;
                    k.x = c.x[i - 1] + (c.x[i] - c.x[i - 1]) * u;
                    k.y = c.y[i - 1] + (c.y[i] - c.y[i - 1]) * u;
                    k.dx = dx / m;
                    k.dy = dy / m;
                    ver(mx(k.x), my(k.y), 0);
                    double d = Math.hypot(sx - CX, sy - 330);
                    if (d < R) cand.add(new Object[]{Math.abs(d - 150) + c.clase * 14 + (c.nombre.equals(guia.nombre) ? -40 : 0), k});
                }
            }
        }
        // los que quedaron sobre una curva al cambiar el zoom, afuera
        for (int i = puestos.size() - 1; i >= 0; i--) if (!derecho(puestos.get(i), tramos.get(puestos.get(i).n), 14)) puestos.remove(i);
        cand.sort((a, b) -> Double.compare((Double) a[0], (Double) b[0]));
        Map<String, Float> anchos = new HashMap<>();
        for (int vuelta = 0; vuelta < 2; vuelta++) // primero un cartel por calle, después repetimos si sobra lugar
            for (Object[] o : cand) {
                if (puestos.size() >= 12) return;
                Cartel k = (Cartel) o[1];
                int iguales = 0;
                boolean pegado = false;
                ver(mx(k.x), my(k.y), 0);
                for (Cartel z : puestos) if (z.n.equals(k.n)) { iguales++; pegado |= Math.hypot(z.px - sx, z.py - sy) < 270; }
                if (iguales > vuelta || pegado) continue;
                Float w = anchos.get(k.n);
                if (w == null) anchos.put(k.n, w = g.ancho(k.n, LETRA, true));
                k.w = w;
                if (!ubicar(k, true) || !derecho(k, tramos.get(k.n), 8)) continue;
                boolean mal = false;
                for (Cartel z : puestos) if (choca(k, z)) { mal = true; break; }
                if (!mal) puestos.add(k);
            }
    }

    /** Que la calle siga por debajo de todo el texto. */
    private static boolean derecho(Cartel k, List<float[]> l, double tol) {
        if (l == null) return false;
        double c = Math.cos(Math.toRadians(k.ang)), s = Math.sin(Math.toRadians(k.ang));
        for (int i = -2; i <= 2; i++) {
            double x = k.px + c * k.w * .23 * i, y = k.py + s * k.w * .23 * i;
            boolean si = false;
            for (float[] q : l) {
                double dx = q[2] - q[0], dy = q[3] - q[1], m = dx * dx + dy * dy, u = m == 0 ? 0 : Math.max(0, Math.min(1, ((x - q[0]) * dx + (y - q[1]) * dy) / m));
                if (Math.hypot(q[0] + dx * u - x, q[1] + dy * u - y) < tol) { si = true; break; }
            }
            if (!si) return false;
        }
        return true;
    }

    // ---- auto ----
    private static void trazo(Lienzo g, String s) {
        g.empezar();
        String[] t = s.trim().split("[ ,]+");
        for (int i = 0; i < t.length; ) {
            switch (t[i]) {
                case "M": g.mover(n(t, i + 1), n(t, i + 2)); i += 3; break;
                case "L": g.linea(n(t, i + 1), n(t, i + 2)); i += 3; break;
                case "Q": g.curva(n(t, i + 1), n(t, i + 2), n(t, i + 3), n(t, i + 4)); i += 5; break;
                default: g.cerrar(); i++;
            }
        }
    }

    private static float n(String[] t, int i) { return Float.parseFloat(t[i]); }

    /** Si afuera es de noche de verdad, más allá de cómo se vea el mapa. */
    public boolean esNoche;
    private boolean freno = true;
    /** Luz de giro: -1 izquierda, 1 derecha, 0 ninguna. */
    private int giro;
    private double doblando, rumboAntes = Double.NaN, parpadeo;

    /** Qué luces van prendidas, según la velocidad, el rumbo y el recorrido. */
    private void luces(double dt) {
        freno = !guia.dudosa && guia.vel < (freno ? 4 : 1.5);
        double d = Double.isNaN(rumboAntes) ? 0 : Math.IEEEremainder(guia.rumbo - rumboAntes, 2 * Math.PI);
        rumboAntes = guia.rumbo;
        // cuánto dobló en los últimos dos segundos: una esquina llega enseguida; una curva de ruta, no
        doblando = (doblando + (Math.abs(d) > .6 ? 0 : d)) * Math.exp(-dt / 2);
        int antes = giro;
        double g = Math.toDegrees(doblando);
        if (Math.abs(g) > 24) giro = g > 0 ? 1 : -1;
        else if (Math.abs(g) < 9) giro = 0;
        Navegador n = nav;
        if (n != null && !n.perdido && !n.llego) {
            // con un recorrido se sabe de antes
            Ruta.Maniobra m = n.proxima();
            double falta = m.s - n.s;
            if (falta > -5 && falta < 60 && (m.tipo == Ruta.DERECHA || m.tipo == Ruta.IZQUIERDA)) giro = m.tipo == Ruta.DERECHA ? 1 : -1;
        }
        parpadeo = giro != antes ? 0 : (parpadeo + dt) % .8;
    }

    /** Con la foto del auto de verdad, o dibujado del color elegido. */
    public boolean foto = true;

    private void autoReal(Lienzo g) {
        float w = (float) Math.max(96, Math.min(136, 136 - (alto - 340) * .06)), x = 0, y = -2, h = 188.7f;
        g.guardar(CX - w / 2, AUTO_Y - w * .55f, w / 200);
        if (esNoche) {
            g.guardar(0, 32, 1); // los haces salen de adelante del techo, que los tapa
            faros(g);
            g.volver();
        }
        g.brillo(100, 110, 132, 122, 0x99000000);
        g.ovalo(100, 178, 104, 20, 0x880B0D10);
        g.auto("base", x, y, 200, h);
        if (esNoche || freno) g.auto("posicion", x, y, 200, h);
        if (freno) g.auto("stop", x, y, 200, h);
        if (esNoche || freno) for (int i = 20; i < 200; i += 159) g.brillo(i, 103, freno ? 62 : 44, freno ? 48 : 32, freno ? 0x90FF2A1A : 0x50FF2A1A);
        if (freno) g.brillo(102.5f, 38, 48, 16, 0x80FF2A1A);
        if (giro != 0 && parpadeo < .42) {
            g.auto(giro < 0 ? "izquierda" : "derecha", x, y, 200, h);
            g.brillo(giro < 0 ? 12 : 189, 112, 60, 44, 0xD0FFA51E);
        }
        g.volver();
    }

    /** Visto de atrás y de arriba. Medidas en doscientos avos del ancho; la trompa queda hacia y = -14. */
    private void dibujarAuto(Lienzo g) {
        if (foto) { autoReal(g); return; }
        int claro = mezcla(auto, 0xFFFFFFFF, .34), brillo = mezcla(auto, 0xFFFFFFFF, .58), oscuro = mezcla(auto, 0xFF000000, .5), junta = mezcla(auto, 0xFF000000, .68);
        float w = (float) Math.max(92, Math.min(132, 132 - (alto - 340) * .06)), e = w / 200;
        g.guardar(CX - w / 2, AUTO_Y - w * .55f, e);
        if (esNoche) faros(g);
        g.brillo(100, 100, 132, 128, 0x99000000);
        g.ovalo(100, 172, 104, 24, 0x880B0D10);
        g.caja(15, 140, 32, 49, 9, 0xFF0B0D10);
        g.caja(153, 140, 32, 49, 9, 0xFF0B0D10);
        // espejos
        trazo(g, "M 43 33 Q 28 27 25 35 Q 24 44 31 46 L 40 44 Z M 157 33 Q 172 27 175 35 Q 176 44 169 46 L 160 44 Z"); g.pintar(claro, oscuro, 28, 46);
        // carrocería, más angosta hacia la trompa
        trazo(g, "M 60 -8 Q 100 -19 140 -8 Q 159 8 166 48 Q 172 74 184 95 Q 192 110 192 130 Q 193 158 187 171 Q 183 183 168 184 L 32 184 Q 17 183 13 171 Q 7 158 8 130 Q 8 110 16 95 Q 28 74 34 48 Q 41 8 60 -8 Z"); g.pintar(mezcla(auto, 0xFFFFFFFF, .2), oscuro, -10, 184);
        g.raya(80, -11, 77, 2, 1.6f, oscuro);
        g.raya(120, -11, 123, 2, 1.6f, oscuro);
        // vidrios: parabrisas y costados asoman alrededor del techo
        trazo(g, "M 61 7 Q 100 -4 139 7 Q 154 34 167 90 Q 100 112 33 90 Q 46 34 61 7 Z"); g.pintar(0xFF10161B);
        trazo(g, "M 47 58 Q 40 76 32 91 L 45 97 L 54 62 Z M 153 58 Q 160 76 168 91 L 155 97 L 146 62 Z"); g.pintar(auto);
        // techo
        trazo(g, "M 66 13 Q 100 4 134 13 Q 146 34 151 58 Q 100 46 49 58 Q 54 34 66 13 Z"); g.pintar(brillo, auto, 4, 56);
        g.raya(68, 16, 57, 49, 1.8f, oscuro);
        g.raya(132, 16, 143, 49, 1.8f, oscuro);
        // luneta
        trazo(g, "M 50 63 Q 100 51 150 63 Q 157 80 159 95 Q 130 107 100 107 Q 70 107 41 95 Q 43 80 50 63 Z"); g.pintar(0xFF0D1216, 0xFF25323B, 56, 106);
        trazo(g, "M 58 66 Q 76 61 94 60.5 L 78 102 Q 62 100 49 94 Q 52 79 58 66 Z"); g.pintar(0x4DA9C4D6);
        g.raya(100, 103, 132, 96, 2.4f, 0xFF050708);
        // alerón y tercera luz
        trazo(g, "M 50 51 Q 100 39 150 51 L 156 62 Q 100 50 44 62 Z"); g.pintar(brillo, auto, 42, 60);
        trazo(g, "M 44 62 Q 100 50 156 62 L 155 65.5 Q 100 54 45 65.5 Z"); g.pintar(junta);
        if (freno) g.brillo(100, 54, 52, 20, 0xCCFF2A1A);
        trazo(g, "M 80 52 Q 100 50 120 52 L 120 56 Q 100 54 80 56 Z"); g.pintar(freno ? 0xFFFF4A38 : 0xFF9A1C15);
        // hombros, portón y paragolpes
        trazo(g, "M 28 90 Q 60 111 100 111 Q 140 111 172 90 L 174 93 Q 142 114.5 100 114.5 Q 58 114.5 26 93 Z"); g.pintar(claro);
        trazo(g, "M 63 121 Q 64 137 56 143 Q 100 150 144 143 Q 136 137 137 121 L 139 121 Q 139 136 147 144 Q 100 152 53 144 Q 61 136 61 121 Z"); g.pintar(junta);
        g.ovalo(100, 122, 4.2f, 4.6f, 0xFFC9D0D6);
        trazo(g, "M 10 137 Q 30 147 56 150 Q 100 155 144 150 Q 170 147 190 137 L 190 139.5 Q 170 149.5 144 152.5 Q 100 157.5 56 152.5 Q 30 149.5 10 139.5 Z"); g.pintar(claro);
        g.caja(73, 158, 54, 14, 3, 0xFF0B0E11);
        g.caja(77, 160.3f, 46, 9.4f, 2, 0xFFEFF2F3);
        trazo(g, "M 38 174 Q 100 169 162 174 Q 160 183 152 184 L 48 184 Q 40 183 38 174 Z"); g.pintar(0xFF101418);
        g.caja(20, 164, 17, 5, 2, 0xFFB5231B);
        g.caja(163, 164, 17, 5, 2, 0xFFB5231B);
        traseras(g);
        g.volver();
    }

    /** Nacen en punta hacia el portón y se abren hacia el costado. */
    private void traseras(Lienzo g) {
        boolean prende = giro != 0 && parpadeo < .42;
        for (int i = 0; i < 2; i++) {
            boolean izq = i == 0;
            float x = izq ? 36 : 164;
            if (freno) {
                g.brillo(x, 114, 84, 60, 0xE0FF2A1A);
            } else if (esNoche) g.brillo(x, 114, 60, 40, 0x80FF2A1A);
            trazo(g, izq ? "M 21 94 Q 45 102 71 119 Q 45 130 10 128 Q 8 109 21 94 Z" : "M 179 94 Q 155 102 129 119 Q 155 130 190 128 Q 192 109 179 94 Z");
            if (freno) g.pintar(0xFFFF6A55, 0xFFFF2614, 94, 130);
            else if (esNoche) g.pintar(0xFFF0402F, 0xFFA8160F, 94, 130);
            else g.pintar(0xFFC9352A, 0xFF86130D, 94, 130);
            trazo(g, izq ? "M 20 102 Q 40 107 59 117.5 Q 40 112 18.5 107 Z M 16 111 Q 36 114 54 119 Q 35 118 15 116 Z" : "M 180 102 Q 160 107 141 117.5 Q 160 112 181.5 107 Z M 184 111 Q 164 114 146 119 Q 165 118 185 116 Z");
            g.pintar(freno ? 0xFFFFF1EC : esNoche ? 0xFFFFB7AE : 0xFFE88F86);
            boolean este = prende && izq == giro < 0;
            if (este) {
                g.brillo(izq ? 22 : 178, 122, 80, 52, 0xE6FFA51E);
            }
            trazo(g, este ? izq ? "M 11 118 Q 38 124 62 121 Q 40 131.5 10 129 Z" : "M 189 118 Q 162 124 138 121 Q 160 131.5 190 129 Z"
                    : izq ? "M 12 122 Q 38 124.5 58 121 Q 38 128.5 11 127 Z" : "M 188 122 Q 162 124.5 142 121 Q 162 128.5 189 127 Z");
            g.pintar(este ? 0xFFFFB02E : 0xFFF3D9D3);
        }
    }

    /** Los haces blancos hacia adelante; la trompa casi no se ve, pero la luz sí. */
    private void faros(Lienzo g) {
        // varios abanicos, uno adentro del otro, para que el borde sea suave
        for (int lado = -1; lado < 2; lado += 2) for (int k = 0; k < 6; k++) {
            float x = 100 + lado * 33, abre = 118 - k * 17, lejos = -262 + k * 13, cx = x + lado * 26;
            g.empezar();
            g.mover(x - 11, -9);
            g.linea(x + 11, -9);
            g.linea(cx + abre, lejos + 38);
            g.curva(cx, lejos - 26, cx - abre, lejos + 38);
            g.cerrar();
            g.pintar(0x00E6F1FF, 0x20E6F1FF, lejos, -8);
        }
        for (int i = -1; i < 2; i += 2) {
            g.brillo(100 + i * 33, -11, 40, 26, 0xD0E6F1FF);
            g.raya(100 + i * 25, -14, 100 + i * 42, -8, 5, 0xFFFFFFFF);
        }
    }
}
