package ar.launcherauto.radares.nucleo;

import java.util.ArrayList;
import java.util.List;

/** Decide cuándo hablar y qué decir. Sin Android, para probarlo en una PC y usarlo también en el launcher. */
public final class Avisador {
    private static final double VEL_MINIMA = 4;
    /** Con cuánta anticipación avisa, según lo rápido que vaya. */
    private static final double SEGUNDOS = 20, CERCA_MIN = 250, CERCA_MAX = 900;
    /** Se puede volver a avisar recién cuando quedó así de lejos. */
    private static final double REARME = 1500;
    /** Radares tan juntos se avisan una sola vez por pasada. */
    private static final double JUNTOS = 150;

    private List<Zona> zonas = new ArrayList<>();
    private Punto anterior;

    /** Las primeras tienen prioridad si hay dos en el mismo lugar: van primero las propias. */
    public void zonas(List<Zona> nuevas) {
        for (Zona n : nuevas) {
            for (Zona v : zonas) {
                if (v.avisado && Punto.distancia(n.lat, n.lon, v.lat, v.lon) < JUNTOS) {
                    n.avisado = true;
                    n.apurado = v.apurado;
                    n.dicho = v.dicho;
                }
            }
        }
        zonas = nuevas;
    }

    /** Recibe cada posición del GPS y devuelve lo que hay que decir, o null. */
    public String mover(Punto p) {
        p = completar(p);
        for (Zona z : zonas) {
            if (z.avisado && Punto.distancia(p.lat, p.lon, z.lat, z.lon) > REARME) z.avisado = z.apurado = false;
        }
        if (p.vel < VEL_MINIMA || Double.isNaN(p.rumbo)) return null;

        double alcance = Math.max(CERCA_MIN, Math.min(CERCA_MAX, p.vel * SEGUNDOS));
        Zona mejor = null;
        double dMejor = alcance;
        for (Zona z : zonas) {
            if (z.avisado) continue;
            double d = Punto.distancia(p.lat, p.lon, z.lat, z.lon);
            if (d < dMejor && adelante(p, z, d)) {
                mejor = z;
                dMejor = d;
            }
        }
        if (mejor != null) {
            int limite = mejor.limite;
            boolean camara = mejor.camara, propia = true;
            for (Zona z : zonas) {
                if (Punto.distancia(mejor.lat, mejor.lon, z.lat, z.lon) >= JUNTOS) continue;
                z.avisado = true;
                if (propia && z.limite > 0 && mismoLado(p, z)) {
                    limite = z.limite;
                    camara = z.camara;
                    propia = false;
                }
            }
            for (Zona z : zonas) {
                if (Punto.distancia(mejor.lat, mejor.lon, z.lat, z.lon) < JUNTOS) z.dicho = limite;
            }
            return (camara ? "Cámara a " : "Radar a ") + redondear(dMejor) + " metros."
                    + (limite > 0 ? " Máxima " + limite + "." : "");
        }

        for (Zona z : zonas) {
            if (!z.avisado || z.apurado || z.dicho == 0 || p.vel * 3.6 < z.dicho + 4) continue;
            double d = Punto.distancia(p.lat, p.lon, z.lat, z.lon);
            if (d < Math.max(120, p.vel * 8) && adelante(p, z, d)) {
                for (Zona o : zonas) {
                    if (Punto.distancia(z.lat, z.lon, o.lat, o.lon) < JUNTOS) o.apurado = true;
                }
                return "Bajá la velocidad. Máxima " + z.dicho + ".";
            }
        }
        return null;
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

    private static long redondear(double d) {
        return Math.max(50, Math.round(d / 50) * 50);
    }
}
