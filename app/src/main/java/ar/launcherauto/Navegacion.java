package ar.launcherauto;

import android.content.Context;
import android.location.Location;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import ar.launcherauto.motor.Buscador;
import ar.launcherauto.motor.Mapa;
import ar.launcherauto.motor.Navegador;
import ar.launcherauto.motor.Paquete;
import ar.launcherauto.motor.Red;
import ar.launcherauto.motor.Ruta;
import ar.launcherauto.motor.Superficie;
import ar.launcherauto.motor.Viajes;

/** El recorrido en marcha. Sigue aunque haya otra app adelante, porque recibe el GPS del servicio. */
final class Navegacion {
    interface Lista { void lista(List<Buscador.Lugar> l, boolean fallo); }
    interface Camino { void camino(Ruta r); }

    private static Navegacion una;

    static synchronized Navegacion de(Context c, Paquete p) {
        if (una == null) una = new Navegacion(c.getApplicationContext(), p);
        return una;
    }

    static Navegacion actual() { return una; }
    static boolean activa() { return una != null && una.nav != null; }

    private final Context c;
    private final Paquete p;
    private final ExecutorService hilo = Executors.newSingleThreadExecutor();
    private final Handler h = new Handler(Looper.getMainLooper());
    private final AtomicInteger pedido = new AtomicInteger();
    private final Locutor locutor;
    private Red red;
    private Buscador buscador;
    volatile Navegador nav;
    volatile boolean simulando;
    volatile String aviso;
    private double dx, dy;
    private boolean recalculando;
    private long ultimoIntento;

    private Navegacion(Context c, Paquete p) {
        this.c = c;
        this.p = p;
        locutor = Locutor.de(c);
    }

    /** Sólo contesta la última búsqueda pedida. */
    void buscar(String texto, double x, double y, Lista r) {
        int n = pedido.incrementAndGet();
        hilo.execute(() -> {
            if (n != pedido.get()) return;
            List<Buscador.Lugar> l = Collections.emptyList();
            boolean fallo = false;
            long t = System.currentTimeMillis();
            try {
                if (buscador == null) buscador = new Buscador(p);
                l = buscador.buscar(texto, x, y);
                Log.i("Destino", "búsqueda: " + l.size() + " en " + (System.currentTimeMillis() - t) + " ms");
            } catch (IOException | RuntimeException e) {
                Log.w("Destino", e);
                fallo = true;
            }
            List<Buscador.Lugar> f = l;
            boolean g = fallo;
            h.post(() -> { if (n == pedido.get()) r.lista(f, g); });
        });
    }

    interface Nombres { void listos(); }

    /** Le pone nombre a la salida y la llegada de los recorridos que no lo tienen. */
    void nombrar(List<Viajes.Viaje> l, Nombres r) {
        hilo.execute(() -> {
            try {
                if (buscador == null) buscador = new Buscador(p);
                for (Viajes.Viaje v : l) {
                    if (v.de.isEmpty()) v.de = buscador.describir((v.lon0 + 180) * Mapa.UNI, (v.lat0 + 90) * Mapa.UNI);
                    if (v.a.isEmpty()) v.a = buscador.describir((v.lon1 + 180) * Mapa.UNI, (v.lat1 + 90) * Mapa.UNI);
                }
            } catch (IOException | RuntimeException e) {
                Log.w("Recorridos", e);
            }
            h.post(r::listos);
        });
    }

    void calcular(double x, double y, double rumbo, double ax, double ay, String nombre, boolean sinTierra, Camino r) {
        hilo.execute(() -> {
            Ruta o = null;
            try {
                if (red == null) red = new Red(p);
                red.superficie = superficie();
                long t = System.currentTimeMillis();
                o = red.buscar(x, y, rumbo, ax, ay, sinTierra);
                Log.i("Destino", (o == null ? "sin camino" : Math.round(o.largo()) + " m") + " en " + (System.currentTimeMillis() - t) + " ms");
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                Log.w("Destino", e);
            }
            if (o != null) {
                o.destino = nombre;
                o.detalle = mirar(o);
            }
            Ruta f = o;
            h.post(() -> r.camino(f));
        });
    }

    private Superficie superficie;

    /** Null si no se pudo leer. */
    private Superficie superficie() {
        if (superficie == null) try (InputStream i = new BufferedInputStream(c.getAssets().open("caminos.bin"))) {
            superficie = new Superficie(i);
        } catch (IOException e) {
            Log.w("Destino", e);
        }
        return superficie;
    }

    private Superficie.Detalle mirar(Ruta r) {
        try {
            if (superficie == null) return null;
            Superficie.Detalle d = superficie.mirar(r);
            Log.i("Destino", "asfalto " + Math.round(d.asfalto) + " m, tierra " + Math.round(d.metros(d.tierra)) + " m, sin datos " + Math.round(d.metros(d.dudosos)) + " m, peajes " + d.peajes.size());
            return d;
        } catch (RuntimeException e) {
            Log.w("Destino", e);
            return null;
        }
    }

    /** Cuenta en voz alta cómo es el camino. sabe: ya se le avisó de la tierra. */
    void contar(Superficie.Detalle d, boolean radares, boolean sabe) {
        if (d == null) return;
        List<String> l = d.frases(radares);
        if (sabe) l.remove("camino_tierra");
        locutor.indicar(l);
    }

    void preguntarTierra() { locutor.indicar(java.util.Arrays.asList("camino_tierra", "evitar_tierra")); }

    void empezar(Ruta r, double ax, double ay, boolean simulado) {
        dx = ax;
        dy = ay;
        simulando = simulado;
        recalculando = false;
        nav = new Navegador(r);
        Radares.revisar(c);
    }

    void terminar() {
        nav = null;
        simulando = false;
        locutor.callar(Locutor.VIAJE);
        Radares.revisar(c);
    }

    void probarVoz() {
        List<String> l = new ArrayList<>();
        l.add("en_100");
        l.add("derecha");
        locutor.indicar(l);
    }

    void callar() { locutor.callar(Locutor.VIAJE); }

    /** Del GPS de verdad. */
    void gps(Location l) {
        if (simulando || l.hasAccuracy() && l.getAccuracy() > 60) return;
        mover((l.getLongitude() + 180) * Mapa.UNI, (l.getLatitude() + 90) * Mapa.UNI, l.getSpeed(), l.hasBearing() && l.getBearing() != 0 && l.getSpeed() > 1.5 ? Math.toRadians(l.getBearing()) : Double.NaN);
    }

    void mover(double x, double y, double v, double rumbo) {
        Navegador n = nav;
        if (n == null) return;
        locutor.indicar(n.mover(x, y, v));
        if (n.llego) {
            c.getSharedPreferences("launcher", Context.MODE_PRIVATE).edit().remove("pendiente").apply();
            h.postDelayed(() -> { if (nav == n) { nav = null; simulando = false; Radares.revisar(c); } }, 6000);
            return;
        }
        long t = System.currentTimeMillis();
        if (!n.perdido || recalculando || t - ultimoIntento < 6000) return;
        recalculando = true;
        ultimoIntento = t;
        locutor.indicar(Collections.singletonList("recalculando"));
        calcular(x, y, rumbo, dx, dy, n.ruta.destino, n.ruta.sinTierra, r -> {
            recalculando = false;
            if (r != null && nav == n) {
                nav = new Navegador(r);
                nav.seguir();
            }
        });
    }
}
