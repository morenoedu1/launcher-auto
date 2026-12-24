package ar.launcherauto.motor;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.zip.Inflater;

/** Lee las calles guardadas en el equipo. No usa internet. */
public final class Mapa {
    public static final double UNI = 200000;
    final int LADO, COLS;

    /** Edificio, plaza o agua, con los puntos en sentido antihorario. */
    public static final class Area {
        public int tipo, altura;
        public int[] x, y;
        public int x0, y0, x1, y1;
    }

    static final class Cuadro {
        Calle[] calles = {};
        Area[] areas = {};
    }

    private static final Cuadro NADA = new Cuadro();

    /** De dónde salen los bytes: en Android, del instalador; en las pruebas, de un archivo. */
    public interface Fuente {
        void leer(long pos, byte[] b) throws IOException;
    }

    private final Fuente fuente;
    private final ExecutorService hilo;
    private final int[] claves, pos, largos;
    private final Set<Integer> pidiendo = new HashSet<>();
    private final Map<Integer, Cuadro> listos = new LinkedHashMap<Integer, Cuadro>(64, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Integer, Cuadro> e) { return size() > 48; }
    };

    /** Con hilo nulo, carga en el momento. */
    public Mapa(Fuente f, ExecutorService h) throws IOException {
        fuente = f;
        hilo = h;
        byte[] c = new byte[12];
        f.leer(0, c);
        ByteBuffer b = ByteBuffer.wrap(c);
        if (b.getInt() != 0x4C414D33) throw new IOException("El archivo del mapa no es válido");
        LADO = b.getInt();
        COLS = (int) (360 * UNI) / LADO;
        int n = b.getInt();
        byte[] t = new byte[n * 12];
        f.leer(12, t);
        java.nio.IntBuffer i = ByteBuffer.wrap(t).asIntBuffer();
        claves = new int[n];
        pos = new int[n];
        largos = new int[n];
        i.get(claves).get(pos).get(largos);
    }

    public static int ux(double lon) { return (int) Math.round((lon + 180) * UNI); }
    public static int uy(double lat) { return (int) Math.round((lat + 90) * UNI); }

    /** Calles de los cuadros a menos de rx, ry unidades del punto. */
    public List<Calle> cerca(double x, double y, double rx, double ry) {
        List<Calle> r = new ArrayList<>();
        int a = (int) Math.floor((x - rx) / LADO), b = (int) Math.floor((x + rx) / LADO);
        int c = (int) Math.floor((y - ry) / LADO), d = (int) Math.floor((y + ry) / LADO);
        for (int j = c; j <= d; j++)
            for (int i = a; i <= b; i++)
                for (Calle k : cuadro(j * COLS + i).calles)
                    if (k.x1 >= x - rx && k.x0 <= x + rx && k.y1 >= y - ry && k.y0 <= y + ry) r.add(k);
        return r;
    }

    /** Edificios, plazas y agua a menos de rx, ry unidades del punto. */
    public List<Area> areas(double x, double y, double rx, double ry) {
        List<Area> r = new ArrayList<>();
        int m = 200; // un edificio puede asomar del cuadro que lo guarda
        int a = (int) Math.floor((x - rx - m) / LADO), b = (int) Math.floor((x + rx + m) / LADO);
        int c = (int) Math.floor((y - ry - m) / LADO), d = (int) Math.floor((y + ry + m) / LADO);
        for (int j = c; j <= d; j++)
            for (int i = a; i <= b; i++)
                for (Area k : cuadro(j * COLS + i).areas)
                    if (k.x1 >= x - rx && k.x0 <= x + rx && k.y1 >= y - ry && k.y0 <= y + ry) r.add(k);
        return r;
    }

    private Cuadro cuadro(final int clave) {
        synchronized (listos) {
            Cuadro r = listos.get(clave);
            if (r != null) return r;
            if (hilo != null && !pidiendo.add(clave)) return NADA;
        }
        if (hilo == null) return cargar(clave);
        hilo.execute(() -> cargar(clave));
        return NADA;
    }

    private Cuadro cargar(int clave) {
        Cuadro r = NADA;
        try {
            int i = Arrays.binarySearch(claves, clave);
            if (i >= 0) {
                byte[] z = new byte[largos[i]];
                fuente.leer(pos[i] & 0xffffffffL, z);
                r = decodificar(z, clave, false);
            }
        } catch (Exception e) {
            r = NADA; // un cuadro dañado no tiene que cerrar la app
        }
        synchronized (listos) {
            listos.put(clave, r);
            pidiendo.remove(clave);
        }
        return r;
    }

    /** Las calles de un cuadro, sin guardarlas ni leer los edificios. Para buscar caminos. */
    Calle[] calles(int clave) throws IOException {
        int i = Arrays.binarySearch(claves, clave);
        if (i < 0) return new Calle[0];
        byte[] z = new byte[largos[i]];
        fuente.leer(pos[i] & 0xffffffffL, z);
        try {
            return decodificar(z, clave, true).calles;
        } catch (Exception e) {
            return new Calle[0];
        }
    }

    private Cuadro decodificar(byte[] z, int clave, boolean soloCalles) throws Exception {
        Inflater f = new Inflater();
        f.setInput(z);
        byte[] b = new byte[Math.max(1024, z.length * 4)];
        int n = 0;
        while (!f.finished()) {
            if (n == b.length) b = Arrays.copyOf(b, n * 2);
            int k = f.inflate(b, n, b.length - n);
            if (k == 0 && (f.needsInput() || f.needsDictionary())) throw new IOException("cuadro cortado");
            n += k;
        }
        f.end();
        int[] p = {0};
        String[] nom = new String[varint(b, p)];
        for (int i = 0; i < nom.length; i++) {
            int l = varint(b, p);
            nom[i] = new String(b, p[0], l, StandardCharsets.UTF_8);
            p[0] += l;
        }
        Calle[] r = new Calle[varint(b, p)];
        for (int i = 0; i < r.length; i++) {
            Calle c = r[i] = new Calle();
            int q = b[p[0]++];
            c.clase = q & 7;
            c.manoUnica = (q & 8) != 0;
            c.sinAuto = (q & 16) != 0;
            c.rotonda = (q & 32) != 0;
            c.tierra = (q & 64) != 0;
            int k = varint(b, p);
            c.nombre = k == 0 ? null : nom[k - 1];
            int m = varint(b, p);
            c.x = new int[m];
            c.y = new int[m];
            c.x0 = c.y0 = Integer.MAX_VALUE;
            int x = clave % COLS * LADO, y = clave / COLS * LADO;
            for (int j = 0; j < m; j++) {
                x += zz(varint(b, p));
                y += zz(varint(b, p));
                c.x[j] = x;
                c.y[j] = y;
                c.x0 = Math.min(c.x0, x);
                c.x1 = Math.max(c.x1, x);
                c.y0 = Math.min(c.y0, y);
                c.y1 = Math.max(c.y1, y);
            }
        }
        if (soloCalles) {
            Cuadro s = new Cuadro();
            s.calles = r;
            return s;
        }
        Area[] z2 = new Area[varint(b, p)];
        for (int i = 0; i < z2.length; i++) {
            Area c = z2[i] = new Area();
            c.tipo = b[p[0]++];
            c.altura = b[p[0]++] & 255;
            int m = varint(b, p), x = clave % COLS * LADO, y = clave / COLS * LADO;
            c.x = new int[m];
            c.y = new int[m];
            c.x0 = c.y0 = Integer.MAX_VALUE;
            for (int j = 0; j < m; j++) {
                c.x[j] = x += zz(varint(b, p));
                c.y[j] = y += zz(varint(b, p));
                c.x0 = Math.min(c.x0, x);
                c.x1 = Math.max(c.x1, x);
                c.y0 = Math.min(c.y0, y);
                c.y1 = Math.max(c.y1, y);
            }
        }
        Cuadro q = new Cuadro();
        q.calles = r;
        q.areas = z2;
        return q;
    }

    private static int zz(int n) { return n >>> 1 ^ -(n & 1); }

    private static int varint(byte[] b, int[] p) {
        int r = 0, s = 0, v;
        do {
            v = b[p[0]++];
            r |= (v & 127) << s;
            s += 7;
        } while (v < 0);
        return r;
    }
}
