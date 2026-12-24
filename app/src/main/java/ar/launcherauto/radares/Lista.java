package ar.launcherauto.radares;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import ar.launcherauto.radares.nucleo.Punto;

/** Pantalla principal: lo que ya marcaste. */
public class Lista extends Activity {
    private Almacen almacen;
    private Estados estados;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        almacen = new Almacen(this);
        estados = new Estados(this);
        if (b == null && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (Avisos.prendido(this)) {
            // Por si el teléfono lo había cerrado. Si ya anda, no cambia nada.
            if (conUbicacion()) Avisos.prender(this);
            else Avisos.apagar(this);
        }
        mostrar();
    }

    /** La ventana de agregar no tapa del todo esta pantalla: al cerrarse vuelve el foco. */
    @Override
    public void onWindowFocusChanged(boolean foco) {
        super.onWindowFocusChanged(foco);
        if (foco) mostrar();
    }

    private void mostrar() {
        List<Radar> radares = new ArrayList<>();
        String error = null;
        try {
            radares = almacen.todos();
        } catch (IOException | JSONException e) {
            error = "No pude leer los radares guardados: " + e.getMessage();
        }
        Collections.reverse(radares);

        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        int m = Vistas.dp(this, 16);
        c.setPadding(m, m, m, m);
        agregar(c, Vistas.texto(this, "Radares", 30, Vistas.BLANCO), 0);
        mostrarAvisos(c);
        agregar(c, Vistas.boton(this, "+ Agregar radar acá", 22, true,
                () -> startActivity(new Intent(this, Agregar.class))), 76);
        AppWidgetManager w = getSystemService(AppWidgetManager.class);
        ComponentName widget = new ComponentName(this, BotonWidget.class);
        if (w.isRequestPinAppWidgetSupported() && w.getAppWidgetIds(widget).length == 0) {
            agregar(c, Vistas.boton(this, "Poner el botón en la pantalla de inicio", 16, false,
                    () -> w.requestPinAppWidget(widget, null, null)), 56);
        }
        if (error != null || radares.isEmpty()) {
            agregar(c, Vistas.texto(this, error != null ? error
                    : "Todavía no marcaste ninguno. Tocá el botón cuando veas un radar: después te pregunto si ya lo pasaste.", 17, Vistas.SUAVE), 0);
        } else {
            List<Radar> todos = radares;
            for (Radar r : radares) {
                String fecha = DateFormat.getMediumDateFormat(this).format(new Date(r.creado)) + " "
                        + DateFormat.getTimeFormat(this).format(new Date(r.creado));
                TextView t = Vistas.boton(this, titulo(r) + "\n" + r.detalle() + "\n" + fecha, 17, false, () -> opciones(r));
                t.setGravity(android.view.Gravity.START | android.view.Gravity.CENTER_VERTICAL);
                if (r.tipo.equals(Radar.PENDIENTE)) t.setTextColor(Vistas.AMBAR);
                if (!estados.activo(r)) t.setTextColor(Vistas.SUAVE);
                agregar(c, t, 88);
            }
            agregar(c, Vistas.boton(this, "Compartir una copia", 16, false, () -> compartir(todos)), 56);
        }
        mostrarDeInternet(c);
        ScrollView s = new ScrollView(this);
        s.setFitsSystemWindows(true);
        s.addView(c);
        setContentView(s);
    }

    private boolean conUbicacion() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private void mostrarAvisos(LinearLayout c) {
        boolean prendido = Avisos.prendido(this);
        Switch s = new Switch(this);
        s.setText(prendido ? "Avisos por voz: prendidos" : "Avisos por voz: apagados");
        s.setTextSize(20);
        s.setTextColor(prendido ? Vistas.AMBAR : Vistas.BLANCO);
        s.setChecked(prendido);
        s.setOnCheckedChangeListener((b, si) -> {
            if (si) prenderAvisos();
            else Avisos.apagar(this);
            mostrar();
        });
        agregar(c, s, 64);
        if (!prendido) return;
        Switch m = new Switch(this);
        m.setText("Callarse si avisa el estéreo");
        m.setTextSize(17);
        m.setTextColor(Vistas.BLANCO);
        m.setChecked(Avisos.seCalla(this));
        m.setOnCheckedChangeListener((b, si) -> {
            Avisos.callarse(this, si);
            mostrar();
        });
        agregar(c, m, 56);
        if (Avisos.callado(this)) {
            agregar(c, Vistas.texto(this, "Ahora está avisando el estéreo: el teléfono no suena.", 15, Vistas.SUAVE), 0);
        }
        if (!getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName())) {
            agregar(c, Vistas.boton(this, "Para que no se corte: permitir uso de batería", 15, false,
                    () -> startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:" + getPackageName())))), 56);
        }
        if (!Settings.canDrawOverlays(this)) {
            agregar(c, Vistas.boton(this, "Para confirmar radares manejando: mostrar sobre otras apps", 15, false,
                    () -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + getPackageName())))), 56);
        }
        if (!Arranque.puedeSolo(this)) {
            agregar(c, Vistas.boton(this, "Para que siga solo al reiniciar: ubicación \"todo el tiempo\"", 15, false,
                    () -> requestPermissions(new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION}, 3)), 56);
        }
    }

    private void prenderAvisos() {
        if (!conUbicacion()) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, 2);
            return;
        }
        if (!getSystemService(LocationManager.class).isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            Toast.makeText(this, "Prendé la ubicación del teléfono", Toast.LENGTH_LONG).show();
        }
        Avisos.prender(this);
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 4);
        }
    }

    @Override
    public void onRequestPermissionsResult(int codigo, String[] permisos, int[] r) {
        if (codigo == 2 && r.length > 0) {
            if (conUbicacion()) prenderAvisos();
            else Toast.makeText(this, "Sin la ubicación precisa no puedo avisarte", Toast.LENGTH_LONG).show();
        }
        mostrar();
    }

    private void mostrarDeInternet(LinearLayout c) {
        agregar(c, Vistas.texto(this, "De Internet", 24, Vistas.BLANCO), 0);
        int total = DeInternet.todos(this).size();
        Location yo = ubicacion();
        agregar(c, Vistas.texto(this, total + " ya cargados en el país. "
                + (yo == null ? "Cuando el teléfono sepa dónde estás, acá ves los más cercanos."
                : "Los más cercanos (tocá uno para verlo en el mapa o desactivarlo):"), 15, Vistas.SUAVE), 0);
        if (yo != null) {
            for (Radar r : DeInternet.cercanos(this, yo.getLatitude(), yo.getLongitude(), 15)) {
                double km = Punto.distancia(yo.getLatitude(), yo.getLongitude(), r.lat, r.lon) / 1000;
                String donde = String.format(Locale.getDefault(), "A %.1f km, hacia el ", km)
                        + Punto.cardinal(Punto.hacia(yo.getLatitude(), yo.getLongitude(), r.lat, r.lon));
                TextView t = Vistas.boton(this, titulo(r) + "\n" + donde, 16, false, () -> opcionesDeInternet(r));
                if (!estados.activo(r)) t.setTextColor(Vistas.SUAVE);
                t.setGravity(android.view.Gravity.START | android.view.Gravity.CENTER_VERTICAL);
                agregar(c, t, 64);
            }
        }
        List<Radar> apagados = estados.desactivados(DeInternet.todos(this));
        if (!apagados.isEmpty()) {
            agregar(c, Vistas.boton(this, "Ver los desactivados (" + apagados.size() + ")", 16, false,
                    () -> verDesactivados(apagados, yo)), 56);
        }
        agregar(c, Vistas.texto(this, "© colaboradores de OpenStreetMap, licencia ODbL", 12, Vistas.SUAVE), 0);
    }

    private String titulo(Radar r) {
        return estados.activo(r) ? r.titulo() : r.titulo() + " · DESACTIVADO";
    }

    private void opcionesDeInternet(Radar r) {
        new AlertDialog.Builder(this).setTitle(titulo(r))
                .setItems(new String[]{"Ver en el mapa", cambioDeEstado(r)}, (d, i) -> {
                    if (i == 0) mapa(r);
                    else cambiarEstado(r);
                }).show();
    }

    private String cambioDeEstado(Radar r) {
        return estados.activo(r) ? "Desactivar: ya no está" : "Volver a activar";
    }

    private void cambiarEstado(Radar r) {
        List<String> id = Collections.singletonList(r.id);
        if (estados.activo(r)) estados.desactivar(id);
        else estados.confirmar(id);
        mostrar();
    }

    private void verDesactivados(List<Radar> lista, Location yo) {
        String[] t = new String[lista.size()];
        for (int i = 0; i < t.length; i++) {
            Radar r = lista.get(i);
            t[i] = r.titulo() + (yo == null ? "" : String.format(Locale.getDefault(), ", a %.1f km",
                    Punto.distancia(yo.getLatitude(), yo.getLongitude(), r.lat, r.lon) / 1000));
        }
        new AlertDialog.Builder(this).setTitle("Desactivados")
                .setItems(t, (d, i) -> opcionesDeInternet(lista.get(i))).show();
    }

    /** La última posición que conozca el teléfono, o null. */
    private Location ubicacion() {
        Location mejor = null;
        try {
            LocationManager m = getSystemService(LocationManager.class);
            for (String p : m.getProviders(true)) {
                Location l = m.getLastKnownLocation(p);
                if (l != null && (mejor == null || l.getTime() > mejor.getTime())) mejor = l;
            }
        } catch (SecurityException e) {
            return null; // Todavía no dio el permiso.
        }
        return mejor;
    }

    private void agregar(LinearLayout c, View v, int alto) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2);
        l.topMargin = Vistas.dp(this, 10);
        v.setMinimumHeight(Vistas.dp(this, alto));
        c.addView(v, l);
    }

    private void opciones(Radar r) {
        new AlertDialog.Builder(this).setTitle(r.titulo())
                .setItems(new String[]{"Ver en el mapa", "Cambiar lado o velocidad", "Correr el lugar", cambioDeEstado(r), "Borrar"}, (d, i) -> {
                    if (i == 0) mapa(r);
                    else if (i == 1) startActivity(new Intent(this, Agregar.class).putExtra(Agregar.ID, r.id));
                    else if (i == 2) correr(r);
                    else if (i == 3) cambiarEstado(r);
                    else confirmarBorrado(r);
                }).show();
    }

    /** Ajuste fino sobre la línea por la que ibas al marcarlo. */
    private void correr(Radar r) {
        if (Double.isNaN(r.rumboMarcado)) {
            Toast.makeText(this, "Lo marcaste parado: no sé para qué lado correrlo", Toast.LENGTH_LONG).show();
            return;
        }
        int[] metros = {-200, -100, -50, -20, 20, 50, 100, 200};
        String[] nombres = new String[metros.length];
        for (int i = 0; i < metros.length; i++) {
            nombres[i] = Math.abs(metros[i]) + (metros[i] < 0 ? " m para atrás" : " m para adelante");
        }
        new AlertDialog.Builder(this).setTitle("Según para dónde ibas").setItems(nombres, (d, i) -> {
            double[] l = Punto.correr(r.lat, r.lon, r.rumboMarcado, metros[i]);
            r.lat = l[0];
            r.lon = l[1];
            try {
                almacen.guardar(r);
                Toast.makeText(this, "Listo, lo corrí " + nombres[i], Toast.LENGTH_LONG).show();
            } catch (IOException | JSONException e) {
                Toast.makeText(this, "No se pudo guardar", Toast.LENGTH_LONG).show();
            }
            mostrar();
        }).show();
    }

    private void confirmarBorrado(Radar r) {
        new AlertDialog.Builder(this).setMessage("¿Borrar este radar?")
                .setNegativeButton("No", null)
                .setPositiveButton("Borrar", (d, i) -> {
                    try {
                        almacen.borrar(r.id);
                    } catch (IOException | JSONException e) {
                        Toast.makeText(this, "No se pudo borrar", Toast.LENGTH_LONG).show();
                    }
                    mostrar();
                }).show();
    }

    private void mapa(Radar r) {
        String p = String.format(Locale.US, "%.6f,%.6f", r.lat, r.lon);
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:" + p + "?q=" + p)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "No hay ninguna app de mapas", Toast.LENGTH_LONG).show();
        }
    }

    private void compartir(List<Radar> lista) {
        try {
            startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, Almacen.texto(lista)), "Compartir radares"));
        } catch (JSONException e) {
            Toast.makeText(this, "No se pudo armar la copia", Toast.LENGTH_LONG).show();
        }
    }
}
