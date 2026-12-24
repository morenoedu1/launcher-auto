import ar.launcherauto.radares.nucleo.Punto;
import java.util.*;

public class PruebaPunto {
    static void ver(boolean ok, String que) {
        if (!ok) throw new AssertionError(que);
        System.out.println("bien: " + que);
    }
    static double metros(Punto a, double lat, double lon) {
        double y = Math.toRadians(a.lat - lat) * 6371000;
        double x = Math.toRadians(a.lon - lon) * 6371000 * Math.cos(Math.toRadians(lat));
        return Math.hypot(x, y);
    }
    public static void main(String[] z) {
        double lat = -33.7456, lon = -61.9688, v = 30; // 108 km/h
        // Hacia el este, la primera posición llega 5 s después del toque: 150 m más adelante.
        double lon5 = lon + Math.toDegrees(150 / (6371000 * Math.cos(Math.toRadians(lat))));
        Punto p = Punto.enElToque(Arrays.asList(new Punto(lat, lon5, v, 90, 15000)), 10000);
        ver(metros(p, lat, lon) < 1, "vuelve atrás hasta el lugar del toque");
        p = Punto.enElToque(Arrays.asList(new Punto(lat, lon, v, 0, 9000)), 10000);
        ver(Math.abs(metros(p, lat, lon) - 30) < 1 && p.lat > lat, "adelanta una posición de 1 s antes");
        p = Punto.enElToque(Arrays.asList(new Punto(0, 0, v, 0, 1000), new Punto(lat, lon, v, 0, 10000)), 10000);
        ver(metros(p, lat, lon) < 1, "elige la más cercana al toque");
        ver(Punto.enElToque(Arrays.asList(new Punto(lat, lon, v, 0, 50000)), 10000) == null, "andando, descarta la de 40 s después");
        ver(Punto.enElToque(Arrays.asList(new Punto(lat, lon, 0, 0, 0)), 100000) == null, "descarta una vieja");
        p = Punto.enElToque(Arrays.asList(new Punto(lat, lon, 0, 45, 50000)), 10000);
        ver(p != null && Double.isNaN(p.rumbo), "parado, acepta el lugar pero sin rumbo");
        ver(Punto.enElToque(new ArrayList<>(), 0) == null, "sin GPS no inventa");
        double[] l = Punto.correr(lat, lon, 90, -200);
        ver(l[1] < lon && Math.abs(metros(new Punto(l[0], l[1], 0, 0, 0), lat, lon) - 200) < 1, "corre 200 m para atrás");
        // De Venado Tuerto a Murphy: unos 15 km al noreste.
        double d = Punto.distancia(lat, lon, -33.6450, -61.8518);
        ver(d > 15000 && d < 16500 && Punto.cardinal(Punto.hacia(lat, lon, -33.6450, -61.8518)).equals("noreste"), "distancia y dirección");
        ver(Punto.opuesto(270) == 90 && Punto.opuesto(10) == 190, "sentido contrario");
        ver(Punto.cardinal(350).equals("norte") && Punto.cardinal(181).equals("sur"), "nombres de los rumbos");
    }
}
