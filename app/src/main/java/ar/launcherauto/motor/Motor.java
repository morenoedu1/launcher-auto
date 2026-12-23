package ar.launcherauto.motor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Dibuja la pantalla completa del launcher. No depende de Android, así se puede probar aparte. */
public final class Motor {
    public static final int TINTA = 0xFFFFF7E6, FONDO = 0xFF101215;
    public static final float[][] BOTON = {{210, 204}, {120, 360}, {210, 516}, {1070, 204}, {1160, 360}, {1070, 516}, {1214, 146}};
    public static final int AJUSTES = 6;
    private static final float CX = 640, CY = 360, R = 336;

    public int auto = 0xFF1C3F7C, acento = 0xFFF5A623;
    public String[] nombres = new String[6];
    public String hora = "", estado = "";
    public int colorEstado = 0xFFFFCA7B;
    public boolean internet;

    private final Mapa mapa;
    private final Guia guia;
    private double alto = 17, campo;
    // cámara del cuadro actual
    private double sR, cR, sP, cP, atras, kx;

    public Motor(Mapa m, Guia g) { mapa = m; guia = g; }

    public static int mezcla(int a, int b, double t) {
        int r = 0xFF;
        for (int i = 16; i >= 0; i -= 8) r = r << 8 | (int) Math.round((a >> i & 255) * (1 - t) + (b >> i & 255) * t);
        return r;
    }

    static int alfa(int c, double a) { return (int) Math.round(255 * a) << 24 | c & 0xFFFFFF; }

    public static int tocar(float x, float y) {
        for (int i = 0; i < BOTON.length; i++) {
            float r = i == AJUSTES ? 58 : 98, dx = Math.abs(x - BOTON[i][0]), dy = Math.abs(y - BOTON[i][1]);
            if (dx <= r * .866f && dy + dx * .577f <= r) return i;
        }
        return -1;
    }

    private static void hexa(Lienzo g, double x, double y, double r) {
        for (int k = 0; k < 6; k++) {
            float px = (float) (x + r * Math.sin(k * Math.PI / 3)), py = (float) (y - r * Math.cos(k * Math.PI / 3));
            if (k == 0) g.mover(px, py); else g.linea(px, py);
        }
        g.cerrar();
    }

    /** Lo que no se mueve: el panal y las celdas. x0..x1 e y0..y1 es lo visible. */
    public void fondo(Lienzo g, float x0, float y0, float x1, float y1) {
        g.caja(x0, y0, x1 - x0, y1 - y0, 0, FONDO);
        double r = 104 / 3.0, w = r * Math.sqrt(3);
        for (int capa = 0; capa < 3; capa++) {
            g.empezar();
            for (int j = (int) Math.floor((y0 - 360) / (r * 1.5)) - 1; j <= (y1 - 360) / (r * 1.5) + 1; j++)
                for (int i = (int) Math.floor((x0 - 120) / w) - 1; i <= (x1 - 120) / w + 1; i++) {
                    int k = Math.floorMod(i * 37 + j * 53 + i * j * 7, 19);
                    if ((k == 0 ? 2 : k == 5 || k == 11 ? 1 : 0) != capa) continue;
                    hexa(g, 120 + i * w + ((j & 1) != 0 ? w / 2 : 0), 360 + j * r * 1.5, r - 2);
                }
            g.pintar(capa == 0 ? 0xFF191C21 : alfa(acento, capa == 1 ? .1 : .3));
        }
        for (int v = 0; v < 3; v++) {
            g.empezar();
            for (int i = 0; i < BOTON.length; i++) {
                double q = i == AJUSTES ? 58 : 98;
                hexa(g, BOTON[i][0], BOTON[i][1], v == 0 ? q + 7 : v == 1 ? q : q - (i == AJUSTES ? 5 : 7));
            }
            g.pintar(v == 0 ? FONDO : v == 1 ? acento : 0xFF22262C);
        }
        for (int i = 0; i < 6; i++) {
            float x = BOTON[i][0], y = BOTON[i][1];
            if (nombres[i] == null) {
                g.caja(x - 3, y - 42, 6, 44, 3, TINTA);
                g.caja(x - 22, y - 23, 44, 6, 3, TINTA);
                g.texto("Elegir app", x, y + 40, 23, true, 1, TINTA);
            } else {
                g.icono(i, x, y - 22, 78);
                g.texto(corto(g, nombres[i], 23, 142), x, y + 42, 23, true, 1, TINTA);
            }
        }
        float ax = BOTON[6][0], ay = BOTON[6][1];
        for (int i = -1; i < 2; i++) {
            g.caja(ax - 20, ay - 17 + i * 13, 40, 4, 2, 0xFF8D979F);
            g.ovalo(ax + (i == 0 ? 8 : -8), ay - 15 + i * 13, 6, 6, TINTA);
        }
        g.texto("Ajustes", ax, ay + 24, 20, true, 1, TINTA);
        g.ovalo(CX, CY, R + 13, R + 13, FONDO);
    }

    private static String corto(Lienzo g, String s, float tam, float max) {
        if (g.ancho(s, tam, true) <= max) return s;
        while (s.length() > 1 && g.ancho(s + "…", tam, true) > max) s = s.substring(0, s.length() - 1);
        return s.trim() + "…";
    }

    static double altura(double v) {
        double[][] z = {{0, 17}, {36, 17}, {44, 35}, {60, 35}, {80, 80}, {90, 250}, {130, 300}};
        for (int i = 1; i < z.length; i++)
            if (v <= z[i][0]) return z[i - 1][1] + (z[i][1] - z[i - 1][1]) * (v - z[i - 1][0]) / (z[i][0] - z[i - 1][0]);
        return 300;
    }

    // ---- cámara ----
    private double qx, qy, qz;

    private void ver(double mx, double my) {
        double f = mx * sR + my * cR + atras;
        qx = mx * cR - my * sR;
        qy = f * sP - alto * cP;
        qz = f * cP + alto * sP;
    }

    private static final double F = 800, CERCA = 3;
    private final double[] pe = new double[12], ps = new double[20];

    /** Agrega al trazo un polígono del piso (metros respecto del auto), recortado por delante de la cámara. */
    private void piso(Lienzo g, double... p) {
        int n = p.length / 2, m = 0;
        double[] e = n <= 4 ? pe : new double[n * 3], o = n <= 4 ? ps : new double[n * 4 + 4];
        for (int i = 0; i < n; i++) {
            ver(p[2 * i], p[2 * i + 1]);
            e[3 * i] = qx; e[3 * i + 1] = qy; e[3 * i + 2] = qz;
        }
        for (int i = 0; i < n; i++) {
            int a = 3 * i, b = 3 * ((i + 1) % n);
            boolean ia = e[a + 2] > CERCA, ib = e[b + 2] > CERCA;
            if (ia) { o[m++] = CX + F * e[a] / e[a + 2]; o[m++] = 330 - F * e[a + 1] / e[a + 2]; }
            if (ia != ib) {
                double t = (CERCA - e[a + 2]) / (e[b + 2] - e[a + 2]);
                o[m++] = CX + F * (e[a] + t * (e[b] - e[a])) / CERCA;
                o[m++] = 330 - F * (e[a + 1] + t * (e[b + 1] - e[a + 1])) / CERCA;
            }
        }
        if (m < 6) return;
        boolean iz = true, de = true, ar = true, ab = true;
        for (int i = 0; i < m; i += 2) {
            iz &= o[i] < 300; de &= o[i] > 980; ar &= o[i + 1] < 20; ab &= o[i + 1] > 700;
        }
        if (iz || de || ar || ab) return;
        g.mover((float) o[0], (float) o[1]);
        for (int i = 2; i < m; i += 2) g.linea((float) o[i], (float) o[i + 1]);
        g.cerrar();
    }

    private void cinta(Lienzo g, Calle c, double w) {
        double ax = (c.x[0] - guia.x) * kx, ay = (c.y[0] - guia.y) * Guia.KY;
        redondel(g, ax, ay, w);
        for (int i = 1; i < c.x.length; i++) {
            double bx = (c.x[i] - guia.x) * kx, by = (c.y[i] - guia.y) * Guia.KY;
            double l = Math.hypot(bx - ax, by - ay);
            if (l > 0) {
                double nx = (by - ay) / l * w, ny = -(bx - ax) / l * w;
                piso(g, ax - nx, ay - ny, bx - nx, by - ny, bx + nx, by + ny, ax + nx, ay + ny);
            }
            redondel(g, bx, by, w);
            ax = bx;
            ay = by;
        }
    }

    /** Tapa las uniones. De lejos no se nota, así que se saltea. */
    private void redondel(Lienzo g, double x, double y, double w) {
        ver(x, y);
        if (qz < CERCA || w * F / qz < 2.5) return;
        double[] p = new double[16];
        for (int i = 0; i < 8; i++) { p[2 * i] = x + w * Math.sin(i * Math.PI / 4); p[2 * i + 1] = y + w * Math.cos(i * Math.PI / 4); }
        piso(g, p);
    }

    private void rayas(Lienzo g, Calle c, double paso) {
        double resto = 0;
        for (int i = 1; i < c.x.length; i++) {
            double ax = (c.x[i - 1] - guia.x) * kx, ay = (c.y[i - 1] - guia.y) * Guia.KY;
            double dx = (c.x[i] - c.x[i - 1]) * kx, dy = (c.y[i] - c.y[i - 1]) * Guia.KY, l = Math.hypot(dx, dy);
            if (l == 0) continue;
            dx /= l;
            dy /= l;
            double w = .16 + alto / 260, d = resto;
            for (; d < l; d += paso) {
                double e = Math.min(l, d + paso * .45);
                double x = ax + dx * d, y = ay + dy * d;
                if (x * x + y * y > 9e6) continue;
                piso(g, x - dy * w, y + dx * w, ax + dx * e - dy * w, ay + dy * e + dx * w, ax + dx * e + dy * w, ay + dy * e - dx * w, x + dy * w, y - dx * w);
            }
            resto = d - l;
        }
    }

    private static final double[] ANCHO = {8.5, 7, 6.5, 6, 4.8, 4.5, 2.6, 2.8};

    /** Un cuadro completo encima del fondo. */
    public void cuadro(Lienzo g, double dt) {
        alto += (altura(guia.vel) - alto) * Math.min(1, dt * 1.4);
        kx = guia.kx();
        double a = 36 * Math.PI / 180, p = a - Math.atan(170 / F);
        sP = Math.sin(p);
        cP = Math.cos(p);
        atras = alto / Math.tan(a);
        sR = Math.sin(guia.rumbo);
        cR = Math.cos(guia.rumbo);

        g.recortarCirculo(CX, CY, R);
        double radio = Math.min(3600, alto * 13 + 60);
        List<Calle> cs = mapa.cerca(guia.x, guia.y, radio / kx, radio / Guia.KY);
        int urbanas = 0;
        double k3 = 260 / kx, k4 = 260 / Guia.KY;
        for (Calle c : cs)
            if (c.clase == 4 && c.nombre != null && c.x1 > guia.x - k3 && c.x0 < guia.x + k3 && c.y1 > guia.y - k4 && c.y0 < guia.y + k4) urbanas++;
        campo += ((urbanas < 3 ? 1 : 0) - campo) * Math.min(1, dt * .8);
        g.caja(300, 20, 680, 680, 0, mezcla(0xFF2A3138, 0xFF35482F, campo));

        double grande = 1 + alto / 95;
        if (alto < 90) {
            g.empezar();
            for (Calle c : cs) if (c.clase < 6) cinta(g, c, ANCHO[c.clase] + 2.4);
            g.pintar(mezcla(0xFF3B454D, 0xFF44573A, campo));
        }
        g.empezar();
        for (Calle c : cs) if (c.clase == 7 || c.clase == 6 && alto < 120) cinta(g, c, ANCHO[c.clase] * grande);
        g.pintar(mezcla(0xFF4A5158, 0xFF6B6547, campo));
        g.empezar();
        for (Calle c : cs) if (c.clase >= 3 && c.clase < 6) cinta(g, c, ANCHO[c.clase] * grande);
        g.pintar(0xFF59656E);
        g.empezar();
        for (Calle c : cs) if (c.clase < 3) cinta(g, c, ANCHO[c.clase] * grande);
        g.pintar(0xFF6C7983);
        if (guia.actual != null) {
            g.empezar();
            for (Calle c : cs) if (c == guia.actual || guia.nombre != null && guia.nombre.equals(c.nombre)) rayas(g, c, alto > 60 ? 36 : 9);
            g.pintar(mezcla(acento, 0xFFFFFFFF, .4));
        }

        g.empezar(); rect(g, 300, 20, 980, 254); g.pintar(FONDO, alfa(FONDO, 0), 95, 254);
        g.empezar(); rect(g, 300, 552, 980, 610); g.pintar(alfa(FONDO, 0), FONDO, 552, 606);
        g.empezar(); rect(g, 300, 605, 980, 700); g.pintar(FONDO);
        carteles(g, cs);
        dibujarAuto(g);
        g.volver();

        g.arco(CX, CY, 340, 10, 135, 270, mezcla(FONDO, acento, .2));
        if (guia.vel > .5) g.arco(CX, CY, 340, 10, 135, (float) (270 * Math.min(1, guia.vel / 140)), acento);
        String t = guia.nombre != null ? guia.nombre : guia.hayPosicion ? "Calle sin nombre" : "Buscando dónde estás";
        g.texto(corto(g, t, 34, 330), CX, 72, 34, true, 1, TINTA);
        if (guia.proxima != null)
            g.texto(corto(g, "Próxima: " + guia.proxima + ", a " + distancia(guia.distProxima), 21, 440), CX, 106, 21, false, 1, 0xFFE6DCC8);
        g.texto(String.valueOf(Math.round(guia.vel)), CX, 624, 72, true, 1, TINTA);
        g.texto("km/h", CX, 672, 20, true, 1, mezcla(acento, 0xFFFFFFFF, .4));

        g.texto(hora, 32, 48, 44, true, 0, TINTA);
        int ci = internet ? 0xFF8BE0AB : 0xFF9A958A;
        for (int i = 0; i < 3; i++) g.arco(182, 60, 7 + i * 8, 3.4f, 225, 90, ci);
        g.ovalo(182, 59, 3, 3, ci);
        g.texto(internet ? "Conectado" : "Sin internet", 212, 49, 20, true, 0, ci);
        float w = g.ancho(estado, 20, true) + 28;
        g.caja(1256 - w, 24, w, 44, 12, FONDO);
        g.texto(estado, 1242, 47, 20, true, 2, colorEstado);
    }

    private static void rect(Lienzo g, float a, float b, float c, float d) {
        g.mover(a, b); g.linea(c, b); g.linea(c, d); g.linea(a, d); g.cerrar();
    }

    static String distancia(double m) {
        return m < 1000 ? (m < 100 ? Math.round(m / 5) * 5 : Math.round(m / 10) * 10) + " m" : String.format(java.util.Locale.GERMANY, "%.1f km", m / 1000);
    }

    // ---- nombres de calles ----
    private static final class Cartel { int x, y; }
    private final Map<String, Cartel> puestos = new LinkedHashMap<>();
    private double reloj;

    private float[] lugar(Lienzo g, String n, int x, int y) {
        ver((x - guia.x) * kx, (y - guia.y) * Guia.KY);
        if (qz < CERCA) return null;
        float px = (float) (CX + F * qx / qz), py = (float) (330 - F * qy / qz), w = g.ancho(n, 22, true) + 24;
        double ex = Math.abs(px - CX) + w / 2, ey = Math.abs(py - CY) + 18;
        if (py < 138 || py > 548 || ex * ex + ey * ey > 324 * 324) return null;
        if (Math.abs(px - CX) < 84 + w / 2 && py > 380) return null; // no tapar el auto
        return new float[]{px, py, w};
    }

    private boolean deCostado(String n) { return n.equals(guia.izquierda) || n.equals(guia.derecha); }

    private void carteles(Lienzo g, List<Calle> cs) {
        List<float[]> usados = new ArrayList<>();
        List<String> textos = new ArrayList<>();
        if (guia.vel < 62) for (int i = 0; i < 2; i++) {
            String n = i == 0 ? guia.izquierda : guia.derecha;
            if (n == null) continue;
            n = corto(g, n, 22, 140);
            n = i == 0 ? "‹ " + n : n + " ›";
            float w = g.ancho(n, 22, true) + 24;
            usados.add(new float[]{i == 0 ? 326 + w / 2 : 954 - w / 2, 420, w});
            textos.add(n);
        }
        for (Iterator<Map.Entry<String, Cartel>> it = puestos.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, Cartel> e = it.next();
            float[] q = e.getKey().equals(guia.nombre) || guia.vel < 62 && deCostado(e.getKey()) ? null : lugar(g, e.getKey(), e.getValue().x, e.getValue().y);
            if (q == null || choca(usados, q)) { it.remove(); continue; }
            usados.add(q);
            textos.add(e.getKey());
        }
        if (puestos.size() < 7) {
            // primero las calles más importantes y más cercanas; cada nombre, una sola vez
            Set<String> vistos = new HashSet<>(puestos.keySet());
            Map<String, double[]> mejor = new LinkedHashMap<>();
            for (Calle c : cs) {
                if (c.nombre == null || c.nombre.equals(guia.nombre) || guia.vel < 62 && deCostado(c.nombre) || vistos.contains(c.nombre) || alto > 90 && c.clase > 3) continue;
                for (int i = 0; i < c.x.length; i++)
                    for (int m = 0; m < 10 && (m == 0 || i + 1 < c.x.length); m++) {
                        int x = m == 0 ? c.x[i] : c.x[i] + (int) ((c.x[i + 1] - c.x[i]) * m / 10L), y = m == 0 ? c.y[i] : c.y[i] + (int) ((c.y[i + 1] - c.y[i]) * m / 10L);
                        float[] q = lugar(g, c.nombre, x, y);
                        if (q == null || choca(usados, q)) continue;
                        double s = Math.abs(Math.abs(q[0] - CX) - 190) + (548 - q[1]) * .5 + c.clase * 12 + (Math.abs(q[0] - CX) < 100 ? 200 : 0);
                        double[] v = mejor.get(c.nombre);
                        if (v == null || s < v[0]) mejor.put(c.nombre, new double[]{s, x, y});
                    }
            }
            List<Map.Entry<String, double[]>> orden = new ArrayList<>(mejor.entrySet());
            orden.sort((u, v) -> Double.compare(u.getValue()[0], v.getValue()[0]));
            for (Map.Entry<String, double[]> e : orden) {
                if (puestos.size() >= 7) break;
                Cartel k = new Cartel();
                k.x = (int) e.getValue()[1];
                k.y = (int) e.getValue()[2];
                float[] q = lugar(g, e.getKey(), k.x, k.y);
                if (q == null || choca(usados, q)) continue;
                puestos.put(e.getKey(), k);
                usados.add(q);
                textos.add(e.getKey());
            }
        }
        for (int i = 0; i < usados.size(); i++) {
            float[] q = usados.get(i);
            g.caja(q[0] - q[2] / 2, q[1] - 17, q[2], 34, 8, TINTA);
            g.texto(textos.get(i), q[0], q[1], 22, true, 1, 0xFF17191D);
        }
    }

    private static boolean choca(List<float[]> u, float[] q) {
        for (float[] o : u) if (Math.abs(o[0] - q[0]) < (o[2] + q[2]) / 2 + 8 && Math.abs(o[1] - q[1]) < 40) return true;
        return false;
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

    private void dibujarAuto(Lienzo g) {
        int claro = mezcla(auto, 0xFFFFFFFF, .42), oscuro = mezcla(auto, 0xFF000000, .42);
        float w = (float) Math.max(72, Math.min(158, 3700 / alto)), e = w / 200;
        g.guardar(CX - w / 2, 500 - w * .63f, e);
        g.ovalo(100, 184, 100, 24, 0x990B0D10);
        g.caja(19, 148, 32, 50, 9, 0xFF0B0D10);
        g.caja(149, 148, 32, 50, 9, 0xFF0B0D10);
        trazo(g, "M 50 20 Q 100 4 150 20 L 160 56 L 40 56 Z"); g.pintar(auto);
        trazo(g, "M 54 30 Q 100 18 146 30 L 152 46 L 48 46 Z"); g.pintar(0xFF141B21);
        trazo(g, "M 44 47 L 33 104 L 20 126 L 28 74 Z M 156 47 L 167 104 L 180 126 L 172 74 Z"); g.pintar(0xFF141B21);
        trazo(g, "M 45 47 Q 100 37 155 47 L 166 102 Q 100 92 34 102 Z"); g.pintar(claro, auto, 36, 104);
        trazo(g, "M 33 102 Q 100 91 167 102 L 169 109 Q 100 99 31 109 Z"); g.pintar(oscuro);
        trazo(g, "M 33 109 Q 100 99 167 109 L 174 136 Q 100 129 26 136 Z"); g.pintar(0xFF1A242B);
        trazo(g, "M 46 111 Q 76 105 98 105 L 84 131 Q 56 132 36 134 Z"); g.pintar(0xFF3A4C57);
        trazo(g, "M 20 126 L 25 136 Q 100 128 175 136 L 180 126 Q 191 138 191 154 L 187 186 Q 185 195 173 195 L 27 195 Q 15 195 13 186 L 9 154 Q 9 138 20 126 Z");
        g.pintar(claro, oscuro, 122, 190);
        trazo(g, "M 14 143 Q 100 135 186 143 L 187 158 Q 100 151 13 158 Z"); g.pintar(0xFF0F1317);
        trazo(g, "M 15 144 L 58 140.5 L 53 153 L 14 157 Z M 185 144 L 142 140.5 L 147 153 L 186 157 Z"); g.pintar(0xFFF0392D);
        trazo(g, "M 19 147 L 50 144 L 49 147 L 19 150 Z M 181 147 L 150 144 L 151 147 L 181 150 Z"); g.pintar(0xFFFFB3AA);
        g.caja(75, 160, 50, 14, 3, 0xFF0F1317);
        g.caja(79, 163, 42, 8, 2, 0xFFF3F6F7);
        trazo(g, "M 15 177 L 185 177 L 184 187 Q 182 195 173 195 L 27 195 Q 18 195 16 187 Z"); g.pintar(0xFF14181C);
        trazo(g, "M 10 82 Q 2 80 4 90 L 8 97 L 28 95 L 31 86 Z M 190 82 Q 198 80 196 90 L 192 97 L 172 95 L 169 86 Z"); g.pintar(claro, auto, 78, 100);
        g.volver();
    }
}
