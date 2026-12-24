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
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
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

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        almacen = new Almacen(this);
        if (b == null && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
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
                TextView t = Vistas.boton(this, r.titulo() + "\n" + r.detalle() + "\n" + fecha, 17, false, () -> opciones(r));
                t.setGravity(android.view.Gravity.START | android.view.Gravity.CENTER_VERTICAL);
                if (r.tipo.equals(Radar.PENDIENTE)) t.setTextColor(Vistas.AMBAR);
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

    private void mostrarDeInternet(LinearLayout c) {
        agregar(c, Vistas.texto(this, "De Internet", 24, Vistas.BLANCO), 0);
        int total = DeInternet.todos(this).size();
        Location yo = ubicacion();
        agregar(c, Vistas.texto(this, total + " ya cargados en el país. "
                + (yo == null ? "Cuando el teléfono sepa dónde estás, acá ves los más cercanos."
                : "Los más cercanos (tocá uno para verlo en el mapa):"), 15, Vistas.SUAVE), 0);
        if (yo != null) {
            for (Radar r : DeInternet.cercanos(this, yo.getLatitude(), yo.getLongitude(), 15)) {
                double km = Punto.distancia(yo.getLatitude(), yo.getLongitude(), r.lat, r.lon) / 1000;
                String donde = String.format(Locale.getDefault(), "A %.1f km, hacia el ", km)
                        + Punto.cardinal(Punto.hacia(yo.getLatitude(), yo.getLongitude(), r.lat, r.lon));
                TextView t = Vistas.boton(this, r.titulo() + "\n" + donde, 16, false, () -> mapa(r));
                t.setGravity(android.view.Gravity.START | android.view.Gravity.CENTER_VERTICAL);
                agregar(c, t, 64);
            }
        }
        agregar(c, Vistas.texto(this, "© colaboradores de OpenStreetMap, licencia ODbL", 12, Vistas.SUAVE), 0);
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
                .setItems(new String[]{"Ver en el mapa", "Cambiar lado o velocidad", "Correr el lugar", "Borrar"}, (d, i) -> {
                    if (i == 0) mapa(r);
                    else if (i == 1) startActivity(new Intent(this, Agregar.class).putExtra(Agregar.ID, r.id));
                    else if (i == 2) correr(r);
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
