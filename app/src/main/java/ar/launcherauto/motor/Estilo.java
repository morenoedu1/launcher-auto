package ar.launcherauto.motor;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Un estilo de pantalla en uno de sus colores. La tabla y los fondos los arma herramientas/estilos.py. */
public final class Estilo {
    static final int DETALLE = 0; // "el color de los detalles"
    public String id, color, nombre, nombreColor, noche, fondo, frente;
    public boolean oculto;
    float fx, fy, fw, fh, velR, velW, cartelR, tam, vy, radioTapa;
    int familia, modo, tinta, suave, arriba, arribaS, ok, perIco, perFondo, disco, discoFondo, cartel, barra;
    public int detalle;
    /** suelo, verde, agua, calle, avenida, huella, pared, paredLado, techo, letra, borde, flecha */
    final int[] mapa = new int[12];

    /** El mapa ocupa toda la pantalla, atrás de los botones. */
    public boolean entero() { return fondo.isEmpty(); }

    public static List<Estilo> leer(InputStream s) throws IOException {
        List<Estilo> l = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(s, StandardCharsets.UTF_8))) {
            String[] n = r.readLine().split("\\|", -1);
            for (String f; (f = r.readLine()) != null && !f.isEmpty(); ) {
                String[] v = f.split("\\|", -1);
                Map<String, String> m = new HashMap<>();
                for (int i = 0; i < n.length; i++) m.put(n[i], v[i]);
                l.add(new Estilo(m));
            }
        }
        return l;
    }

    private Estilo(Map<String, String> m) {
        id = m.get("estilo");
        color = m.get("color");
        nombre = m.get("nombreEstilo");
        nombreColor = m.get("nombreColor");
        noche = m.get("noche");
        fondo = m.get("fondo");
        frente = m.get("frente");
        oculto = m.get("oculto").equals("1");
        fx = n(m, "fx"); fy = n(m, "fy"); fw = n(m, "fw"); fh = n(m, "fh");
        velR = n(m, "velR"); velW = n(m, "velW"); cartelR = n(m, "cartelR");
        tam = n(m, "tam"); vy = n(m, "vy"); radioTapa = n(m, "radioTapa");
        familia = (int) n(m, "familia"); modo = (int) n(m, "modo");
        tinta = c(m, "tinta"); suave = c(m, "suave"); arriba = c(m, "arriba"); arribaS = c(m, "arribaS"); ok = c(m, "ok");
        perIco = c(m, "perIco"); perFondo = c(m, "perFondo"); disco = c(m, "disco"); discoFondo = c(m, "discoFondo");
        detalle = c(m, "detalle"); cartel = c(m, "cartel"); barra = c(m, "barra");
        String[] p = m.get("mapa").split(" ");
        for (int i = 0; i < 12; i++) mapa[i] = 0xFF000000 | Integer.parseInt(p[i], 16);
    }

    private static float n(Map<String, String> m, String k) { return Float.parseFloat(m.get(k)); }

    /** "a" es el color de los detalles; vacío, nada (casi transparente). */
    private static int c(Map<String, String> m, String k) {
        String s = m.get(k);
        if (s.equals("a")) return DETALLE;
        if (s.isEmpty()) return 0x01000000;
        s = s.substring(1);
        if (s.length() == 3) s = "" + s.charAt(0) + s.charAt(0) + s.charAt(1) + s.charAt(1) + s.charAt(2) + s.charAt(2);
        return 0xFF000000 | Integer.parseInt(s, 16);
    }

    /** Blanco o casi negro, lo que mejor se lea encima. */
    static int encima(int c) { return Tablero.luz(c) > .52 ? 0xFF15171A : 0xFFFFFFFF; }

    /** El color a, si se distingue del fondo; si no, b. */
    static int legible(int a, int fondo, int b) { return Math.abs(Tablero.luz(a) - Tablero.luz(fondo)) > .22 ? a : b; }
}
