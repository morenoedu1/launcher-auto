package ar.launcherauto.radares.nucleo;

import java.util.List;

/** Una posición del GPS. Sin Android, para poder probarla en una PC. */
public final class Punto {
    private static final double RADIO = 6371000;
    /** Andando, una posición más lejana en el tiempo ya no dice dónde estaba el radar. */
    static final double MAX_SEGUNDOS = 30;
    /** Por debajo de esto (m/s) el rumbo del GPS no es confiable. */
    static final double VEL_MINIMA = 2;

    public final double lat, lon, vel, rumbo;
    public final long ms;

    /** rumbo: NaN si no se conoce. ms: reloj monótono. */
    public Punto(double lat, double lon, double vel, double rumbo, long ms) {
        this.lat = lat;
        this.lon = lon;
        this.vel = vel;
        this.rumbo = vel >= VEL_MINIMA ? rumbo : Double.NaN;
        this.ms = ms;
    }

    /** Dónde estaba el auto en el instante del toque, o null si no hay posición útil. */
    public static Punto enElToque(List<Punto> puntos, long toque) {
        Punto mejor = null;
        for (Punto p : puntos) {
            if (mejor == null || Math.abs(p.ms - toque) < Math.abs(mejor.ms - toque)) mejor = p;
        }
        if (mejor == null) return null;
        double seg = (toque - mejor.ms) / 1000.0;
        if (Math.abs(seg) > MAX_SEGUNDOS && (mejor.vel >= VEL_MINIMA || seg > 0)) return null;
        if (Double.isNaN(mejor.rumbo)) return mejor;
        double[] l = correr(mejor.lat, mejor.lon, mejor.rumbo, mejor.vel * seg);
        return new Punto(l[0], l[1], mejor.vel, mejor.rumbo, toque);
    }

    /** {lat, lon} a esos metros hacia el rumbo; negativo es para atrás. */
    public static double[] correr(double lat, double lon, double rumbo, double metros) {
        double r = Math.toRadians(rumbo);
        return new double[]{
                lat + Math.toDegrees(metros * Math.cos(r) / RADIO),
                lon + Math.toDegrees(metros * Math.sin(r) / (RADIO * Math.cos(Math.toRadians(lat))))};
    }

    /** Metros entre dos lugares. */
    public static double distancia(double lat1, double lon1, double lat2, double lon2) {
        double y = Math.toRadians(lat2 - lat1);
        double x = Math.toRadians(lon2 - lon1) * Math.cos(Math.toRadians((lat1 + lat2) / 2));
        return Math.hypot(x, y) * RADIO;
    }

    /** Hacia dónde queda el segundo lugar visto desde el primero. */
    public static double hacia(double lat1, double lon1, double lat2, double lon2) {
        double x = (lon2 - lon1) * Math.cos(Math.toRadians((lat1 + lat2) / 2));
        return (Math.toDegrees(Math.atan2(x, lat2 - lat1)) + 360) % 360;
    }

    public static double opuesto(double rumbo) {
        return (rumbo + 180) % 360;
    }

    public static String cardinal(double rumbo) {
        String[] n = {"norte", "noreste", "este", "sudeste", "sur", "sudoeste", "oeste", "noroeste"};
        return n[(int) Math.round(rumbo / 45) % 8];
    }
}
