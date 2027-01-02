package ar.launcherauto;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.location.LocationListener;
import android.net.ConnectivityManager;
import android.net.Uri;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.view.Gravity;
import java.util.LinkedHashMap;
import java.util.Map;
import java.io.IOException;
import ar.launcherauto.motor.Estilo;
import android.speech.RecognizerIntent;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import java.util.Calendar;
import ar.launcherauto.motor.Viajes;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.Arrays;
import ar.launcherauto.motor.Estacion;
import ar.launcherauto.motor.Navegador;
import java.util.Locale;
import java.util.concurrent.Executors;

import ar.launcherauto.motor.Guia;
import ar.launcherauto.motor.Iconos;
import ar.launcherauto.motor.Mapa;
import ar.launcherauto.motor.Motor;
import ar.launcherauto.motor.Paquete;
import ar.launcherauto.motor.Buscador;
import ar.launcherauto.motor.Ruta;
import ar.launcherauto.motor.Superficie;
import ar.launcherauto.radares.nucleo.Zona;
import ar.launcherauto.motor.Sol;

public final class Principal extends Activity implements LocationListener {
    private static final String[] AUTOS = {"El mío (308)", "Celeste", "Blanco", "Gris plata", "Negro", "Rojo", "Verde", "Naranja"};
    private static final int[] AUTO = {0xFF17335F, 0xFF4F9BD9, 0xFFDFE4E8, 0xFF8D979F, 0xFF23272C, 0xFFB3231F, 0xFF1F6B4A, 0xFFD9661F};
    private static final String[] TONOS = {"Miel", "Azul", "Turquesa", "Verde", "Rojo", "Violeta", "Rosa", "Plata"};
    private static final int[] TONO = {0xFFF5A623, 0xFF4DA3FF, 0xFF2EC9C0, 0xFF57CF6B, 0xFFFF6257, 0xFFA98BFF, 0xFFFF7FB8, 0xFFC3CCD4};
    private static final String[] CUEROS = {"Negro", "Bordó", "Marrón", "Azul noche", "Gris", "Suela", "Verde inglés", "Crema"};
    private static final int[] CUERO = {0xFF24262A, 0xFF4A1620, 0xFF3D2A20, 0xFF18243C, 0xFF4A4E55, 0xFF8A5230, 0xFF17352B, 0xFFCFC3AE};
    private static final String[] METALES = {"Grafito", "Plata", "Negro", "Champán", "Bronce", "Azul acero", "Aluminio natural"};
    private static final int[] METAL = {0xFF565C64, 0xFFB9BEC5, 0xFF2A2D32, 0xFFB5A68C, 0xFF7A5C42, 0xFF46586E, 0xFFA9AFB6};
    private static final String[] MAPAS = {"Automático: claro de día, oscuro de noche", "Siempre claro", "Siempre oscuro"};
    private static final String[] ZOOMS = {"Más cerca", "Normal", "Más lejos", "Mucho más lejos"};
    private static final double[] ZOOM = {.72, 1, 1.35, 1.8};
    /** Apps que se ponen solas la primera vez, si están instaladas. */
    private static final String[] DE_FABRICA = {null, "com.google.android.youtube", "com.spotify.music", "com.google.android.apps.maps", null, null};
    private static final int VERDE = 0xFF8BE0AB, AMBAR = 0xFFFFCA7B;

    private SharedPreferences datos;
    private Antena gps;
    private Mapa mapa;
    private Guia guia;
    private Motor motor;
    private Pantalla pantalla;
    private Musica musica;
    private ArchivoMapa archivo;
    private Actualizador actualizador;
    private Actualizador.Version nueva;
    private Temperatura temperatura;
    private List<Estilo> estilos = new ArrayList<>();
    private Navegacion navegacion;
    private int senales = -1;
    private boolean pedidas;
    private int segundos;
    private boolean pidiendo;
    private final Handler reloj = new Handler(Looper.getMainLooper());
    private final Runnable cadaSegundo = new Runnable() {
        @Override public void run() {
            actualizarEstado();
            reloj.postDelayed(this, 1000);
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams a = getWindow().getAttributes();
            a.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(a);
        }
        datos = getSharedPreferences("launcher", MODE_PRIVATE);
        gps = Antena.de(this);
        actualizador = new Actualizador(this);
        archivo = new ArchivoMapa(this);
        if (Pintor.tecno == null) Pintor.cargar(getAssets());
        try {
            estilos = Estilo.leer(getAssets().open("estilos/tabla.txt"));
        } catch (IOException | RuntimeException e) {
            Log.w("Estilo", e);
        }
        try {
            Paquete p = new Paquete(archivo.abrir());
            navegacion = Navegacion.de(this, p);
            mapa = new Mapa(p.fino(), Executors.newSingleThreadExecutor());
        } catch (Exception e) {
            Log.w("Mapa", e);
            new AlertDialog.Builder(this).setTitle("Falta el mapa").setMessage("Hay que bajar la versión completa una vez. Pesa unos 124 MB.").setCancelable(false)
                    .setNegativeButton("Cerrar", (d, w) -> finish()).setPositiveButton("Bajar", (d, w) -> buscarNueva(true, true)).show();
            return;
        }
        guia = new Guia(mapa);
        // hasta que el GPS se ubique, mostramos el último lugar (la primera vez, Venado Tuerto)
        guia.ubicar(Double.parseDouble(datos.getString("lat", "-33.7456")), Double.parseDouble(datos.getString("lon", "-61.9688")));
        motor = new Motor(mapa, guia);
        pantalla = new Pantalla(this, motor, guia, this::tocado);
        musica = new Musica(this);
        temperatura = new Temperatura(this, datos);
        aplicarAjustes();
        setContentView(pantalla);
        cargarBotones();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        actualizador.terminar();
        if (temperatura != null) temperatura.terminar();
    }

    @Override protected void onResume() {
        super.onResume();
        if (pantalla == null) return;
        pantallaCompleta();
        cargarBotones(); // por si se instaló o sacó alguna app
        if (refrescarApps != null) refrescarApps.run();
        pantalla.andar(true);
        Pregunta.enPantalla(this);
        reloj.post(cadaSegundo);
        musica.escuchar(true);
        if (permiso()) Radares.revisar(this);
        segundos = 0;
        escucharGps();
        // una mirada por día, sin molestar
        if (System.currentTimeMillis() - datos.getLong("buscada", 0) > 20 * 3600000L) reloj.postDelayed(() -> { if (motor.internet) buscarNueva(false, false); }, 8000);
    }

    @Override protected void onPause() {
        super.onPause();
        if (pantalla == null) return;
        pantalla.andar(false);
        Pregunta.enPantalla(null);
        reloj.removeCallbacks(cadaSegundo);
        musica.escuchar(false);
        gps.dejar(this);
        guardarLugar();
    }

    @Override public void onWindowFocusChanged(boolean f) { if (f) pantallaCompleta(); }

    @SuppressWarnings("deprecation")
    private void pantallaCompleta() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    // ---- GPS ----
    private boolean permiso() { return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED; }

    private void escucharGps() {
        if (!permiso()) {
            if (!pidiendo) {
                pidiendo = true;
                requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
            }
            return;
        }
        if (gps.existe()) gps.escuchar(this, 0);
        else Toast.makeText(this, "Este equipo no tiene GPS", Toast.LENGTH_LONG).show();
    }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
        if (!permiso()) return;
        escucharGps();
        Radares.revisar(this);
    }

    @Override public void onLocationChanged(Location l) {
        if (guia.simula) return;
        if (!Antena.delGps(l) && (!l.hasSpeed() || !l.hasAccuracy() || l.getAccuracy() > 25)) {
            guia.aproximar(l.getLatitude(), l.getLongitude(), l.hasAccuracy() ? l.getAccuracy() : 100);
            return;
        }
        if (l.hasAccuracy() && l.getAccuracy() > 60) return;
        guia.gps(l.getLatitude(), l.getLongitude(), l.hasSpeed() ? l.getSpeed() * 3.6 : -1, l.hasBearing() ? l.getBearing() : -1, l.getElapsedRealtimeNanos() / 1e9);
    }

    @Override public void onStatusChanged(String p, int s, Bundle b) { }
    @Override public void onProviderEnabled(String p) { }
    @Override public void onProviderDisabled(String p) { }

    private void guardarLugar() {
        if (guia.simula) return;
        datos.edit().putString("lat", String.valueOf(guia.y / Mapa.UNI - 90)).putString("lon", String.valueOf(guia.x / Mapa.UNI - 180)).apply();
    }

    private void actualizarEstado() {
        musica.leer(motor, pantalla.pintor);
        motor.radares = Radares.prendido(this);
        int modo = indice("dianoche", 3, 0);
        motor.esNoche = Sol.deNoche(guia.y / Mapa.UNI - 90, guia.x / Mapa.UNI - 180, System.currentTimeMillis());
        boolean noche = modo == 2 || modo == 0 && motor.esNoche;
        if (noche != motor.deNoche) {
            motor.deNoche = noche;
            aplicarAjustes();
        }
Locale ar = new Locale("es", "AR");
        String d = new SimpleDateFormat("EEEE", ar).format(new Date());
        motor.dia = d.substring(0, 1).toUpperCase(ar) + d.substring(1);
        motor.fecha = new SimpleDateFormat("d 'de' MMM", ar).format(new Date()).replace(".", "");
        motor.temperatura = temperatura.actual();
        motor.radarCerca = Radares.elQueViene();
        if (senales != DelTelefono.cambios) {
            senales = DelTelefono.cambios;
            new Thread(() -> {
                List<double[]> s = new ArrayList<>();
                for (Zona z : Radares.todos(this)) s.add(new double[]{(z.lon + 180) * Mapa.UNI, (z.lat + 90) * Mapa.UNI, z.limite, z.camara ? 1 : 0});
                motor.senales = s;
            }).start();
        }
        if (!pedidas) {
            pedidas = true;
            navegacion.estaciones(l -> motor.estaciones = l);
        }
        preguntarSiSigue();
        motor.volumen = Locutor.volumen(this);
        motor.nav = navegacion.nav;
        if (navegacion.simulando && navegacion.nav != null) {
            double[] s = guia.simulado();
            navegacion.mover(s[0], s[1], s[2], Double.NaN);
        } else if (simulandoCamino && navegacion.nav == null) {
            simulandoCamino = false;
            guia.terminarSimulacion();
        }
        // cada pedido contestado deja callado al teléfono 11 minutos: sólo si acá se va a avisar
        if (segundos++ % 300 == 2 && Radares.prendido(this)) DelTelefono.pedir(this);
        motor.hora = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date());
        boolean hay = gps.hay();
        motor.estado = guia.simula ? "Simulación" : !permiso() ? "Falta permiso de GPS" : !gps.habilitado() ? "GPS apagado" : hay ? "GPS listo" : gps.masOMenos() ? "Ubicación aproximada" : gps.satelites > 0 ? "Buscando GPS: " + gps.satelites + " sat." : "Buscando GPS…";
        motor.colorEstado = hay && !guia.simula ? VERDE : AMBAR;
        ConnectivityManager m = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkCapabilities n = m.getNetworkCapabilities(m.getActiveNetwork());
        motor.internet = n != null && n.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }

    // ---- botones ----
    private void cargarBotones() {
        PackageManager pm = getPackageManager();
        SharedPreferences.Editor e = datos.edit();
        for (int i = 0; i < 6; i++) {
            String s = datos.getString("boton" + i, null);
            if (s == null && DE_FABRICA[i] != null) {
                Intent in = pm.getLaunchIntentForPackage(DE_FABRICA[i]);
                if (in != null && in.getComponent() != null) e.putString("boton" + i, s = in.getComponent().flattenToString());
            }
            Drawable icono = null;
            String nombre = null;
            if ("todas".equals(s) || s == null && i == 4) {
                icono = getDrawable(R.drawable.todas);
                nombre = "Todas";
            } else if (s != null) {
                try {
                    ComponentName c = ComponentName.unflattenFromString(s);
                    icono = pm.getActivityIcon(c);
                    nombre = pm.getActivityInfo(c, 0).loadLabel(pm).toString();
                } catch (Exception x) {
                    icono = null; // la app ya no está
                }
            }
            int propio = datos.getInt("icono" + i, -1);
            motor.contorno[i] = !datos.getBoolean("contorno", true) || nombre == null ? -1 : propio >= 0 ? propio
                    : "Todas".equals(nombre) ? Iconos.TODAS : Iconos.para(s.substring(0, s.indexOf('/')), nombre);
            pantalla.pintor.iconos[i] = icono;
            motor.nombres[i] = nombre;
        }
        e.apply();
        pantalla.rehacerFondo();
    }

    private void tocado(int i, boolean largo) {
        if (i == Motor.AJUSTES) { ajustes(); return; }
        if (i == Motor.RADARES) { cambiarRadares(); return; }
        if (i == Motor.DESTINO) {
            if (largo) escucharDestino();
            else destino();
            return;
        }
        if (i == Motor.SILENCIO) { silencio(); return; }
        if (i == Motor.VER) {
            if (largo) destino();
            else motor.mirar();
            return;
        }
        if (i > Motor.AJUSTES) {
            if (i != Motor.CANCION) musica.tecla(i == Motor.ANTERIOR ? KeyEvent.KEYCODE_MEDIA_PREVIOUS : i == Motor.PAUSA ? KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE : KeyEvent.KEYCODE_MEDIA_NEXT);
            else if (musica.permiso() || musica.haySpotify()) musica.abrir();
            else pedirMusica();
            reloj.postDelayed(this::actualizarEstado, 350);
            return;
        }
        String s = datos.getString("boton" + i, i == 4 ? "todas" : null);
        if (largo || motor.nombres[i] == null) elegirApp(i);
        else if ("todas".equals(s)) verTodas();
        else abrir(ComponentName.unflattenFromString(s));
    }

    private void abrir(ComponentName c) {
        try {
            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(c).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
        } catch (Exception e) {
            Toast.makeText(this, "No se pudo abrir la app", Toast.LENGTH_SHORT).show();
        }
    }

    private List<ResolveInfo> apps() {
        PackageManager pm = getPackageManager();
        List<ResolveInfo> l = new ArrayList<>();
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0))
            if (!r.activityInfo.packageName.equals(getPackageName())) l.add(r);
        Collections.sort(l, new ResolveInfo.DisplayNameComparator(pm));
        return l;
    }

    private static ComponentName componente(ResolveInfo r) { return new ComponentName(r.activityInfo.packageName, r.activityInfo.name); }

    private void mostrar(AlertDialog.Builder b) {
        AlertDialog d = b.create();
        d.setOnDismissListener(x -> pantallaCompleta());
        d.show();
    }

    private void verTodas() {
        List<ResolveInfo> l = apps();
        ListaApps a = new ListaApps(this, l, false);
        AlertDialog d = new AlertDialog.Builder(this).setTitle("Todas las apps (dejá apretada una para más opciones)").setAdapter(a, (x, w) -> abrir(componente(l.get(w)))).create();
        d.getListView().setOnItemLongClickListener((p, v, i, id) -> {
            opciones(l.get(i));
            return true;
        });
        refrescarApps = () -> {
            l.clear();
            l.addAll(apps());
            a.notifyDataSetChanged();
        };
        d.setOnDismissListener(x -> {
            refrescarApps = null;
            pantallaCompleta();
        });
        d.show();
    }

    /** Mientras la lista está abierta, la pone al día: al volver de desinstalar, por ejemplo. */
    private Runnable refrescarApps;

    private void opciones(ResolveInfo r) {
        PackageManager pm = getPackageManager();
        String paquete = r.activityInfo.packageName, nombre = r.loadLabel(pm).toString();
        Uri u = Uri.parse("package:" + paquete);
        boolean fija = (r.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
        Map<String, Runnable> o = new LinkedHashMap<>();
        o.put("Abrir", () -> abrir(componente(r)));
        if (!fija) o.put("Desinstalar", () -> ir(new Intent(Intent.ACTION_DELETE, u)));
        o.put(fija ? "Desactivar, cerrar o borrar datos" : "Cerrar del todo, permisos y espacio", () -> ir(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, u)));
        o.put("Poner en un botón", () -> queBoton(i -> {
            datos.edit().putString("boton" + i, componente(r).flattenToString()).remove("icono" + i).apply();
            cargarBotones();
            Toast.makeText(this, nombre + " quedó en el botón", Toast.LENGTH_SHORT).show();
        }));
        List<Runnable> que = new ArrayList<>(o.values());
        mostrar(new AlertDialog.Builder(this).setTitle(fija ? nombre + " (viene con el equipo, no se desinstala)" : nombre).setItems(o.keySet().toArray(new String[0]), (d, w) -> que.get(w).run()));
    }

    private void ir(Intent i) {
        try {
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, "Este equipo no muestra esa pantalla", Toast.LENGTH_LONG).show();
        }
    }

    private void elegirApp(int i) {
        List<ResolveInfo> l = apps();
        mostrar(new AlertDialog.Builder(this).setTitle("Elegí la app para este botón").setAdapter(new ListaApps(this, l, true), (d, w) -> {
            datos.edit().putString("boton" + i, w == 0 ? "todas" : componente(l.get(w - 1)).flattenToString()).remove("icono" + i).apply();
            cargarBotones();
        }));
    }

    private void cambiarRadares() {
        if (Radares.prendido(this)) {
            Radares.apagar(this);
            Toast.makeText(this, "Avisos de radares apagados", Toast.LENGTH_SHORT).show();
        } else if (!permiso()) {
            Toast.makeText(this, "Para avisar de los radares hace falta el permiso de ubicación", Toast.LENGTH_LONG).show();
            pidiendo = false;
            escucharGps();
        } else {
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 2);
            Radares.prender(this);
            Toast.makeText(this, "Avisos de radares prendidos", Toast.LENGTH_SHORT).show();
        }
        motor.radares = Radares.prendido(this);
    }

    // ---- a dónde vamos ----
    private boolean simulandoCamino;

    private void destino() {
        if (navegacion.nav == null) { pedirDestino(); return; }
        JSONObject o = simulandoCamino ? null : sigue();
        List<String> q = new ArrayList<>(Arrays.asList("Terminar el recorrido", "Volumen de las indicaciones", "Elegir otro destino", "Guardar donde estoy ahora"));
        if (!simulandoCamino) q.add("Estaciones de servicio en el camino");
        if (o != null) q.add("Seguir directo a " + o.optString("nombre"));
        mostrar(new AlertDialog.Builder(this).setTitle("Vas a " + navegacion.nav.ruta.destino + (o != null ? ", y después a " + o.optString("nombre") : "")).setItems(q.toArray(new String[0]), (d, w) -> {
            if (w == 0) terminarCamino();
            else if (w == 1) volumen();
            else if (w == 2) pedirDestino();
            else if (w == 4) estacionesPorDelante();
            else if (w == 5) seguirViaje();
            else new Destinos(this, navegacion, datos, guia.x, guia.y, null).guardarAca();
        }));
    }

    private void pedirDestino() {
        if (motor.aviso != null) return;
        Destinos l = new Destinos(this, navegacion, datos, guia.x, guia.y, this::calcular);
        l.dictar = this::escucharDestino;
        l.mostrar().setOnDismissListener(x -> pantallaCompleta());
    }

    private static final int DICTADO = 7;

    /** Abre el micrófono de Google (o el que tenga el equipo). */
    private void escucharDestino() {
        if (motor.aviso != null) return;
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-AR").putExtra(RecognizerIntent.EXTRA_PROMPT, "¿A dónde vamos?").putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5);
        try {
            startActivityForResult(i, DICTADO);
        } catch (RuntimeException e) { // ActivityNotFoundException o sin permiso
            Log.w("Destino", e);
            mostrar(new AlertDialog.Builder(this).setTitle("Este equipo no tiene dictado").setMessage("Hace falta la aplicación de Google. Instalala o actualizala desde Play Store, y probá de nuevo.").setPositiveButton("Listo", null));
        }
    }

    @Override protected void onActivityResult(int que, int como, Intent i) {
        super.onActivityResult(que, como, i);
        if (que != DICTADO) return;
        pantallaCompleta();
        List<String> l = i == null ? null : i.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (como != RESULT_OK || l == null || l.isEmpty()) {
            if (como != RESULT_CANCELED) Toast.makeText(this, motor.internet ? "No te entendí. Probá de nuevo." : "El dictado necesita internet", Toast.LENGTH_LONG).show();
            return;
        }
        if (navegacion.nav != null) terminarCamino();
        Destinos d = new Destinos(this, navegacion, datos, guia.x, guia.y, this::calcular);
        d.dictar = this::escucharDestino;
        d.porVoz(l, x -> calcular(x, true));
    }

    private void calcular(Buscador.Lugar l) { calcular(l, false); }

    /** Si se pidió por voz, arranca solo a los ocho segundos: se puede cancelar. */
    private void calcular(Buscador.Lugar l, boolean solo) {
        if (Math.hypot((l.x - guia.x) * guia.kx(), (l.y - guia.y) * Guia.KY) < 40) {
            Toast.makeText(this, "Ya estás ahí: " + l.nombre, Toast.LENGTH_LONG).show();
            return;
        }
        motor.aviso = "Buscando el camino…";
        double x = guia.x, y = guia.y, rumbo = guia.vel > 5 ? guia.rumbo : Double.NaN;
        navegacion.calcular(x, y, rumbo, l.x, l.y, l.nombre, false, r -> {
            if (r == null || r.detalle == null || r.detalle.metros(r.detalle.tierra) < 600) { proponer(r, l, solo, false, ""); return; }
            motor.aviso = "Buscando por asfalto…";
            navegacion.calcular(x, y, rumbo, l.x, l.y, l.nombre, true, o -> {
                if (o == null || o.detalle == null || o.detalle.dudas() > r.detalle.dudas() / 2) proponer(r, l, solo, false, "\nNo encontré otro camino que evite la tierra.");
                else preguntarTierra(r, o, l, solo);
            });
        });
    }

    private void preguntarTierra(Ruta r, Ruta asfalto, Buscador.Lugar l, boolean solo) {
        motor.aviso = null;
        if (isFinishing()) return;
        navegacion.preguntarTierra();
        double queda = asfalto.detalle.dudas();
        AlertDialog a = new AlertDialog.Builder(this).setTitle("¿Evitar caminos de tierra?").setMessage("Por tierra: " + medida(r) + " Son " + Superficie.km(r.detalle.metros(r.detalle.tierra)) + " de tierra.\n\nEvitándola: " + medida(asfalto)
                + (queda > 0 ? " Quedan " + Superficie.km(queda) + " de tierra o sin datos." : " Todo por asfalto."))
                .setPositiveButton("Evitar tierra", (d, w) -> proponer(asfalto, l, solo, true, "")).setNegativeButton("Ir por tierra", (d, w) -> proponer(r, l, solo, true, "")).setNeutralButton("Cancelar", null).create();
        contarAtras(a, solo ? 10 : 0, "Evitar tierra", () -> proponer(asfalto, l, true, true, ""));
    }

    /** Muestra el diálogo y, con segundos, elige solo la primera opción cuando se acaban. */
    private void contarAtras(AlertDialog a, int segundos, String texto, Runnable elegir) {
        int[] faltan = {segundos};
        Runnable cuenta = new Runnable() {
            @Override public void run() {
                if (faltan[0] == 0) {
                    a.dismiss();
                    elegir.run();
                    return;
                }
                a.getButton(AlertDialog.BUTTON_POSITIVE).setText(texto + " (" + faltan[0]-- + ")");
                reloj.postDelayed(this, 1000);
            }
        };
        a.setOnDismissListener(d -> {
            reloj.removeCallbacks(cuenta);
            pantallaCompleta();
        });
        a.show();
        if (segundos > 0) cuenta.run();
    }

    private static String medida(Ruta r) {
        int m = (int) Math.round(r.tiempo() / 60);
        return (r.largo() < 1000 ? Math.round(r.largo() / 10) * 10 + " metros" : String.format(Locale.GERMANY, r.largo() < 20000 ? "%.1f km" : "%.0f km", r.largo() / 1000)) + ", unos " + (m >= 60 ? m / 60 + " h " + m % 60 + " min" : Math.max(1, m) + " minutos") + ".";
    }

    /** sabe: ya se le habló de la tierra. */
    private void proponer(Ruta r, Buscador.Lugar l, boolean solo, boolean sabe, String nota) {
        motor.aviso = null;
        if (isFinishing()) return;
        if (r == null) {
            mostrar(new AlertDialog.Builder(this).setTitle("No encontré un camino").setMessage("Probá con un punto cercano, como una esquina o la entrada de la ciudad.").setPositiveButton("Listo", null));
            return;
        }
        int q = enElCamino(r);
        navegacion.contar(r.detalle, q > 0, sabe);
        AlertDialog a = new AlertDialog.Builder(this).setTitle(l.nombre).setMessage(medida(r) + (r.detalle == null ? "" : "\n\n" + r.detalle.texto()) + nota + (q == 0 ? "\nRadares: no figura ninguno." : "\nRadares o cámaras: " + q + ".")
                + "\n\nEl mapa no sabe de cortes ni de tránsito: mandan los carteles.")
                .setPositiveButton("Empezar", (d, w) -> salir(r, l)).setNeutralButton("Simular", (d, w) -> empezar(r, l, true)).setNegativeButton("Cancelar", null).create();
        contarAtras(a, solo ? 8 : 0, "Empezar", () -> salir(r, l));
    }

    // ---- estaciones de servicio ----
    /** Antes de arrancar: con más de diez kilómetros de ruta nacional, ofrece parar a cargar. Si no se contesta, arranca. */
    private void salir(Ruta r, Buscador.Lugar l) {
        if (r.nacional() < 10000) { empezar(r, l, false); return; }
        navegacion.enCamino(r, 0, e -> {
            if (isFinishing()) return;
            if (e.isEmpty()) {
                Toast.makeText(this, "No figura ninguna estación de servicio en el camino", Toast.LENGTH_LONG).show();
                empezar(r, l, false);
                return;
            }
            navegacion.preguntarEstacion();
            AlertDialog a = new AlertDialog.Builder(this).setTitle("¿Buscar una estación de servicio en el camino?")
                    .setMessage((e.size() == 1 ? "Hay una: " : "Hay " + e.size() + ". La primera es ") + e.get(0).e.nombre + ", a " + Motor.distancia(e.get(0).s) + ".")
                    .setPositiveButton("No, seguir", (d, w) -> empezar(r, l, false)).setNegativeButton("Sí, ver cuáles", (d, w) -> elegirEstacion(e, 0, l, r.sinTierra, () -> empezar(r, l, false)))
                    .setOnCancelListener(d -> empezar(r, l, false)).create();
            contarAtras(a, 12, "No, seguir", () -> empezar(r, l, false));
        });
    }

    /** despues: adónde se sigue al salir de la estación. no: qué hacer si no elige ninguna. */
    private void elegirEstacion(List<Estacion.EnCamino> e, double desde, Buscador.Lugar despues, boolean sinTierra, Runnable no) {
        List<CharSequence> o = new ArrayList<>();
        for (Estacion.EnCamino q : e) {
            String t = q.e.nombre;
            SpannableString s = new SpannableString(t + "\na " + Motor.distancia(q.s - desde));
            s.setSpan(new RelativeSizeSpan(.75f), t.length(), s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            o.add(s);
        }
        mostrar(new AlertDialog.Builder(this).setTitle("¿En cuál paramos?").setItems(o.toArray(new CharSequence[0]), (d, w) -> parar(e.get(w).e, despues, sinTierra, no))
                .setNegativeButton("Seguir sin parar", (d, w) -> no.run()).setOnCancelListener(d -> no.run()));
    }

    private void parar(Estacion e, Buscador.Lugar despues, boolean sinTierra, Runnable no) {
        motor.aviso = "Buscando el camino…";
        navegacion.calcular(guia.x, guia.y, guia.vel > 5 ? guia.rumbo : Double.NaN, e.x, e.y, e.nombre, sinTierra, r -> {
            motor.aviso = null;
            if (isFinishing()) return;
            if (r == null) {
                Toast.makeText(this, "No encontré cómo llegar a esa estación", Toast.LENGTH_LONG).show();
                no.run();
                return;
            }
            Buscador.Lugar l = new Buscador.Lugar();
            l.tipo = "parada";
            l.nombre = e.nombre;
            l.x = e.x;
            l.y = e.y;
            new Destinos(this, navegacion, datos, guia.x, guia.y, null).anotarReciente(despues);
            empezar(r, l, false);
            // queda guardado: al cargar se apaga el auto
            try {
                datos.edit().putString("sigue", new JSONObject().put("nombre", despues.nombre).put("x", despues.x).put("y", despues.y).put("sinTierra", sinTierra).put("cuando", System.currentTimeMillis()).toString()).apply();
            } catch (JSONException x) {
                Log.w("Destino", x);
            }
            Log.i("Destino", "parada en " + (e.x / Mapa.UNI - 180) + " " + (e.y / Mapa.UNI - 90) + ", después " + despues.nombre);
            Toast.makeText(this, "Primero a " + e.nombre + ". Después seguimos a " + despues.nombre + ".", Toast.LENGTH_LONG).show();
        });
    }

    /** El destino que quedó para después de cargar, o null. */
    private JSONObject sigue() {
        try {
            JSONObject o = new JSONObject(datos.getString("sigue", "{}"));
            return o.has("x") && System.currentTimeMillis() - o.getLong("cuando") < 12 * 3600000L ? o : null;
        } catch (JSONException e) {
            return null;
        }
    }

    private static Buscador.Lugar lugar(JSONObject o) {
        Buscador.Lugar l = new Buscador.Lugar();
        l.nombre = o.optString("nombre");
        l.x = o.optDouble("x");
        l.y = o.optDouble("y");
        return l;
    }

    private boolean preguntado;

    /** Al llegar a la estación, o al volver a prender el auto. */
    private void preguntarSiSigue() {
        if (preguntado || motor.aviso != null || navegacion.nav != null && !navegacion.nav.llego || !guia.hayPosicion) return;
        JSONObject o = sigue();
        if (o == null) return;
        preguntado = true;
        mostrar(new AlertDialog.Builder(this).setTitle("¿Seguimos a " + o.optString("nombre") + "?").setMessage("Cuando termines de cargar, tocá Seguir.").setCancelable(false)
                .setPositiveButton("Seguir", (d, w) -> seguirViaje()).setNegativeButton("Terminar el viaje", (d, w) -> datos.edit().remove("sigue").apply()));
    }

    private void seguirViaje() {
        JSONObject o = sigue();
        if (o == null) return;
        Buscador.Lugar l = lugar(o);
        motor.aviso = "Buscando el camino…";
        navegacion.calcular(guia.x, guia.y, guia.vel > 5 ? guia.rumbo : Double.NaN, l.x, l.y, l.nombre, o.optBoolean("sinTierra"), r -> {
            motor.aviso = null;
            if (isFinishing()) return;
            if (r != null) empezar(r, l, false);
            else {
                preguntado = false;
                Toast.makeText(this, "No encontré el camino. Probá de nuevo en un rato.", Toast.LENGTH_LONG).show();
            }
        });
    }

    private void estacionesPorDelante() {
        Navegador n = navegacion.nav;
        if (n == null) return;
        JSONObject o = sigue();
        Buscador.Lugar l = o != null ? lugar(o) : navegacion.destino();
        double s = n.s;
        navegacion.enCamino(n.ruta, s, e -> {
            if (isFinishing()) return;
            if (e.isEmpty()) Toast.makeText(this, "No figura ninguna estación de servicio por delante en el camino", Toast.LENGTH_LONG).show();
            else elegirEstacion(e, s, l, n.ruta.sinTierra, () -> { });
        });
    }

    // ---- recorridos ----
    private void recorridos() {
        Recorridos g = Recorridos.de(this);
        Viajes.Viaje ahora = g.actual();
        List<Viajes.Viaje> l = g.todos();
        List<Viajes.Viaje> sin = new ArrayList<>();
        for (int i = l.size() - 1; i >= Math.max(0, l.size() - 200); i--) if (l.get(i).de.isEmpty() || l.get(i).a.isEmpty()) sin.add(l.get(i));
        if (sin.isEmpty()) { mostrarRecorridos(ahora, l); return; }
        for (Viajes.Viaje v : sin) {
            v.de = Destinos.cercaDe(datos, v.lat0, v.lon0);
            v.a = Destinos.cercaDe(datos, v.lat1, v.lon1);
        }
        navegacion.nombrar(sin, () -> {
            if (g.todos().size() == l.size()) g.escribir(l);
            if (!isFinishing()) mostrarRecorridos(ahora, l);
        });
    }

    private void mostrarRecorridos(Viajes.Viaje ahora, List<Viajes.Viaje> l) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        long hoy = c.getTimeInMillis();
        c.set(Calendar.DAY_OF_MONTH, 1);
        long mes = c.getTimeInMillis();
        double kh = 0, km = 0, kt = 0;
        List<Viajes.Viaje> todos = new ArrayList<>(l);
        if (ahora != null) todos.add(ahora);
        for (Viajes.Viaje v : todos) {
            kt += v.metros;
            if (v.ini >= mes) km += v.metros;
            if (v.ini >= hoy) kh += v.metros;
        }
        SimpleDateFormat f = new SimpleDateFormat("EEE d 'de' MMM, HH:mm", new Locale("es", "AR"));
        List<CharSequence> o = new ArrayList<>();
        o.add("Hoy " + Motor.distancia(kh) + "  ·  este mes " + Motor.distancia(km) + "  ·  total " + Motor.distancia(kt));
        for (int i = todos.size() - 1; i >= Math.max(0, todos.size() - 200); i--) {
            Viajes.Viaje v = todos.get(i);
            long m = Math.round((v.fin - v.ini) / 60000.);
            String t = v == ahora ? "Viaje de ahora" : v.de.equals(v.a) ? "Vuelta por " + v.de : v.de + " → " + v.a;
            SpannableString s = new SpannableString(t + "\n" + f.format(new Date(v.ini)) + "  ·  " + Motor.distancia(v.metros) + "  ·  " + (m >= 60 ? m / 60 + " h " + m % 60 + " min" : Math.max(1, m) + " min")
                    + "  ·  promedio " + Math.round(v.andando > 0 ? v.metros / v.andando * 3.6 : 0) + ", máxima " + Math.round(v.max) + " km/h");
            s.setSpan(new RelativeSizeSpan(.75f), t.length(), s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            o.add(s);
        }
        if (todos.isEmpty()) o.add("Todavía no hay ninguno. Se anotan solos cuando el auto se mueve con señal de GPS.");
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle("Recorridos").setItems(o.toArray(new CharSequence[0]), null).setPositiveButton("Listo", null);
        if (!l.isEmpty()) b.setNeutralButton("Borrar todos", (d, w) -> mostrar(new AlertDialog.Builder(this).setTitle("¿Borrar los " + l.size() + " recorridos?").setMessage("No se pueden recuperar.").setNegativeButton("No", null)
                .setPositiveButton("Borrar", (x, y) -> Recorridos.de(this).borrar())));
        mostrar(b);
    }

    private void empezar(Ruta r, Buscador.Lugar l, boolean simulado) {
        if (guia.simula) guia.terminarSimulacion();
        simulandoCamino = simulado;
        if (simulado) {
            guardarLugar();
            guia.simularRuta(r);
        } else {
            if (!l.tipo.equals("parada")) new Destinos(this, navegacion, datos, guia.x, guia.y, null).anotarReciente(l);
            if (!permiso()) escucharGps();
        }
        if (!simulado) datos.edit().remove("sigue").apply();
        preguntado = false;
        navegacion.empezar(r, l.x, l.y, simulado);
        motor.nav = navegacion.nav;
    }

    private void terminarCamino() {
        if (!simulandoCamino) datos.edit().remove("sigue").apply();
        navegacion.terminar();
        motor.nav = null;
        if (simulandoCamino) guia.terminarSimulacion();
        simulandoCamino = false;
    }

    /** Radares a menos de 35 metros del camino, contando como uno los que están juntos. */
    private int enElCamino(Ruta r) {
        List<Zona> si = new ArrayList<>();
        for (Zona z : Radares.todos(this)) {
            double x = (z.lon + 180) * Mapa.UNI, y = (z.lat + 90) * Mapa.UNI;
            boolean junto = false;
            for (Zona o : si) if (ar.launcherauto.radares.nucleo.Punto.distancia(o.lat, o.lon, z.lat, z.lon) < 150) { junto = true; break; }
            if (!junto && r.cerca(x, y, 35)) si.add(z);
        }
        return si.size();
    }

    private void silencio() {
        int v = Locutor.volumen(this);
        datos.edit().putInt("volumen", v == 0 ? datos.getInt("volumenAntes", 2) : 0).putInt("volumenAntes", v == 0 ? 2 : v).apply();
        motor.volumen = Locutor.volumen(this);
        if (motor.volumen == 0) navegacion.callar();
        Toast.makeText(this, motor.volumen == 0 ? "Indicaciones en silencio" : "Indicaciones con sonido", Toast.LENGTH_SHORT).show();
    }

    private void volumen() {
        mostrar(new AlertDialog.Builder(this).setTitle("Volumen de las indicaciones").setSingleChoiceItems(new String[]{"En silencio", "Bajo", "Medio", "Alto"}, Locutor.volumen(this), (d, w) -> {
            datos.edit().putInt("volumen", w).putInt("volumenAntes", w == 0 ? 2 : w).apply();
            motor.volumen = w;
            navegacion.probarVoz();
        }).setPositiveButton("Listo", null));
    }

    /** Como launcher del estéreo, "atrás" no lo cierra. */
    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() { if (musica == null || !musica.conPermiso) super.onBackPressed(); }

    // ---- ajustes ----
    private void ajustes() {
        Estilo e = estilo();
        Map<String, Runnable> o = new LinkedHashMap<>();
        o.put("Estilo: " + (e == null ? "Aluminio" : e.nombre), this::elegirEstilo);
        if (e != null) {
            o.put("Color de fondo: " + e.nombreColor, () -> elegirFondo(e));
            o.put("Color de los detalles", () -> {
                String[] n = new String[TONOS.length + 1];
                int[] c = new int[n.length];
                n[0] = "El que trae el estilo";
                c[0] = motor.estilo().detalle;
                System.arraycopy(TONOS, 0, n, 1, TONOS.length);
                System.arraycopy(TONO, 0, c, 1, TONOS.length);
                elegir("det_" + e.id, "Color de los detalles", n, c, 0);
            });
        } else {
            o.put("Detalles y separadores", () -> elegir("tono", "Detalles y separadores", TONOS, TONO, 0));
            o.put("Costuras", () -> elegir("costura", "Costuras", TONOS, TONO, 0));
            o.put("Cuero", () -> elegir("cuero", "Cuero", CUEROS, CUERO, 0));
            o.put("Aluminio", () -> elegir("metal", "Aluminio", METALES, METAL, 6));
        }
        o.put("Color del auto", () -> elegir("auto", "Color del auto", AUTOS, AUTO, 0));
        // los estilos oscuros se ven igual de día y de noche
        if (e == null || !e.noche.isEmpty()) o.put("Mapa de día y de noche", () -> elegir("dianoche", "Mapa de día y de noche", MAPAS, null, 0));
        o.put("Distancia del mapa", () -> elegir("zoom", "Distancia del mapa", ZOOMS, null, 1));
        o.put("Edificios en relieve: " + (motor.relieve ? "sí" : "no"), () -> {
            datos.edit().putBoolean("relieve", !motor.relieve).apply();
            aplicarAjustes();
        });
        o.put("Cambiar un botón", () -> queBoton(this::elegirApp));
        o.put("Íconos de contorno: " + (datos.getBoolean("contorno", true) ? "sí" : "no"), () -> {
            datos.edit().putBoolean("contorno", !datos.getBoolean("contorno", true)).apply();
            cargarBotones();
        });
        o.put("Elegir el ícono de un botón", () -> queBoton(this::elegirIcono));
        o.put("Conectar la música", this::pedirMusica);
        o.put(guia.simula ? "Terminar la simulación" : "Simular un paseo", this::simular);
        o.put(nueva != null ? "Actualizar a la versión " + nueva.nombre : "Buscar actualización (tenés la " + Actualizador.actual(this) + ")", () -> buscarNueva(true, false));
        o.put("Recorridos", this::recorridos);
        o.put("GPS y satélites", this::verGps);
        o.put("Temperatura de afuera", () -> {
            mostrar(new AlertDialog.Builder(this).setTitle("Temperatura de afuera").setMessage((temperatura.actual() == null ? "El launcher todavía no la recibió. Suele llegar cuando cambia, con el auto en marcha. Si no aparece, mandale a Claude una foto de esto:\n\n"
                    : "Afuera hay " + temperatura.actual() + " grados.\n\n") + temperatura.detalle()).setPositiveButton("Listo", null));
        });
        o.put("Volumen de las indicaciones", this::volumen);
        o.put("Radares del teléfono", () -> {
            boolean avisa = Radares.prendido(this);
            if (avisa) DelTelefono.pedir(this); // también lo deja callado
            int k = DelTelefono.cargar(this, new ArrayList<>(), new java.util.HashSet<>());
            long hace = (System.currentTimeMillis() - datos.getLong("telefonoCuando", 0)) / 60000;
            mostrar(new AlertDialog.Builder(this).setTitle("Radares del teléfono").setMessage((k < 0 ? "Todavía no llegaron. El estéreo tiene que usar el internet de tu teléfono, y la app Radares tiene que estar actualizada y con los avisos prendidos."
                    : (k == 1 ? "Hay 1 radar marcado por vos." : "Hay " + k + " radares marcados por vos.") + " Se actualizaron hace " + (hace < 60 ? hace + " minutos." : hace / 60 + " horas."))
                    + (avisa ? "" : "\n\nLos avisos del launcher están apagados, así que ahora no se los pido al teléfono: así sigue avisando él.")).setPositiveButton("Listo", null));
        });
        o.put("Avisos de radares: " + (Locutor.radaresHablados(this) ? "con voz" : "sólo campanita"), () -> {
            String[] fuerzas = {"Normal", "Fuerte", "Muy fuerte"};
            mostrar(new AlertDialog.Builder(this).setTitle("Avisos de radares").setItems(new String[]{"Avisar: " + (Locutor.radaresHablados(this) ? "con voz" : "sólo campanita"),
                    "La música, mientras habla: " + (Locutor.pausaMusica(this) ? "se pausa" : "baja"), "Volumen de la voz: " + fuerzas[Locutor.fuerza(this)].toLowerCase(Locale.ROOT),
                    "Preguntar si siguen ahí: " + (Respuestas.pregunta(this) ? "sí, con internet" : "no"), "Radares que sacaste: " + Respuestas.sacados(this).size()}, (y, w) -> {
                if (w == 0) opcionRadares("Avisar", new String[]{"Con voz", "Sólo campanita"}, Locutor.radaresHablados(this) ? 0 : 1, q -> datos.edit().putBoolean("radaresHablados", q == 0).apply());
                else if (w == 1) opcionRadares("La música, mientras habla", new String[]{"Se pausa y sigue sola", "Sólo baja"}, Locutor.pausaMusica(this) ? 0 : 1, q -> datos.edit().putBoolean("radaresPausan", q == 0).apply());
                else if (w == 3) mostrar(new AlertDialog.Builder(this).setTitle("Al pasar un radar").setSingleChoiceItems(new String[]{"Preguntar si sigue ahí", "No preguntar"}, Respuestas.pregunta(this) ? 0 : 1, (x, q) -> datos.edit().putBoolean("preguntarRadares", q == 0).apply()).setPositiveButton("Listo", null));
                else if (w == 4) {
                    int k = Respuestas.sacados(this).size();
                    AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle("Radares que sacaste").setMessage(k == 0 ? "Ninguno. Cuando contestes que un radar ya no está, deja de avisar." : "Hay " + k + " que ya no avisan, porque contestaste que no estaban.").setPositiveButton("Listo", null);
                    if (k > 0) b.setNeutralButton("Volver a activarlos", (x, q) -> Respuestas.olvidar(this, Respuestas.sacados(this)));
                    mostrar(b);
                } else opcionRadares("Volumen de la voz", fuerzas, Locutor.fuerza(this), q -> datos.edit().putInt("radaresFuerza", q).apply());
            }));
        });
        int[] metros = {0, 15, 30, 45, 60};
        o.put("Adelantar los avisos: " + (Locutor.adelanto(this) == 0 ? "no" : Locutor.adelanto(this) + " metros"), () -> {
            int cual = 0;
            for (int i = 0; i < metros.length; i++) if (metros[i] == Locutor.adelanto(this)) cual = i;
            mostrar(new AlertDialog.Builder(this).setTitle("Adelantar todos los avisos").setSingleChoiceItems(new String[]{"No adelantar", "15 metros", "30 metros", "45 metros", "60 metros"}, cual, (d, w) -> datos.edit().putInt("adelanto", metros[w]).apply()).setPositiveButton("Listo", null));
        });
        o.put("Acerca de", () -> {
            mostrar(new AlertDialog.Builder(this).setTitle("Acerca de").setMessage("Calles, edificios, lugares y radares: © colaboradores de OpenStreetMap, con licencia ODbL (openstreetmap.org/copyright).\n\nEl mapa está guardado en el equipo y no usa internet. Los radares pueden estar incompletos o desactualizados.\n\nVoz: Piper, es_AR daniela, sobre grabaciones de OpenSLR 61, con licencia CC BY-SA 4.0. Letras: Oxanium, DM Sans, Crimson Text y DejaVu, con licencias libres.\n\nFluidez: " + Math.round(pantalla.porSegundo) + " cuadros por segundo.").setPositiveButton("Listo", null));
        });
        List<Runnable> que = new ArrayList<>(o.values());
        mostrar(new AlertDialog.Builder(this).setTitle("Ajustes").setItems(o.keySet().toArray(new String[0]), (d, w) -> que.get(w).run()));
    }

    /** Se actualiza sola mientras está abierta. */
    private void verGps() {
        AlertDialog a = new AlertDialog.Builder(this).setTitle("GPS").setMessage(gps.detalle()).setPositiveButton("Listo", null).create();
        Runnable r = new Runnable() {
            @Override public void run() {
                a.setMessage(gps.detalle());
                reloj.postDelayed(this, 1000);
            }
        };
        a.setOnDismissListener(d -> {
            reloj.removeCallbacks(r);
            pantallaCompleta();
        });
        a.show();
        reloj.postDelayed(r, 1000);
    }

    /** Al elegir suena un aviso de muestra. */
    private void opcionRadares(String titulo, String[] o, int actual, Boton r) {
        mostrar(new AlertDialog.Builder(this).setTitle(titulo).setSingleChoiceItems(o, actual, (x, q) -> {
            r.usar(q);
            Locutor.de(this).radar("Radar a 300 metros. Máxima 60. Bajá la velocidad.");
        }).setPositiveButton("Listo", null));
    }

    // ---- estilos ----
    private Estilo buscar(String id, String color) {
        Estilo primero = null;
        for (Estilo e : estilos) {
            if (!e.id.equals(id)) continue;
            if (e.color.equals(color)) return e;
            if (primero == null) primero = e;
        }
        return primero;
    }

    /** El elegido, o null para el aluminio. */
    private Estilo estilo() {
        String id = datos.getString("estilo", "");
        return buscar(id, datos.getString("color_" + id, ""));
    }

    private void elegirEstilo() {
        List<Estilo> l = new ArrayList<>();
        l.add(null);
        for (Estilo e : estilos) if (l.stream().noneMatch(x -> x != null && x.id.equals(e.id))) l.add(buscar(e.id, datos.getString("color_" + e.id, "")));
        Estilo a = estilo();
        muestras("Elegí un estilo", l, false, a, e -> datos.edit().putString("estilo", e == null ? "" : e.id).apply());
    }

    private void elegirFondo(Estilo a) {
        List<Estilo> l = new ArrayList<>();
        for (Estilo e : estilos) if (e.id.equals(a.id) && !e.oculto) l.add(e);
        muestras("Color de fondo: " + a.nombre, l, true, a, e -> datos.edit().putString("color_" + e.id, e.color).apply());
    }

    private interface Elegido { void es(Estilo e); }

    /** Miniaturas de a tres. Al tocar una se aplica y se cierra. */
    private void muestras(String titulo, List<Estilo> l, boolean porColor, Estilo actual, Elegido r) {
        float d = getResources().getDisplayMetrics().density;
        GridView g = new GridView(this);
        g.setNumColumns(3);
        g.setHorizontalSpacing((int) (10 * d));
        g.setVerticalSpacing((int) (12 * d));
        g.setPadding((int) (16 * d), (int) (12 * d), (int) (16 * d), (int) (12 * d));
        g.setClipToPadding(false);
        g.setAdapter(new ArrayAdapter<Estilo>(this, 0, l) {
            @Override public View getView(int i, View v, ViewGroup p) {
                Estilo e = l.get(i);
                LinearLayout c = v instanceof LinearLayout ? (LinearLayout) v : new LinearLayout(Principal.this);
                if (c.getChildCount() == 0) {
                    c.setOrientation(LinearLayout.VERTICAL);
                    ImageView f = new ImageView(Principal.this);
                    f.setAdjustViewBounds(true);
                    f.setPadding((int) (3 * d), (int) (3 * d), (int) (3 * d), (int) (3 * d));
                    c.addView(f, new LinearLayout.LayoutParams(-1, -2));
                    TextView t = new TextView(Principal.this);
                    t.setTextSize(16);
                    t.setTextColor(0xFFFFF7E6);
                    t.setGravity(Gravity.CENTER);
                    t.setPadding(0, (int) (4 * d), 0, 0);
                    c.addView(t, new LinearLayout.LayoutParams(-1, -2));
                }
                ImageView f = (ImageView) c.getChildAt(0);
                f.setImageBitmap(Pintor.abrir("muestra-" + (e == null ? "aluminio" : e.id + "-" + e.color)));
                f.setBackgroundColor(e == actual ? 0xFFFFB02E : 0x33FFFFFF);
                ((TextView) c.getChildAt(1)).setText(e == null ? "Aluminio" : porColor ? e.nombreColor : e.nombre);
                return c;
            }
        });
        AlertDialog a = new AlertDialog.Builder(this).setTitle(titulo).setView(g).setNegativeButton("Cerrar", null).create();
        g.setOnItemClickListener((p, v, i, id) -> {
            r.es(l.get(i));
            aplicarAjustes();
            actualizarEstado();
            a.dismiss();
        });
        a.setOnDismissListener(x -> pantallaCompleta());
        a.show();
        a.getWindow().setLayout((int) (getResources().getDisplayMetrics().widthPixels * .92), WindowManager.LayoutParams.MATCH_PARENT);
    }

    private interface Boton { void usar(int i); }

    private void queBoton(Boton b) {
        String[] n = {"Izquierda, arriba", "Izquierda, medio", "Izquierda, abajo", "Derecha, arriba", "Derecha, medio", "Derecha, abajo"};
        for (int i = 0; i < 6; i++) if (motor.nombres[i] != null) n[i] += ": " + motor.nombres[i];
        mostrar(new AlertDialog.Builder(this).setTitle("¿Qué botón?").setItems(n, (d, i) -> b.usar(i)));
    }

    private void elegirIcono(int i) {
        String[] n = new String[Iconos.NOMBRES.length + 1];
        n[0] = "Automático, según la app";
        System.arraycopy(Iconos.NOMBRES, 0, n, 1, Iconos.NOMBRES.length);
        ArrayAdapter<String> l = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, n) {
            @Override public View getView(int k, View v, ViewGroup p) {
                TextView t = (TextView) super.getView(k, v, p);
                float d = getResources().getDisplayMetrics().density;
                Drawable c = k == 0 ? null : new Contorno(k - 1);
                if (c != null) c.setBounds(0, 0, (int) (40 * d), (int) (40 * d));
                t.setCompoundDrawables(c, null, null, null);
                t.setCompoundDrawablePadding((int) (18 * d));
                t.setMinHeight((int) (60 * d));
                return t;
            }
        };
        mostrar(new AlertDialog.Builder(this).setTitle("Elegí el ícono").setAdapter(l, (d, k) -> {
            datos.edit().putInt("icono" + i, k - 1).putBoolean("contorno", true).apply();
            cargarBotones();
        }));
    }

    private int indice(String clave, int largo, int defecto) {
        int i = datos.getInt(clave, defecto);
        return i >= 0 && i < largo ? i : defecto;
    }

    private void aplicarAjustes() {
        motor.auto = AUTO[indice("auto", AUTO.length, 0)];
        motor.foto = indice("auto", AUTO.length, 0) == 0;
        Estilo e = estilo();
        motor.vestir(e, e == null || e.noche.isEmpty() ? null : buscar(e.id, e.noche));
        int t = e == null ? 0 : indice("det_" + e.id, TONO.length + 1, 0);
        motor.detalle = e == null ? TONO[indice("tono", TONO.length, 0)] : t > 0 ? TONO[t - 1] : motor.estilo().detalle;
        motor.costura = TONO[indice("costura", TONO.length, 0)];
        motor.cuero = CUERO[indice("cuero", CUERO.length, 0)];
        motor.metal = METAL[indice("metal", METAL.length, 6)];
        motor.lejania = ZOOM[indice("zoom", ZOOM.length, 1)];
        motor.relieve = datos.getBoolean("relieve", true);
        pantalla.rehacerFondo();
    }

    /** Lista para elegir uno, con una muestra del color. El cambio se ve al instante detrás. */
    private void elegir(String clave, String titulo, String[] nombres, int[] colores, int defecto) {
        ArrayAdapter<String> l = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_single_choice, nombres) {
            @Override public View getView(int i, View v, ViewGroup p) {
                TextView t = (TextView) super.getView(i, v, p);
                if (colores != null) {
                    float d = getResources().getDisplayMetrics().density;
                    GradientDrawable g = new GradientDrawable();
                    g.setShape(GradientDrawable.OVAL);
                    g.setColor(colores[i]);
                    g.setStroke((int) (2 * d), 0x88FFFFFF);
                    g.setBounds(0, 0, (int) (32 * d), (int) (32 * d));
                    t.setCompoundDrawables(g, null, null, null);
                    t.setCompoundDrawablePadding((int) (16 * d));
                }
                return t;
            }
        };
        mostrar(new AlertDialog.Builder(this).setTitle(titulo).setSingleChoiceItems(l, indice(clave, nombres.length, defecto), (d, w) -> {
            datos.edit().putInt(clave, w).apply();
            aplicarAjustes();
            actualizarEstado();
        }).setPositiveButton("Listo", null));
    }

    private void pedirMusica() {
        if (musica.permiso()) {
            Toast.makeText(this, "La música ya está conectada. Poné una canción y aparece sola.", Toast.LENGTH_LONG).show();
            return;
        }
        if (!musica.conPermiso) {
            mostrar(new AlertDialog.Builder(this).setTitle("Conectar la música")
                    .setMessage("Esta es la versión para el teléfono: muestra la canción de Spotify, sin la tapa del disco. La versión del auto muestra también la tapa.\n\nEn Spotify, tocá tu foto de perfil, Configuración y privacidad, Reproducción, buscá \"Estado de transmisión del dispositivo\" y activalo. Después cambiá de canción.")
                    .setNegativeButton("Listo", null).setPositiveButton("Abrir Spotify", (d, w) -> musica.abrir()));
            return;
        }
        mostrar(new AlertDialog.Builder(this).setTitle("Conectar la música")
                .setMessage("Para mostrar la canción y la tapa del disco, Android pide el permiso de acceso a notificaciones. El launcher sólo lo usa para la música.\n\nEn la pantalla que sigue, buscá \"Launcher del auto\" y activalo.\n\nSi Android dice que es un ajuste restringido: Ajustes del teléfono, Apps, Launcher del auto, los tres puntitos de arriba, \"Permitir ajustes restringidos\", y probá de nuevo.")
                .setNegativeButton("Ahora no", null)
                .setPositiveButton("Ir al permiso", (d, w) -> {
                    try {
                        startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
                    } catch (Exception e) {
                        Toast.makeText(this, "Este equipo no muestra esa pantalla", Toast.LENGTH_LONG).show();
                    }
                }));
    }

    /** A la vista, cuenta lo que encontró; si no, sólo deja el punto rojo en Ajustes. Completa: con el mapa incluido. */
    private void buscarNueva(boolean aLaVista, boolean completa) {
        if (aLaVista) Toast.makeText(this, "Buscando una versión nueva…", Toast.LENGTH_SHORT).show();
        actualizador.buscar(completa ? null : archivo.version(), (v, error) -> {
            if (error == null) datos.edit().putLong("buscada", System.currentTimeMillis()).apply();
            nueva = v;
            if (motor != null) motor.hayNueva = v != null;
            if (!aLaVista) return;
            AlertDialog.Builder b = new AlertDialog.Builder(this);
            if (error != null) b.setTitle("No se pudo buscar").setMessage(error).setPositiveButton("Listo", null);
            else if (v == null) b.setTitle("Estás al día").setMessage("Tenés la última versión, la " + Actualizador.actual(this) + ".").setPositiveButton("Listo", null);
            else b.setTitle("Versión " + v.nombre).setMessage("Hay una versión nueva. Pesa " + Actualizador.peso(v.largo) + ". Tus ajustes y botones se mantienen.")
                    .setNegativeButton("Ahora no", null).setPositiveButton("Actualizar", (d, w) -> actualizador.instalar(v));
            mostrar(b);
        });
    }

    private void simular() {
        if (navegacion.nav != null) terminarCamino();
        else if (guia.simula) guia.terminarSimulacion();
        else {
            guardarLugar();
            if (!guia.empezarSimulacion()) Toast.makeText(this, "No hay calles cerca para simular", Toast.LENGTH_LONG).show();
        }
        actualizarEstado();
    }
}
