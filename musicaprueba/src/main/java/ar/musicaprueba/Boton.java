package ar.musicaprueba;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.view.KeyEvent;

public final class Boton extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        KeyEvent k = i.getParcelableExtra(Intent.EXTRA_KEY_EVENT);
        if (k != null && k.getAction() == KeyEvent.ACTION_DOWN && k.getKeyCode() == KeyEvent.KEYCODE_MEDIA_PLAY) c.startForegroundService(new Intent(c, Toca.class));
    }
}
