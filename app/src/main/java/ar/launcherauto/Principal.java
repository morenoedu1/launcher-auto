package ar.launcherauto;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.ConnectivityManager;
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
import java.util.Locale;
import java.util.concurrent.Executors;

import ar.launcherauto.motor.Guia;
import ar.launcherauto.motor.Iconos;
import ar.launcherauto.motor.Mapa;
import ar.launcherauto.motor.Motor;
import ar.launcherauto.motor.Paquete;
import ar.launcherauto.motor.Buscador;
import ar.launcherauto.motor.Ruta;
import ar.launcherauto.radares.nucleo.Zona;
import ar.launcherauto.motor.Sol;

public final class Principal extends Activity implements LocationListener {
    private static final String[] AUTOS = {"Azul oscuro", "Celeste", "Blanco", "Gris plata", "Negro", "Rojo", "Verde", "Naranja"};
    private static final int[] AUTO = {0xFF1C3F7C, 0xFF4F9BD9, 0xFFDFE4E8, 0xFF8D979F, 0xFF23272C, 0xFFB3231F, 0xFF1F6B4A, 0xFFD9661F};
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
    private LocationManager gps;
    private Mapa mapa;
    private Guia guia;
    private Motor motor;
    private Pantalla pantalla;
    private Musica musica;
    private ArchivoMapa archivo;
    private Actualizador actualizador;
    private Actualizador.Version nueva;
    private Temperatura temperatura;
    private Navegacion navegacion;
    private int segundos;
    private long ultimaLectura;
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
        gps = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        actualizador = new Actualizador(this);
        archivo = new ArchivoMapa(this);
        if (Pintor.tecno == null) {
            try {
                Pintor.tecno = Typeface.createFromAsset(getAssets(), "tecno.ttf");
            } catch (RuntimeException e) {
                Log.w("Letra", e);
            }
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
        pantalla.andar(true);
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
        reloj.removeCallbacks(cadaSegundo);
        musica.escuchar(false);
        gps.removeUpdates(this);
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

    @SuppressLint("MissingPermission")
    private void escucharGps() {
        if (!permiso()) {
            if (!pidiendo) {
                pidiendo = true;
                requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
            }
            return;
        }
        try {
            gps.requestLocationUpdates(LocationManager.GPS_PROVIDER, 0, 0, this);
        } catch (IllegalArgumentException e) {
            Toast.makeText(this, "Este equipo no tiene GPS", Toast.LENGTH_LONG).show();
        }
    }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { if (permiso()) escucharGps(); }

    @Override public void onLocationChanged(Location l) {
        ultimaLectura = SystemClock.elapsedRealtime();
        if (guia.simula || l.hasAccuracy() && l.getAccuracy() > 60) return;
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
        boolean noche = modo == 2 || modo == 0 && Sol.deNoche(guia.y / Mapa.UNI - 90, guia.x / Mapa.UNI - 180, System.currentTimeMillis());
        if (noche != motor.deNoche) {
            motor.deNoche = noche;
            pantalla.rehacerFondo();
        }
Locale ar = new Locale("es", "AR");
        String d = new SimpleDateFormat("EEEE", ar).format(new Date());
        motor.dia = d.substring(0, 1).toUpperCase(ar) + d.substring(1);
        motor.fecha = new SimpleDateFormat("d 'de' MMM", ar).format(new Date()).replace(".", "");
        motor.temperatura = temperatura.actual();
        motor.radarCerca = Radares.elQueViene();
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
        boolean hay = ultimaLectura > 0 && SystemClock.elapsedRealtime() - ultimaLectura < 5000;
        motor.estado = guia.simula ? "Simulación" : !permiso() ? "Falta permiso de GPS" : !gps.isProviderEnabled(LocationManager.GPS_PROVIDER) ? "GPS apagado" : hay ? "GPS listo" : "Buscando GPS…";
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
        if (i == Motor.DESTINO) { destino(); return; }
        if (i == Motor.SILENCIO) { silencio(); return; }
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
        mostrar(new AlertDialog.Builder(this).setTitle("Todas las apps").setAdapter(new ListaApps(this, l, false), (d, w) -> abrir(componente(l.get(w)))));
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
        mostrar(new AlertDialog.Builder(this).setTitle("Vas a " + navegacion.nav.ruta.destino).setItems(new String[]{"Terminar el recorrido", "Volumen de las indicaciones", "Elegir otro destino"}, (d, w) -> {
            if (w == 0) terminarCamino();
            else if (w == 1) volumen();
            else pedirDestino();
        }));
    }

    private void pedirDestino() {
        if (motor.aviso != null) return;
        AlertDialog d = new Destinos(this, navegacion, datos, guia.x, guia.y, this::calcular).mostrar();
        d.setOnDismissListener(x -> pantallaCompleta());
    }

    private void calcular(Buscador.Lugar l) {
        motor.aviso = "Buscando el camino…";
        navegacion.calcular(guia.x, guia.y, guia.vel > 5 ? guia.rumbo : Double.NaN, l.x, l.y, l.nombre, r -> {
            motor.aviso = null;
            if (isFinishing()) return;
            if (r == null) {
                mostrar(new AlertDialog.Builder(this).setTitle("No encontré un camino").setMessage("Probá con un punto cercano, como una esquina o la entrada de la ciudad.").setPositiveButton("Listo", null));
                return;
            }
            int m = (int) Math.round(r.tiempo() / 60);
            String t = (r.largo() < 1000 ? Math.round(r.largo() / 10) * 10 + " metros" : String.format(Locale.GERMANY, r.largo() < 20000 ? "%.1f km" : "%.0f km", r.largo() / 1000)) + ", unos " + (m >= 60 ? m / 60 + " h " + m % 60 + " min" : Math.max(1, m) + " minutos") + ".";
            int q = enElCamino(r);
            mostrar(new AlertDialog.Builder(this).setTitle(l.nombre).setMessage(t + (q == 0 ? "" : q == 1 ? "\nHay un radar o cámara en el camino." : "\nHay " + q + " radares o cámaras en el camino.")
                    + "\n\nEl mapa no sabe de cortes ni de tránsito: mandan los carteles.")
                    .setPositiveButton("Empezar", (d, w) -> empezar(r, l, false)).setNeutralButton("Simular", (d, w) -> empezar(r, l, true)).setNegativeButton("Cancelar", null));
        });
    }

    private void empezar(Ruta r, Buscador.Lugar l, boolean simulado) {
        if (guia.simula) guia.terminarSimulacion();
        simulandoCamino = simulado;
        if (simulado) {
            guardarLugar();
            guia.simularRuta(r);
        } else {
            new Destinos(this, navegacion, datos, guia.x, guia.y, null).anotarReciente(l);
            if (!permiso()) escucharGps();
        }
        navegacion.empezar(r, l.x, l.y, simulado);
        motor.nav = navegacion.nav;
    }

    private void terminarCamino() {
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
        String[] o = {"Color del auto", "Detalles y separadores", "Costuras", "Cuero", "Aluminio", "Mapa de día y de noche", "Distancia del mapa",
                "Edificios en relieve: " + (motor.relieve ? "sí" : "no"), "Cambiar un botón", "Íconos de contorno: " + (datos.getBoolean("contorno", true) ? "sí" : "no"), "Elegir el ícono de un botón", "Conectar la música", guia.simula ? "Terminar la simulación" : "Simular un paseo",
                nueva != null ? "Actualizar a la versión " + nueva.nombre : "Buscar actualización (tenés la " + Actualizador.actual(this) + ")", "Temperatura de afuera", "Volumen de las indicaciones", "Radares del teléfono", "Avisos de radares: " + (Locutor.radaresHablados(this) ? "con voz" : "sólo campanita"), "Acerca del mapa"};
        mostrar(new AlertDialog.Builder(this).setTitle("Ajustes").setItems(o, (d, w) -> {
            switch (w) {
                case 0: elegir("auto", "Color del auto", AUTOS, AUTO, 0); break;
                case 1: elegir("tono", "Detalles y separadores", TONOS, TONO, 0); break;
                case 2: elegir("costura", "Costuras", TONOS, TONO, 0); break;
                case 3: elegir("cuero", "Cuero", CUEROS, CUERO, 0); break;
                case 4: elegir("metal", "Aluminio", METALES, METAL, 6); break;
                case 5: elegir("dianoche", "Mapa de día y de noche", MAPAS, null, 0); break;
                case 6: elegir("zoom", "Distancia del mapa", ZOOMS, null, 1); break;
                case 7:
                    datos.edit().putBoolean("relieve", !motor.relieve).apply();
                    aplicarAjustes();
                    break;
                case 8: queBoton(this::elegirApp); break;
                case 9:
                    datos.edit().putBoolean("contorno", !datos.getBoolean("contorno", true)).apply();
                    cargarBotones();
                    break;
                case 10: queBoton(this::elegirIcono); break;
                case 11: pedirMusica(); break;
                case 12: simular(); break;
                case 13: buscarNueva(true, false); break;
                case 14:
                    mostrar(new AlertDialog.Builder(this).setTitle("Temperatura de afuera").setMessage((temperatura.actual() == null ? "El launcher todavía no la recibió. Suele llegar cuando cambia, con el auto en marcha. Si no aparece, mandale a Claude una foto de esto:\n\n"
                            : "Afuera hay " + temperatura.actual() + " grados.\n\n") + temperatura.detalle()).setPositiveButton("Listo", null));
                    break;
                case 15: volumen(); break;
                case 16:
                    boolean avisa = Radares.prendido(this);
                    if (avisa) DelTelefono.pedir(this); // también lo deja callado
                    int k = DelTelefono.cargar(this, new ArrayList<>(), new java.util.HashSet<>());
                    long hace = (System.currentTimeMillis() - datos.getLong("telefonoCuando", 0)) / 60000;
                    mostrar(new AlertDialog.Builder(this).setTitle("Radares del teléfono").setMessage((k < 0 ? "Todavía no llegaron. El estéreo tiene que usar el internet de tu teléfono, y la app Radares tiene que estar actualizada y con los avisos prendidos."
                            : (k == 1 ? "Hay 1 radar marcado por vos." : "Hay " + k + " radares marcados por vos.") + " Se actualizaron hace " + (hace < 60 ? hace + " minutos." : hace / 60 + " horas."))
                            + (avisa ? "" : "\n\nLos avisos del launcher están apagados, así que ahora no se los pido al teléfono: así sigue avisando él.")).setPositiveButton("Listo", null));
                    break;
                case 17:
                    mostrar(new AlertDialog.Builder(this).setTitle("Avisos de radares").setSingleChoiceItems(new String[]{"Con voz", "Sólo campanita"}, Locutor.radaresHablados(this) ? 0 : 1, (x, q) -> {
                        datos.edit().putBoolean("radaresHablados", q == 0).apply();
                        Locutor.de(this).radar("Radar a 300 metros. Máxima 60. Bajá la velocidad.");
                    }).setPositiveButton("Listo", null));
                    break;
                default:
                    mostrar(new AlertDialog.Builder(this).setTitle("Acerca del mapa").setMessage("Calles, edificios, lugares y radares: © colaboradores de OpenStreetMap, con licencia ODbL (openstreetmap.org/copyright).\n\nEl mapa está guardado en el equipo y no usa internet. Los radares pueden estar incompletos o desactualizados.\n\nVoz: Piper, es_AR daniela, sobre grabaciones de OpenSLR 61, con licencia CC BY-SA 4.0.\n\nFluidez: " + Math.round(pantalla.porSegundo) + " cuadros por segundo.").setPositiveButton("Listo", null));
            }
        }));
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
        motor.detalle = TONO[indice("tono", TONO.length, 0)];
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
