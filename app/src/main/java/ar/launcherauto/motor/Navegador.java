package ar.launcherauto.motor;

import java.util.ArrayList;
import java.util.List;

/** Sigue el avance por un camino y decide qué decir y cuándo. Recibe una posición por segundo. */
public final class Navegador {
    private static final int[] DISTANCIAS = {1000, 500, 300, 200, 100};
    private static final String[] VOZ = {"derecha", "izquierda", "mantener_derecha", "mantener_izquierda", "vuelta_u"};

    public final Ruta ruta;
    /** Metros recorridos sobre el camino. */
    public volatile double s;
    public volatile boolean llego, perdido;
    private double vel;
    private int que, dicho, fuera;
    private boolean empezo, entro;
    /** Lo más cerca que estuvo del camino mientras no entraba. */
    private double lejos = 800;

    /** La posición llega tarde: se avisa todo estos metros antes. */
    public double adelanto;

    public Navegador(Ruta r) { ruta = r; }

    /** Lo que se muestra que falta para una maniobra, igual que lo que se dice. */
    public double hasta(Ruta.Maniobra m) { return Math.max(0, m.s - s - adelanto); }

    /** Después de recalcular: sin saludo. */
    public void seguir() { empezo = true; }

    public double falta() { return Math.max(0, ruta.largo() - s); }

    public double segundos() {
        int i = ruta.indice(s);
        double l = ruta.metros[i + 1] - ruta.metros[i], u = l == 0 ? 0 : (s - ruta.metros[i]) / l;
        return Math.max(0, ruta.tiempo() - ruta.segundos[i] - (ruta.segundos[i + 1] - ruta.segundos[i]) * u);
    }

    public Ruta.Maniobra proxima() { return ruta.maniobras.get(Math.min(que, ruta.maniobras.size() - 1)); }

    /** La que viene pegada a la próxima, o null. */
    public Ruta.Maniobra despues() {
        if (que + 1 >= ruta.maniobras.size()) return null;
        Ruta.Maniobra a = ruta.maniobras.get(que), b = ruta.maniobras.get(que + 1);
        return b.s - a.s < 160 ? b : null;
    }

    /** Suaviza el avance entre una posición y la otra. */
    public void entre(double dt) { if (!perdido && !llego) s = Math.min(ruta.largo(), s + vel * dt); }

    /** Nueva posición, en unidades del mapa; velocidad en m/s. Devuelve las grabaciones a reproducir, o vacío. */
    public List<String> mover(double x, double y, double v) {
        List<String> r = new ArrayList<>();
        if (llego) return r;
        double[] p = proyectar(x, y, s - 120, s + Math.max(350, v * 8));
        if (p[1] > 60) p = proyectar(x, y, 0, ruta.largo()); // atajo, o reaparece después de un túnel
        vel = v;
        // saliendo de un estacionamiento o una estación de servicio: todavía no llegó a la calle, no está perdido
        if (!entro && p[1] > 45 && p[1] < lejos + 60) {
            lejos = Math.min(lejos, p[1]);
            s = p[0];
            if (!empezo) {
                empezo = true;
                r.add("empezamos");
            }
            return r;
        }
        if (p[1] <= 45) entro = true;
        if (p[1] > 45) {
            if (v > 1.5 && ++fuera >= 4) perdido = true;
            return r;
        }
        fuera = 0;
        s = p[0];
        int antes = que;
        // la maniobra se da por hecha cuando quedó atrás; en la rotonda, al entrar
        while (que < ruta.maniobras.size() - 1 && ruta.maniobras.get(que).s < s - 8) que++;
        if (que != antes) dicho = 0;
        Ruta.Maniobra m = proxima();
        double d = m.s - s - adelanto;
        if (m.tipo == Ruta.LLEGADA && d < 30) {
            llego = true;
            r.add("llegaste");
            return r;
        }
        double cerca = Math.max(38, v * 4.5), medio = v > 22 ? 500 : 300;
        int nivel = d <= cerca ? 3 : d <= medio + v ? 2 : v > 18 && d <= 1000 + v ? 1 : 0;
        if (!empezo) {
            empezo = true;
            r.add("empezamos");
            if (nivel < 2) { dicho = nivel; return r; }
        }
        if (nivel <= dicho) return r;
        // recién avisado de lejos: no repetir enseguida si aparece justo en el límite
        dicho = nivel;
        if (nivel < 3) {
            int c = 0;
            for (int q : DISTANCIAS) if (Math.abs(q - d) < Math.abs(DISTANCIAS[c] - d)) while (DISTANCIAS[c] != q) c++;
            if (d > 75) r.add("en_" + DISTANCIAS[c]);
        } else if (m.tipo == Ruta.LLEGADA) {
            return new ArrayList<>();
        }
        r.add(voz(m));
        Ruta.Maniobra b = despues();
        if (nivel == 3 && b != null && b.tipo != Ruta.LLEGADA) {
            r.add("y_despues");
            r.add(voz(b));
        }
        return r;
    }

    private static String voz(Ruta.Maniobra m) {
        if (m.tipo == Ruta.LLEGADA) return "destino";
        if (m.tipo == Ruta.ROTONDA) return "rotonda_" + Math.max(1, Math.min(6, m.salida));
        return VOZ[m.tipo];
    }

    /** {metros sobre el camino, distancia a él} */
    private double[] proyectar(double x, double y, double a, double b) {
        double k = Red.kx(y), mejor = 1e12, donde = s;
        for (int i = ruta.indice(Math.max(0, a)); i < ruta.x.length - 1 && ruta.metros[i] <= b; i++) {
            double ax = (ruta.x[i] - x) * k, ay = (ruta.y[i] - y) * Guia.KY, dx = (ruta.x[i + 1] - ruta.x[i]) * k, dy = (ruta.y[i + 1] - ruta.y[i]) * Guia.KY, l = dx * dx + dy * dy;
            double u = l == 0 ? 0 : Math.max(0, Math.min(1, -(ax * dx + ay * dy) / l)), d = Math.hypot(ax + u * dx, ay + u * dy);
            double m = ruta.metros[i] + (ruta.metros[i + 1] - ruta.metros[i]) * u;
            if (d + Math.abs(m - s) * .01 < mejor) { mejor = d + Math.abs(m - s) * .01; donde = m; }
        }
        int i = ruta.indice(donde);
        double[] q = ruta.punto(donde);
        return new double[]{donde, Math.hypot((q[0] - x) * k, (q[1] - y) * Guia.KY)};
    }
}
