package ar.launcherauto.motor;

import java.util.List;

/** Sigue la posición del auto: la suaviza entre lecturas del GPS y la apoya en la calle. */
public final class Guia {
    public static final double KY = 110574 / Mapa.UNI;
    private final Mapa mapa;
    public double x, y;          // posición que se muestra
    public double rumbo;         // radianes, 0 = norte, horario
    public double vel;           // km/h que se muestra
    public Calle actual;
    public String nombre, proxima;
    public double distProxima;
    public boolean hayPosicion;
    private double gx, gy, gRumbo, gVel, edad = 99, reloj, reloj2;
    private boolean rumboFirme;

    // simulación
    public boolean simula;
    private Ruta sr;
    private double sm;
    private Calle sc;
    private int si, sd = 1, cruces;
    private double st;

    /** Lo que va en el velocímetro. */
    String velocidad() { return dudosa ? "–" : String.valueOf(Math.round(vel)); }

    public Guia(Mapa m) { mapa = m; }

    public double kx() { return 111320 / Mapa.UNI * Math.cos(Math.toRadians(y / Mapa.UNI - 90)); }

    public void ubicar(double lat, double lon) {
        x = gx = (lon + 180) * Mapa.UNI;
        y = gy = (lat + 90) * Mapa.UNI;
        hayPosicion = true;
    }

    /** La posición es aproximada: no se sabe la velocidad. */
    public boolean dudosa;

    /** Lectura sin GPS, por wifi o antenas, con su error en metros. Mueve el auto sin inventar velocidad. */
    public void aproximar(double lat, double lon, double error) {
        double nx = (lon + 180) * Mapa.UNI, ny = (lat + 90) * Mapa.UNI, mx = (nx - gx) * kx(), my = (ny - gy) * KY, d = Math.hypot(mx, my);
        dudosa = true;
        gVel = 0;
        edad = 0;
        refT = -1;
        if (hayPosicion && d < Math.max(15, error * .6)) return; // dentro del error: no temblar
        if (hayPosicion && d > Math.max(40, error)) {
            gRumbo = Math.atan2(mx, my);
            if (!rumboFirme || d > 400) { rumbo = gRumbo; rumboFirme = true; }
        }
        gx = nx;
        gy = ny;
        if (!hayPosicion || Math.hypot((nx - x) * kx(), (ny - y) * KY) > 400) { x = nx; y = ny; actual = null; }
        hayPosicion = true;
    }

    private double refX, refY, refT = -1, propio = -1;

    /** Lectura del GPS, con la hora en segundos. Velocidad o rumbo en negativo si el equipo no los da. */
    public void gps(double lat, double lon, double kmh, double grados, double t) {
        double nx = (lon + 180) * Mapa.UNI, ny = (lat + 90) * Mapa.UNI;
        // rumbo y velocidad propios, por lo que nos movimos
        double mx = (nx - refX) * kx(), my = (ny - refY) * KY, m = Math.hypot(mx, my);
        if (refT < 0 || t - refT > 8 || m > 400) { refX = nx; refY = ny; refT = t; propio = -1; }
        else if (m > 9 && t > refT) {
            propio = (Math.toDegrees(Math.atan2(mx, my)) + 360) % 360;
            if (kmh < 0) kmh = m / (t - refT) * 3.6;
            refX = nx; refY = ny; refT = t;
        }
        if (kmh < 0) kmh = t - refT > 5 ? 0 : gVel;
        if (grados <= 0) grados = propio; // hay equipos que informan cero cuando no lo saben
        gVel = kmh < 2 ? 0 : kmh;
        dudosa = false;
        if (grados >= 0 && kmh > 4) {
            gRumbo = Math.toRadians(grados);
            if (!rumboFirme) { rumbo = gRumbo; rumboFirme = true; }
        }
        gx = nx;
        gy = ny;
        edad = 0;
        double lejos = Math.hypot((nx - x) * kx(), (ny - y) * KY);
        if (!hayPosicion || lejos > 150) { x = nx; y = ny; actual = null; }
        hayPosicion = true;
    }

    public void avanzar(double dt) {
        if (!hayPosicion) return;
        if (simula) { dudosa = false; simular(dt); }
        edad += dt;
        reloj2 += dt;
        if (edad > 4 && !simula) gVel = Math.max(0, gVel - 10 * dt); // sin señal: no seguir de largo
        vel += (gVel - vel) * Math.min(1, dt * 2.5);
        if (gVel == 0 && vel < .7) vel = 0;
        double k = kx(), m = gVel / 3.6 * dt;
        if (edad < 4) {
            gx += Math.sin(gRumbo) * m / k;
            gy += Math.cos(gRumbo) * m / KY;
        }
        double px = gx, py = gy, meta = gRumbo;
        double[] a = apoyar(gx, gy, gRumbo, gVel > 4);
        if (a != null) {
            px = a[0];
            py = a[1];
            if (gVel > 4 || dudosa) meta = a[2];
        }
        double f = Math.min(1, dt * (dudosa ? .9 : 3)); // las aproximadas llegan de a saltos: deslizarse
        if (gVel > 0) { x += Math.sin(gRumbo) * m / k; y += Math.cos(gRumbo) * m / KY; }
        x += (px - x) * f;
        y += (py - y) * f;
        rumbo += dif(meta, rumbo) * Math.min(1, dt * 3.5);
        reloj -= dt;
        if (reloj <= 0) { reloj = .4; buscarProxima(); }
    }

    static double dif(double a, double b) {
        double d = (a - b) % (2 * Math.PI);
        return d > Math.PI ? d - 2 * Math.PI : d < -Math.PI ? d + 2 * Math.PI : d;
    }

    /** Punto de la calle más creíble: cerca, y en el sentido en que vamos. */
    private double[] apoyar(double qx, double qy, double r, boolean conRumbo) {
        double k = kx(), mejor = 1e9, fx = 0, fy = 0, fr = 0;
        Calle c = null;
        for (Calle t : mapa.cerca(qx, qy, 40 / k, 40 / KY))
            for (int i = 1; i < t.x.length; i++) {
                double ax = (t.x[i - 1] - qx) * k, ay = (t.y[i - 1] - qy) * KY;
                double dx = (t.x[i] - t.x[i - 1]) * k, dy = (t.y[i] - t.y[i - 1]) * KY, l = dx * dx + dy * dy;
                if (l == 0) continue;
                double u = Math.max(0, Math.min(1, -(ax * dx + ay * dy) / l));
                double ex = ax + u * dx, ey = ay + u * dy, d = Math.hypot(ex, ey);
                if (d > 25) continue;
                double g = Math.atan2(dx, dy), e = Math.abs(dif(g, r));
                if (e > Math.PI / 2) { g += Math.PI; e = Math.PI - e; }
                if (conRumbo && e > 1) continue; // calle que cruzamos, no la nuestra
                double p = d + (conRumbo ? e * 22 : 0) + (t.clase >= 6 ? 8 : 0);
                if (nombre != null && nombre.equals(t.nombre)) p -= 5;
                if (p < mejor) { mejor = p; c = t; fx = qx + ex / k; fy = qy + ey / KY; fr = g; }
            }
        actual = c;
        // al doblar hay un instante sin calle: el nombre se sostiene un momento
        if (c == null) { if (reloj2 > 2.5) nombre = null; return null; }
        reloj2 = 0;
        nombre = c.nombre;
        return new double[]{fx, fy, fr};
    }

    /** Primer cruce por delante con una calle que tenga otro nombre. */
    private void buscarProxima() {
        proxima = null;
        if (actual == null) return;
        double k = kx(), s = Math.sin(rumbo), c = Math.cos(rumbo), mejor = vel > 75 ? 3000 : 700;
        List<Calle> t = mapa.cerca(x, y, mejor / k, mejor / KY);
        java.util.HashMap<Long, Double> mios = new java.util.HashMap<>();
        for (Calle a : t) {
            if (a != actual && (nombre == null || !nombre.equals(a.nombre))) continue;
            for (int i = 0; i < a.x.length; i++) {
                double dx = (a.x[i] - x) * k, dy = (a.y[i] - y) * KY, f = dx * s + dy * c, l = Math.abs(dx * c - dy * s);
                if (f > 6 && f < mejor && l < 20 + f * .6) mios.put((long) a.x[i] << 32 | a.y[i], Math.hypot(f, l));
            }
        }
        for (Calle a : t) {
            if (a.nombre == null || a.nombre.equals(nombre)) continue;
            for (int i = 0; i < a.x.length; i++) {
                Double d = mios.get((long) a.x[i] << 32 | a.y[i]);
                if (d != null && d < mejor) { mejor = d; proxima = a.nombre; distProxima = d; }
            }
        }
    }

    /** Arranca un paseo de mentira en la calle más cercana. */
    public boolean empezarSimulacion() {
        double k = kx(), mejor = 1e9;
        sc = null;
        sr = null;
        for (Calle t : mapa.cerca(x, y, 1500 / k, 1500 / KY)) {
            if (t.clase > 4 || t.nombre == null) continue;
            for (int i = 1; i < t.x.length; i++) {
                double d = Math.hypot((t.x[i] - x) * k, (t.y[i] - y) * KY);
                if (d < mejor) { mejor = d; sc = t; si = i - 1; st = 0; }
            }
        }
        if (sc == null) return false;
        sd = 1;
        simula = true;
        gVel = vel = 0;
        ubicarEnSim();
        x = gx;
        y = gy;
        rumbo = gRumbo;
        return true;
    }

    /** Paseo de mentira por un camino calculado. */
    public void simularRuta(Ruta r) {
        sr = r;
        sm = 0;
        simula = true;
        gVel = vel = 0;
        double[] p = r.punto(0);
        x = gx = p[0];
        y = gy = p[1];
        rumbo = gRumbo = p[2];
        actual = null;
    }

    private void porRuta(double dt) {
        int i = sr.indice(sm);
        double obj = Math.max(20, (sr.metros[i + 1] - sr.metros[i]) / Math.max(.01, sr.segundos[i + 1] - sr.segundos[i]) * 3.6);
        // afloja antes de cada maniobra y al llegar
        for (Ruta.Maniobra m : sr.maniobras) {
            double d = m.s - sm;
            if (d > -12 && d < 400) obj = Math.min(obj, (m.tipo == Ruta.LLEGADA ? 6 : m.tipo == Ruta.MANTENER_D || m.tipo == Ruta.MANTENER_I ? 60 : 22) + Math.sqrt(Math.max(0, d)) * 7);
        }
        gVel += Math.max(-26 * dt, Math.min(9 * dt, obj - gVel));
        sm = Math.min(sr.largo(), sm + gVel / 3.6 * dt);
        if (sm >= sr.largo() - 1) gVel = 0;
        double[] p = sr.punto(sm);
        gx = p[0];
        gy = p[1];
        gRumbo = p[2];
        gx -= Math.sin(gRumbo) * gVel / 3.6 * dt / kx();
        gy -= Math.cos(gRumbo) * gVel / 3.6 * dt / KY;
        edad = 0;
    }

    public double[] simulado() { return new double[]{gx, gy, gVel / 3.6}; }

    public void terminarSimulacion() { sr = null; simula = false; gVel = 0; edad = 99; }

    private void ubicarEnSim() {
        int j = si + sd;
        gx = sc.x[si] + (sc.x[j] - sc.x[si]) * st;
        gy = sc.y[si] + (sc.y[j] - sc.y[si]) * st;
        gRumbo = Math.atan2((sc.x[j] - sc.x[si]) * kx(), (sc.y[j] - sc.y[si]) * KY);
    }

    private void simular(double dt) {
        if (sr != null) { porRuta(dt); return; }
        double obj = sc.clase == 0 ? 95 : sc.clase == 1 ? 75 : sc.clase <= 3 ? 52 : 36;
        gVel += Math.max(-14 * dt, Math.min(6 * dt, obj - gVel));
        double m = gVel / 3.6 * dt, k = kx();
        for (int v = 0; v < 20 && m > 0; v++) {
            int j = si + sd;
            double l = Math.hypot((sc.x[j] - sc.x[si]) * k, (sc.y[j] - sc.y[si]) * KY);
            if (st * l + m < l) { st += m / l; m = 0; break; }
            m -= l * (1 - st);
            st = 0;
            si = j;
            elegir(k);
        }
        ubicarEnSim();
        // lo que sigue suma el avance de este cuadro: se lo descontamos
        gx -= Math.sin(gRumbo) * gVel / 3.6 * dt / k;
        gy -= Math.cos(gRumbo) * gVel / 3.6 * dt / KY;
        edad = 0;
    }

    /** En cada esquina: seguir derecho y, cada tanto, doblar. */
    private void elegir(double k) {
        int vx = sc.x[si], vy = sc.y[si], dir = sd;
        double r = Math.atan2((vx - sc.x[si - sd]) * k, (vy - sc.y[si - sd]) * KY);
        boolean fin = si + sd < 0 || si + sd >= sc.x.length;
        Calle mc = null;
        int mi = 0, md = 1, salidas = 0;
        double mejor = 1e9;
        boolean doblar = cruces > 0 && cruces % 9 == 0;
        for (Calle t : mapa.cerca(vx, vy, 2, 2)) {
            if (t.clase >= 6) continue;
            for (int i = 0; i < t.x.length; i++) {
                if (t.x[i] != vx || t.y[i] != vy) continue;
                for (int d = -1; d <= 1; d += 2) {
                    if (i + d < 0 || i + d >= t.x.length || t.manoUnica && d < 0) continue;
                    double e = Math.abs(dif(Math.atan2((t.x[i + d] - vx) * k, (t.y[i + d] - vy) * KY), r));
                    if (e > 2.6) continue;
                    if (e > .8) salidas++;
                    double p = doblar ? Math.abs(e - Math.PI / 2) : e;
                    if (p < mejor) { mejor = p; mc = t; mi = i; md = d; }
                }
            }
        }
        if (salidas > 0) cruces++;
        if (mc != null && (fin || doblar && mejor < .5)) { sc = mc; si = mi; sd = md; if (doblar) cruces++; }
        else if (fin) sd = -dir; // calle sin salida: pegamos la vuelta
    }
}
