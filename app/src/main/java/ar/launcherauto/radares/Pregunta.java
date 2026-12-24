package ar.launcherauto.radares;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.CountDownTimer;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.Log;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.List;

/**
 * "¿Sigue ahí el radar?", justo después de pasarlo. Es un cartel sobre la app que estés usando;
 * sin ese permiso, una notificación. Si no contestás se va solo y no cambia nada.
 */
final class Pregunta {
    static final String SIGUE = "sigue", NO_ESTA = "no_esta";
    private static final String CANAL = "preguntas", CANAL_MUDO = "preguntas_mudas";
    private static final int CONTESTAR = 20000, DESHACER = 7000;

    private final Service servicio;
    private final ContextThemeWrapper tema;
    private final Voz voz;
    private final Estados estados;
    private final WindowManager ventanas;
    private final NotificationManager notificaciones;
    private List<String> ids;
    private View cartel;
    private CountDownTimer cuenta;

    Pregunta(Service s, Voz voz, Estados estados) {
        servicio = s;
        tema = new ContextThemeWrapper(s, R.style.Tema);
        this.voz = voz;
        this.estados = estados;
        ventanas = s.getSystemService(WindowManager.class);
        notificaciones = s.getSystemService(NotificationManager.class);
        notificaciones.createNotificationChannel(new NotificationChannel(CANAL, "¿Sigue ahí el radar?", NotificationManager.IMPORTANCE_HIGH));
        NotificationChannel mudo = new NotificationChannel(CANAL_MUDO, "¿Sigue ahí el radar? (sin sonido)", NotificationManager.IMPORTANCE_HIGH);
        mudo.setSound(null, null);
        mudo.enableVibration(false);
        notificaciones.createNotificationChannel(mudo);
    }

    void hacer(List<String> cuales, boolean camara, int limite) {
        // Con la pantalla apagada no hay dónde contestar: queda para la próxima.
        if (!servicio.getSystemService(PowerManager.class).isInteractive()) return;
        cerrar();
        ids = cuales;
        String titulo = camara ? "¿Sigue ahí la cámara?" : "¿Sigue ahí el radar?";
        String detalle = limite > 0 ? "Máxima " + limite : "Recién lo pasaste";
        Log.i("Radares", "pregunta: " + titulo);
        if (Settings.canDrawOverlays(servicio)) {
            mostrar(titulo, detalle, CONTESTAR,
                    Vistas.boton(tema, "Sí, sigue", 22, false, () -> contestar(true)),
                    Vistas.boton(tema, "Ya no está", 22, true, () -> contestar(false)));
        } else {
            notificaciones.notify(3, new Notification.Builder(servicio, Avisos.callado(servicio) ? CANAL_MUDO : CANAL).setSmallIcon(R.drawable.aviso)
                    .setContentTitle(titulo).setContentText(detalle).setTimeoutAfter(CONTESTAR).setAutoCancel(true)
                    .addAction(accion("Sí, sigue", SIGUE, 2)).addAction(accion("Ya no está", NO_ESTA, 3)).build());
        }
        voz.decir(titulo);
    }

    private Notification.Action accion(String texto, String accion, int codigo) {
        return new Notification.Action.Builder(null, texto, PendingIntent.getService(servicio, codigo,
                new Intent(servicio, Avisos.class).setAction(accion), PendingIntent.FLAG_IMMUTABLE)).build();
    }

    void contestar(boolean sigue) {
        List<String> de = ids;
        cerrar();
        if (de == null) return;
        Log.i("Radares", "respuesta: " + (sigue ? "sigue" : "no está"));
        if (sigue) {
            estados.confirmar(de);
            voz.decir("Confirmado.");
            return;
        }
        estados.desactivar(de);
        voz.decir("Desactivado.");
        if (Settings.canDrawOverlays(servicio)) {
            mostrar("Desactivado", "No te aviso más de este", DESHACER, Vistas.boton(tema, "Deshacer", 22, false, () -> {
                cerrar();
                estados.olvidar(de);
                voz.decir("Sigue activo.");
            }));
        }
    }

    private void mostrar(String titulo, String detalle, int ms, TextView... botones) {
        LinearLayout c = new LinearLayout(tema);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackgroundResource(R.drawable.cartel);
        int m = dp(16);
        c.setPadding(m, m, m, m);
        c.addView(Vistas.texto(tema, titulo, 24, Vistas.BLANCO));
        c.addView(Vistas.texto(tema, detalle, 16, Vistas.SUAVE));
        ProgressBar barra = new ProgressBar(tema, null, android.R.attr.progressBarStyleHorizontal);
        barra.setMax(ms);
        barra.setProgress(ms);
        c.addView(barra, new LinearLayout.LayoutParams(-1, dp(20)));
        LinearLayout f = new LinearLayout(tema);
        for (int i = 0; i < botones.length; i++) {
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -1, 1);
            if (i > 0) l.leftMargin = dp(12);
            botones[i].setMinHeight(dp(84));
            f.addView(botones[i], l);
        }
        c.addView(f);

        int ancho = Math.min(servicio.getResources().getDisplayMetrics().widthPixels - dp(24), dp(480));
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(ancho, -2,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        p.y = dp(16);
        try {
            ventanas.addView(c, p);
        } catch (WindowManager.BadTokenException e) {
            Log.w("Radares", "No pude mostrar el cartel", e);
            return;
        }
        cartel = c;
        cuenta = new CountDownTimer(ms, 100) {
            @Override
            public void onTick(long falta) {
                barra.setProgress((int) falta);
            }

            @Override
            public void onFinish() {
                cerrar();
            }
        }.start();
    }

    void cerrar() {
        if (cuenta != null) cuenta.cancel();
        if (cartel != null) ventanas.removeView(cartel);
        cuenta = null;
        cartel = null;
        ids = null;
        notificaciones.cancel(3);
    }

    private int dp(int v) {
        return Vistas.dp(tema, v);
    }
}
