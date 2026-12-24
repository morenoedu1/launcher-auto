package ar.launcherauto.motor;

/** Cuenta de la altura del sol, para pasar el mapa a oscuro cuando anochece donde está el auto. */
public final class Sol {
    private Sol() { }

    /** Grados sobre el horizonte. */
    public static double altura(double lat, double lon, long milis) {
        double d = milis / 86400000.0 + 2440587.5 - 2451545.0;
        double g = Math.toRadians(357.529 + .98560028 * d), q = 280.459 + .98564736 * d;
        double l = Math.toRadians(q + 1.915 * Math.sin(g) + .020 * Math.sin(2 * g)), e = Math.toRadians(23.439);
        double asc = Math.atan2(Math.cos(e) * Math.sin(l), Math.cos(l)), dec = Math.asin(Math.sin(e) * Math.sin(l));
        double hora = Math.toRadians((18.697374558 + 24.06570982441908 * d) % 24 * 15 + lon) - asc, f = Math.toRadians(lat);
        return Math.toDegrees(Math.asin(Math.sin(f) * Math.sin(dec) + Math.cos(f) * Math.cos(dec) * Math.cos(hora)));
    }

    public static boolean deNoche(double lat, double lon, long milis) { return altura(lat, lon, milis) < -2; }
}
