package ar.launcherauto.radares.nucleo;

import java.util.ArrayList;
import java.util.List;

/** Decide cuándo hablar y qué decir. Sin Android, para probarlo en una PC y usarlo también en el launcher. */
public final class Avisador {
    private static final double VEL_MINIMA = 4;
    /** A cuántos metros habla. */
    private static final int[] FASES = {500, 300, 150, 50};
    /** El GPS da una posición por segundo: se decide una antes y se espera lo que falte. */
    private static final double CADA = 1.05;
    /** Segundos que lleva decir la máxima y "bajá la velocidad". */
    private static final double MAXIMA = 1.7, BAJA = 1.4;
    /** Segundos desde que arranca cada aviso hasta que se termina de escuchar el número. */
    private double[] habla = {3, 2.3, 1.6, 1.4};
    private double espera;

    /** La posición llega tarde: se avisa todo estos metros antes. */
    private double adelanto = 30;

    public void adelanto(double metros) { adelanto = metros; }

    public void habla(double... segundos) { habla = segundos; }

    /** Cuánto esperar para decir lo que devolvió mover(), así el número se escucha justo a esa distancia. */
    public double espera() { return espera; }
    /** Vuelve a estar listo para avisar cuando lo dejé atrás estos metros, o cuando me alejé estos otros para cualquier lado. */
    private static final double DEJADO = 60, LEJOS = 150;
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
                    n.paso = v.paso;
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
            boolean atras = p.vel >= VEL_MINIMA && !Double.isNaN(p.rumbo) && diferencia(p.rumbo, Punto.hacia(p.lat, p.lon, z.lat, z.lon)) > 90;
            boolean contado = z.preguntado || z.minimo > PEGADO || !mismoLado(p, z); // primero, que pasados() lo cuente
            if (d > z.minimo + LEJOS || atras && contado && d > z.minimo + DEJADO) {
                z.fase = 0;
                z.minimo = Double.MAX_VALUE;
                z.preguntado = false;
                z.paso = false;
            }
        }
        if (p.vel < VEL_MINIMA || Double.isNaN(p.rumbo)) return null;

        Zona mejor = null;
        double dMejor = Double.MAX_VALUE;
        for (Zona z : zonas) {
            double d = Punto.distancia(p.lat, p.lon, z.lat, z.lon);
            if (d < dMejor && fase(d - adelanto, p.vel) > z.fase && adelante(p, z, d)) {
                mejor = z;
                dMejor = d;
            }
        }
        if (mejor == null) return null;
        dMejor -= adelanto;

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
        // si aparece cerca, como al doblar una esquina, va sin campanita para no perder tiempo
        double tarda = !primero ? habla[fase - 1] : dMejor < 230 ? habla[2] + .6 : habla[0];
        espera = Math.max(0, (dMejor - FASES[fase - 1]) / p.vel - tarda);
        // a cuánto va a estar cuando se escuche el número
        double oye = dMejor - p.vel * (espera + tarda);
        long metros = FASES[fase - 1];
        if (metros - oye > 35) metros = Math.max(50, Math.min(metros, Math.round(oye / 50) * 50));
        while (fase < FASES.length && metros <= FASES[fase] + 25) fase++; // si apareció tarde, no repetir enseguida el siguiente
        for (Zona z : zonas) {
            if (!juntas(mejor, z)) continue;
            z.fase = Math.max(z.fase, fase);
            z.dicho = limite;
        }
        // lo que entra antes del próximo aviso
        double lugar = fase == FASES.length ? 0 : (metros - FASES[fase]) / p.vel - habla[fase];
        String t = (primero ? camara ? "Cámara a " : "Radar a " : "A ") + metros + " metros.";
        if (primero && limite > 0) {
            t += " Máxima " + limite + ".";
            lugar -= MAXIMA;
        }
        return limite > 0 && p.vel * 3.6 >= limite + 2 && lugar >= BAJA ? t + " Bajá la velocidad." : t;
    }

    /** Segundos que faltan para pasar justo por un radar avisado, o -1. Una sola vez por pasada; se llama después de mover(). */
    public double paso() {
        Punto p = anterior;
        if (p == null || Double.isNaN(p.rumbo) || p.vel < VEL_MINIMA) return -1;
        for (Zona z : zonas) {
            if (z.fase == 0 || z.paso || !mismoLado(p, z)) continue;
            double d = Punto.distancia(p.lat, p.lon, z.lat, z.lon), a = Math.toRadians(diferencia(p.rumbo, Punto.hacia(p.lat, p.lon, z.lat, z.lon)));
            double largo = d * Math.cos(a) - adelanto;
            if (d * Math.sin(a) > 45 || largo > p.vel * CADA || largo < -70) continue;
            for (Zona o : zonas) if (Punto.distancia(z.lat, z.lon, o.lat, o.lon) < 50) o.paso = true;
            return Math.max(0, largo / p.vel);
        }
        return -1;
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
            if (d < dMejor && d > adelanto && adelante(p, z, d)) {
                mejor = z;
                dMejor = d;
            }
        }
        if (mejor == null) return null;
        return new double[]{dMejor - adelanto, mejor.dicho, mejor.camara ? 1 : 0, mejor.dicho > 0 && p.vel * 3.6 >= mejor.dicho + 2 ? 1 : 0};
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

    /** 0 si está lejos, y de 1 a 4 a medida que se acerca. */
    private int fase(double d, double vel) {
        int f = 0;
        while (f < FASES.length && d - vel * (habla[f] + CADA) <= FASES[f]) f++;
        return f;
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
