package ar.launcherauto.motor;

import java.util.Random;

/** El marco: cuero, costuras, placas y aro de aluminio. Se dibuja una sola vez y queda guardado. */
final class Tablero {
    static final float CX = 640, CY = 360, ARO = 342, BORDE = 374;
    static final float AFUERA = 34, Y0 = 92, Y1 = 566, Z0 = 582, Z1 = 704;

    private Tablero() { }

    /** x del lado de la placa que sigue al aro, para la placa izquierda. */
    static float orilla(float y, float crece) {
        double r = BORDE - crece, d = y - CY;
        return (float) (CX - Math.sqrt(Math.max(0, r * r - d * d)));
    }

    static float centro(float y) { return (AFUERA + orilla(y, 0)) / 2; }

    /** Contorno de una placa: tres lados rectos con esquinas redondas y uno que sigue al aro. */
    static float[] placa(boolean derecha, float y0, float y1, float crece) {
        float x = AFUERA - crece, r = 20 + crece;
        y0 -= crece;
        y1 += crece;
        float[] p = new float[2 * (2 * 9 + 41)];
        int n = 0;
        for (int i = 0; i <= 8; i++) {
            double a = i * Math.PI / 16;
            p[n++] = x + r - (float) (r * Math.sin(a));
            p[n++] = y1 - r + (float) (r * Math.cos(a));
        }
        for (int i = 0; i <= 8; i++) {
            double a = i * Math.PI / 16;
            p[n++] = x + r - (float) (r * Math.cos(a));
            p[n++] = y0 + r - (float) (r * Math.sin(a));
        }
        for (int i = 0; i <= 40; i++) {
            float y = y0 + (y1 - y0) * i / 40;
            p[n++] = orilla(y, crece);
            p[n++] = y;
        }
        if (derecha) for (int i = 0; i < n; i += 2) p[i] = 2 * CX - p[i];
        return p;
    }

    static void trazar(Lienzo g, float[] p) {
        g.empezar();
        g.mover(p[0], p[1]);
        for (int i = 2; i < p.length; i += 2) g.linea(p[i], p[i + 1]);
        g.cerrar();
    }

    static double luz(int c) { return ((c >> 16 & 255) * .3 + (c >> 8 & 255) * .59 + (c & 255) * .11) / 255; }

    private static int tono(int c, double k) {
        int r = 0xFF;
        for (int i = 16; i >= 0; i -= 8) r = r << 8 | (int) Math.max(0, Math.min(255, (c >> i & 255) * k));
        return r;
    }

    /** Cuero: celdas irregulares con surcos, iluminadas desde arriba. La baldosa empalma sola. */
    static int[] cuero(int color, int n) {
        int m = n / 8;
        Random z = new Random(7);
        float[] px = new float[m * m], py = new float[m * m], alto = new float[m * m], v = new float[n * n];
        for (int i = 0; i < m * m; i++) {
            px[i] = (i % m + z.nextFloat()) * 8;
            py[i] = (i / m + z.nextFloat()) * 8;
            alto[i] = z.nextFloat();
        }
        for (int y = 0; y < n; y++)
            for (int x = 0; x < n; x++) {
                float a = 1e9f, b = 1e9f, h = 0;
                for (int j = -2; j <= 2; j++)
                    for (int i = -2; i <= 2; i++) {
                        int u = Math.floorMod(x / 8 + i, m), w = Math.floorMod(y / 8 + j, m), k = w * m + u;
                        float dx = px[k] + (x / 8 + i - u) * 8 - x, dy = py[k] + (y / 8 + j - w) * 8 - y, d = dx * dx + dy * dy;
                        if (d < a) { b = a; a = d; h = alto[k]; } else if (d < b) b = d;
                    }
                float s = (float) (Math.sqrt(b) - Math.sqrt(a));
                v[y * n + x] = Math.min(1, s / 2.6f) * (.8f + .2f * h);
            }
        double base = luz(color) < .12 ? .075 : 0;
        int[] o = new int[n * n];
        for (int y = 0; y < n; y++)
            for (int x = 0; x < n; x++) {
                float c = v[y * n + x], d = v[(y + 1) % n * n + x] - v[Math.floorMod(y - 1, n) * n + x], e = v[y * n + (x + 1) % n] - v[y * n + Math.floorMod(x - 1, n)];
                double k = .62 + .38 * c + .34 * d + .14 * e;
                o[y * n + x] = Motor.mezcla(tono(color, k), 0xFFFFFFFF, base * Math.max(0, k - .7));
            }
        return o;
    }

    private static int[] guardado, cueroGuardado;
    private static int deColor, cueroDeColor;

    private static double campana(double x, double c, double w) { return Math.exp(-(x - c) * (x - c) / (w * w)); }

    /** Aluminio cepillado del tamaño de la pantalla, con los reflejos que hace la luz al cruzar el cepillado. */
    static synchronized int[] metal(int color) {
        if (guardado != null && deColor == color) return guardado;
        final int w = 1280, h = 720;
        Random z = new Random(3);
        int[] o = new int[w * h];
        // los reflejos corren apenas inclinados; se calculan una vez por columna
        double[] reflejo = new double[w + 300];
        for (int u = 0; u < reflejo.length; u++)
            reflejo[u] = .74 + .62 * campana(u, 215, 62) + .30 * campana(u, 345, 34) + .22 * campana(u, 95, 26) - .10 * campana(u, 285, 30);
        double brillo = luz(color) > .5 ? 1.5 : .55; // en los tonos oscuros las letras son blancas
        float[] t = new float[w];
        for (int y = 0; y < h; y++) {
            float fila = (z.nextFloat() - .5f) * .16f + (z.nextInt(9) == 0 ? (z.nextFloat() - .5f) * .2f : 0), a = 0, b = 0;
            for (int x = 0; x < w; x++) {
                a = a * .985f + (z.nextFloat() - .5f) * .035f; // vetas largas
                b = b * .86f + (z.nextFloat() - .5f) * .07f;   // vetas cortas
                t[x] = fila + a + b;
            }
            for (int x = 0; x < w; x++) {
                int u = (int) ((x < 640 ? x : w - 1 - x) + y * .3f);
                double k = reflejo[u] * (1 + t[x]);
                o[y * w + x] = k > 1 ? Motor.mezcla(color, 0xFFFFFFFF, Math.min(.9, (k - 1) * brillo)) : tono(color, k);
            }
        }
        deColor = color;
        return guardado = o;
    }

    private static synchronized int[] cueroListo(int color) {
        if (cueroGuardado == null || cueroDeColor != color) { cueroGuardado = cuero(color, 256); cueroDeColor = color; }
        return cueroGuardado;
    }

    /** Hilera de puntadas a lo largo de una línea, sobre una costura hundida. */
    static void costura(Lienzo g, float[] p, boolean cerrada, int hilo) {
        int n = p.length / 2, t = cerrada ? n : n - 1;
        for (int v = 0; v < 2; v++)
            for (int i = 0; i < t; i++) {
                int j = (i + 1) % n;
                float d = v == 0 ? 0 : 1.8f;
                g.raya(p[2 * i], p[2 * i + 1] + d, p[2 * j], p[2 * j + 1] + d, v == 0 ? 8 : 1, v == 0 ? 0x66000000 : 0x22FFFFFF);
            }
        double total = 0;
        double[] hasta = new double[t + 1];
        for (int i = 0; i < t; i++) {
            int j = (i + 1) % n;
            hasta[i + 1] = total += Math.hypot(p[2 * j] - p[2 * i], p[2 * j + 1] - p[2 * i + 1]);
        }
        int cuantas = (int) Math.round(total / 19);
        for (int i = 0; i < cuantas; i++) {
            float[] a = punto(p, hasta, (i + .18) * total / cuantas), b = punto(p, hasta, (i + .82) * total / cuantas);
            g.raya(a[0], a[1] + 1.6f, b[0], b[1] + 1.6f, 4, 0x99000000);
            g.raya(a[0], a[1], b[0], b[1], 3.4f, Motor.mezcla(hilo, 0xFF000000, .18));
            g.raya(a[0], a[1] - .6f, b[0], b[1] - .6f, 1.5f, Motor.mezcla(hilo, 0xFFFFFFFF, .3));
        }
    }

    private static float[] punto(float[] p, double[] hasta, double s) {
        int i = 0, n = p.length / 2;
        while (i < hasta.length - 2 && hasta[i + 1] < s) i++;
        int j = (i + 1) % n;
        float u = (float) ((s - hasta[i]) / Math.max(1e-6, hasta[i + 1] - hasta[i]));
        return new float[]{p[2 * i] + (p[2 * j] - p[2 * i]) * u, p[2 * i + 1] + (p[2 * j + 1] - p[2 * i + 1]) * u};
    }

    static float[] circulo(double r) {
        float[] p = new float[2 * 180];
        for (int i = 0; i < 180; i++) {
            p[2 * i] = (float) (CX + r * Math.cos(i * Math.PI / 90));
            p[2 * i + 1] = (float) (CY + r * Math.sin(i * Math.PI / 90));
        }
        return p;
    }

    /** Abierta del lado del aro, por afuera de la placa. */
    static float[] costuraPlaca(boolean derecha) {
        float[] p = placa(derecha, Y0, Z1 - 4, 11), q = new float[2 * 20];
        // del borde de abajo, por afuera, hasta el borde de arriba
        q[0] = derecha ? 2 * CX - orilla(Z1 + 7, 11) + 24 : orilla(Z1 + 7, 11) - 24;
        q[1] = p[1];
        System.arraycopy(p, 0, q, 2, 36);
        q[38] = derecha ? 2 * CX - orilla(Y0 - 11, 11) + 24 : orilla(Y0 - 11, 11) - 24;
        q[39] = p[35];
        return q;
    }

    static void fondo(Lienzo g, Motor m, float x0, float y0, float x1, float y1) {
        g.empezar();
        g.mover(x0, y0); g.linea(x1, y0); g.linea(x1, y1); g.linea(x0, y1); g.cerrar();
        g.pintarTextura(cueroListo(m.cuero), 256, 256);
        g.pintar(0x1CFFFFFF, 0x00FFFFFF, y0, 300);
        g.pintar(0x00000000, 0x66000000, 300, y1);
        for (int i = 0; i < 9; i++) g.ovalo(CX, CY + 7, ARO + 22 - i * 2.4f, ARO + 22 - i * 2.4f, 0x16000000);

        costura(g, costuraPlaca(false), false, m.costura);
        costura(g, costuraPlaca(true), false, m.costura);
        int[] metal = metal(m.metal);
        for (int i = 0; i < 4; i++) placa(g, m, i % 2 == 1, i < 2 ? Y0 : Z0, i < 2 ? Y1 : Z1, metal);
        costura(g, circulo(ARO + 13), true, m.costura);
        aro(g, m);

        int tinta = m.tintaMetal();
        for (int i = 0; i < 6; i++) {
            float y = Motor.BOTON[i][1], x = Motor.BOTON[i][0];
            if (i % 3 > 0) separador(g, m, i > 2, y - Motor.ALTO_BOTON / 2);
            if (m.nombres[i] == null) {
                g.raya(x - 20, y - 18, x + 20, y - 18, 5, tinta);
                g.raya(x, y - 38, x, y + 2, 5, tinta);
                g.texto("Elegir app", x, y + 46, 23, true, 1, tinta);
            } else {
                if (m.contorno[i] >= 0) {
                    // grabado en el metal: un filo de luz abajo del trazo
                    Iconos.dibujar(g, m.contorno[i], m.nombres[i], x, y - 19 + 1.6f, 74, Tablero.luz(m.metal) > .5 ? 0xFFE9ECEF : 0xFF0E1013);
                    Iconos.dibujar(g, m.contorno[i], m.nombres[i], x, y - 19, 74, tinta);
                } else {
                    g.ovalo(x, y + 21, 36, 7, 0x40000000);
                    g.icono(i, x, y - 18, 80);
                }
                g.texto(Motor.corto(g, m.nombres[i], 23, 190), x, y + 48, 23, true, 1, tinta);
            }
        }
        // perilla de ajustes
        float ax = Motor.BOTON[6][0], ay = Motor.BOTON[6][1];
        for (float x : new float[]{Motor.RADAR_X, Motor.IR_X}) {
            g.ovalo(x, Motor.RADAR_Y + 3, 31, 31, 0x80000000);
            disco(g, x, Motor.RADAR_Y, 29, m.metal);
            g.ovalo(x, Motor.RADAR_Y, 24, 24, tono(m.metal, .96));
        }
        g.ovalo(ax, ay + 3, 31, 31, 0x80000000);
        disco(g, ax, ay, 29, m.metal);
        g.ovalo(ax, ay, 24, 24, tono(m.metal, .96));
        for (int i = -1; i < 2; i++) {
            g.raya(ax - 12, ay + i * 9, ax + 12, ay + i * 9, 2.6f, tinta);
            g.ovalo(ax + (i == 0 ? 5 : -5), ay + i * 9, 4, 4, tinta);
        }
        // de noche el aluminio baja un poco el brillo, para no encandilar
        if (m.deNoche) g.caja(x0, y0, x1 - x0, y1 - y0, 0, 0x38000000);
    }

    private static void placa(Lienzo g, Motor m, boolean der, float y0, float y1, int[] metal) {
        for (int i = 5; i > 0; i--) { trazar(g, placa(der, y0 + 4, y1 + 4, i * 1.8f)); g.pintar(0x38000000); }
        trazar(g, placa(der, y0, y1, 0));
        g.pintar(tono(m.metal, .5));
        bisel(g, placa(der, y0, y1, 0), placa(der, y0, y1, -BISEL), m.metal, false);
        trazar(g, placa(der, y0, y1, -BISEL));
        g.pintarTextura(metal, 1280, 720);
        float k = (y1 - y0) * .4f;
        g.pintar(0x3CFFFFFF, 0x00FFFFFF, y0, y0 + k);
        g.pintar(0x00000000, 0x4A000000, y1 - k, y1);
        if (y1 - y0 > 200) for (int i = 0; i < 2; i++) tornillo(g, m, der ? 2 * CX - 60 : 60, i == 0 ? y0 + 26 : y1 - 26, 20 + i * 35);
    }

    /** Ancho del borde biselado de las placas. */
    static final float BISEL = 9;

    /**
     * Borde cortado en ángulo y pulido. Cada tramo se ilumina según hacia dónde mira, con la luz arriba a la
     * izquierda, y suma reflejos que cambian a lo largo del borde. Hundido: el corte mira hacia adentro.
     */
    static void bisel(Lienzo g, float[] f, float[] d, int color, boolean hundido) {
        int n = f.length / 2;
        double s = 0;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            double ax = f[2 * i], ay = f[2 * i + 1], bx = f[2 * j], by = f[2 * j + 1], l = Math.hypot(bx - ax, by - ay);
            double cx = d[2 * i], cy = d[2 * i + 1], ex = d[2 * j], ey = d[2 * j + 1];
            if (l < .01) continue;
            // normal hacia afuera, perpendicular al borde
            double nx = (by - ay) / l, ny = -(bx - ax) / l;
            if (nx * (ax + bx - cx - ex) + ny * (ay + by - cy - ey) < 0) { nx = -nx; ny = -ny; }
            double luz = -.5 * nx - .87 * ny;
            if (hundido) luz = -luz;
            int partes = Math.max(1, (int) (l / 5));
            for (int q = 0; q < partes; q++) {
                double u = q / (double) partes, v = Math.min(1, (q + 1.25) / partes), w = s + l * u;
                double reflejo = .20 * Math.sin(w / 37) + .13 * Math.sin(w / 14.5 + 1) + .5 * Math.pow(Math.max(0, Math.sin(w / 71 + .6)), 14);
                double k = .74 + .62 * luz + reflejo * (.45 + .55 * Math.abs(luz));
                g.empezar();
                g.mover((float) (ax + (bx - ax) * u), (float) (ay + (by - ay) * u));
                g.linea((float) (ax + (bx - ax) * v), (float) (ay + (by - ay) * v));
                g.linea((float) (cx + (ex - cx) * v), (float) (cy + (ey - cy) * v));
                g.linea((float) (cx + (ex - cx) * u), (float) (cy + (ey - cy) * u));
                g.cerrar();
                g.pintar(k > 1 ? Motor.mezcla(color, 0xFFFFFFFF, Math.min(.96, (k - 1) * 1.9 + .1)) : tono(color, Math.max(.24, k)));
            }
            // aristas: filo claro afuera y quiebre contra la cara
            g.raya((float) ax, (float) ay, (float) bx, (float) by, 1.1f, luz > 0 ? 0xB0FFFFFF : 0x90000000);
            g.raya((float) cx, (float) cy, (float) ex, (float) ey, 1.3f, luz > 0 ? 0x70000000 : 0x90FFFFFF);
            s += l;
        }
    }

    /** Tornillo Allen. */
    private static void tornillo(Lienzo g, Motor m, float x, float y, double giro) {
        g.ovalo(x, y + 1.5f, 10, 10, 0x90000000);
        disco(g, x, y, 8.5f, Motor.mezcla(m.metal, 0xFFFFFFFF, .2));
        g.empezar();
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(giro + i * 60);
            float px = (float) (x + 4.4 * Math.cos(a)), py = (float) (y + 4.4 * Math.sin(a));
            if (i == 0) g.mover(px, py); else g.linea(px, py);
        }
        g.cerrar();
        g.pintar(0xFF15171A);
    }

    private static void separador(Lienzo g, Motor m, boolean der, float y) {
        float a = AFUERA + 16, b = orilla(y, 0) - 14;
        if (der) { float t = 2 * CX - a; a = 2 * CX - b; b = t; }
        g.raya(a, y, b, y, 6, 0x70000000);
        g.raya(a, y + 3.2f, b, y + 3.2f, 1, 0x40FFFFFF);
        g.raya(a, y, b, y, 2.6f, m.detalle);
    }

    /** Metal torneado: el brillo cambia con el ángulo. */
    static void disco(Lienzo g, float x, float y, float r, int color) {
        for (int i = 0; i < 180; i++) {
            double a = i * Math.PI / 90, b = a + Math.PI / 60;
            g.empezar();
            g.mover(x, y);
            g.linea((float) (x + r * Math.cos(a)), (float) (y + r * Math.sin(a)));
            g.linea((float) (x + r * Math.cos(b)), (float) (y + r * Math.sin(b)));
            g.cerrar();
            double k = .86 + .5 * Math.cos(2 * a + 1.2) + .2 * Math.cos(4 * a + .4) + .1 * Math.cos(10 * a);
            g.pintar(k > 1 ? Motor.mezcla(color, 0xFFFFFFFF, Math.min(.92, (k - 1) * 1.6)) : tono(color, k));
        }
    }

    private static void aro(Lienzo g, Motor m) {
        disco(g, CX, CY, ARO, Motor.mezcla(m.metal, 0xFFFFFFFF, .2));
        Random z = new Random(5);
        for (float r = 311; r < ARO - 1; r += 1.3f) g.arco(CX, CY, r, 1, 0, 360, (int) (z.nextFloat() * 52) << 24 | (z.nextBoolean() ? 0xFFFFFF : 0));
        int claro = Motor.mezcla(m.metal, 0xFFFFFFFF, .12);
        bisel(g, circulo(ARO), circulo(ARO - 9), claro, false);
        bisel(g, circulo(319), circulo(310), claro, true);
        g.ovalo(CX, CY, 310, 310, 0xFF0B0D10);
    }
}
