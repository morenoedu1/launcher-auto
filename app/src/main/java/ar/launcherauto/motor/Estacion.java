package ar.launcherauto.motor;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Una estación de servicio. Salen de los lugares del mapa. */
public final class Estacion {
    public double x, y;
    /** Como figura en el mapa, y lo que entra en el cartelito. */
    public String nombre, marca;

    /** Una estación a tantos metros de la salida de un camino. */
    public static final class EnCamino {
        public Estacion e;
        public double s;
    }

    private static final Pattern MARCA = Pattern.compile("(?i)(?<!\\p{L})(YPF|Shell|Axion|Puma|Gulf|Refinor|Dapsa|Petrobras|A\\.?C\\.?A|Voy|GNC)(?!\\p{L})");

    static String marca(String n) {
        Matcher m = MARCA.matcher(n);
        if (!m.find()) return "";
        String s = m.group(1).replace(".", "");
        return s.length() <= 3 && !s.equalsIgnoreCase("voy") ? s.toUpperCase(java.util.Locale.ROOT) : s.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + s.substring(1).toLowerCase(java.util.Locale.ROOT);
    }

    public static List<Estacion> leer(InputStream lugares) throws IOException {
        List<Estacion> l = new ArrayList<>();
        Map<Long, List<Estacion>> celdas = new HashMap<>();
        try (BufferedReader b = new BufferedReader(new InputStreamReader(lugares, "UTF-8"))) {
            for (String s; (s = b.readLine()) != null; ) {
                if (!s.contains("\tEstación de servicio\t")) continue;
                String[] t = s.split("\t", -1);
                Estacion e = new Estacion();
                e.nombre = t[1];
                e.marca = marca(t[1]);
                e.x = Integer.parseInt(t[3]);
                e.y = Integer.parseInt(t[4]);
                if (repetida(celdas, e)) continue;
                celdas.computeIfAbsent(celda(e.x, e.y, 0, 0), k -> new ArrayList<>()).add(e);
                l.add(e);
            }
        }
        return l;
    }

    private static long celda(double x, double y, int i, int j) { return ((long) (x / 400) + i) << 32 | (long) (y / 400) + j; }

    /** El mismo lugar cargado dos veces, como punto y como edificio. */
    private static boolean repetida(Map<Long, List<Estacion>> celdas, Estacion e) {
        double k = Red.kx(e.y);
        for (int i = -1; i <= 1; i++)
            for (int j = -1; j <= 1; j++) {
                List<Estacion> q = celdas.get(celda(e.x, e.y, i, j));
                if (q != null) for (Estacion o : q) if (Math.hypot((o.x - e.x) * k, (o.y - e.y) * Guia.KY) < 70) return true;
            }
        return false;
    }

    /** Las que están sobre el camino, en orden. En autopista, sólo las de mi mano. */
    public static List<EnCamino> enCamino(List<Estacion> todas, Ruta r) {
        List<EnCamino> l = new ArrayList<>();
        int x0 = Integer.MAX_VALUE, y0 = x0, x1 = 0, y1 = 0;
        for (int i = 0; i < r.x.length; i++) {
            x0 = Math.min(x0, r.x[i]);
            x1 = Math.max(x1, r.x[i]);
            y0 = Math.min(y0, r.y[i]);
            y1 = Math.max(y1, r.y[i]);
        }
        for (Estacion e : todas) {
            double k = Red.kx(e.y), mejor = 120, lx = mejor / k, ly = mejor / Guia.KY;
            if (e.x < x0 - lx || e.x > x1 + lx || e.y < y0 - ly || e.y > y1 + ly) continue;
            EnCamino c = null;
            boolean enfrente = false;
            for (int i = 1; i < r.x.length; i++) {
                if (Math.max(r.x[i - 1], r.x[i]) < e.x - lx || Math.min(r.x[i - 1], r.x[i]) > e.x + lx || Math.max(r.y[i - 1], r.y[i]) < e.y - ly || Math.min(r.y[i - 1], r.y[i]) > e.y + ly) continue;
                double ax = (r.x[i - 1] - e.x) * k, ay = (r.y[i - 1] - e.y) * Guia.KY, dx = (r.x[i] - r.x[i - 1]) * k, dy = (r.y[i] - r.y[i - 1]) * Guia.KY, q = dx * dx + dy * dy;
                double u = q == 0 ? 0 : Math.max(0, Math.min(1, -(ax * dx + ay * dy) / q)), d = Math.hypot(ax + u * dx, ay + u * dy);
                if (d >= mejor) continue;
                mejor = d;
                if (c == null) c = new EnCamino();
                c.e = e;
                c.s = r.metros[i - 1] + u * (r.metros[i] - r.metros[i - 1]);
                // de dos manos separadas, las de la izquierda quedan del otro lado del cantero
                enfrente = r.calle[i].clase == 0 && r.calle[i].manoUnica && d > 12 && dx * -ay - dy * -ax > 0;
            }
            if (c != null && !enfrente) l.add(c);
        }
        l.sort((a, b) -> Double.compare(a.s, b.s));
        return l;
    }
}
