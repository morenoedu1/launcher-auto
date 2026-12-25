package ar.musicaprueba;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.IBinder;

public final class Toca extends Service {
    private MediaSession s;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int f, int id) {
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("m", "m", NotificationManager.IMPORTANCE_LOW));
        startForeground(1, new Notification.Builder(this, "m").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("prueba").build());
        if (s == null) s = new MediaSession(this, "prueba");
        Bitmap b = Bitmap.createBitmap(600, 600, Bitmap.Config.ARGB_8888);
        new Canvas(b).drawColor(Color.rgb(20, 130, 90));
        s.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, "Tema recordado").putString(MediaMetadata.METADATA_KEY_ARTIST, "Autor de prueba")
                .putLong(MediaMetadata.METADATA_KEY_DURATION, 200000).putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, b).build());
        s.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE).setState(PlaybackState.STATE_PLAYING, 90000, 1).build());
        s.setActive(true);
        return START_NOT_STICKY;
    }
}
