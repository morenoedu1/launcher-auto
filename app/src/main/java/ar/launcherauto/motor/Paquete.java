package ar.launcherauto.motor;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.zip.InflaterInputStream;

/** El archivo del mapa: calles y edificios, red de rutas, giros prohibidos y lugares. */
public final class Paquete {
    private final Mapa.Fuente f;
    private final long[] pos = new long[4];
    private final int[] largo = new int[4];

    public Paquete(Mapa.Fuente f) throws IOException {
        this.f = f;
        byte[] c = new byte[36];
        f.leer(0, c);
        ByteBuffer b = ByteBuffer.wrap(c);
        if (b.getInt() != 0x4C415031) throw new IOException("El archivo del mapa no es válido");
        for (int i = 0; i < 4; i++) {
            pos[i] = b.getInt() & 0xffffffffL;
            largo[i] = b.getInt();
        }
    }

    public Mapa.Fuente fino() { return (p, b) -> f.leer(pos[0] + p, b); }
    public Mapa.Fuente rutas() { return (p, b) -> f.leer(pos[1] + p, b); }

    private InputStream abrir(int i) throws IOException {
        byte[] b = new byte[largo[i]];
        f.leer(pos[i], b);
        return new InflaterInputStream(new ByteArrayInputStream(b), new java.util.zip.Inflater(), 32768);
    }

    public int[] giros() throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] t = new byte[32768];
        try (InputStream s = abrir(2)) {
            for (int n; (n = s.read(t)) > 0; ) o.write(t, 0, n);
        }
        int[] r = new int[o.size() / 4];
        ByteBuffer.wrap(o.toByteArray()).asIntBuffer().get(r);
        return r;
    }

    /** Un lugar por renglón: tipo, nombre, rubro, x, y. */
    public InputStream lugares() throws IOException { return abrir(3); }
}
