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
import android.os.Bundle;
import android.os.Handler;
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

import ar.launcherauto.radares.nucleo.Avisador;
import ar.launcherauto.radares.nucleo.Punto;
import ar.launcherauto.radares.nucleo.Zona;

/** Avisa de los radares por los parlantes, también con otra app adelante. */
public final class Radares extends Service implements LocationListener {
    private static final String CANAL = "radares", APAGAR = "apagar";
    /** Quieto este rato, mira el GPS más espaciado. */
    private static final long PARADA = 5 * 60000;

    private final Avisador avisador = new Avisador();
    private Antena gps;
    private Locutor voz;
    private long movido;
    private boolean lento, alarma;
    private int cargados = -1;
    private long pedidos = -400000; // que el primero salga aunque el equipo recién arranque
    private static double[] adelante;
    private final Handler despues = new Handler(Looper.getMainLooper());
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

    /** En el auto anda siempre, para no soltar el GPS al pasar a otra app. */
    private static boolean hace(Context c) { return prendido(c) || Navegacion.activa() || Antena.enAuto(c); }

    /** Hace falta para los avisos de radares o para un recorrido. Arrancarlo, sólo con la app a la vista: Android no deja prender el GPS desde atrás. */
    static void revisar(Context c) {
        Intent i = new Intent(c, Radares.class);
        if (hace(c)) c.startForegroundService(i);
        else c.stopService(i);
    }

    private Notification notificacion() {
        PendingIntent abrir = PendingIntent.getActivity(this, 0, new Intent(this, Principal.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent apagar = PendingIntent.getService(this, 1, new Intent(this, Radares.class).setAction(APAGAR), PendingIntent.FLAG_IMMUTABLE);
        boolean r = prendido(this), n = Navegacion.activa();
        Notification.Builder b = new Notification.Builder(this, CANAL).setSmallIcon(R.drawable.aviso).setContentTitle(r && n ? "Radares e indicaciones" : n ? "Indicaciones en marcha" : r ? "Avisos de radares prendidos" : "GPS prendido")
                .setContentText(r || n ? "Suena por los parlantes" : "Para tener la ubicación siempre lista").setContentIntent(abrir).setOngoing(true);
        if (r || n) b.addAction(new Notification.Action.Builder(null, "Apagar", apagar).build());
        return b.build();
    }

    @Override public void onCreate() {
        super.onCreate();
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CANAL, "Radares e indicaciones", NotificationManager.IMPORTANCE_LOW));
        startForeground(1, notificacion());
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            stopSelf();
            return;
        }
        gps = Antena.de(this);
        movido = SystemClock.elapsedRealtime();
        escuchar(false);
    }

    private void preparar() {
        if (gps == null) return;
        if (!prendido(this)) {
            callar();
            adelante = null;
            return;
        }
        if (voz == null) {
            voz = Locutor.de(this);
            voz.radaresPrendidos();
        }
        if (cargados == DelTelefono.cambios) return;
        cargados = DelTelefono.cambios;
        avisador.habla(voz.habla());
        List<Zona> l = todos(this);
        Log.i("Radares", l.size() + " radares cargados");
        avisador.zonas(l);
    }

    @Override public int onStartCommand(Intent i, int f, int id) {
        startForeground(1, notificacion());
        if (i != null && Pregunta.CONTESTA.equals(i.getAction())) Pregunta.contestar(this, i.getStringArrayListExtra("ids"), i.getBooleanExtra("sigue", true));
        if (i != null && APAGAR.equals(i.getAction())) {
            Navegacion n = Navegacion.actual();
            if (n != null) n.terminar();
            apagar(this);
        }
        preparar();
        if (!hace(this)) stopSelf(); // Android lo revivió y ya no hace falta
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
        Set<String> sacados = Respuestas.sacados(c);
        l.removeIf(z -> sacados.contains(z.id));
        return l;
    }

    private void escuchar(boolean espaciado) {
        lento = espaciado;
        gps.escuchar(this, espaciado ? 10000 : 1000);
    }

    @Override public void onLocationChanged(Location l) {
        if (l.hasAccuracy() && l.getAccuracy() > 60) return;
        boolean firme = Antena.delGps(l) || l.hasSpeed() && l.hasAccuracy() && l.getAccuracy() <= 40;
        Recorridos.de(this).mover(l);
        long ahora = SystemClock.elapsedRealtime();
        if (l.getSpeed() > 2) movido = ahora;
        if (!Antena.enAuto(this) && lento != ahora - movido > PARADA) escuchar(!lento);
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
        if (!firme) return; // con una ubicación aproximada no se sabe a qué velocidad ni por dónde: avisaría mal
        long ms = l.getElapsedRealtimeNanos() / 1000000;
        double lat = l.getLatitude(), lon = l.getLongitude();
        if (!Double.isNaN(rumbo)) { // desde que el GPS la midió, el auto ya avanzó
            double[] q = Punto.correr(lat, lon, rumbo, l.getSpeed() * Math.max(0, Math.min(2000, ahora - ms)) / 1000);
            lat = q[0];
            lon = q[1];
        }
        avisador.adelanto(Locutor.adelanto(this));
        String t = avisador.mover(new Punto(lat, lon, l.getSpeed(), rumbo, ms));
        if (t != null) {
            Log.i("Radares", "aviso: " + t);
            despues.removeCallbacksAndMessages(null);
            despues.postDelayed(() -> { if (voz != null) voz.radar(t); }, (long) (avisador.espera() * 1000));
        }
        double paso = avisador.paso();
        if (paso >= 0) {
            Log.i("Radares", "paso por el radar");
            despues.removeCallbacksAndMessages(null);
            despues.postDelayed(() -> { if (voz != null) voz.pasando(); }, (long) (paso * 1000));
        }
        List<Zona> pasados = avisador.pasados();
        if (!pasados.isEmpty() && Respuestas.hayQuePreguntar(this, pasados)) {
            List<String> ids = new ArrayList<>();
            for (Zona z : pasados) ids.add(z.id);
            Pregunta.hacer(this, ids, pasados.get(0).camara, pasados.get(0).limite);
        }
        double[] o = avisador.objetivo();
        // pasado de velocidad: la campanita repetida, cada vez más seguido, hasta aflojar o dejarlo atrás
        boolean pasado = o != null && o[3] > 0;
        if (pasado != alarma) Log.i("Radares", pasado ? "alarma: pasado de velocidad" : "alarma: fin");
        alarma = pasado;
        voz.alarma(pasado ? (int) Math.max(420, Math.min(950, 400 + o[0] * 1.1)) : 0);
        adelante = o;
        cuando = ahora;
    }

    @Override public void onDestroy() {
        adelante = null;
        if (gps != null) gps.dejar(this);
        callar();
        super.onDestroy();
    }

    private void callar() {
        despues.removeCallbacksAndMessages(null);
        if (voz == null) return;
        voz.alarma(0);
        voz.callar(Locutor.RADAR);
        voz = null;
    }

    @Override public IBinder onBind(Intent i) { return null; }
    @Override public void onStatusChanged(String p, int s, Bundle b) { }
    @Override public void onProviderEnabled(String p) { }
    @Override public void onProviderDisabled(String p) { }
}
