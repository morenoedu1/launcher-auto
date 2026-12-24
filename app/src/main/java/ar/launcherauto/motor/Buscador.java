package ar.launcherauto.motor;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Busca destinos en el mapa guardado: ciudades, esquinas, calles y lugares. */
public final class Buscador {
    public static final class Lugar {
        public String nombre, detalle;
        public double x, y;
        double puntaje;
    }

    private static final class Ciudad {
        String nombre, llano;
        char tipo;
        int x, y;
    }

    private final Paquete paquete;
    private final Mapa mapa;
    private List<Ciudad> ciudades;
    // nombres de calles alrededor del último centro consultado
    private Map<String, List<Calle>> calles;
    private double cx, cy;

    public Buscador(Paquete p) throws IOException {
        paquete = p;
        mapa = new Mapa(p.fino(), null);
    }

    static String llano(String s) {
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "").replaceAll("[^a-z0-9]+", " ").trim();
    }

    /** Palabras que no ayudan a distinguir una calle. */
    private static String calle(String s) {
        return llano(s).replaceAll("\\b(avenida|avda|av|calle|boulevard|bulevar|bv|general|gral|intendente|int|presidente|pte|doctor|dr|ruta nacional|ruta provincial)\\b", " ").replaceAll(" +", " ").trim();
    }

    private synchronized List<Ciudad> ciudades() throws IOException {
        if (ciudades != null) return ciudades;
        List<Ciudad> l = new ArrayList<>();
        try (BufferedReader r = leer()) {
            for (String s; (s = r.readLine()) != null && s.charAt(0) < 'p'; ) {
                String[] t = s.split("\t");
                Ciudad c = new Ciudad();
                c.tipo = t[0].charAt(0);
                c.nombre = t[1];
                c.llano = llano(t[1]);
                c.x = Integer.parseInt(t[3]);
                c.y = Integer.parseInt(t[4]);
                l.add(c);
            }
        }
        return ciudades = l;
    }

    private BufferedReader leer() throws IOException { return new BufferedReader(new InputStreamReader(paquete.lugares(), StandardCharsets.UTF_8), 32768); }

    /** La localidad de un punto. */
    private String localidad(double x, double y) throws IOException {
        Ciudad m = null;
        double mejor = 40000;
        for (Ciudad c : ciudades()) {
            if (c.tipo > 'd' || Math.abs(c.y - y) * Guia.KY > 40000) continue;
            // una ciudad grande llega más lejos que un pueblo
            double d = Red.metros(c.x, c.y, x, y) / (c.tipo == 'a' ? 4 : c.tipo == 'b' ? 2 : 1);
            if (d < mejor) { mejor = d; m = c; }
        }
        return m == null ? "" : m.nombre;
    }

    static String lejos(double m) { return m < 950 ? Math.round(m / 50) * 50 + " m" : m < 9950 ? String.format(Locale.GERMANY, "%.1f km", m / 1000) : Math.round(m / 1000) + " km"; }

    /** Hasta 25 resultados, el mejor primero. x, y: dónde estamos. */
    public List<Lugar> buscar(String texto, double x, double y) throws IOException {
        List<Lugar> l = new ArrayList<>();
        String q = llano(texto);
        if (q.length() < 2) return l;
        double bx = x, by = y;
        String donde = texto;
        // "Belgrano y San Martín, Rosario": lo que va después de la coma es la ciudad
        int coma = texto.lastIndexOf(',');
        if (coma > 0) {
            Ciudad c = ciudad(llano(texto.substring(coma + 1)), x, y);
            if (c != null) {
                bx = c.x;
                by = c.y;
                donde = texto.substring(0, coma);
            }
        }
        String[] esquina = llano(donde).split(" (y|e|esquina|esq) ");
        if (esquina.length > 1 && esquina[0].length() > 1) esquinas(l, esquina[0], esquina[1], bx, by);
        String corto = llano(donde);
        for (Ciudad c : ciudades()) {
            double p = parecido(c.llano, q);
            if (p == 0) continue;
            double d = Red.metros(c.x, c.y, x, y);
            Lugar r = nuevo(c.nombre, "", c.x, c.y, p * 100 + (c.tipo == 'a' ? 60 : c.tipo == 'b' ? 40 : c.tipo == 'c' ? 20 : 0) - Math.log10(1 + d / 1000) * 12);
            r.detalle = (c.tipo == 'e' ? "Barrio de " + localidad(c.x, c.y) + " · " : "") + lejos(d);
            l.add(r);
        }
        String sinNumero = corto.replaceAll(" \\d{1,5}$", "");
        for (Map.Entry<String, List<Calle>> e : calles(bx, by).entrySet()) {
            double p = parecido(calle(e.getKey()), calle(sinNumero));
            if (p == 0) continue;
            double[] c = cercano(e.getValue(), bx, by);
            l.add(nuevo(e.getKey(), "Calle · " + localidad(c[0], c[1]) + " · " + lejos(Red.metros(c[0], c[1], x, y)) + (sinNumero.equals(corto) ? "" : " · sin la altura exacta"), c[0], c[1], p * 92 + 14 - Red.metros(c[0], c[1], bx, by) / 900));
        }
        try (BufferedReader r = leer()) {
            for (String s; (s = r.readLine()) != null; ) {
                if (s.charAt(0) != 'p') continue;
                String[] t = s.split("\t");
                double p = Math.max(parecido(llano(t[1]), corto), t[2].isEmpty() ? 0 : parecido(llano(t[2]), corto) * .7);
                if (p == 0) continue;
                int a = Integer.parseInt(t[3]), b = Integer.parseInt(t[4]);
                double d = Red.metros(a, b, bx, by);
                double z = p * 95 + 18 - Math.log10(1 + d / 400) * 28;
                if (z < 20) continue;
                l.add(nuevo(t[1], (t[2].isEmpty() ? "" : t[2] + " · ") + localidad(a, b) + " · " + lejos(Red.metros(a, b, x, y)), a, b, z));
                if (l.size() > 400) podar(l, 60);
            }
        }
        podar(l, 25);
        return l;
    }

    private static void podar(List<Lugar> l, int n) {
        l.sort((a, b) -> Double.compare(b.puntaje, a.puntaje));
        Set<String> v = new HashSet<>();
        for (int i = 0; i < l.size(); i++) if (!v.add(l.get(i).nombre + l.get(i).detalle)) l.remove(i--);
        while (l.size() > n) l.remove(l.size() - 1);
    }

    private static Lugar nuevo(String n, String d, double x, double y, double p) {
        Lugar r = new Lugar();
        r.nombre = n;
        r.detalle = d;
        r.x = x;
        r.y = y;
        r.puntaje = p;
        return r;
    }

    /** 0 si no tiene nada que ver; 1 si es igual. Todas las palabras buscadas tienen que ser comienzo de alguna. */
    static double parecido(String s, String q) {
        if (q.isEmpty() || s.isEmpty()) return 0;
        if (s.equals(q)) return 1;
        String t = " " + s;
        for (String w : q.split(" ")) if (!t.contains(" " + w)) return 0;
        return s.startsWith(q) ? .8 : .6;
    }

    private Ciudad ciudad(String q, double x, double y) throws IOException {
        Ciudad m = null;
        double mejor = 0;
        for (Ciudad c : ciudades()) {
            double p = parecido(c.llano, q);
            if (p == 0 || c.tipo > 'd') continue;
            p = p * 100 + (c.tipo == 'a' ? 60 : c.tipo == 'b' ? 40 : 20) - Math.log10(1 + Red.metros(c.x, c.y, x, y) / 1000) * 12;
            if (p > mejor) { mejor = p; m = c; }
        }
        return m;
    }

    private synchronized Map<String, List<Calle>> calles(double x, double y) throws IOException {
        if (calles != null && Red.metros(x, y, cx, cy) < 3000) return calles;
        Map<String, List<Calle>> r = new HashMap<>();
        int a = (int) x / mapa.LADO, b = (int) y / mapa.LADO;
        for (int j = b - 4; j <= b + 4; j++)
            for (int i = a - 4; i <= a + 4; i++)
                for (Calle c : mapa.calles(j * mapa.COLS + i)) {
                    if (c.nombre == null || c.sinAuto) continue;
                    List<Calle> l = r.get(c.nombre);
                    if (l == null) r.put(c.nombre, l = new ArrayList<>());
                    l.add(c);
                }
        cx = x;
        cy = y;
        return calles = r;
    }

    private static double[] cercano(List<Calle> l, double x, double y) {
        double mejor = 1e12;
        double[] r = {x, y};
        for (Calle c : l)
            for (int i = 0; i < c.x.length; i++) {
                double d = Red.metros(c.x[i], c.y[i], x, y);
                if (d < mejor) { mejor = d; r = new double[]{c.x[i], c.y[i]}; }
            }
        return r;
    }

    private void esquinas(List<Lugar> l, String a, String b, double x, double y) throws IOException {
        Map<Long, String> pa = new HashMap<>();
        Map<String, List<Calle>> t = calles(x, y);
        a = calle(a);
        b = calle(b);
        Map<String, Double> notas = new HashMap<>();
        for (Map.Entry<String, List<Calle>> e : t.entrySet()) {
            double p = parecido(calle(e.getKey()), a);
            if (p == 0) continue;
            notas.put(e.getKey(), p);
            for (Calle c : e.getValue()) for (int i = 0; i < c.x.length; i++) pa.put(Red.clave(c.x[i], c.y[i]), e.getKey());
        }
        Set<String> ya = new HashSet<>();
        for (Map.Entry<String, List<Calle>> e : t.entrySet()) {
            double p = parecido(calle(e.getKey()), b);
            if (p == 0) continue;
            for (Calle c : e.getValue())
                for (int i = 0; i < c.x.length; i++) {
                    String o = pa.get(Red.clave(c.x[i], c.y[i]));
                    if (o == null || o.equals(e.getKey())) continue;
                    String en = localidad(c.x[i], c.y[i]);
                    if (!ya.add(o + "|" + e.getKey() + "|" + en)) continue;
                    double d = Red.metros(c.x[i], c.y[i], x, y);
                    l.add(nuevo(o + " y " + e.getKey(), "Esquina · " + en + " · " + lejos(d), c.x[i], c.y[i], 130 + (p + notas.get(o)) * 30 - d / 900));
                }
        }
    }
}
