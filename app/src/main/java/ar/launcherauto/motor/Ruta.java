package ar.launcherauto.motor;

import java.util.ArrayList;
import java.util.List;

/** Un camino ya calculado, con sus maniobras. */
public final class Ruta {
    public static final int DERECHA = 0, IZQUIERDA = 1, MANTENER_D = 2, MANTENER_I = 3, EN_U = 4, ROTONDA = 5, LLEGADA = 6;

    public static final class Maniobra {
        /** Metros desde la salida. */
        public double s;
        public int tipo, salida;
        public String nombre;
    }

    public int[] x, y;
    /** Metros y segundos acumulados en cada punto. */
    public double[] metros, segundos;
    /** Calle del tramo que llega a cada punto. */
    public Calle[] calle;
    public final List<Maniobra> maniobras = new ArrayList<>();
    public String destino = "";
    /** Se calculó esquivando la tierra: si hay que recalcular, igual. */
    public boolean sinTierra;
    /** De qué es el camino; null si no se pudo mirar. */
    public Superficie.Detalle detalle;

    public double largo() { return metros[metros.length - 1]; }
    public double tiempo() { return segundos[segundos.length - 1]; }

    private static final java.util.regex.Pattern NACIONAL = java.util.regex.Pattern.compile("(?i)\\bruta nacional\\b|^ruta \\d|\\bautopista\\b|\\bautov[ií]a\\b|\\bRN ?\\d");

    /** Metros por rutas nacionales, autovías y autopistas. */
    public double nacional() {
        double t = 0;
        String antes = null;
        boolean era = false;
        for (int i = 1; i < x.length; i++) {
            String n = calle[i].nombre;
            if (n != antes) era = (antes = n) != null && NACIONAL.matcher(n).find();
            if (era) t += metros[i] - metros[i - 1];
        }
        return t;
    }

    /** Último punto que quedó atrás a esos metros de la salida. */
    public int indice(double s) {
        int i = java.util.Arrays.binarySearch(metros, s);
        if (i < 0) i = -i - 2;
        return Math.max(0, Math.min(metros.length - 2, i));
    }

    /** Si el camino pasa a menos de esos metros de un punto. */
    public boolean cerca(double px, double py, double m) { return donde(px, py, m) >= 0; }

    /** A cuántos metros de la salida pasa cerca de un punto, o -1. */
    public double donde(double px, double py, double m) {
        double k = Red.kx(py), lx = m / k, ly = m / Guia.KY;
        for (int i = 1; i < x.length; i++) {
            if (Math.max(x[i - 1], x[i]) < px - lx || Math.min(x[i - 1], x[i]) > px + lx || Math.max(y[i - 1], y[i]) < py - ly || Math.min(y[i - 1], y[i]) > py + ly) continue;
            double ax = (x[i - 1] - px) * k, ay = (y[i - 1] - py) * Guia.KY, dx = (x[i] - x[i - 1]) * k, dy = (y[i] - y[i - 1]) * Guia.KY, l = dx * dx + dy * dy;
            double u = l == 0 ? 0 : Math.max(0, Math.min(1, -(ax * dx + ay * dy) / l));
            if (Math.hypot(ax + u * dx, ay + u * dy) < m) return metros[i - 1] + u * (metros[i] - metros[i - 1]);
        }
        return -1;
    }

    /** {x, y, rumbo} a esos metros. */
    public double[] punto(double s) {
        int i = indice(s);
        double l = metros[i + 1] - metros[i], u = l == 0 ? 0 : Math.max(0, Math.min(1, (s - metros[i]) / l));
        return new double[]{x[i] + (x[i + 1] - x[i]) * u, y[i] + (y[i + 1] - y[i]) * u, Red.rumbo(x[i], y[i], x[i + 1], y[i + 1])};
    }
}
