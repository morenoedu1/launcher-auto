package ar.launcherauto;

import android.annotation.SuppressLint;
import android.content.Context;
import android.location.GnssStatus;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import com.google.android.gms.common.ConnectionResult;
import com.google.android.gms.common.GoogleApiAvailability;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * El único que le pide la ubicación al GPS; reparte lo que llega entre los que escuchan. Mientras no hay señal no lo
 * suelta: cortar una búsqueda la hace empezar de nuevo. Sólo lo reinicia si no escucha ningún satélite.
 */
final class Antena implements LocationListener {
    private static final int CADA = 5000;
    private static final long SORDO = 90000, AYUDA = 300000;
    private static Antena una;

    static synchronized Antena de(Context c) {
        if (una == null) una = new Antena(c.getApplicationContext());
        return una;
    }

    /** En el estéreo hay corriente: el GPS queda siempre prendido. */
    static boolean enAuto(Context c) { return c.getResources().getBoolean(R.bool.en_auto); }

    private final Context c;
    private final LocationManager gps;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Map<LocationListener, Integer> oyentes = new LinkedHashMap<>();
    private boolean prendida, conAyuda;
    /** Satélites que se escuchan ahora y la señal del mejor. */
    int satelites, mejor;
    /** Los que llegan con fuerza para bajar sus datos. */
    private int fuertes;
    /** La última lectura. */
    Location lugar;
    private long ultima, desde, tic, escuchados, ayuda;
    /** Segundos que tardaron las últimas búsquedas, la más nueva primero. */
    final List<Integer> tardo = new ArrayList<>();

    private final GnssStatus.Callback cielo = new GnssStatus.Callback() {
        @Override public void onSatelliteStatusChanged(GnssStatus s) {
            int n = 0, f = 0;
            float m = 0;
            for (int i = 0; i < s.getSatelliteCount(); i++) if (s.getCn0DbHz(i) > 0) {
                n++;
                m = Math.max(m, s.getCn0DbHz(i));
                if (s.getCn0DbHz(i) >= 28) f++;
            }
            satelites = n;
            fuertes = f;
            mejor = Math.round(m);
            if (n > 0) escuchados = SystemClock.elapsedRealtime();
        }
    };
    private final Runnable cuidar = this::cuidar;

    private Antena(Context c) {
        this.c = c;
        gps = c.getSystemService(LocationManager.class);
    }

    // ---- mientras el GPS no da: wifi, antenas de celular y lo que sepa Google, igual que Maps ----
    private long aprox;
    private boolean avisada;
    private String fuente = "";
    private FusedLocationProviderClient google;
    private final LocationCallback deGoogle = new LocationCallback() {
        @Override public void onLocationResult(LocationResult r) { if (r.getLastLocation() != null) aproximar(r.getLastLocation()); }
    };
    private final LocationListener deRed = new LocationListener() {
        @Override public void onLocationChanged(Location l) { aproximar(l); }
        @Override public void onStatusChanged(String p, int s, Bundle b) { }
        @Override public void onProviderEnabled(String p) { }
        @Override public void onProviderDisabled(String p) { }
    };

    @SuppressLint("MissingPermission")
    private void pedirAproximada(boolean si) {
        try {
            if (google != null) google.removeLocationUpdates(deGoogle);
            gps.removeUpdates(deRed);
            google = null;
            fuente = "";
            if (!si) return;
            if (GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(c) != ConnectionResult.SUCCESS) { porRed(); return; }
            fuente = "Google";
            google = LocationServices.getFusedLocationProviderClient(c);
            LocationRequest r = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, Math.max(1000, pedido)).setMinUpdateIntervalMillis(500).build();
            google.requestLocationUpdates(r, deGoogle, Looper.getMainLooper()).addOnFailureListener(e -> {
                Log.w("Antena", "Google no la da", e);
                porRed();
            });
        } catch (RuntimeException e) {
            Log.w("Antena", "sin aproximada", e);
        }
    }

    @SuppressLint("MissingPermission")
    private void porRed() {
        fuente = "";
        if (!gps.getAllProviders().contains(LocationManager.NETWORK_PROVIDER)) return;
        fuente = "la red";
        gps.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, Math.max(1000, pedido), 0, deRed, Looper.getMainLooper());
    }

    private void aproximar(Location l) {
        if (!avisada) {
            avisada = true;
            Log.i("Antena", "llega la ubicación de " + fuente + ", a " + Math.round(l.getAccuracy()) + " m");
        }
        aprox = SystemClock.elapsedRealtime();
        precisa = l.hasAccuracy() ? Math.round(l.getAccuracy()) : 999;
        if (hay() || l.hasAccuracy() && l.getAccuracy() > 500) return; // el GPS manda
        lugar = l;
        for (LocationListener o : new ArrayList<>(oyentes.keySet())) o.onLocationChanged(l);
    }

    private int precisa;

    /** No hay GPS, pero se sabe más o menos dónde está. */
    boolean masOMenos() { return !hay() && aprox > 0 && SystemClock.elapsedRealtime() - aprox < 40000 && precisa <= 500; }

    static boolean delGps(Location l) { return LocationManager.GPS_PROVIDER.equals(l.getProvider()); }

    boolean existe() { return gps.getAllProviders().contains(LocationManager.GPS_PROVIDER); }
    boolean habilitado() { return gps.isProviderEnabled(LocationManager.GPS_PROVIDER); }
    boolean hay() { return ultima > 0 && SystemClock.elapsedRealtime() - ultima < (pedido > 5000 ? 15000 : 5000); }
    /** Segundos que lleva buscando. */
    int buscando() { return prendida && !hay() ? (int) ((SystemClock.elapsedRealtime() - desde) / 1000) : 0; }

    /** Hace falta el permiso de ubicación. Volver a llamarlo cambia cada cuánto. */
    void escuchar(LocationListener l, int ms) {
        Integer antes = oyentes.put(l, ms);
        if (!prendida || antes == null || antes != ms) pedir();
    }

    void dejar(LocationListener l) {
        if (oyentes.remove(l) == null) return;
        if (!oyentes.isEmpty()) { pedir(); return; }
        gps.removeUpdates(this);
        gps.unregisterGnssStatusCallback(cielo);
        pedirAproximada(false);
        h.removeCallbacks(cuidar);
        prendida = false;
        satelites = mejor = 0;
    }

    private int pedido = -1;

    @SuppressLint("MissingPermission")
    private void pedir() {
        if (oyentes.isEmpty() || !existe()) return;
        int ms = Integer.MAX_VALUE;
        for (int i : oyentes.values()) ms = Math.min(ms, i);
        if (prendida && ms == pedido) return;
        try {
            // con el mismo oyente reemplaza el pedido anterior, sin cortar la búsqueda
            gps.requestLocationUpdates(LocationManager.GPS_PROVIDER, ms, 0, this, Looper.getMainLooper());
            pedido = ms;
            pedirAproximada(true);
            if (prendida) return;
            gps.registerGnssStatusCallback(cielo, h);
        } catch (SecurityException e) {
            Log.w("Antena", "sin permiso");
            return;
        }
        prendida = true;
        conAyuda = false;
        long t = SystemClock.elapsedRealtime();
        desde = tic = escuchados = t;
        h.removeCallbacks(cuidar);
        h.postDelayed(cuidar, 1000);
        Log.i("Antena", "prendida, cada " + ms + " ms");
    }

    private void cuidar() {
        h.postDelayed(cuidar, CADA);
        long t = SystemClock.elapsedRealtime();
        boolean durmio = t - tic > 30000;
        tic = t;
        if (hay() || !habilitado()) { escuchados = t; return; }
        if (ultima > desde) { // se perdió la señal
            desde = ultima;
            conAyuda = false;
        }
        // al despertar el equipo, o si no escucha nada de nada, apagar y prender de nuevo
        if (durmio || t - escuchados > SORDO) {
            Log.i("Antena", durmio ? "reinicio al despertar" : "reinicio: ningún satélite");
            escuchados = t;
            conAyuda = false;
            gps.removeUpdates(this);
            h.postDelayed(() -> {
                pedido = -1;
                boolean p = prendida;
                pedir();
                if (!p) return;
                satelites = mejor = 0;
            }, 1000);
        }
        if ((!conAyuda || t - ayuda > AYUDA) && internet()) {
            conAyuda = true;
            ayuda = t;
            // la hora exacta y dónde está cada satélite: sin esto los tiene que escuchar del cielo, que es lo que más tarda
            for (String q : new String[]{"force_time_injection", "force_xtra_injection", "force_psds_injection"}) {
                try {
                    gps.sendExtraCommand(LocationManager.GPS_PROVIDER, q, null);
                } catch (RuntimeException e) {
                    Log.i("Antena", q + ": " + e.getMessage());
                }
            }
            Log.i("Antena", "ayuda por internet pedida");
        }
    }

    private boolean internet() {
        ConnectivityManager m = c.getSystemService(ConnectivityManager.class);
        NetworkCapabilities n = m.getNetworkCapabilities(m.getActiveNetwork());
        return n != null && n.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }

    @Override public void onLocationChanged(Location l) {
        long t = SystemClock.elapsedRealtime();
        if (!hay()) {
            int s = (int) ((t - Math.max(desde, ultima)) / 1000);
            tardo.add(0, s);
            if (tardo.size() > 5) tardo.remove(5);
            Log.i("Antena", "señal a los " + s + " s, con " + satelites + " satélites");
        }
        ultima = t;
        lugar = l;
        for (LocationListener o : new ArrayList<>(oyentes.keySet())) o.onLocationChanged(l);
    }

    /** Para la pantalla de ajustes. */
    String detalle() {
        if (!existe()) return "Este equipo no tiene GPS.";
        if (!habilitado()) return "La ubicación está apagada en los ajustes de Android.";
        boolean hay = hay();
        StringBuilder s = new StringBuilder(hay ? "Con señal." : prendida ? "Buscando hace " + tiempo(buscando()) + "." : "Apagado.");
        s.append("\n\nSatélites que escucha: ").append(satelites).append(satelites > 0 ? ", con fuerza suficiente: " + fuertes + " (hacen falta 4)" : "");
        if (mejor > 0) s.append("\nSeñal del mejor: ").append(mejor).append(mejor >= 38 ? " (buena)" : mejor >= 32 ? " (regular)" : " (floja, al aire libre suele pasar de 40)");
        if (!tardo.isEmpty()) {
            s.append("\nÚltimas búsquedas: ");
            for (int i = 0; i < tardo.size(); i++) s.append(i == 0 ? "" : ", ").append(tiempo(tardo.get(i)));
        }
        if (!hay) s.append("\n\n").append(satelites == 0 ? "No escucha ninguno. Bajo techo es normal. Si pasa más de dos minutos al aire libre, lo más probable es la antena: que esté desenchufada, tapada o fallada."
                : fuertes < 4 ? "Le llega muy flojo para ubicarse solo. Si está al aire libre, es la antena: tapada por algo de metal, mal ubicada o mal enchufada. Movela mirando estos números."
                : "Escucha bien y se está ubicando. Al aire libre no debería faltar mucho.");
        s.append("\n\nUbicación por wifi y antenas: ").append(fuente.isEmpty() ? "este equipo no la tiene." : aprox == 0 ? "todavía no llegó (" + fuente + ")."
                : "de " + fuente + ", con error de unos " + precisa + " m, hace " + tiempo((int) ((SystemClock.elapsedRealtime() - aprox) / 1000)) + ".");
        s.append("\nAyuda por internet: ").append(internet() ? "disponible." : "no hay internet, así que puede tardar más.");
        return s.toString();
    }

    private static String tiempo(int s) { return s < 60 ? s + " s" : s / 60 + " min" + (s % 60 > 0 ? " " + s % 60 + " s" : ""); }

    @Override public void onStatusChanged(String p, int s, Bundle b) { }
    @Override public void onProviderEnabled(String p) { }
    @Override public void onProviderDisabled(String p) { }
}
