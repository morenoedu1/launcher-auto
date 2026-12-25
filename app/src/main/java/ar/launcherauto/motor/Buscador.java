package ar.launcherauto.motor;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Busca destinos en el mapa guardado: ciudades, esquinas, calles y lugares. */
public final class Buscador {
    public static final class Lugar {
        public String nombre, detalle;
        /** Para la lista de destinos: qué clase de renglón es. */
        public String tipo = "";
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

    /** Minúsculas sin acentos y sólo letras, números y espacios simples. A mano, porque corre miles de veces. */
    public static String llano(String s) {
        StringBuilder r = new StringBuilder(s.length());
        boolean hueco = false;
        for (int i = 0; i < s.length(); i++) {
            char c = Character.toLowerCase(s.charAt(i));
            if (c > 127) c = sinAcento(c);
            if (c >= 'a' && c <= 'z' || c >= '0' && c <= '9') {
                if (hueco && r.length() > 0) r.append(' ');
                hueco = false;
                r.append(c);
            } else hueco = true;
        }
        return r.toString();
    }

    private static final Pattern VERBO = Pattern.compile("^(?:(?:ok|bueno|dale|che|por favor|hola)[ ,]+)*(?:quiero ir|quisiera ir|necesito ir|tengo que ir|ll[eé]vame|llevame|llevar?me|vamos|vayamos|and[aá]|navegá|navega|navegar|c[oó]mo llego|poneme|busc[aá]me|busc[aá]|buscar|ir)(?=[ ,])[ ,]*(?:(?:a|al|hasta|para|hacia)(?= ))? *", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** De "llevame a la esquina de Moreno y Mitre en Rosario" a "Moreno y Mitre, Rosario". */
    public static String pedido(String s) {
        s = s.trim().replaceAll("[.!?¿¡]+", "");
        String r = VERBO.matcher(s).replaceFirst("").trim();
        r = r.replaceFirst("(?i)^(?:a|al|hasta) +", "").replaceFirst("(?i)^(?:la )?esquina de +", "").replaceFirst("(?i)^(?:mi|un|una|el|la) +(?=[^ ]+$)", "").replaceAll("(?i) (?:esquina|casi|entre) ", " y ").replaceAll("(?i),? por favor$", "");
        r = r.replaceFirst("(?i) (?:en|de la ciudad de) (?=[^ ]+(?: [^ ]+){0,3}$)", ", ");
        return r.isEmpty() ? s : r;
    }

    /** Dónde es: "Moreno, Venado Tuerto". Para nombrar los recorridos. */
    public String describir(double x, double y) throws IOException {
        int a = (int) x / mapa.LADO, b = (int) y / mapa.LADO;
        double mejor = 80, k = 111320 / Mapa.UNI * Math.cos(Math.toRadians(y / Mapa.UNI - 90));
        String n = null;
        for (int j = b - 1; j <= b + 1; j++)
            for (int i = a - 1; i <= a + 1; i++)
                for (Calle c : mapa.calles(j * mapa.COLS + i)) {
                    if (c.nombre == null) continue;
                    for (int q = 1; q < c.x.length; q++) {
                        double ax = (c.x[q - 1] - x) * k, ay = (c.y[q - 1] - y) * Guia.KY, dx = (c.x[q] - c.x[q - 1]) * k, dy = (c.y[q] - c.y[q - 1]) * Guia.KY, l = dx * dx + dy * dy;
                        double u = l == 0 ? 0 : Math.max(0, Math.min(1, -(ax * dx + ay * dy) / l)), d = Math.hypot(ax + u * dx, ay + u * dy);
                        if (d < mejor) { mejor = d; n = c.nombre; }
                    }
                }
        String l = localidad(x, y);
        return n == null ? l.isEmpty() ? "Ruta" : "Zona de " + l : l.isEmpty() ? n : n + ", " + l;
    }

    private static char sinAcento(char c) {
        if (c >= 'à' && c <= 'å') return 'a';
        if (c == 'ç') return 'c';
        if (c >= 'è' && c <= 'ë') return 'e';
        if (c >= 'ì' && c <= 'ï') return 'i';
        if (c == 'ñ') return 'n';
        if (c >= 'ò' && c <= 'ö') return 'o';
        if (c >= 'ù' && c <= 'ü') return 'u';
        return ' ';
    }

    /** Palabras que no ayudan a distinguir una calle. */
    private static String calle(String s) {
        return SOBRA.matcher(llano(s)).replaceAll(" ").replaceAll(" +", " ").trim();
    }

    private static final Pattern SOBRA = Pattern.compile("\\b(avenida|avda|av|calle|boulevard|bulevar|bv|general|gral|intendente|int|presidente|pte|doctor|dr|ruta nacional|ruta provincial)\\b");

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

    private BufferedReader leer() throws IOException { return new BufferedReader(new InputStreamReader(new ByteArrayInputStream(texto()), StandardCharsets.UTF_8), 32768); }

    private byte[] texto, doblado;

    /** Todos los lugares, y una copia del mismo largo en minúsculas sin acentos para buscar rápido (1 = saltear). */
    private synchronized byte[] texto() throws IOException {
        if (texto != null) return texto;
        ByteArrayOutputStream o = new ByteArrayOutputStream(1 << 23);
        byte[] t = new byte[32768];
        try (InputStream e = paquete.lugares()) { for (int n; (n = e.read(t)) > 0; ) o.write(t, 0, n); }
        byte[] b = o.toByteArray(), d = new byte[b.length];
        for (int i = 0; i < b.length; i++) {
            int c = b[i];
            if (c == (byte) 0xC3 && i + 1 < b.length) {
                d[i] = (byte) sinAcento(Character.toLowerCase((char) (0xC0 | b[i + 1] & 0x3F)));
                d[++i] = 1;
            } else d[i] = (byte) (c >= 'A' && c <= 'Z' ? c + 32 : c);
        }
        doblado = d;
        return texto = b;
    }

    /** Los renglones de lugares donde aparece esa palabra. */
    private List<String> renglones(String palabra) throws IOException {
        List<String> l = new ArrayList<>();
        byte[] b = texto(), d = doblado, p = palabra.getBytes(StandardCharsets.US_ASCII);
        for (int i = 0, inicio = 0; i < d.length; i++) {
            if (d[i] == 10) { inicio = i + 1; continue; }
            if (d[i] != p[0]) continue;
            int j = i, k = 0;
            while (k < p.length && j < d.length) {
                if (d[j] == 1) j++;
                else if (d[j] == p[k]) { j++; k++; }
                else break;
            }
            if (k < p.length) continue;
            int f = i;
            while (f < b.length && b[f] != 10) f++;
            if (b[inicio] == 'p') l.add(new String(b, inicio, f - inicio, StandardCharsets.UTF_8));
            i = f;
            inicio = f + 1;
        }
        return l;
    }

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
        if (esquina.length > 1 && esquina[0].length() > 1) esquinas(l, esquina[0], esquina[1], bx, by, x, y);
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
        String larga = "";
        for (String w : corto.split(" ")) if (w.length() > larga.length()) larga = w;
        if (!larga.isEmpty()) {
            for (String s : renglones(larga)) {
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
            // "aeropuerto rosario": el nombre no lo dice, pero sí el rubro y la ciudad
            if (l.isEmpty() && corto.indexOf(' ') > 0) {
                Map<String, Double> v = new HashMap<>();
                for (String w : corto.split(" ")) {
                    if (w.length() < 3) continue;
                    List<String> k = renglones(w);
                    if (k.size() > 1500) continue;
                    for (String s : k) {
                        if (v.put(s, 0.) != null) continue;
                        String[] t = s.split("\t");
                        int a = Integer.parseInt(t[3]), b = Integer.parseInt(t[4]);
                        String en = localidad(a, b);
                        if (parecido(llano(t[1] + " " + t[2] + " " + en), corto) == 0) continue;
                        double d = Red.metros(a, b, x, y);
                        l.add(nuevo(t[1], (t[2].isEmpty() ? "" : t[2] + " · ") + en + " · " + lejos(d), a, b, 60 - Math.log10(1 + d / 400) * 10));
                    }
                }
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
                    if (c.nombre == null) continue;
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

    private void esquinas(List<Lugar> l, String a, String b, double x, double y, double yo, double yoY) throws IOException {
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
        int antes = l.size();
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
                    l.add(nuevo(o + " y " + e.getKey(), "Esquina · " + en + " · " + lejos(Red.metros(c.x[i], c.y[i], yo, yoY)), c.x[i], c.y[i], 130 + (p + notas.get(o)) * 30 - d / 900));
                }
        }
        if (l.size() > antes) return;
        // no se cruzan: las dos calles por separado
        for (Map.Entry<String, List<Calle>> e : t.entrySet()) {
            String n = calle(e.getKey());
            double p = Math.max(parecido(n, a), parecido(n, b));
            if (p == 0) continue;
            double[] c = cercano(e.getValue(), x, y);
            l.add(nuevo(e.getKey(), "No encontré esa esquina · calle de " + localidad(c[0], c[1]), c[0], c[1], p * 90 - Red.metros(c[0], c[1], x, y) / 900));
        }
    }
}
