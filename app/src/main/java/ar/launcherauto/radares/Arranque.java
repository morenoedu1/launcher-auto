package ar.launcherauto.radares;

import android.Manifest;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

/** Al reiniciar el teléfono o actualizar la app, vuelve a prender los avisos si estaban prendidos. */
public class Arranque extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(a) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) return;
        if (!Avisos.prendido(c)) return;
        if (puedeSolo(c)) {
            Avisos.prender(c);
        } else {
            Avisos.crearCanal(c);
            c.getSystemService(NotificationManager.class).notify(2, Avisos.notificacion(c,
                    "Avisos de radares en pausa", "Tocá para volver a prenderlos").setAutoCancel(true).build());
        }
    }

    /** Desde Android 10, para usar el GPS sin abrir la app hace falta el permiso "todo el tiempo". */
    static boolean puedeSolo(Context c) {
        return Build.VERSION.SDK_INT < 29
                || c.checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }
}
