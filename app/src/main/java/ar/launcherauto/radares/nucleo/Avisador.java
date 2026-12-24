package ar.launcherauto.radares.nucleo;

import java.util.ArrayList;
import java.util.List;

/** Decide cuándo hablar y qué decir. Sin Android, para probarlo en una PC y usarlo también en el launcher. */
public final class Avisador {
    private static final double VEL_MINIMA = 4;
    /** A cuántos metros habla. */
    private static final int[] FASES = {500, 300, 50};
    /** Empieza a hablar este rato antes, para que la frase llegue a tiempo. */
    private static final double ANTICIPO = 1;
    /** Se puede volver a avisar recién cuando quedó así de lejos. */
    private static final double REARME = 1500;
    /** Radares tan juntos se avisan como uno solo. */
    private static final double JUNTOS = 150;
    /** Pasó de verdad por el radar si estuvo así de cerca, y ya lo dejó atrás al alejarse estos metros. */
    private static final double PEGADO = 80, ATRAS = 40;

    private List<Zona> zonas = new ArrayList<>();
    private Punto anterior;

    /** Las primeras tienen prioridad si hay dos en el mismo lugar: van primero las propias. */
    public void zonas(List<Zona> nuevas) {
        for (Zona n : nuevas) {
            for (Zona v : zonas) {
                if (v.fase > n.fase && Punto.distancia(n.lat, n.lon, v.lat, v.lon) < JUNTOS) {
                    n.fase = v.fase;
                    n.dicho = v.dicho;
                    n.minimo = v.minimo;
                    n.preguntado = v.preguntado;
                }
            }
        }
        zonas = nuevas;
    }

    /** Recibe cada posición del GPS y devuelve lo que hay que decir, o null. */
    public String mover(Punto p) {
        p = completar(p);
        for (Zona z : zonas) {
            if (z.fase == 0) continue;
            double d = Punto.distancia(p.lat, p.lon, z.lat, z.lon);
            z.minimo = Math.min(z.minimo, d);
            if (d > REARME) {
                z.fase = 0;
                z.minimo = Double.MAX_VALUE;
                z.preguntado = false;
            }
        }
        if (p.vel < VEL_MINIMA || Double.isNaN(p.rumbo)) return null;

        Zona mejor = null;
        double dMejor = Double.MAX_VALUE;
        for (Zona z : zonas) {
            double d = Punto.distancia(p.lat, p.lon, z.lat, z.lon);
            if (d < dMejor && fase(d, p.vel) > z.fase && adelante(p, z, d)) {
                mejor = z;
                dMejor = d;
            }
        }
        if (mejor == null) return null;

        boolean primero = mejor.fase == 0, camara = mejor.camara;
        int fase = fase(dMejor, p.vel), limite = primero ? mejor.limite : mejor.dicho;
        if (primero) {
            for (Zona z : zonas) {
                if (juntas(mejor, z) && z.limite > 0 && mismoLado(p, z)) {
                    limite = z.limite;
                    camara = z.camara;
                    break;
                }
            }
        }
        for (Zona z : zonas) {
            if (!juntas(mejor, z)) continue;
            z.fase = Math.max(z.fase, fase);
            z.dicho = limite;
        }
        String donde = (camara ? "Cámara a " : "Radar a ") + metros(dMejor, fase) + " metros.";
        if (limite == 0) return donde;
        String maxima = " Máxima " + limite + ".";
        if (p.vel * 3.6 < limite + 2) return donde + maxima;
        // Encima del radar lo urgente va primero.
        return fase == FASES.length ? "Bajá la velocidad." + maxima + " " + donde : donde + maxima + " Bajá la velocidad.";
    }

    /**
     * El radar ya avisado que sigue por delante: {metros, máxima o 0, 1 si es cámara, 1 si voy pasado}, o null.
     * Se llama después de mover().
     */
    public double[] objetivo() {
        Punto p = anterior;
        if (p == null || Double.isNaN(p.rumbo) || p.vel < VEL_MINIMA) return null;
        Zona mejor = null;
        double dMejor = FASES[0] * 1.3;
        for (Zona z : zonas) {
            if (z.fase == 0) continue;
            double d = Punto.distancia(p.lat, p.lon, z.lat, z.lon);
            if (d < dMejor && adelante(p, z, d)) {
                mejor = z;
                dMejor = d;
            }
        }
        if (mejor == null) return null;
        return new double[]{dMejor, mejor.dicho, mejor.camara ? 1 : 0, mejor.dicho > 0 && p.vel * 3.6 >= mejor.dicho + 2 ? 1 : 0};
    }

    /** Los radares avisados que acaba de dejar atrás, una sola vez por pasada. Se llama después de mover(). */
    public List<Zona> pasados() {
        List<Zona> l = new ArrayList<>();
        Punto p = anterior;
        if (p == null || Double.isNaN(p.rumbo)) return l;
        Zona z = null;
        for (Zona c : zonas) {
            if (c.fase == 0 || c.preguntado || c.minimo > PEGADO) continue;
            if (Punto.distancia(p.lat, p.lon, c.lat, c.lon) > c.minimo + ATRAS && mismoLado(p, c)) {
                z = c;
                break;
            }
        }
        if (z == null) return l;
        for (Zona c : zonas) {
            if (!juntas(z, c)) continue;
            c.preguntado = true;
            if (mismoLado(p, c)) l.add(c);
        }
        return l;
    }

    /** 0 si está lejos, y 1, 2 o 3 a medida que se acerca. */
    private static int fase(double d, double vel) {
        int f = 0;
        while (f < FASES.length && d - vel * ANTICIPO <= FASES[f]) f++;
        return f;
    }

    /** Si aparece a mitad de camino, por ejemplo al doblar, dice lo que falta de verdad. */
    private static long metros(double d, int fase) {
        int f = FASES[fase - 1];
        return f - d > 75 ? Math.max(50, Math.round(d / 50) * 50) : f;
    }

    private static boolean juntas(Zona a, Zona b) {
        return Punto.distancia(a.lat, a.lon, b.lat, b.lon) < JUNTOS;
    }

    /** Si el GPS no dio velocidad o rumbo, los saca de la posición anterior. */
    private Punto completar(Punto p) {
        Punto a = anterior;
        if (a != null && p.ms > a.ms && (Double.isNaN(p.rumbo) || p.vel == 0)) {
            double seg = (p.ms - a.ms) / 1000.0, d = Punto.distancia(a.lat, a.lon, p.lat, p.lon);
            if (seg < 1 && d < 8) return p; // Muy juntas para saberlo: espera la próxima.
            if (seg <= 6 && d >= 8 && d / seg < 70) p = new Punto(p.lat, p.lon, d / seg, Punto.hacia(a.lat, a.lon, p.lat, p.lon), p.ms);
        }
        return anterior = p;
    }

    private static boolean adelante(Punto p, Zona z, double d) {
        if (!mismoLado(p, z)) return false;
        double a = diferencia(p.rumbo, Punto.hacia(p.lat, p.lon, z.lat, z.lon));
        // Cuánto queda al costado de mi línea: deja afuera calles paralelas y tolera curvas suaves.
        return a < 60 && d * Math.sin(Math.toRadians(a)) < 40 + .12 * d;
    }

    private static boolean mismoLado(Punto p, Zona z) {
        return Double.isNaN(z.rumbo) || diferencia(p.rumbo, z.rumbo) < 60;
    }

    static double diferencia(double a, double b) {
        double d = Math.abs(a - b) % 360;
        return d > 180 ? 360 - d : d;
    }
}
