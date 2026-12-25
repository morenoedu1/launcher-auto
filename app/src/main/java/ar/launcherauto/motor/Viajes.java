package ar.launcherauto.motor;

import java.util.Locale;

/** Arma los recorridos con las lecturas del GPS: arranca al moverse y cierra tras cinco minutos quieto. */
public final class Viajes {
    public static final long QUIETO = 300000;

    /** Un renglón de unas cien letras. */
    public static final class Viaje {
        /** Milisegundos; fin es la última vez que se movió. */
        public long ini, fin;
        public double metros, andando, max, lat0, lon0, lat1, lon1;
        public String de = "", a = "";

        public String renglon() {
            return String.format(Locale.ROOT, "%d|%d|%.0f|%.0f|%.1f|%.5f|%.5f|%.5f|%.5f|%s|%s", ini, fin, metros, andando, max, lat0, lon0, lat1, lon1, limpio(de), limpio(a));
        }

        private static String limpio(String s) { return s.replace('|', ' ').replace('\n', ' '); }

        /** Null si el renglón está roto. */
        public static Viaje leer(String s) {
            String[] p = s.split("\\|", -1);
            if (p.length != 11) return null;
            try {
                Viaje v = new Viaje();
                v.ini = Long.parseLong(p[0]);
                v.fin = Long.parseLong(p[1]);
                v.metros = Double.parseDouble(p[2]);
                v.andando = Double.parseDouble(p[3]);
                v.max = Double.parseDouble(p[4]);
                v.lat0 = Double.parseDouble(p[5]);
                v.lon0 = Double.parseDouble(p[6]);
                v.lat1 = Double.parseDouble(p[7]);
                v.lon1 = Double.parseDouble(p[8]);
                v.de = p[9];
                v.a = p[10];
                return v;
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }

    public Viaje actual;
    private long antes;
    private double lat, lon, vel;

    /** Velocidad en m/s y hora en milisegundos. Devuelve el viaje que se cerró, o null. */
    public Viaje mover(long ms, double la, double lo, double v) {
        Viaje listo = cerrarSiQuieto(ms);
        if (actual == null) {
            if (v < 2.5) { anotar(ms, la, lo, v); return listo; }
            actual = new Viaje();
            actual.ini = actual.fin = ms;
            actual.lat0 = actual.lat1 = la;
            actual.lon0 = actual.lon1 = lo;
            anotar(ms, la, lo, v);
        }
        double dt = (ms - antes) / 1000.;
        if (dt < 0) { anotar(ms, la, lo, v); return listo; }
        if (antes > 0 && dt > 0 && dt <= 5) {
            actual.metros += (v + vel) / 2 * dt;
            if (v > 1) actual.andando += dt;
        } else if (dt > 5) {
            // hubo un hueco sin señal: al menos, la línea recta
            double r = Math.hypot((la - lat) * 111195, (lo - lon) * 111320 * Math.cos(Math.toRadians(la)));
            if (lat != 0 && r > 50 && r < dt * 45) {
                actual.metros += r;
                actual.andando += Math.min(dt, r / Math.max(5, v));
            }
        }
        // un salto imposible de velocidad es un error del GPS
        if (v > actual.max / 3.6 && v < 70 && v - vel < 8 * Math.max(1, Math.min(dt, 5)) + 3) actual.max = v * 3.6;
        if (v > 1.5) {
            actual.fin = ms;
            actual.lat1 = la;
            actual.lon1 = lo;
        }
        anotar(ms, la, lo, v);
        return listo;
    }

    private void anotar(long ms, double la, double lo, double v) {
        antes = ms;
        lat = la;
        lon = lo;
        vel = v;
    }

    /** Sigue uno que quedó a medias al apagarse el equipo. */
    public void retomar(Viaje v) {
        actual = v;
        anotar(v.fin, v.lat1, v.lon1, 0);
    }

    public Viaje cerrarSiQuieto(long ms) {
        if (actual == null || ms - actual.fin < QUIETO) return null;
        Viaje v = actual;
        actual = null;
        return v.metros < 300 ? null : v;
    }
}
