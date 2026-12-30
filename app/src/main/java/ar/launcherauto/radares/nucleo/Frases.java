package ar.launcherauto.radares.nucleo;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pasa lo que dice el Avisador a los nombres de las grabaciones, en el mismo orden. */
public final class Frases {
    private static final Pattern PARTES = Pattern.compile("(Radar a|Cámara a|A) (\\d+) metros|Máxima (\\d+)|(Bajá la velocidad)");

    private Frases() { }

    public static List<String> clips(String t) {
        List<String> l = new ArrayList<>();
        Matcher m = PARTES.matcher(t);
        while (m.find()) {
            if (m.group(1) != null) l.add((m.group(1).equals("A") ? "faltan_" : m.group(1).startsWith("Radar") ? "radar_" : "camara_") + m.group(2));
            else if (m.group(4) != null) l.add("baja");
            else {
                int v = Integer.parseInt(m.group(3));
                if (v >= 20 && v <= 130 && v % 10 == 0) l.add("maxima_" + v); // de otra máxima no hay grabación: mejor no decirla
            }
        }
        return l;
    }

    /** Uno a 500 metros, dos a 300 y tres más cerca. */
    public static int toques(String t) {
        Matcher m = PARTES.matcher(t);
        while (m.find()) if (m.group(2) != null) {
            int d = Integer.parseInt(m.group(2));
            return d > 325 ? 1 : d > 175 ? 2 : 3;
        }
        return 3;
    }
}
