package ar.launcherauto;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * "¿Sigue ahí el radar?", apenas se lo pasa. Con el launcher a la vista, un cartel sobre el mapa; con otra app
 * adelante, una notificación. Si no se contesta, se va solo y no cambia nada.
 */
final class Pregunta {
    static final String CONTESTA = "contesta";
    private static final String CANAL = "preguntas";
    private static final int ESPERA = 20000, DESHACER = 7000;
    private static final Handler reloj = new Handler(Looper.getMainLooper());
    private static Activity pantalla;
    private static View cartel;

    private Pregunta() { }

    /** El launcher a la vista, o null cuando deja de estarlo. */
    static void enPantalla(Activity a) {
        cerrar();
        pantalla = a;
    }

    static void hacer(Context c, List<String> ids, boolean camara, int limite) {
        String titulo = camara ? "¿Sigue ahí la cámara?" : "¿Sigue ahí el radar?", detalle = limite > 0 ? "La de máxima " + limite + " que acabás de pasar" : "El que acabás de pasar";
        if (!camara) detalle = detalle.replace("La de", "El de");
        Log.i("Radares", "pregunta: " + titulo + (pantalla == null ? " (notificación)" : ""));
        if (pantalla != null) mostrar(titulo, detalle, ESPERA, new String[]{"Sí, sigue", "Ya no está"}, () -> contestar(c, ids, true), () -> contestar(c, ids, false));
        else {
            NotificationManager n = c.getSystemService(NotificationManager.class);
            n.createNotificationChannel(new NotificationChannel(CANAL, "¿Sigue ahí el radar?", NotificationManager.IMPORTANCE_HIGH));
            n.notify(3, new Notification.Builder(c, CANAL).setSmallIcon(R.drawable.aviso).setContentTitle(titulo).setContentText(detalle).setTimeoutAfter(ESPERA).setAutoCancel(true)
                    .addAction(accion(c, "Sí, sigue", ids, true)).addAction(accion(c, "Ya no está", ids, false)).build());
        }
        Locutor.de(c).preguntar(camara);
    }

    private static Notification.Action accion(Context c, String texto, List<String> ids, boolean sigue) {
        Intent i = new Intent(c, Radares.class).setAction(CONTESTA).putStringArrayListExtra("ids", new ArrayList<>(ids)).putExtra("sigue", sigue);
        return new Notification.Action.Builder(null, texto, PendingIntent.getService(c, sigue ? 2 : 3, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT)).build();
    }

    static void contestar(Context c, List<String> ids, boolean sigue) {
        cerrar();
        c.getSystemService(NotificationManager.class).cancel(3);
        if (ids == null) return;
        Log.i("Radares", "respuesta: " + (sigue ? "sigue" : "no está"));
        if (sigue) { Respuestas.confirmar(c, ids); return; }
        Respuestas.sacar(c, ids);
        if (pantalla != null) mostrar("Listo, lo saqué", "No te aviso más de ese", DESHACER, new String[]{"Deshacer"}, () -> {
            cerrar();
            Respuestas.olvidar(c, ids);
        });
    }

    private static void mostrar(String titulo, String detalle, int ms, String[] botones, Runnable... que) {
        cerrar();
        Activity a = pantalla;
        View raiz = a.findViewById(android.R.id.content);
        float e = Math.min(raiz.getWidth() / 1280f, raiz.getHeight() / 720f);
        LinearLayout v = new LinearLayout(a);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setClickable(true); // que no pase al mapa
        v.setPadding((int) (22 * e), (int) (14 * e), (int) (22 * e), (int) (20 * e));
        v.setBackground(fondo(0xF514171B, 24 * e, 0xFF4A5058, 2 * e));
        v.setElevation(12 * e);
        v.addView(texto(a, titulo, 32 * e, 0xFFFFFFFF));
        v.addView(texto(a, detalle, 20 * e, 0xFFC9CED4));
        LinearLayout f = new LinearLayout(a);
        for (int i = 0; i < botones.length; i++) {
            TextView b = texto(a, botones[i], 28 * e, 0xFFFFFFFF);
            b.setBackground(fondo(i == 1 ? 0xFF8E2A22 : 0xFF2F3740, 16 * e, 0, 0));
            Runnable r = que[i];
            b.setOnClickListener(x -> r.run());
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, (int) (92 * e), 1);
            if (i > 0) l.leftMargin = (int) (16 * e);
            f.addView(b, l);
        }
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2);
        l.topMargin = (int) (12 * e);
        v.addView(f, l);
        // arriba del mapa: no tapa el auto, la velocidad ni la próxima indicación
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams((int) (560 * e), -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        p.topMargin = (int) ((raiz.getHeight() - 720 * e) / 2 + 92 * e);
        a.addContentView(v, p);
        cartel = v;
        reloj.postDelayed(Pregunta::cerrar, ms);
    }

    private static TextView texto(Context c, String s, float t, int color) {
        TextView v = new TextView(c);
        v.setText(s);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, t);
        v.setTextColor(color);
        v.setGravity(Gravity.CENTER);
        return v;
    }

    private static GradientDrawable fondo(int color, float radio, int borde, float ancho) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radio);
        if (ancho > 0) g.setStroke((int) Math.max(1, ancho), borde);
        return g;
    }

    private static void cerrar() {
        reloj.removeCallbacksAndMessages(null);
        if (cartel != null) ((ViewGroup) cartel.getParent()).removeView(cartel);
        cartel = null;
    }
}
