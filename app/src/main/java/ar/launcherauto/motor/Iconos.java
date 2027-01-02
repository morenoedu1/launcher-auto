package ar.launcherauto.motor;

/**
 * Paquete de íconos de contorno, dibujados a línea en una grilla de 48 x 48. Órdenes: L líneas, C círculo,
 * A arco (centro, radio, desde, barrido), R rectángulo redondeado, P punto, T rayos (centro, radios, cantidad).
 */
public final class Iconos {
    private Iconos() { }

    public static final int TODAS = 4, RADAR = 27, COMBUSTIBLE = 32, INICIAL = 100;
    public static final String[] NOMBRES = {"Radio", "Video", "Música", "Mapa", "Todas las apps", "Teléfono", "Cámara", "Configuración", "Navegador", "Mensajes",
            "Reloj", "Calendario", "Archivos", "Correo", "Calculadora", "Fotos", "Contactos", "Auto", "Clima", "Micrófono", "Tienda", "Televisión", "Velocímetro",
            "Auriculares", "Navegación", "Descargas", "Antena", "Radar", "Herramientas", "Casa", "Trabajo", "Micrófono", "Combustible"};
    private static final String[] TRAZOS = {
            "R 5 16 38 26 5 L 12 16 36 6 C 16 29 6.5 L 29 25 37 25 L 29 33 37 33",
            "R 4 9 40 30 9 L 20 17.5 31 24 20 30.5 20 17.5",
            "C 14 37 5.5 C 35 33 5.5 L 19.5 37 19.5 11 40.5 7 40.5 33 L 19.5 19 40.5 15",
            "A 24 18 13 150 240 L 12.7 24.5 24 44 35.3 24.5 C 24 18 4.8",
            "R 6 6 14.5 14.5 4 R 27.5 6 14.5 14.5 4 R 6 27.5 14.5 14.5 4 R 27.5 27.5 14.5 14.5 4",
            "L 9 8 18 6 21.5 16 16.5 20.5 20.5 27 27.5 31.5 32 26.5 42 30 40.5 39 36 42 24 38.5 13.5 29 7 16 9 8",
            "R 4 14 40 27 6 L 15 14 19 7 29 7 33 14 C 24 27 8",
            "C 24 24 6 C 24 24 13 T 24 24 13 19 8",
            "C 24 24 19 L 5 24 43 24 A 37.05 24 23.05 124.5 111 A 10.95 24 23.05 -55.5 111",
            "R 5 7 38 27 7 L 14 34 14 43 24 34 L 14 17 34 17 L 14 25 27 25",
            "C 24 24 19 L 24 12 24 24 32.5 29",
            "R 6 9 36 33 5 L 6 19 42 19 L 15 4 15 13 L 33 4 33 13 P 16 27 1.8 P 24 27 1.8 P 32 27 1.8 P 16 35 1.8 P 24 35 1.8",
            "L 5 40 5 9 18 9 23 16 43 16 43 40 5 40",
            "R 4 10 40 28 5 L 6 13 24 27 42 13",
            "R 9 4 30 40 5 R 15 10 18 8 2 P 17 26 1.9 P 24 26 1.9 P 31 26 1.9 P 17 35 1.9 P 24 35 1.9 P 31 35 1.9",
            "R 5 8 38 32 5 C 16 18 4 L 6 36 19 25 27 32 33 26 42 34",
            "C 24 15 8.5 A 24 42 17 180 180 L 7 42 41 42",
            "L 8 25 13 11 35 11 40 25 R 5 25 38 13 4 L 11 38 11 43 L 37 38 37 43 P 13 31.5 2.2 P 35 31.5 2.2",
            "C 24 24 8 T 24 24 13.5 19 8",
            "R 17 4 14 24 7 A 24 21 14 0 180 L 24 35 24 43 L 16 43 32 43",
            "L 8 15 40 15 43 43 5 43 8 15 A 24 15 8 180 180",
            "R 4 7 40 28 4 L 15 42 33 42 L 24 35 24 42",
            "A 24 28 19 155 230 L 24 28 33 17 P 24 28 2.6 T 24 28 13.5 15 0",
            "A 24 26 17 180 180 R 3 26 9.5 15 4 R 35.5 26 9.5 15 4",
            "L 24 5 41 42 24 33 7 42 24 5",
            "L 24 6 24 30 L 14 21 24 31 34 21 L 7 34 7 42 41 42 41 34",
            "L 24 19 15 44 L 24 19 33 44 L 18.5 35 29.5 35 C 24 15 3.6 A 24 15 10.5 135 90 A 24 15 10.5 -45 90 A 24 15 17.5 140 80 A 24 15 17.5 -40 80",
            "R 4 11 23 17 4 C 15.5 19.5 4 L 15.5 28 15.5 43 L 8 43 23 43 A 27 19.5 9 -40 80 A 27 19.5 16.5 -40 80",
            "A 33 15 10 0 270 L 43 15 35.5 12.5 33 5 L 23.3 17.6 5.5 35.5 L 30.4 24.7 12.5 42.5 A 9 39 5 45 180",
            "L 5 23 24 7 43 23 L 10.5 19 10.5 41 37.5 41 37.5 19 L 19.5 41 19.5 28 28.5 28 28.5 41",
            "R 5 15 38 26 4 L 17 15 17 8 31 8 31 15 L 5 27 43 27 L 24 24.5 24 30",
            "R 17 5 14 24 7 A 24 21 15 0 180 L 24 36 24 43 L 16 43 32 43",
            "R 9 6 19 36 3 L 5 42 32 42 R 13.5 11 10 9 1 L 28 23 33 23 33 34 A 36 34 3 180 -180 L 39 34 39 17 32.5 10.5"};

    private static final String[][] REGLAS = {
            {"spotify|music|música|musica|deezer|tidal|soundcloud|player|poweramp|audio", "2"}, {"youtube|netflix|video|vlc|twitch|prime|disney|hbo|peliculas|dvd", "1"},
            {"waze|navi|gps|osmand|sygic|here", "24"}, {"maps|mapa", "3"}, {"radar", "27"}, {"herramient|tools|toolbox", "28"}, {"speed|torque|obd|velocidad", "22"}, {"radio|fm|tunein", "0"},
            {"whatsapp|telegram|messag|mensaj|sms|messenger|chat|discord", "9"}, {"dialer|phone|teléfono|telefono|btcall|bluetooth|llamada", "5"},
            {"dvr|camera|cámara|camara|avin|reverse|dashcam", "6"}, {"settings|ajustes|config", "7"}, {"chrome|browser|naveg|firefox|opera|edge", "8"},
            {"clock|reloj|alarm", "10"}, {"calendar|calendario", "11"}, {"file|archivo|explorer", "12"}, {"mail|correo|outlook", "13"}, {"calcul", "14"},
            {"gallery|galer|photo|foto", "15"}, {"contact", "16"}, {"zlink|carplay|androidauto|projection|autokit|tlink|carlink", "17"}, {"weather|clima|tiempo", "18"},
            {"record|grabador|voice|assistant|gemini", "19"}, {"vending|store|tienda|market", "20"}, {"tv|cast", "21"}, {"download|descarga", "25"}};

    /** El ícono que mejor va con la app, por su nombre. Si no hay, su inicial. */
    public static int para(String paquete, String nombre) {
        String s = (paquete + " " + nombre).toLowerCase(java.util.Locale.ROOT);
        for (String[] r : REGLAS) if (java.util.regex.Pattern.compile(r[0]).matcher(s).find()) return Integer.parseInt(r[1]);
        return INICIAL;
    }

    public static void dibujar(Lienzo g, int i, String nombre, float cx, float cy, float lado, int color) {
        float e = lado / 48, w = 2.7f * e;
        if (i < 0 || i >= TRAZOS.length) {
            g.arco(cx, cy, 19 * e, w, 0, 360, color);
            String s = nombre == null || nombre.isEmpty() ? "?" : nombre.substring(0, 1).toUpperCase();
            g.texto(s, cx, cy, 24 * e, true, 1, color);
            return;
        }
        String[] t = TRAZOS[i].split(" ");
        float x = cx - lado / 2, y = cy - lado / 2;
        for (int k = 0; k < t.length; ) {
            char o = t[k++].charAt(0);
            float[] n = new float[t.length - k];
            int c = 0;
            while (k < t.length && !Character.isLetter(t[k].charAt(0))) n[c++] = Float.parseFloat(t[k++]);
            switch (o) {
                case 'L':
                    for (int q = 2; q < c; q += 2) g.raya(x + n[q - 2] * e, y + n[q - 1] * e, x + n[q] * e, y + n[q + 1] * e, w, color);
                    break;
                case 'C': g.arco(x + n[0] * e, y + n[1] * e, n[2] * e, w, 0, 360, color); break;
                case 'A': g.arco(x + n[0] * e, y + n[1] * e, n[2] * e, w, n[3], n[4], color); break;
                case 'P': g.ovalo(x + n[0] * e, y + n[1] * e, n[2] * e, n[2] * e, color); break;
                case 'T':
                    for (int q = 0; q < n[4]; q++) {
                        double a = 2 * Math.PI * q / n[4];
                        float u = (float) Math.cos(a), v = (float) Math.sin(a);
                        g.raya(x + (n[0] + n[2] * u) * e, y + (n[1] + n[2] * v) * e, x + (n[0] + n[3] * u) * e, y + (n[1] + n[3] * v) * e, w, color);
                    }
                    break;
                default: // R
                    float a = x + n[0] * e, b = y + n[1] * e, d = a + n[2] * e, f = b + n[3] * e, r = n[4] * e;
                    g.raya(a + r, b, d - r, b, w, color);
                    g.raya(a + r, f, d - r, f, w, color);
                    g.raya(a, b + r, a, f - r, w, color);
                    g.raya(d, b + r, d, f - r, w, color);
                    g.arco(a + r, b + r, r, w, 180, 90, color);
                    g.arco(d - r, b + r, r, w, 270, 90, color);
                    g.arco(d - r, f - r, r, w, 0, 90, color);
                    g.arco(a + r, f - r, r, w, 90, 90, color);
            }
        }
    }
}
