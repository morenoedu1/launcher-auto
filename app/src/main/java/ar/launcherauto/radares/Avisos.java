package ar.launcherauto.radares;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.hardware.TriggerEvent;
import android.hardware.TriggerEventListener;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;

import org.json.JSONException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import ar.launcherauto.radares.nucleo.Avisador;
import ar.launcherauto.radares.nucleo.Punto;
import ar.launcherauto.radares.nucleo.Servidor;
import ar.launcherauto.radares.nucleo.Zona;

/**
 * Sigue el GPS en segundo plano y avisa por voz.
 * Si el teléfono queda quieto apaga el GPS, y lo vuelve a prender cuando el sensor siente movimiento.
 * Mientras está prendido le pasa los radares al launcher del estéreo, y se calla si avisa él.
 */
public class Avisos extends Service implements LocationListener {
    private static final String APAGAR = "apagar", CANAL = "avisos";
    /** Sin andar a más de VIAJE m/s durante este rato, se considera estacionado. */
    private static final long PARADA = 4 * 60000, TANTEO = 90000;
    private static final double VIAJE = 4;
    /** El launcher pide cada 5 minutos: así puede fallar un pedido sin que suenen los dos. */
    private static final long SILENCIO = 11 * 60000;
    /** Cuándo pidió los radares por última vez, o -1. */
    private static volatile long ultimoPedido = -1;

    private final Handler reloj = new Handler(Looper.getMainLooper());
    private final Avisador avisador = new Avisador();
    private final TriggerEventListener alMoverse = new TriggerEventListener() {
        @Override
        public void onTrigger(TriggerEvent e) {
            seguir(TANTEO);
        }
    };
    private LocationManager gps;
    private SensorManager sensores;
    private PowerManager.WakeLock despierto;
    private Voz voz;
    private Almacen almacen;
    private Estados estados;
    private Pregunta pregunta;
    private Servidor servidor;
    private boolean dijoCallado;
    private int respuestas;
    private long leido = -1, dormirA;
    private boolean siguiendo;

    static SharedPreferences ajustes(Context c) {
        return c.getSharedPreferences("ajustes", MODE_PRIVATE);
    }

    static boolean prendido(Context c) {
        return ajustes(c).getBoolean("avisos", false);
    }

    static void prender(Context c) {
        ajustes(c).edit().putBoolean("avisos", true).apply();
        c.startForegroundService(new Intent(c, Avisos.class));
    }

    static void apagar(Context c) {
        ajustes(c).edit().putBoolean("avisos", false).apply();
        c.stopService(new Intent(c, Avisos.class));
    }

    /** El estéreo pidió los radares hace poco: avisa él. */
    static boolean avisaElEstereo() {
        return ultimoPedido >= 0 && SystemClock.elapsedRealtime() - ultimoPedido <= SILENCIO;
    }

    static boolean seCalla(Context c) {
        return ajustes(c).getBoolean("callarse", true);
    }

    static void callarse(Context c, boolean si) {
        ajustes(c).edit().putBoolean("callarse", si).apply();
    }

    static boolean callado(Context c) {
        return seCalla(c) && avisaElEstereo();
    }

    static void crearCanal(Context c) {
        c.getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CANAL, "Avisos de radares", NotificationManager.IMPORTANCE_LOW));
    }

    static Notification.Builder notificacion(Context c, String titulo, String texto) {
        PendingIntent abrir = PendingIntent.getActivity(c, 0, new Intent(c, Lista.class), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(c, CANAL).setSmallIcon(R.drawable.aviso).setContentTitle(titulo)
                .setContentText(texto).setContentIntent(abrir);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        crearCanal(this);
        startForeground(1, fija("Te aviso por voz"));
        gps = getSystemService(LocationManager.class);
        sensores = getSystemService(SensorManager.class);
        despierto = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "radares:avisos");
        despierto.setReferenceCounted(false);
        almacen = new Almacen(this);
        voz = new Voz(this, () -> callado(this));
        estados = new Estados(this);
        pregunta = new Pregunta(this, voz, estados);
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            stopSelf();
            return;
        }
        servidor = new Servidor(Servidor.PUERTO, () -> almacen.paraElLauncher(estados), () -> {
            ultimoPedido = SystemClock.elapsedRealtime();
            Log.i("Radares", "el estéreo pidió los radares");
            reloj.post(this::revisarSilencio);
        }, () -> {
            ultimoPedido = -1; // Como si nunca hubiera pedido: vuelve a sonar ya.
            Log.i("Radares", "el estéreo pidió que avise el teléfono");
            reloj.post(this::revisarSilencio);
        }, (estado, id) -> {
            boolean bien = estados.delAuto(estado, id);
            Log.i("Radares", "del auto: " + estado + " " + id + (bien ? "" : " (no se guardó)"));
            return bien;
        });
        servidor.abrir();
        seguir(PARADA);
    }

    /** Actualiza la notificación cuando empieza o termina el silencio. */
    private void revisarSilencio() {
        if (siguiendo && callado(this) != dijoCallado) estadoNormal();
    }

    private void estadoNormal() {
        dijoCallado = callado(this);
        estado(dijoCallado ? "En silencio: avisa el estéreo" : "Te aviso por voz");
    }

    @Override
    public int onStartCommand(Intent i, int f, int id) {
        if (i != null && APAGAR.equals(i.getAction())) {
            apagar(this);
            return START_NOT_STICKY;
        }
        if (i != null && Pregunta.SIGUE.equals(i.getAction())) pregunta.contestar(true);
        if (i != null && Pregunta.NO_ESTA.equals(i.getAction())) pregunta.contestar(false);
        return START_STICKY;
    }

    private Notification fija(String texto) {
        PendingIntent p = PendingIntent.getService(this, 1, new Intent(this, Avisos.class).setAction(APAGAR), PendingIntent.FLAG_IMMUTABLE);
        return notificacion(this, "Avisos de radares prendidos", texto).setOngoing(true)
                .addAction(new Notification.Action.Builder(null, "Apagar", p).build()).build();
    }

    private void estado(String texto) {
        getSystemService(NotificationManager.class).notify(1, fija(texto));
    }

    private void seguir(long rato) {
        dormirA = SystemClock.elapsedRealtime() + rato;
        if (siguiendo) return;
        siguiendo = true;
        despierto.acquire();
        escuchar(1000);
        estadoNormal();
        reloj.postDelayed(this::revisar, 15000);
    }

    private void revisar() {
        if (SystemClock.elapsedRealtime() < dormirA) {
            reloj.postDelayed(this::revisar, 15000);
            return;
        }
        siguiendo = false;
        Sensor s = sensores.getDefaultSensor(Sensor.TYPE_SIGNIFICANT_MOTION);
        if (s != null && sensores.requestTriggerSensor(alMoverse, s)) gps.removeUpdates(this);
        else escuchar(20000); // Sin ese sensor, mira cada tanto.
        despierto.release();
        estado("En espera hasta que salgas");
    }

    private void escuchar(long cada) {
        try {
            gps.removeUpdates(this);
            gps.requestLocationUpdates(LocationManager.GPS_PROVIDER, cada, 0, this, Looper.getMainLooper());
        } catch (SecurityException e) {
            stopSelf();
        }
    }

    @Override
    public void onLocationChanged(Location l) {
        if (l.hasAccuracy() && l.getAccuracy() > 60) return;
        if (l.hasSpeed() && l.getSpeed() > VIAJE) seguir(PARADA);
        revisarSilencio();
        leerRadares();
        String texto = avisador.mover(new Punto(l.getLatitude(), l.getLongitude(), l.hasSpeed() ? l.getSpeed() : 0,
                l.hasBearing() ? l.getBearing() : Double.NaN, l.getElapsedRealtimeNanos() / 1000000));
        if (texto != null) {
            Log.i("Radares", "aviso: " + texto);
            voz.decir(texto);
        }
        preguntar(avisador.pasados());
    }

    private void preguntar(List<Zona> pasados) {
        List<String> ids = new ArrayList<>();
        boolean hace = false;
        for (Zona z : pasados) {
            ids.add(z.id);
            hace |= estados.hayQuePreguntar(z.id);
        }
        if (hace) pregunta.hacer(ids, pasados.get(0).camara, pasados.get(0).limite);
    }

    /** Vuelve a leer sólo si marcaste, cambiaste o borraste alguno. */
    private void leerRadares() {
        long cambio = almacen.cambio();
        if (cambio == leido && respuestas == Estados.cambios.get()) return;
        leido = cambio;
        respuestas = Estados.cambios.get();
        List<Radar> todos = new ArrayList<>();
        try {
            todos.addAll(almacen.todos());
        } catch (IOException | JSONException e) {
            Log.e("Radares", "No pude leer los propios", e);
        }
        todos.addAll(DeInternet.todos(this));
        List<Zona> zonas = new ArrayList<>();
        for (Radar r : todos) {
            if (estados.activo(r)) zonas.add(new Zona(r.id, r.lat, r.lon, r.rumbo(), r.limite, r.tipo.equals(Radar.CAMARA)));
        }
        avisador.zonas(zonas);
    }

    @Override
    public void onProviderEnabled(String p) {
        estadoNormal();
    }

    @Override
    public void onProviderDisabled(String p) {
        estado("No puedo avisar: prendé la ubicación del teléfono");
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onStatusChanged(String p, int e, Bundle b) { }

    @Override
    public void onDestroy() {
        if (servidor != null) servidor.cerrar();
        reloj.removeCallbacksAndMessages(null);
        gps.removeUpdates(this);
        Sensor s = sensores.getDefaultSensor(Sensor.TYPE_SIGNIFICANT_MOTION);
        if (s != null) sensores.cancelTriggerSensor(alMoverse, s);
        despierto.release();
        pregunta.cerrar();
        voz.cerrar();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }
}
