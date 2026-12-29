package ar.launcherauto.motor;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** De qué es el camino: asfalto, tierra o sin datos, y dónde hay peajes. Lee lo que arma armar_superficie.py. */
public final class Superficie {
    public static final int ASFALTO = 0, TIERRA = 1, SIN_DATOS = 2;

    /** Un pedazo del camino, en metros desde la salida. */
    public static final class Tramo {
        public double desde, hasta;
        public String nombre;
        public double largo() { return hasta - desde; }
    }

    public static final class Detalle {
        public double asfalto;
        public final List<Tramo> tierra = new ArrayList<>(), dudosos = new ArrayList<>();
        /** Metros desde la salida. */
        public final List<Double> peajes = new ArrayList<>();

        public double metros(List<Tramo> l) {
            double t = 0;
            for (Tramo q : l) t += q.largo();
            return t;
        }

        /** Metros de tierra, o que podrían serlo. */
        public double dudas() { return metros(tierra) + metros(dudosos); }

        /** Un renglón por tema, para mostrar antes de salir. */
        public String texto() {
            StringBuilder s = new StringBuilder();
            double t = metros(tierra), d = metros(dudosos);
            if (t == 0 && d == 0) s.append("Todo por asfalto.");
            if (t > 0) {
                s.append("CAMINO DE TIERRA: ").append(km(t)).append(asfalto > 500 ? ". Asfalto: " + km(asfalto) + "." : ".");
                tramos(s, tierra);
            }
            if (d > 0) {
                s.append(t > 0 ? "\n" : "").append("PUEDE HABER TIERRA: en ").append(km(d)).append(" el mapa no dice de qué es el camino.");
                tramos(s, dudosos);
            }
            s.append("\nPeajes: ");
            if (peajes.isEmpty()) s.append("no figura ninguno.");
            else {
                s.append(peajes.size()).append(peajes.size() > 1 ? ", en los km " : ", en el km ");
                for (int i = 0; i < peajes.size(); i++) s.append(i == 0 ? "" : i == peajes.size() - 1 ? " y " : ", ").append(Math.round(peajes.get(i) / 1000));
                s.append(" del viaje.");
            }
            return s.toString();
        }

        private static void tramos(StringBuilder s, List<Tramo> l) {
            for (int i = 0; i < Math.min(3, l.size()); i++) {
                Tramo q = l.get(i);
                s.append("\n  •  ").append(q.desde < 500 ? "Desde la salida" : "A los " + km(q.desde)).append(": ").append(km(q.largo())).append(q.nombre == null ? "" : " por " + q.nombre);
            }
            if (l.size() > 3) s.append("\n  •  Y ").append(l.size() - 3).append(l.size() == 4 ? " tramo más" : " tramos más");
        }

        /** Las grabaciones que lo cuentan. */
        public List<String> frases(boolean radares) {
            List<String> l = new ArrayList<>();
            // una cuadra de tierra al llegar no merece un aviso hablado
            if (metros(tierra) >= 600) l.add("camino_tierra");
            else if (!dudosos.isEmpty()) l.add("camino_dudoso");
            else if (tierra.isEmpty()) l.add("camino_asfalto");
            if (!peajes.isEmpty()) l.add("camino_peajes");
            if (radares) l.add("camino_radares");
            return l;
        }
    }

    public static String km(double m) {
        if (m < 950) return Math.max(50, Math.round(m / 50) * 50) + " metros";
        return m < 10000 ? String.format(Locale.GERMANY, "%.1f km", m / 1000) : Math.round(m / 1000) + " km";
    }

    private final int[] px, py;
    private final byte[] tierra, dudosos;

    public Superficie(InputStream i) throws IOException {
        DataInputStream d = new DataInputStream(i);
        if (d.readInt() != 0x4C535531) throw new IOException("El archivo de caminos no es válido");
        px = new int[d.readInt()];
        py = new int[px.length];
        for (int k = 0; k < px.length; k++) {
            px[k] = d.readInt();
            py[k] = d.readInt();
        }
        tierra = new byte[d.readInt()];
        d.readFully(tierra);
        dudosos = new byte[d.readInt()];
        d.readFully(dudosos);
    }

    private static boolean esta(byte[] f, long h) {
        long u = h & 0xffffffffL, v = h >>> 32 | 1, n = f.length * 8L;
        for (int i = 0; i < 11; i++) {
            long k = (u + i * v & 0xffffffffL) % n;
            if ((f[(int) (k >> 3)] >> (k & 7) & 1) == 0) return false;
        }
        return true;
    }

    int tramo(int ax, int ay, int bx, int by) {
        long p = Red.clave(ax, ay), q = Red.clave(bx, by);
        long h = Math.min(p, q) * 0x9E3779B97F4A7C15L ^ Math.max(p, q) * 0xC2B2AE3D27D4EB4FL;
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        h ^= h >>> 31;
        return esta(tierra, h) ? TIERRA : esta(dudosos, h) ? SIN_DATOS : ASFALTO;
    }

    public Detalle mirar(Ruta r) {
        int n = r.x.length;
        int[] q = new int[n];
        for (int i = 1; i < n; i++) q[i] = r.calle[i].tierra ? TIERRA : r.calle[i].clase < 2 || r.calle[i].clase > 4 ? ASFALTO : tramo(r.x[i - 1], r.y[i - 1], r.x[i], r.y[i]);
        // las puntas están cortadas por la mitad: valen como su vecino
        if (n > 3) {
            if (!r.calle[1].tierra) q[1] = q[2];
            if (!r.calle[n - 1].tierra) q[n - 1] = q[n - 2];
        }
        Detalle d = new Detalle();
        juntar(r, q, TIERRA, 200, d.tierra);
        juntar(r, q, SIN_DATOS, 1000, d.dudosos);
        d.asfalto = Math.max(0, r.largo() - d.metros(d.tierra) - d.metros(d.dudosos));
        for (int k = 0; k < px.length; k++) {
            double s = r.donde(px[k], py[k], 25);
            if (s < 0) continue;
            boolean otra = true;
            for (double o : d.peajes) if (Math.abs(o - s) < 700) otra = false; // las otras cabinas del mismo peaje
            if (otra) d.peajes.add(s);
        }
        java.util.Collections.sort(d.peajes);
        return d;
    }

    /** Une los pedazos separados por poco y descarta los muy cortos. */
    private static void juntar(Ruta r, int[] q, int tipo, double minimo, List<Tramo> l) {
        List<Tramo> t = new ArrayList<>();
        Tramo u = null;
        for (int i = 1; i < q.length; i++) {
            if (q[i] != tipo) continue;
            boolean otro = u == null || r.metros[i - 1] - u.hasta > 300;
            for (int k = i - 1; !otro && k > 0 && r.metros[k] > u.hasta; k--) if (tipo == SIN_DATOS && q[k] == TIERRA) otro = true;
            if (otro) {
                t.add(u = new Tramo());
                u.desde = r.metros[i - 1];
            }
            u.hasta = r.metros[i];
            if (u.nombre == null) u.nombre = r.calle[i].nombre;
        }
        for (Tramo x : t) if (x.largo() >= minimo) l.add(x);
    }
}
