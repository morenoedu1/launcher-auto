package ar.launcherauto.radares;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import ar.launcherauto.radares.nucleo.Punto;

/** La ventanita que abre el widget: anota dónde estabas al tocar y pregunta qué es, la velocidad y dónde estaba. */
public class Agregar extends Activity implements LocationListener {
    static final String ID = "id";
    private static final int[] VELOCIDADES = {40, 60, 80, 90, 100, 110, 120, 130};
    private static final int[] DISTANCIAS = {50, 100, 150, 200, 300, 500};
    private static final long ESPERA = 45000;
    private static final float PRECISION_MAXIMA = 60;

    private final Handler reloj = new Handler(Looper.getMainLooper());
    private final List<Punto> puntos = new ArrayList<>();
    private LocationManager gps;
    private Almacen almacen;
    private Radar radar;
    private boolean editando, esperando;
    /** Ya contestó todo y va a tocar justo cuando pase al lado. */
    private boolean porPasar;
    /** Del punto donde tocó al radar: negativo es para atrás. */
    private int metros;
    private long toque;
    private TextView estado;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        gps = getSystemService(LocationManager.class);
        almacen = new Almacen(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        empezar();
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (esperando) return; // Todavía falta guardar el anterior.
        if (porPasar) { // Tocar otra vez el widget vale como "estoy pasando ahora".
            pasando();
            return;
        }
        setIntent(i);
        empezar();
    }

    private void empezar() {
        toque = SystemClock.elapsedRealtime();
        reloj.removeCallbacksAndMessages(null);
        gps.removeUpdates(this);
        puntos.clear();
        metros = 0;
        String id = getIntent().getStringExtra(ID);
        editando = id != null;
        if (editando) {
            try {
                radar = almacen.buscar(id);
            } catch (IOException | JSONException e) {
                radar = null;
            }
            if (radar == null) {
                cerrar("No encontré ese radar");
                return;
            }
        } else {
            radar = new Radar();
            radar.id = UUID.randomUUID().toString();
            if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
            } else if (!escuchar()) {
                return;
            }
        }
        preguntarSentido();
    }

    @Override
    public void onRequestPermissionsResult(int codigo, String[] permisos, int[] r) {
        if (r.length == 0) return;
        if (r[0] == PackageManager.PERMISSION_GRANTED) {
            escuchar();
        } else {
            cerrar("Sin permiso de ubicación precisa no puedo marcar radares");
        }
    }

    private boolean escuchar() {
        if (!gps.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            cerrar("Prendé la ubicación del teléfono y probá de nuevo");
            return false;
        }
        try {
            Location ultima = gps.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            if (ultima != null) anotar(ultima);
            gps.requestLocationUpdates(LocationManager.GPS_PROVIDER, 500, 0, this, Looper.getMainLooper());
        } catch (SecurityException e) {
            cerrar("Falta el permiso de ubicación");
            return false;
        }
        return true;
    }

    private void anotar(Location l) {
        if (l.hasAccuracy() && l.getAccuracy() > PRECISION_MAXIMA) return;
        puntos.add(new Punto(l.getLatitude(), l.getLongitude(), l.hasSpeed() ? l.getSpeed() : 0,
                l.hasBearing() ? l.getBearing() : Double.NaN, l.getElapsedRealtimeNanos() / 1000000));
    }

    @Override
    public void onLocationChanged(Location l) {
        anotar(l);
        mostrarEstado();
        if (esperando) guardar();
    }

    // En Android viejo estos avisos no tienen versión por defecto y la app se cerraría.
    @Override
    public void onProviderEnabled(String p) { }

    @Override
    public void onProviderDisabled(String p) { }

    @Override
    @SuppressWarnings("deprecation")
    public void onStatusChanged(String p, int e, Bundle b) { }

    private void preguntarSentido() {
        LinearLayout c = pantalla("¿Qué es y para qué lado?");
        fila(c, 72, Vistas.boton(this, "↑  Radar, para donde " + (editando ? "iba" : "voy"), 20, true, () -> eligio(Radar.IDA)));
        fila(c, 72, Vistas.boton(this, "↓  Radar, sentido contrario", 20, false, () -> eligio(Radar.VUELTA)));
        fila(c, 72, Vistas.boton(this, "↕  Radar, los dos lados", 20, false, () -> eligio(Radar.AMBOS)));
        fila(c, 72, Vistas.boton(this, "Cámara", 20, false, () -> {
            radar.tipo = Radar.CAMARA;
            radar.sentido = Radar.AMBOS;
            radar.limite = 0;
            preguntarLugar();
        }));
        TextView cancelar = Vistas.boton(this, "Cancelar", 16, false, this::finish);
        if (editando) fila(c, 56, cancelar);
        else fila(c, 56, cancelar, Vistas.boton(this, "Completar después", 16, false, this::guardar));
    }

    private void eligio(String sentido) {
        radar.tipo = Radar.RADAR;
        radar.sentido = sentido;
        LinearLayout c = pantalla("¿Velocidad máxima?");
        for (int i = 0; i < VELOCIDADES.length; i += 2) {
            fila(c, 72, velocidad(VELOCIDADES[i]), velocidad(VELOCIDADES[i + 1]));
        }
        fila(c, 56, Vistas.boton(this, "Volver", 16, false, this::preguntarSentido),
                Vistas.boton(this, "No sé", 16, false, () -> conVelocidad(0)));
    }

    private TextView velocidad(int v) {
        return Vistas.boton(this, String.valueOf(v), 28, false, () -> conVelocidad(v));
    }

    private void conVelocidad(int v) {
        radar.limite = v;
        preguntarLugar();
    }

    private void preguntarLugar() {
        if (editando) { // El lugar ya guardado se corre desde la lista.
            guardar();
            return;
        }
        LinearLayout c = pantalla("¿Dónde está el radar?");
        fila(c, 72, Vistas.boton(this, "Justo donde toqué", 20, true, this::guardar));
        fila(c, 72, Vistas.boton(this, "Antes: ya lo pasé", 20, false, () -> preguntarMetros(-1)));
        fila(c, 72, Vistas.boton(this, "Después: todavía no llegué", 20, false, () -> preguntarMetros(1)));
        fila(c, 56, Vistas.boton(this, "Volver", 16, false, this::preguntarSentido));
    }

    /** lado: -1 si el radar quedó atrás del punto donde tocó, 1 si está más adelante. */
    private void preguntarMetros(int lado) {
        LinearLayout c = pantalla(lado < 0 ? "¿Cuántos metros antes?" : "¿Cuántos metros después?");
        for (int i = 0; i < DISTANCIAS.length; i += 2) {
            fila(c, 72, metros(lado, DISTANCIAS[i]), metros(lado, DISTANCIAS[i + 1]));
        }
        if (lado > 0) {
            fila(c, 64, Vistas.boton(this, "No sé: toco cuando pase", 18, false, this::esperarPaso));
        }
        fila(c, 56, Vistas.boton(this, "Volver", 16, false, this::preguntarLugar));
    }

    private TextView metros(int lado, int m) {
        return Vistas.boton(this, m + " m", 26, false, () -> {
            metros = lado * m;
            guardar();
        });
    }

    private void esperarPaso() {
        porPasar = true;
        LinearLayout c = pantalla("Tocá justo cuando pases");
        fila(c, 220, Vistas.boton(this, "¡AHORA!", 44, true, this::pasando));
        fila(c, 56, Vistas.boton(this, "Cancelar", 16, false, this::finish));
    }

    private void pasando() {
        porPasar = false;
        toque = SystemClock.elapsedRealtime();
        guardar();
    }

    /** Guarda ya si hay posición; si no, espera a que el GPS la dé. */
    private void guardar() {
        boolean faltaRumbo = false, sinCorrer = false;
        if (!editando) {
            Punto p = Punto.enElToque(puntos, toque);
            if (p == null) {
                if (!esperando) {
                    esperando = true;
                    LinearLayout c = pantalla("Esperando al GPS…");
                    fila(c, 56, Vistas.boton(this, "Cancelar", 16, false, this::finish));
                    reloj.postDelayed(() -> cerrar("El GPS tardó demasiado y no se guardó. Probá de nuevo."), ESPERA);
                }
                return;
            }
            radar.lat = p.lat;
            radar.lon = p.lon;
            radar.rumboMarcado = p.rumbo;
            if (metros != 0) {
                if (Double.isNaN(p.rumbo)) {
                    sinCorrer = true;
                } else {
                    double[] l = Punto.correr(p.lat, p.lon, p.rumbo, metros);
                    radar.lat = l[0];
                    radar.lon = l[1];
                }
            }
            radar.creado = System.currentTimeMillis();
        }
        if (Double.isNaN(radar.rumboMarcado) && !radar.sentido.equals(Radar.AMBOS)) {
            radar.sentido = Radar.AMBOS;
            faltaRumbo = true;
        }
        try {
            almacen.guardar(radar);
            // Recién marcado cuenta como confirmado.
            if (!editando) new Estados(this).confirmar(Collections.singletonList(radar.id));
        } catch (IOException | JSONException e) {
            cerrar("No se pudo guardar: " + e.getMessage());
            return;
        }
        cerrar(sinCorrer ? "Guardado donde tocaste: estabas parado y no sé para qué lado correrlo"
                : faltaRumbo ? "Guardado para los dos lados: estabas parado y no sé para dónde ibas"
                : "Guardado: " + radar.titulo());
    }

    private void cerrar(String mensaje) {
        Toast.makeText(getApplicationContext(), mensaje, Toast.LENGTH_LONG).show();
        finish();
    }

    @Override
    protected void onDestroy() {
        reloj.removeCallbacksAndMessages(null);
        gps.removeUpdates(this);
        super.onDestroy();
    }

    private LinearLayout pantalla(String titulo) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        int m = Vistas.dp(this, 16);
        c.setPadding(m, m, m, m);
        c.addView(Vistas.texto(this, titulo, 24, Vistas.BLANCO));
        estado = Vistas.texto(this, "", 15, Vistas.SUAVE);
        c.addView(estado);
        mostrarEstado();
        ScrollView s = new ScrollView(this);
        s.addView(c);
        setContentView(s);
        return c;
    }

    private void mostrarEstado() {
        if (estado == null) return;
        if (editando) estado.setText("Cambiando un radar guardado");
        else if (porPasar) estado.setText("Ya está todo elegido, falta el lugar");
        else estado.setText(lugarAnotado());
    }

    private String lugarAnotado() {
        Punto p = Punto.enElToque(puntos, toque);
        if (p == null) return "Buscando GPS… podés ir eligiendo";
        Estados estados = new Estados(this);
        for (Radar r : DeInternet.cercanos(this, p.lat, p.lon, 5)) {
            if (!estados.activo(r)) continue;
            double d = Punto.distancia(p.lat, p.lon, r.lat, r.lon);
            if (d < 500) return "Lugar anotado ✓  Ojo: ya hay uno cargado a " + Math.round(d / 10) * 10 + " m";
        }
        return "Lugar anotado ✓";
    }

    private void fila(LinearLayout c, int alto, TextView... botones) {
        LinearLayout f = new LinearLayout(this);
        LinearLayout.LayoutParams lf = new LinearLayout.LayoutParams(-1, -2);
        lf.topMargin = Vistas.dp(this, 10);
        for (int i = 0; i < botones.length; i++) {
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -1, 1);
            if (i > 0) l.leftMargin = Vistas.dp(this, 10);
            botones[i].setMinHeight(Vistas.dp(this, alto));
            f.addView(botones[i], l);
        }
        c.addView(f, lf);
    }
}
