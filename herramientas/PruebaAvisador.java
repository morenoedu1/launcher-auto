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
            if (t != null) dicho.add(t);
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
    static int n, preguntas, juntos;
    static Avisador con(Zona... z) { Avisador a = new Avisador(); a.zonas(new ArrayList<>(Arrays.asList(z))); return a; }
    static Zona z(double rumbo, int limite) { return new Zona("z" + n++, LAT, LON, rumbo, limite, false); }
    static void ver(List<String> d, String que, String... espera) {
        if (!d.equals(Arrays.asList(espera))) throw new AssertionError(que + ": " + d);
        System.out.println("bien: " + que + " " + d);
    }
    public static void main(String[] x) {
        String[] bien = {"Radar a 500 metros. Máxima 60.", "Radar a 200 metros. Máxima 60.", "Radar a 50 metros. Máxima 60."};
        String[] rapido = {"Radar a 500 metros. Máxima 60. Bajá la velocidad.", "Radar a 200 metros. Máxima 60. Bajá la velocidad.", "Bajá la velocidad. Máxima 60. Radar a 50 metros."};
        for (int v : new int[]{70, 90, 110, 130, 160}) ver(viaje(con(z(N, 60)), 45, v, 3000, 2000, 0, false), "a " + v + ", tres avisos y bajar", rapido);
        for (int v : new int[]{20, 40, 60}) ver(viaje(con(z(N, 60)), 45, v, 2000, 1000, 0, false), "a " + v + ", tres avisos", bien);
        ver(viaje(con(z(45, 60)), 225, 60, 2000, 1000, 0, false), "de vuelta no avisa el que controla la ida");
        ver(viaje(con(z(225, 60)), 225, 60, 2000, 1000, 0, false), "el del mismo sentido sí", bien);
        ver(viaje(con(z(N, 60)), 45, 60, -10, 3000, 0, false), "si ya lo pasé no dice nada");
        ver(viaje(con(z(N, 60)), 0, 50, 2000, 1000, 110, false), "no avisa por la calle paralela a una cuadra");
        ver(viaje(con(z(N, 60)), 45, 60, 2000, 1000, 15, false), "con el radar al costado de la ruta", bien);
        ver(viaje(con(z(N, 60)), 45, 60, 2000, 1000, 0, true), "anda aunque el GPS no dé velocidad ni rumbo", bien);
        double[] cerca = Punto.correr(LAT, LON, 45, 60);
        ver(viaje(con(z(45, 80), new Zona("z" + n++, cerca[0], cerca[1], N, 60, false)), 45, 70, 2000, 1000, 0, false), "dos juntos son uno y vale el propio",
                "Radar a 500 metros. Máxima 80.", "Radar a 200 metros. Máxima 80.", "Radar a 50 metros. Máxima 80.");
        double[] lejos = Punto.correr(LAT, LON, 45, 1000);
        ver(viaje(con(z(N, 60), new Zona("z" + n++, lejos[0], lejos[1], N, 60, false)), 45, 60, 2000, 1500, 0, false), "dos a 1 km, cada uno sus tres",
                bien[0], bien[1], bien[2], bien[0], bien[1], bien[2]);
        Avisador a = con(z(N, 60));
        viaje(a, 45, 60, 2000, 2000, 0, false);
        ver(viaje(a, 225, 60, 2000, 1000, 0, false), "al volver a pasar avisa de nuevo", bien);
        ver(viaje(con(new Zona("z" + n++, LAT, LON, N, 0, true)), 0, 50, 1000, 500, 0, false), "cámara", "Cámara a 500 metros.", "Cámara a 200 metros.", "Cámara a 50 metros.");
        ver(viaje(con(z(N, 60)), 0, 5, 200, 100, 0, false), "caminando no habla");
        // Lo marco 150 m adelante y sigo viaje.
        a = con();
        viaje(a, 45, 40, 600, -150, 0, false);
        a.zonas(new ArrayList<>(Arrays.asList(z(45, 60))));
        ver(viaje(a, 45, 40, 120, 500, 0, false), "recién marcado y todavía adelante", "Radar a 100 metros. Máxima 60.", "Radar a 50 metros. Máxima 60.");
        ver(viaje(con(z(N, 60)), 45, 50, 350, 500, 0, false), "si aparece a 350 dice lo que falta", "Radar a 350 metros. Máxima 60.", "Radar a 200 metros. Máxima 60.", "Radar a 50 metros. Máxima 60.");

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
    static void preguntas(int espera, String que, Avisador a, double rumbo, double kmh, double desde, double hasta, double costado) {
        preguntas = 0;
        viaje(a, rumbo, kmh, desde, hasta, costado, false);
        if (preguntas != espera) throw new AssertionError(que + ": " + preguntas);
        System.out.println("bien: " + que);
    }
}
