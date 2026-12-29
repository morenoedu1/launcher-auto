package ar.launcherauto.motor;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Busca el camino más rápido, sin internet. Cerca de la salida y de la llegada mira todas las calles; en el medio,
 * sólo la red de rutas principales. Respeta manos y giros prohibidos.
 */
public final class Red {
    private static final double KY = Guia.KY;
    private static final double[] KMH = {105, 82, 62, 45, 26, 45, 12, 12}, KMH_CIUDAD = {90, 52, 44, 36, 25, 38, 12, 12};

    private final Mapa fino, grueso;
    private final Map<Long, int[]> giros = new HashMap<>();
    private volatile boolean cancelada;

    public Red(Paquete p) throws IOException {
        fino = new Mapa(p.fino(), null);
        grueso = new Mapa(p.rutas(), null);
        int[] g = p.giros();
        for (int i = 0; i + 6 < g.length; i += 7) {
            long v = clave(g[i + 1], g[i + 2]);
            int[] a = giros.get(v), n = Arrays.copyOf(a == null ? new int[0] : a, (a == null ? 0 : a.length) + 5);
            System.arraycopy(new int[]{g[i], g[i + 3], g[i + 4], g[i + 5], g[i + 6]}, 0, n, n.length - 5, 5);
            giros.put(v, n);
        }
    }

    /** Para saber de qué es cada camino; puede faltar. */
    public Superficie superficie;
    private boolean esquiva;

    /** Cuántas veces más cuesta un tramo cuando se quiere esquivar la tierra. */
    private double pena(Calle c, int ax, int ay, int bx, int by) {
        if (!esquiva) return 1;
        if (c.tierra) return 6;
        if (superficie == null || c.clase < 2 || c.clase > 4) return 1;
        int s = superficie.tramo(ax, ay, bx, by);
        return s == Superficie.TIERRA ? 6 : s == Superficie.SIN_DATOS ? 3 : 1;
    }

    public void cancelar() { cancelada = true; }

    static long clave(int x, int y) { return (long) x << 26 | y; }
    static double kx(double y) { return 111320 / Mapa.UNI * Math.cos(Math.toRadians(y / Mapa.UNI - 90)); }
    static double metros(double ax, double ay, double bx, double by) { return Math.hypot((bx - ax) * kx((ay + by) / 2), (by - ay) * KY); }
    static double rumbo(double ax, double ay, double bx, double by) { return Math.atan2((bx - ax) * kx(ay), (by - ay) * KY); }

    // ---- cuadros con sus cruces ----
    private static final class Hoja {
        Calle[] c;
        final HashMap<Long, int[]> nudos = new HashMap<>();
    }

    private static final int[] NINGUNO = {};

    private static final class Guardadas extends LinkedHashMap<Integer, Hoja> {
        final int tope;
        Guardadas(int t) { super(64, .75f, true); tope = t; }
        @Override protected boolean removeEldestEntry(Map.Entry<Integer, Hoja> e) { return size() > tope; }
    }

    private final Guardadas finas = new Guardadas(90), gruesas = new Guardadas(500);

    private Hoja hoja(boolean fina, int x, int y) throws IOException {
        Mapa m = fina ? fino : grueso;
        int k = y / m.LADO * m.COLS + x / m.LADO;
        Guardadas g = fina ? finas : gruesas;
        Hoja h = g.get(k);
        if (h != null) return h;
        h = new Hoja();
        List<Calle> l = new ArrayList<>();
        for (Calle c : m.calles(k)) if (!c.sinAuto && c.clase < 7 && c.x.length > 1) l.add(c);
        h.c = l.toArray(new Calle[0]);
        int n = 0;
        for (Calle c : h.c) n += c.x.length;
        long[] v = new long[n];
        n = 0;
        for (Calle c : h.c) for (int i = 0; i < c.x.length; i++) v[n++] = clave(c.x[i], c.y[i]);
        Arrays.sort(v);
        for (int i = 0; i < h.c.length; i++) {
            Calle c = h.c[i];
            for (int j = 0; j < c.x.length; j++) {
                if (casa(m, c, j) != k) continue;
                long q = clave(c.x[j], c.y[j]);
                boolean es = j == 0 || j == c.x.length - 1 || casa(m, c, j - 1) != k || casa(m, c, j + 1) != k;
                if (!es) {
                    int p = Arrays.binarySearch(v, q);
                    es = p > 0 && v[p - 1] == q || p < n - 1 && v[p + 1] == q;
                }
                if (es) agregar(h, q, i, j);
            }
        }
        g.put(k, h);
        return h;
    }

    private static int casa(Mapa m, Calle c, int j) { return c.y[j] / m.LADO * m.COLS + c.x[j] / m.LADO; }

    private static void agregar(Hoja h, long q, int i, int j) {
        int[] a = h.nudos.get(q);
        a = a == null ? new int[2] : Arrays.copyOf(a, a.length + 2);
        a[a.length - 2] = i;
        a[a.length - 1] = j;
        h.nudos.put(q, a);
    }

    private static int[] nudo(Hoja h, int x, int y) {
        long q = clave(x, y);
        int[] a = h.nudos.get(q);
        if (a != null) return a;
        // un punto del medio de una calle: pasa al salir y al cambiar de una red a la otra
        h.nudos.put(q, NINGUNO);
        for (int i = 0; i < h.c.length; i++) {
            Calle c = h.c[i];
            if (x < c.x0 || x > c.x1 || y < c.y0 || y > c.y1) continue;
            for (int j = 0; j < c.x.length; j++) if (c.x[j] == x && c.y[j] == y) agregar(h, q, i, j);
        }
        return h.nudos.get(q);
    }

    // ---- la búsqueda ----
    private static final class Paso implements Comparable<Paso> {
        int x, y, px, py; // dónde está y desde dónde llegó
        double g, f;
        Paso antes;
        Calle c;
        int desde, hasta; // tramo recorrido de la calle
        boolean fina, llega;
        @Override public int compareTo(Paso o) { return Double.compare(f, o.f); }
    }

    private static long estado(Paso p) {
        long a = clave(p.x, p.y) * 0x9E3779B97F4A7C15L;
        return (a ^ a >>> 29) * 0xBF58476D1CE4E5B9L + clave(p.px, p.py);
    }

    private static final class Apoyo {
        Calle c;
        int i; // tramo entre i-1 e i
        double x, y, d;
    }

    /** El lugar de la calle transitable más cercana. */
    private Apoyo apoyar(double x, double y, double rumbo) throws IOException {
        for (int radio = 1; radio < 9; radio *= 2) {
            Apoyo m = null;
            double mejor = 1e12, k = kx(y);
            for (int cy = (int) y / fino.LADO - radio; cy <= (int) y / fino.LADO + radio; cy++)
                for (int cx = (int) x / fino.LADO - radio; cx <= (int) x / fino.LADO + radio; cx++)
                    for (Calle c : hoja(true, cx * fino.LADO, cy * fino.LADO).c)
                        for (int i = 1; i < c.x.length; i++) {
                            double ax = (c.x[i - 1] - x) * k, ay = (c.y[i - 1] - y) * KY, dx = (c.x[i] - c.x[i - 1]) * k, dy = (c.y[i] - c.y[i - 1]) * KY, l = dx * dx + dy * dy;
                            if (l == 0) continue;
                            double u = Math.max(.02, Math.min(.98, -(ax * dx + ay * dy) / l)), ex = ax + u * dx, ey = ay + u * dy, d = Math.hypot(ex, ey), p = d + (c.clase == 6 ? 12 : 0);
                            if (!Double.isNaN(rumbo)) {
                                double e = Math.abs(Guia.dif(Math.atan2(dx, dy), rumbo));
                                if (e > Math.PI / 2 && !c.manoUnica) e = Math.PI - e;
                                p += e * 20;
                            }
                            if (p >= mejor) continue;
                            mejor = p;
                            m = new Apoyo();
                            m.c = c;
                            m.i = i;
                            m.x = x + ex / k;
                            m.y = y + ey / KY;
                            m.d = d;
                        }
            if (m != null && m.d < radio * 1500) return m;
        }
        return null;
    }

    /** Camino entre dos puntos, o null. Rumbo en radianes, o NaN si está quieto. */
    public Ruta buscar(double x, double y, double rumbo, double dx, double dy) throws IOException { return buscar(x, y, rumbo, dx, dy, false); }

    /** Con sinTierra, va por tierra sólo si no queda otra. */
    public Ruta buscar(double x, double y, double rumbo, double dx, double dy, boolean sinTierra) throws IOException {
        esquiva = sinTierra;
        Ruta r = elegir(x, y, rumbo, dx, dy);
        if (r != null) r.sinTierra = sinTierra;
        return r;
    }

    private Ruta elegir(double x, double y, double rumbo, double dx, double dy) throws IOException {
        cancelada = false;
        Apoyo a = apoyar(x, y, rumbo), b = apoyar(dx, dy, Double.NaN);
        if (a == null || b == null) return null;
        for (double radio : new double[]{6000, 25000}) {
            for (int extra = 0; extra < 2; extra++) {
                Paso p = buscar(a, b, rumbo, radio, extra == 1);
                if (p != null) return armar(p, a, b);
                if (cancelada) return null;
            }
        }
        return null;
    }

    private Paso buscar(Apoyo a, Apoyo b, double rumbo, double radio, boolean todas) throws IOException {
        double total = metros(a.x, a.y, b.x, b.y), empuje = total > 60000 ? 1.18 : 1.02;
        boolean corta = total < 14000;
        int tope = todas || total < 200000 ? 3 : 2; // en viajes largos, por el medio van sólo las rutas
        long ga = clave(b.c.x[b.i - 1], b.c.y[b.i - 1]), gb = clave(b.c.x[b.i], b.c.y[b.i]);
        PriorityQueue<Paso> cola = new PriorityQueue<>();
        HashMap<Long, Double> visto = new HashMap<>();
        for (int d = -1; d <= 1; d += 2) {
            if (d < 0 && a.c.manoUnica) continue;
            Paso p = new Paso();
            int j = d > 0 ? a.i : a.i - 1, o = d > 0 ? a.i - 1 : a.i;
            p.x = a.c.x[j]; p.y = a.c.y[j];
            p.px = a.c.x[o]; p.py = a.c.y[o];
            p.c = a.c;
            p.desde = o;
            p.hasta = j;
            p.g = metros(a.x, a.y, p.x, p.y) / vel(a.c, true);
            if (!Double.isNaN(rumbo) && Math.abs(Guia.dif(rumbo(p.px, p.py, p.x, p.y), rumbo)) > 2) p.g += 45;
            if (a.c.x[a.i] == b.c.x[b.i] && a.c.y[a.i] == b.c.y[b.i] && a.c.x[a.i - 1] == b.c.x[b.i - 1] && a.c.y[a.i - 1] == b.c.y[b.i - 1]
                    && metros(p.px, p.py, a.x, a.y) < metros(p.px, p.py, b.x, b.y)) {
                p.llega = true; // misma cuadra
                p.f = 0;
                return p;
            }
            p.f = p.g + metros(p.x, p.y, b.x, b.y) / 29.2 * empuje;
            cola.add(p);
        }
        int vueltas = 0;
        while (!cola.isEmpty()) {
            Paso p = cola.poll();
            if (p.llega) return p;
            Double v = visto.get(estado(p));
            if (v != null && v <= p.g) continue;
            visto.put(estado(p), p.g);
            if ((++vueltas & 1023) == 0 && cancelada || vueltas > 1500000) return null;
            // si el destino está en pleno campo, el rodeo por asfalto no aparece nunca: no buscarlo por toda la provincia
            if (esquiva && vueltas > 150000) { cancelada = true; return null; }
            boolean fina = corta || metros(p.x, p.y, a.x, a.y) < radio || metros(p.x, p.y, b.x, b.y) < radio;
            Mapa m = fina ? fino : grueso;
            Hoja h = hoja(fina, p.x, p.y);
            int casa = p.y / m.LADO * m.COLS + p.x / m.LADO;
            int[] n = nudo(h, p.x, p.y), g = giros.get(clave(p.x, p.y));
            double llegaba = rumbo(p.px, p.py, p.x, p.y);
            for (int q = 0; q < n.length; q += 2) {
                Calle c = h.c[n[q]];
                if (!fina && c.clase > tope && c.clase != 5) continue;
                for (int d = -1; d <= 1; d += 2) {
                    int j = n[q + 1], k = j + d;
                    if (k < 0 || k >= c.x.length || d < 0 && c.manoUnica) continue;
                    if (g != null && prohibido(g, p, c.x[k], c.y[k])) continue;
                    double giro = Math.abs(Guia.dif(rumbo(p.x, p.y, c.x[k], c.y[k]), llegaba));
                    double t = giro > 2.8 ? 60 : giro > .9 ? 5 : giro > .5 ? 2 : 0;
                    if (c != p.c && c.clase > p.c.clase && c.clase == 4) t += 1;
                    double e = vel(c, fina);
                    Paso s = null;
                    for (; ; k += d) {
                        int ax = c.x[k - d], ay = c.y[k - d];
                        long ka = clave(ax, ay), kb = clave(c.x[k], c.y[k]);
                        if (ka == ga && kb == gb || ka == gb && kb == ga) {
                            Paso f = nuevo(p, c, j, k, d, fina, t + metros(ax, ay, b.x, b.y) / e * pena(c, ax, ay, c.x[k], c.y[k]));
                            f.llega = true;
                            f.f = f.g;
                            cola.add(f);
                        }
                        t += metros(ax, ay, c.x[k], c.y[k]) / e * pena(c, ax, ay, c.x[k], c.y[k]);
                        if (k + d < 0 || k + d >= c.x.length || casa(m, c, k) != casa || h.nudos.containsKey(kb)) {
                            s = nuevo(p, c, j, k, d, fina, t);
                            break;
                        }
                    }
                    Double w = visto.get(estado(s));
                    if (w != null && w <= s.g) continue;
                    s.f = s.g + metros(s.x, s.y, b.x, b.y) / 29.2 * empuje;
                    cola.add(s);
                }
            }
        }
        return null;
    }

    private static double vel(Calle c, boolean ciudad) {
        double v = (ciudad ? KMH_CIUDAD : KMH)[c.clase];
        return (c.tierra ? v * .55 : v) / 3.6;
    }

    private static Paso nuevo(Paso p, Calle c, int j, int k, int d, boolean fina, double t) {
        Paso s = new Paso();
        s.antes = p;
        s.c = c;
        s.desde = j;
        s.hasta = k;
        s.fina = fina;
        s.x = c.x[k]; s.y = c.y[k];
        s.px = c.x[k - d]; s.py = c.y[k - d];
        s.g = p.g + t;
        return s;
    }

    private static boolean prohibido(int[] g, Paso p, int x, int y) {
        for (int i = 0; i < g.length; i += 5) {
            if (g[i + 1] != p.px || g[i + 2] != p.py) continue;
            boolean este = g[i + 3] == x && g[i + 4] == y;
            if (g[i] == 0 ? este : !este) return true;
        }
        return false;
    }

    // ---- del camino a las indicaciones ----
    private Ruta armar(Paso fin, Apoyo a, Apoyo b) throws IOException {
        List<Paso> l = new ArrayList<>();
        for (Paso p = fin; p != null; p = p.antes) l.add(p);
        Collections.reverse(l);
        List<int[]> v = new ArrayList<>();
        List<Calle> cs = new ArrayList<>();
        List<Integer> cruce = new ArrayList<>();
        List<Double> seg = new ArrayList<>();
        v.add(new int[]{(int) Math.round(a.x), (int) Math.round(a.y)});
        cs.add(a.c);
        seg.add(0.0);
        int[] ultimo = {(int) Math.round(b.x), (int) Math.round(b.y)};
        double t = 0;
        for (int i = 0; i < l.size(); i++) {
            Paso p = l.get(i);
            if (i > 0) cruce.add(v.size() - 1);
            int d = p.hasta > p.desde ? 1 : -1;
            for (int k = p.desde + d; ; k += d) {
                int[] q = p.llega && k == p.hasta ? ultimo : new int[]{p.c.x[k], p.c.y[k]}, w = v.get(v.size() - 1);
                if (q[0] != w[0] || q[1] != w[1]) {
                    t += metros(w[0], w[1], q[0], q[1]) / vel(p.c, p.fina || i == 0);
                    v.add(q);
                    cs.add(p.c);
                    seg.add(t);
                }
                if (k == p.hasta) break;
            }
        }
        if (v.size() < 2) {
            v.add(new int[]{ultimo[0] + 1, ultimo[1]});
            cs.add(a.c);
            seg.add(1.0);
        }
        Ruta r = new Ruta();
        int n = v.size();
        r.x = new int[n];
        r.y = new int[n];
        r.metros = new double[n];
        r.segundos = new double[n];
        r.calle = cs.toArray(new Calle[0]);
        for (int i = 0; i < n; i++) {
            r.x[i] = v.get(i)[0];
            r.y[i] = v.get(i)[1];
            r.segundos[i] = seg.get(i);
            if (i > 0) r.metros[i] = r.metros[i - 1] + metros(r.x[i - 1], r.y[i - 1], r.x[i], r.y[i]);
        }
        maniobras(r, l, cruce);
        return r;
    }

    private void maniobras(Ruta r, List<Paso> l, List<Integer> cruce) throws IOException {
        Ruta.Maniobra rot = null;
        for (int z = 0; z < cruce.size(); z++) {
            int i = cruce.get(z);
            if (i <= 0 || i >= r.x.length - 1) continue;
            Paso p = l.get(z + 1);
            Calle de = r.calle[i], a = r.calle[i + 1];
            double s = r.metros[i];
            double[] atras = r.punto(Math.max(0, s - 18)), delante = r.punto(Math.min(r.largo(), s + 18));
            double entra = rumbo(atras[0], atras[1], r.x[i], r.y[i]), sale = rumbo(r.x[i], r.y[i], delante[0], delante[1]), giro = Math.toDegrees(Guia.dif(sale, entra));
            // las otras salidas que tenía este cruce
            Hoja h = hoja(p.fina, r.x[i], r.y[i]);
            int[] n = nudo(h, r.x[i], r.y[i]);
            List<double[]> otras = new ArrayList<>();
            for (int q = 0; q < n.length; q += 2) {
                Calle c = h.c[n[q]];
                for (int d = -1; d <= 1; d += 2) {
                    int k = n[q + 1] + d;
                    if (k < 0 || k >= c.x.length || d < 0 && c.manoUnica) continue;
                    if (c.x[k] == r.x[i - 1] && c.y[k] == r.y[i - 1] || c.x[k] == r.x[i + 1] && c.y[k] == r.y[i + 1]) continue;
                    double o = Math.toDegrees(Guia.dif(rumbo(r.x[i], r.y[i], c.x[k], c.y[k]), entra));
                    if (Math.abs(o) < 155) otras.add(new double[]{o, c.clase, c.rotonda ? 1 : 0});
                }
            }
            if (rot != null) {
                if (!a.rotonda) {
                    rot.salida++;
                    rot.nombre = nombre(r, i + 1);
                    rot = null;
                } else {
                    for (double[] o : otras) if (o[2] == 0 && o[1] < 6) { rot.salida++; break; }
                }
                continue;
            }
            if (a.rotonda && !de.rotonda) {
                rot = new Ruta.Maniobra();
                rot.tipo = Ruta.ROTONDA;
                rot.s = s;
                r.maniobras.add(rot);
                continue;
            }
            int tipo = -1;
            double g = Math.abs(giro), recto = 999;
            for (double[] o : otras) if (o[1] < 6 || a.clase == 6) recto = Math.min(recto, Math.abs(o[0]));
            if (g > 165) tipo = Ruta.EN_U;
            else if (otras.isEmpty() || recto == 999) continue;
            else if (g < 32) {
                // horqueta: avisamos si la otra rama también va para adelante y es comparable
                for (double[] o : otras)
                    if (Math.abs(o[0]) < 45 && (a.clase == 5 || o[1] == 5 && g > Math.abs(o[0]) || de.clase < 2 && o[1] <= a.clase && g > Math.abs(o[0]) + 6)) tipo = giro > o[0] ? Ruta.MANTENER_D : Ruta.MANTENER_I;
            } else if (g < 52 && (a.clase == 5 || recto < g)) tipo = giro > 0 ? Ruta.MANTENER_D : Ruta.MANTENER_I;
            else if (g >= 52 && (recto < g + 25 || !igual(de.nombre, a.nombre) || a.clase > de.clase)) tipo = giro > 0 ? Ruta.DERECHA : Ruta.IZQUIERDA;
            if (tipo < 0) continue;
            Ruta.Maniobra m = new Ruta.Maniobra();
            m.tipo = tipo;
            m.s = s;
            m.nombre = nombre(r, i + 1);
            Ruta.Maniobra u = r.maniobras.isEmpty() ? null : r.maniobras.get(r.maniobras.size() - 1);
            if (u != null && s - u.s < 45 && u.tipo == tipo && tipo < 2) { // dos dobladas pegadas para el mismo lado: vuelta en U
                u.tipo = Ruta.EN_U;
                u.nombre = m.nombre;
                continue;
            }
            if (u != null && s - u.s < 30 && u.tipo != Ruta.ROTONDA && (u.tipo == 2 || u.tipo == 3)) r.maniobras.remove(u);
            else if (u != null && s - u.s < 30 && tipo > 1 && tipo < 4) continue;
            r.maniobras.add(m);
        }
        Ruta.Maniobra f = new Ruta.Maniobra();
        f.tipo = Ruta.LLEGADA;
        f.s = r.largo();
        r.maniobras.add(f);
    }

    private static boolean igual(String a, String b) { return a == null ? b == null : a.equals(b); }

    /** El nombre de la calle que se toma; si es un enlace sin nombre, el de la que sigue. */
    private static String nombre(Ruta r, int i) {
        double s = r.metros[i];
        for (int k = i; k < r.x.length && r.metros[k] - s < 900; k++) if (r.calle[k].nombre != null && !r.calle[k].rotonda) return r.calle[k].nombre;
        return null;
    }
}
