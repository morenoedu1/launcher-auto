import ar.launcherauto.motor.*;
import java.io.*;

/** Calcula viajes reales y escribe las indicaciones, para revisarlas en una PC. */
public class PruebaRutas {
    static final String[] T = {"doblá a la derecha", "doblá a la izquierda", "mantenete a la derecha", "mantenete a la izquierda", "pegá la vuelta", "rotonda", "llegás"};

    public static void main(String[] a) throws Exception {
        RandomAccessFile r = new RandomAccessFile(a[0], "r");
        Red red = new Red(new Paquete((p, b) -> { r.seek(p); r.readFully(b); }));
        Superficie sup = a.length > 1 ? new Superficie(new BufferedInputStream(new FileInputStream(a[1]))) : null;
        String[][] v = {{"Venado, centro a Ruta 8", "-33.7456,-61.9688", "-33.7300,-61.9500"}, {"Venado a Rosario", "-33.7456,-61.9688", "-32.9468,-60.6393"}, {"Venado a Córdoba", "-33.7456,-61.9688", "-31.4167,-64.1836"},
                {"Venado a Buenos Aires", "-33.7456,-61.9688", "-34.6037,-58.3816"}, {"Venado a Bariloche", "-33.7456,-61.9688", "-41.1335,-71.3103"}, {"Venado a Rufino", "-33.7456,-61.9688", "-34.2683,-62.7116"},
                {"Venado a Elortondo", "-33.7456,-61.9688", "-33.7010,-61.6170"}, {"Venado a Maggiolo", "-33.7456,-61.9688", "-33.7220,-62.2430"}, {"Rosario a Santa Fe", "-32.9468,-60.6393", "-31.6333,-60.7000"},
                {"Venado a Chapuy", "-33.7456,-61.9688", "-33.8010,-61.7390"}, {"Venado a San Eduardo", "-33.7456,-61.9688", "-33.8730,-62.0930"}, {"Buenos Aires a Mar del Plata", "-34.6037,-58.3816", "-38.0055,-57.5426"},
                {"Venado a Carmen por el campo", "-33.7456,-61.9688", "-33.8300,-61.8600"}, {"Venado al campo, al norte", "-33.7456,-61.9688", "-33.6300,-61.9900"}, {"Venado a Teodelina", "-33.7456,-61.9688", "-34.1900,-61.5300"}, {"Cafayate a Cachi", "-26.0730,-65.9760", "-25.1200,-66.1640"}};
        for (String[] q : v) {
            double[] s = dos(q[1]), d = dos(q[2]);
            long t = System.nanoTime();
            Ruta o = red.buscar(s[0], s[1], Double.NaN, d[0], d[1]);
            System.out.printf("%n== %s: %s en %.1f s%n", q[0], o == null ? "SIN CAMINO" : String.format("%.1f km, %d h %02d", o.largo() / 1000, (int) o.tiempo() / 3600, (int) o.tiempo() / 60 % 60), (System.nanoTime() - t) / 1e9);
            if (o == null) System.exit(1);
            if (sup != null) { Superficie.Detalle e = sup.mirar(o); System.out.println(e.texto() + "\n  " + e.frases(false)); }
            int n = 0;
            for (Ruta.Maniobra m : o.maniobras) if (n++ < 14 || n > o.maniobras.size() - 8) System.out.printf("  km %7.2f  %s%s%s%n", m.s / 1000, T[m.tipo], m.tipo == Ruta.ROTONDA ? ", salida " + m.salida : "", m.nombre == null ? "" : ": " + m.nombre);
            System.out.println("  " + o.maniobras.size() + " maniobras. Memoria: " + (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1000000 + " MB");
        }
        Buscador b = new Buscador(new Paquete((p, z) -> { r.seek(p); r.readFully(z); }));
        double[] c = dos("-33.7456,-61.9688");
        for (String q : new String[]{"rosario", "belgrano y san martin", "moreno y maipu", "san martin y cordoba, rosario", "castelli 850", "ypf", "hospital", "kartodromo", "aeropuerto rosario", "mar del plata", "obelisco"}) {
            long t = System.nanoTime();
            java.util.List<Buscador.Lugar> l = b.buscar(q, c[0], c[1]);
            System.out.printf("%n¿%s? %d ms%n", q, (System.nanoTime() - t) / 1000000);
            for (int i = 0; i < Math.min(5, l.size()); i++) System.out.println("  " + l.get(i).nombre + " (" + l.get(i).detalle + ")");
        }
    }

    static double[] dos(String s) {
        String[] t = s.split(",");
        return new double[]{(Double.parseDouble(t[1]) + 180) * Mapa.UNI, (Double.parseDouble(t[0]) + 90) * Mapa.UNI};
    }
}
