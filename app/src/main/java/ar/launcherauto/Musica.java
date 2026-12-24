package ar.launcherauto;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.SystemClock;
import android.view.KeyEvent;

import java.util.List;

import ar.launcherauto.motor.Motor;

/** Lee qué está sonando, en Spotify o en cualquier otra app, y maneja la pausa y los cambios. */
final class Musica {
    private final Context c;
    private final ComponentName escucha;
    private MediaController actual;

    Musica(Context c) {
        this.c = c;
        escucha = new ComponentName(c, "ar.launcherauto.EscuchaMusica");
        boolean hay = true;
        try {
            c.getPackageManager().getServiceInfo(escucha, 0);
        } catch (PackageManager.NameNotFoundException e) {
            hay = false;
        }
        conPermiso = hay;
    }

    /** Falso en la versión del teléfono, que no pide el acceso a notificaciones. */
    final boolean conPermiso;

    // Spotify avisa por su cuenta qué suena, sin permisos, si está activado en su configuración
    private static final String SPOTIFY = "com.spotify.music";
    private String tema, autor = "";
    private boolean toca, escuchando;
    private int largoMs, posMs;
    private long cuando;
    private final BroadcastReceiver avisos = new BroadcastReceiver() {
        @Override public void onReceive(Context x, Intent i) {
            if (i.hasExtra("track")) {
                tema = i.getStringExtra("track");
                autor = i.getStringExtra("artist");
                largoMs = i.getIntExtra("length", 0);
            }
            if (i.hasExtra("playing")) toca = i.getBooleanExtra("playing", false);
            if (i.hasExtra("playbackPosition")) posMs = i.getIntExtra("playbackPosition", 0);
            else if (i.hasExtra("track")) posMs = 0;
            cuando = SystemClock.elapsedRealtime();
        }
    };

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    void escuchar(boolean si) {
        if (conPermiso || si == escuchando) return;
        escuchando = si;
        if (!si) { c.unregisterReceiver(avisos); return; }
        IntentFilter f = new IntentFilter(SPOTIFY + ".metadatachanged");
        f.addAction(SPOTIFY + ".playbackstatechanged");
        c.registerReceiver(avisos, f);
    }

    boolean haySpotify() { return tema != null; }

    boolean permiso() {
        try {
            sesiones();
            return true;
        } catch (SecurityException e) {
            return false;
        }
    }

    private List<MediaController> sesiones() {
        return ((MediaSessionManager) c.getSystemService(Context.MEDIA_SESSION_SERVICE)).getActiveSessions(escucha);
    }

    private static boolean suena(MediaController m) {
        PlaybackState s = m.getPlaybackState();
        return s != null && s.getState() == PlaybackState.STATE_PLAYING;
    }

    void leer(Motor m, Pintor p) {
        actual = null;
        try {
            for (MediaController k : sesiones()) if (actual == null || suena(k) && !suena(actual)) actual = k;
        } catch (SecurityException e) {
            if (tema != null) {
                m.cancion = tema;
                m.artista = autor == null ? "" : autor;
                m.sonando = toca;
                m.avance = largoMs > 0 ? Math.max(0, Math.min(1, (posMs + (toca ? SystemClock.elapsedRealtime() - cuando : 0)) / (double) largoMs)) : -1;
                p.disco = null;
                return;
            }
            m.cancion = "Conectar la música";
            m.artista = conPermiso ? "Tocá acá para ver la canción y la tapa" : "Tocá acá para ver la canción";
            m.sonando = ((AudioManager) c.getSystemService(Context.AUDIO_SERVICE)).isMusicActive();
            m.avance = -1;
            p.disco = null;
            return;
        }
        MediaMetadata d = actual == null ? null : actual.getMetadata();
        String t = d == null ? null : d.getString(MediaMetadata.METADATA_KEY_TITLE);
        if (t == null || t.isEmpty()) {
            m.cancion = "Sin música";
            m.artista = "Poné una canción y aparece acá";
            m.sonando = false;
            m.avance = -1;
            p.disco = null;
            return;
        }
        String a = d.getString(MediaMetadata.METADATA_KEY_ARTIST);
        m.cancion = t;
        m.artista = a == null ? "" : a;
        m.sonando = suena(actual);
        Bitmap b = d.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (b == null) b = d.getBitmap(MediaMetadata.METADATA_KEY_ART);
        if (b == null) b = d.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
        p.disco = b;
        PlaybackState s = actual.getPlaybackState();
        long largo = d.getLong(MediaMetadata.METADATA_KEY_DURATION);
        m.avance = -1;
        if (s != null && largo > 0) {
            double pos = s.getPosition();
            if (m.sonando) pos += (SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime()) * s.getPlaybackSpeed();
            m.avance = Math.max(0, Math.min(1, pos / largo));
        }
    }

    /** Manda la tecla a la app que suena; sin permiso, Android elige la última que se usó. */
    void tecla(int k) {
        KeyEvent a = new KeyEvent(KeyEvent.ACTION_DOWN, k), b = new KeyEvent(KeyEvent.ACTION_UP, k);
        if (actual != null) {
            actual.dispatchMediaButtonEvent(a);
            actual.dispatchMediaButtonEvent(b);
        } else {
            AudioManager m = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            m.dispatchMediaKeyEvent(a);
            m.dispatchMediaKeyEvent(b);
        }
    }

    /** Abre la app que está sonando. */
    void abrir() {
        Intent i = c.getPackageManager().getLaunchIntentForPackage(actual == null ? SPOTIFY : actual.getPackageName());
        if (i != null) c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
}
