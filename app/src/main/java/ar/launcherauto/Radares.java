package ar.launcherauto;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import ar.launcherauto.radares.nucleo.Avisador;
import ar.launcherauto.radares.nucleo.Punto;
import ar.launcherauto.radares.nucleo.Zona;

/** Avisa de los radares por los parlantes, también con otra app adelante. */
public final class Radares extends Service implements LocationListener {
    private static final String CANAL = "radares", APAGAR = "apagar";
    /** Quieto este rato, mira el GPS más espaciado. */
    private static final long PARADA = 5 * 60000;

    private final Avisador avisador = new Avisador();
    private LocationManager gps;
    private Voz voz;
    private long movido;
    private boolean lento, alarma;
    private int cargados = -1;
    private long pedidos = -400000; // que el primero salga aunque el equipo recién arranque
    private static double[] adelante;
    private static long cuando;

    /** El radar que viene, como lo da el avisador, o null. */
    static double[] elQueViene() { return SystemClock.elapsedRealtime() - cuando < 4000 ? adelante : null; }

    static boolean prendido(Context c) { return c.getSharedPreferences("launcher", MODE_PRIVATE).getBoolean("radares", false); }

    private static void anotar(Context c, boolean si) { c.getSharedPreferences("launcher", MODE_PRIVATE).edit().putBoolean("radares", si).apply(); }

    static void prender(Context c) {
        anotar(c, true);
        revisar(c);
        DelTelefono.pedir(c); // con los radares al día, y el teléfono callado desde ya
    }

    static void apagar(Context c) {
        anotar(c, false);
        revisar(c);
        DelTelefono.soltar(c);
    }

    /** Hace falta para los avisos de radares o para un recorrido. Arrancarlo, sólo con la app a la vista: Android no deja prender el GPS desde atrás. */
    static void revisar(Context c) {
        Intent i = new Intent(c, Radares.class);
        if (prendido(c) || Navegacion.activa()) c.startForegroundService(i);
        else c.stopService(i);
    }

    private Notification notificacion() {
        PendingIntent abrir = PendingIntent.getActivity(this, 0, new Intent(this, Principal.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent apagar = PendingIntent.getService(this, 1, new Intent(this, Radares.class).setAction(APAGAR), PendingIntent.FLAG_IMMUTABLE);
        boolean r = prendido(this), n = Navegacion.activa();
        return new Notification.Builder(this, CANAL).setSmallIcon(R.drawable.aviso).setContentTitle(r && n ? "Radares e indicaciones" : n ? "Indicaciones en marcha" : "Avisos de radares prendidos")
                .setContentText("Suena por los parlantes").setContentIntent(abrir).setOngoing(true)
                .addAction(new Notification.Action.Builder(null, "Apagar", apagar).build()).build();
    }

    @Override public void onCreate() {
        super.onCreate();
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CANAL, "Radares e indicaciones", NotificationManager.IMPORTANCE_LOW));
        startForeground(1, notificacion());
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            stopSelf();
            return;
        }
        gps = getSystemService(LocationManager.class);
        movido = SystemClock.elapsedRealtime();
        escuchar(false);
    }

    private void preparar() {
        if (gps == null) return;
        if (!prendido(this)) {
            if (voz != null) voz.cerrar();
            voz = null;
            adelante = null;
            return;
        }
        if (voz == null) voz = new Voz(this);
        if (cargados == DelTelefono.cambios) return;
        cargados = DelTelefono.cambios;
        List<Zona> l = todos(this);
        Log.i("Radares", l.size() + " radares cargados");
        avisador.zonas(l);
    }

    @Override public int onStartCommand(Intent i, int f, int id) {
        startForeground(1, notificacion());
        if (i != null && APAGAR.equals(i.getAction())) {
            Navegacion n = Navegacion.actual();
            if (n != null) n.terminar();
            apagar(this);
        }
        preparar();
        if (!prendido(this) && !Navegacion.activa()) stopSelf(); // Android lo revivió y ya no hace falta
        return START_STICKY;
    }

    /** Primero los marcados en el teléfono, después los del mapa. */
    static List<Zona> todos(Context c) {
        List<Zona> l = new ArrayList<>();
        Set<String> no = new HashSet<>();
        DelTelefono.cargar(c, l, no);
        try (InputStream s = c.getAssets().open("radares.json")) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] t = new byte[8192];
            for (int n; (n = s.read(t)) > 0; ) b.write(t, 0, n);
            JSONArray a = new JSONArray(new String(b.toByteArray(), StandardCharsets.UTF_8));
            for (int i = 0; i < a.length(); i++) {
                JSONArray x = a.getJSONArray(i);
                if (!no.contains("osm" + x.getLong(0))) l.add(new Zona("osm" + x.getLong(0), x.getDouble(1), x.getDouble(2), Double.NaN, x.getInt(4), "camara".equals(x.getString(3))));
            }
        } catch (IOException | JSONException e) {
            throw new IllegalStateException("radares.json viene mal en el instalador", e);
        }
        return l;
    }

    private void escuchar(boolean espaciado) {
        lento = espaciado;
        try {
            gps.removeUpdates(this);
            gps.requestLocationUpdates(LocationManager.GPS_PROVIDER, espaciado ? 10000 : 1000, 0, this, Looper.getMainLooper());
        } catch (SecurityException | IllegalArgumentException e) {
            stopSelf(); // sin permiso o sin GPS
        }
    }

    @Override public void onLocationChanged(Location l) {
        if (l.hasAccuracy() && l.getAccuracy() > 60) return;
        long ahora = SystemClock.elapsedRealtime();
        if (l.getSpeed() > 2) movido = ahora;
        if (lento != ahora - movido > PARADA) escuchar(!lento);
        // hay equipos que informan rumbo cero cuando no lo saben
        double rumbo = l.hasBearing() && l.getBearing() != 0 ? l.getBearing() : Double.NaN;
        Navegacion n = Navegacion.actual();
        if (n != null) n.gps(l);
        if (voz == null || !prendido(this)) return; // sólo indicaciones: los radares los avisa el teléfono
        if (ahora - pedidos > 300000) {
            pedidos = ahora;
            DelTelefono.pedir(this);
        }
        preparar();
        String t = avisador.mover(new Punto(l.getLatitude(), l.getLongitude(), l.getSpeed(), rumbo, l.getElapsedRealtimeNanos() / 1000000));
        if (t != null) {
            Log.i("Radares", "aviso: " + t);
            voz.decir(t, pitidos(t));
        }
        double[] o = avisador.objetivo();
        // pasado de velocidad: pip pip pip sin parar, cada vez más seguido, hasta aflojar o dejarlo atrás
        boolean pasado = o != null && o[3] > 0;
        if (pasado != alarma) Log.i("Radares", pasado ? "alarma: pasado de velocidad" : "alarma: fin");
        alarma = pasado;
        voz.alarma(pasado ? (int) Math.max(170, Math.min(340, 160 + o[0] * .36)) : 0);
        adelante = o;
        cuando = ahora;
    }

    /** Uno a 500 metros, dos a 300 y tres a 50. */
    private static int pitidos(String t) {
        Matcher m = Pattern.compile("a (\\d+) metros").matcher(t);
        int d = m.find() ? Integer.parseInt(m.group(1)) : 0;
        return d > 325 ? 1 : d > 100 ? 2 : 3;
    }

    @Override public void onDestroy() {
        adelante = null;
        if (gps != null) gps.removeUpdates(this);
        if (voz != null) voz.cerrar();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent i) { return null; }
    @Override public void onStatusChanged(String p, int s, Bundle b) { }
    @Override public void onProviderEnabled(String p) { }
    @Override public void onProviderDisabled(String p) { }
}
