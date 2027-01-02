import ar.launcherauto.radares.nucleo.*;
import java.util.*;

public class PruebaAvisador {
    static final double LAT = -33.7, LON = -61.9, N = Double.NaN;
    /** Recorre en línea recta desde "desde" metros antes hasta "hasta" metros después de (LAT, LON), corrido al costado. */
    static List<String> viaje(Avisador a, double rumbo, double kmh, double desde, double hasta, double costado, boolean gpsPobre) {
        List<String> dicho = new ArrayList<>();
        double v = kmh / 3.6;
        long ms = reloj += 100000;
        for (double x = -desde; x < hasta; x += v, ms += 1000) {
            double[] l = Punto.correr(LAT, LON, rumbo, x);
            l = Punto.correr(l[0], l[1], (rumbo + 90) % 360, costado);
            String t = a.mover(new Punto(l[0], l[1], gpsPobre ? 0 : v, gpsPobre ? N : rumbo, ms));
            if (t != null) {
                dicho.add(t);
                // dónde está el auto cuando se termina de oír el número
                boolean largo = !t.startsWith("A ");
                int fase = Integer.parseInt(t.replaceAll(".*? a (\\d+) .*|A (\\d+) .*", "$1$2"));
                oido.add(Math.round(-(x + v * (a.espera() + HABLA[largo ? 0 : fase >= 200 ? 1 : fase >= 100 ? 2 : 3]))));
            }
            double paso = a.paso();
            if (paso >= 0) pasos.add(Math.round(x + v * paso));
            List<Zona> pasados = a.pasados();
            if (!pasados.isEmpty()) {
                preguntas++;
                juntos = pasados.size();
            }
        }
        reloj = ms;
        return dicho;
    }
    static long reloj;
    static final double[] HABLA = {3.4, 1.7, 1.7, 1.6};
    static List<Long> oido = new ArrayList<>(), pasos = new ArrayList<>();
    static int n, preguntas, juntos;
    static double adelanto;
    static Avisador con(Zona... z) { Avisador a = new Avisador(); a.adelanto(adelanto); a.habla(HABLA); a.zonas(new ArrayList<>(Arrays.asList(z))); return a; }
    static Zona z(double rumbo, int limite) { return new Zona("z" + n++, LAT, LON, rumbo, limite, false); }
    static void ver(List<String> d, String que, String... espera) {
        if (!d.equals(Arrays.asList(espera))) throw new AssertionError(que + ": " + d);
        System.out.println("bien: " + que + " " + d + " oídos a " + oido + ", pip a " + pasos);
        oido.clear();
        pasos.clear();
    }
    public static void main(String[] x) {
        String[] bien = {"Radar a 500 metros. Máxima 60.", "A 300 metros.", "A 150 metros.", "A 50 metros."};
        String b = " Bajá la velocidad.";
        for (int v : new int[]{70, 90, 110, 130, 160}) {
            List<String> d = viaje(con(z(N, 60)), 45, v, 3000, 2000, 0, false);
            for (int i = 0; i < 4; i++) {
                if (!d.get(i).startsWith(bien[i])) throw new AssertionError(v + ": " + d);
                if (Math.abs(oido.get(i) - new int[]{500, 300, 150, 50}[i]) > 5) throw new AssertionError("a " + v + " se oyen a " + oido);
            }
            if (d.size() != 4 || pasos.size() != 1 || Math.abs(pasos.get(0)) > 3) throw new AssertionError(v + ": " + d + pasos);
            if (v < 120) ver(d, "a " + v, bien[0] + b, bien[1] + b, bien[2] + b, bien[3]);
            else ver(d, "a " + v, d.toArray(new String[0]));
        }
        for (int v : new int[]{20, 40, 60}) ver(viaje(con(z(N, 60)), 45, v, 2000, 1000, 0, false), "a " + v + ", cuatro avisos", bien);
        ver(viaje(con(z(45, 60)), 225, 60, 2000, 1000, 0, false), "de vuelta no avisa el que controla la ida");
        ver(viaje(con(z(225, 60)), 225, 60, 2000, 1000, 0, false), "el del mismo sentido sí", bien);
        ver(viaje(con(z(N, 60)), 45, 60, -10, 3000, 0, false), "si ya lo pasé no dice nada");
        ver(viaje(con(z(N, 60)), 0, 50, 2000, 1000, 110, false), "no avisa por la calle paralela a una cuadra");
        ver(viaje(con(z(N, 60)), 45, 60, 2000, 1000, 15, false), "con el radar al costado de la ruta", bien);
        ver(viaje(con(z(N, 60)), 45, 60, 2000, 1000, 0, true), "anda aunque el GPS no dé velocidad ni rumbo", bien);
        double[] cerca = Punto.correr(LAT, LON, 45, 60);
        ver(viaje(con(z(45, 80), new Zona("z" + n++, cerca[0], cerca[1], N, 60, false)), 45, 70, 2000, 1000, 0, false), "dos juntos son uno y vale el propio",
                "Radar a 500 metros. Máxima 80.", bien[1], bien[2], bien[3]);
        double[] lejos = Punto.correr(LAT, LON, 45, 1000);
        ver(viaje(con(z(N, 60), new Zona("z" + n++, lejos[0], lejos[1], N, 60, false)), 45, 60, 2000, 1500, 0, false), "dos a 1 km, cada uno los suyos",
                bien[0], bien[1], bien[2], bien[3], bien[0], bien[1], bien[2], bien[3]);
        Avisador a = con(z(N, 60));
        viaje(a, 45, 60, 2000, 2000, 0, false);
        ver(viaje(a, 225, 60, 2000, 1000, 0, false), "al volver a pasar avisa de nuevo", bien);
        ver(viaje(con(new Zona("z" + n++, LAT, LON, N, 0, true)), 0, 50, 1000, 500, 0, false), "cámara", "Cámara a 500 metros.", bien[1], bien[2], bien[3]);
        ver(viaje(con(z(N, 60)), 0, 5, 200, 100, 0, false), "caminando no habla");
        // Lo marco 150 m adelante y sigo viaje.
        a = con();
        viaje(a, 45, 40, 600, -150, 0, false);
        a.zonas(new ArrayList<>(Arrays.asList(z(45, 60))));
        ver(viaje(a, 45, 40, 120, 500, 0, false), "recién marcado y todavía adelante", "Radar a 100 metros. Máxima 60.", bien[3]);
        ver(viaje(con(z(N, 60)), 45, 50, 350, 500, 0, false), "si aparece a 350 dice lo que falta", "Radar a 300 metros. Máxima 60.", bien[2], bien[3]);

        for (double esquina : new double[]{280, 200, 120, 70}) for (int v : new int[]{20, 40, 60}) vueltas(esquina, v, N);
        vueltas(200, 40, 0);
        // pasa, da la vuelta en U a 100 metros y vuelve
        a = con(z(N, 60));
        recorrer(a, 40, new double[][]{{0, -800}, {0, 100}, {12, 100}, {12, -300}});
        if (avisos != 2 || pips != 2) throw new AssertionError("vuelta en U: " + avisos + " avisos, " + pips + " pips");
        // avisado, dobla antes de llegar y vuelve a entrar
        a = con(z(N, 60));
        recorrer(a, 40, new double[][]{{0, -800}, {0, -200}, {150, -200}, {150, -400}, {0, -400}, {0, 300}});
        if (avisos != 2 || pips != 1) throw new AssertionError("dobla y vuelve: " + avisos + " avisos, " + pips + " pips");
        // una curva suave o frenar y arrancar no lo repiten
        a = con(z(N, 60));
        recorrer(a, 50, new double[][]{{-250, -700}, {-60, -450}, {0, -200}, {0, 600}});
        if (avisos != 1 || pips != 1) throw new AssertionError("curva: " + avisos + " avisos, " + pips + " pips");
        System.out.println("bien: vuelta en U, doblar antes y curva");

        // con el adelanto de 30 metros se oye y suena todo 30 metros antes, y se sigue avisando en cada pasada
        adelanto = 30;
        for (int v : new int[]{40, 60, 110}) {
            oido.clear();
            pasos.clear();
            viaje(con(z(N, 60)), 45, v, 3000, 2000, 0, false);
            for (int i = 0; i < 4; i++) if (Math.abs(oido.get(i) - new int[]{530, 330, 180, 80}[i]) > 5) throw new AssertionError("adelantado, a " + v + ": " + oido);
            if (pasos.size() != 1 || Math.abs(pasos.get(0) + 30) > 3) throw new AssertionError("adelantado, a " + v + ", pip: " + pasos);
            System.out.println("bien: adelantado a " + v + ", oídos a " + oido + ", pip a " + pasos);
        }
        for (double esquina : new double[]{280, 200, 120, 70}) for (int v : new int[]{20, 40, 60}) vueltas(esquina, v, N);
        preguntas(1, "pregunta al pasar, adelantado", con(z(N, 60)), 45, 110, 2000, 1000, 0);
        adelanto = 0;
        oido.clear();
        pasos.clear();

        preguntas(1, "pregunta una vez al pasar", con(z(N, 60)), 45, 110, 2000, 1000, 0);
        preguntas(1, "también a 160", con(z(N, 60)), 45, 160, 2000, 1000, 0);
        preguntas(1, "y con el radar a 30 m al costado", con(z(N, 60)), 45, 60, 2000, 1000, 30);
        preguntas(0, "no pregunta si me desvié 200 m antes", con(z(N, 60)), 45, 60, 2000, -200, 0);
        preguntas(0, "ni por el que controla el otro lado", con(z(45, 60)), 225, 60, 2000, 1000, 0);
        preguntas(1, "dos juntos, una sola pregunta", con(z(N, 60), new Zona("z" + n++, cerca[0], cerca[1], N, 60, false)), 45, 60, 2000, 1000, 0);
        if (juntos != 2) throw new AssertionError("tenía que valer para los dos: " + juntos);
        preguntas(1, "si el otro es del sentido contrario no lo toca", con(z(45, 60), new Zona("z" + n++, cerca[0], cerca[1], 225, 60, false)), 45, 60, 2000, 1000, 0);
        if (juntos != 1) throw new AssertionError("tocó el del otro lado");
    }
    static int avisos, pips;
    /** Sigue una línea quebrada, en metros al este y al norte del radar. */
    static void recorrer(Avisador a, double kmh, double[][] q) {
        avisos = pips = 0;
        double v = kmh / 3.6, resto = 0;
        for (int i = 1; i < q.length; i++) {
            double dx = q[i][0] - q[i - 1][0], dy = q[i][1] - q[i - 1][1], l = Math.hypot(dx, dy), r = (Math.toDegrees(Math.atan2(dx, dy)) + 360) % 360;
            double s = resto;
            for (; s < l; s += v) {
                double[] p = Punto.correr(LAT, LON, 0, q[i - 1][1] + dy * s / l);
                p = Punto.correr(p[0], p[1], 90, q[i - 1][0] + dx * s / l);
                String t = a.mover(new Punto(p[0], p[1], v, r, reloj += 1000));
                if (t != null && !t.startsWith("A ")) avisos++;
                if (a.paso() >= 0) pips++;
                a.pasados();
            }
            resto = s - l;
        }
    }
    /** Cuatro pasadas seguidas dando la vuelta manzana, entrando a la calle del radar a "esquina" metros. */
    static void vueltas(double esquina, int kmh, double rumbo) {
        Avisador a = con(z(rumbo, 60));
        recorrer(a, kmh, new double[][]{{0, -900}, {0, 100}});
        int ta = avisos, tp = pips;
        for (int i = 0; i < 3; i++) {
            recorrer(a, kmh, new double[][]{{0, 100}, {110, 100}, {110, -esquina}, {0, -esquina}, {0, 100}});
            ta += avisos;
            tp += pips;
        }
        if (ta != 4 || tp != 4) throw new AssertionError("vueltas a " + esquina + " m, " + kmh + " km/h: " + ta + " avisos y " + tp + " pips");
        System.out.println("bien: 4 pasadas doblando a " + esquina + " m del radar a " + kmh + " km/h: 4 avisos, 4 pips");
    }
    static void preguntas(int espera, String que, Avisador a, double rumbo, double kmh, double desde, double hasta, double costado) {
        preguntas = 0;
        viaje(a, rumbo, kmh, desde, hasta, costado, false);
        if (preguntas != espera) throw new AssertionError(que + ": " + preguntas);
        System.out.println("bien: " + que);
    }
}
