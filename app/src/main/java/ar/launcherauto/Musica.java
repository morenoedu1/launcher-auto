package ar.launcherauto;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.KeyEvent;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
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
            m.sonando = actual != null && suena(actual);
            if (m.sonando || !recordar(m, p)) {
                m.cancion = m.sonando ? nombre(actual.getPackageName()) : "Sin música";
                m.artista = m.sonando ? "" : "Poné una canción y aparece acá";
                m.avance = -1;
                p.disco = null;
            }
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
        guardar(t, m.artista, actual.getPackageName(), m.avance, b);
    }

    // ---- el último tema, para seguir después de apagar el auto ----
    private String guardado = "";
    private long cuandoGuarde;
    private boolean conTapa;
    private Bitmap ultimaTapa;

    private SharedPreferences datos() { return c.getSharedPreferences("musica", Context.MODE_PRIVATE); }
    private File archivoTapa() { return new File(c.getFilesDir(), "ultima-tapa.jpg"); }

    private void guardar(String t, String a, String app, double avance, Bitmap b) {
        long ahora = SystemClock.elapsedRealtime();
        String k = t + "|" + a + "|" + app;
        boolean otro = !k.equals(guardado);
        if (!otro && ahora - cuandoGuarde < 10000 && (conTapa || b == null)) return;
        if (otro) conTapa = false;
        guardado = k;
        cuandoGuarde = ahora;
        datos().edit().putString("tema", t).putString("autor", a).putString("app", app).putFloat("avance", (float) avance).apply();
        if (conTapa) return;
        ultimaTapa = b; // la tapa suele llegar un poco después que el nombre
        File f = archivoTapa();
        if (b == null) {
            f.delete();
            return;
        }
        conTapa = true;
        new Thread(() -> {
            File n = new File(f.getPath() + ".nuevo");
            try (FileOutputStream o = new FileOutputStream(n)) {
                float e = Math.min(1, 400f / Math.max(b.getWidth(), b.getHeight()));
                Bitmap.createScaledBitmap(b, Math.max(1, Math.round(b.getWidth() * e)), Math.max(1, Math.round(b.getHeight() * e)), true).compress(Bitmap.CompressFormat.JPEG, 88, o);
            } catch (IOException | RuntimeException x) {
                Log.w("Musica", x);
                return;
            }
            if (k.equals(guardado) && !n.renameTo(f)) Log.w("Musica", "no se guardó la tapa");
        }).start();
    }

    /** Muestra el último tema, en pausa. Falso si nunca hubo. */
    private boolean recordar(Motor m, Pintor p) {
        SharedPreferences d = datos();
        String t = d.getString("tema", null);
        if (t == null) return false;
        if (ultimaTapa == null && archivoTapa().exists()) ultimaTapa = BitmapFactory.decodeFile(archivoTapa().getPath());
        m.cancion = t;
        m.artista = d.getString("autor", "");
        m.avance = d.getFloat("avance", -1);
        m.sonando = false;
        p.disco = ultimaTapa;
        return true;
    }

    private String nombre(String app) {
        try {
            PackageManager pm = c.getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(app, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return "Música";
        }
    }

    private MediaController sesion(String app) {
        try {
            for (MediaController k : sesiones()) if (k.getPackageName().equals(app)) return k;
        } catch (SecurityException e) {
            return null;
        }
        return null;
    }

    private final Handler h = new Handler(Looper.getMainLooper());

    /**
     * Despierta la última app de música y le pide que siga. Primero con la tecla de play, como un auricular; si no
     * arranca, la abre, le da play y vuelve.
     */
    private void seguir(String app) {
        Log.i("Musica", "seguir con " + app);
        tecla(app, KeyEvent.KEYCODE_MEDIA_PLAY);
        h.postDelayed(() -> {
            MediaController k = sesion(app);
            if (k != null && suena(k)) return;
            if (k != null) k.getTransportControls().play();
            h.postDelayed(() -> {
                MediaController q = sesion(app);
                if (q != null && suena(q)) return;
                Intent i = c.getPackageManager().getLaunchIntentForPackage(app);
                if (i == null) return;
                Log.i("Musica", "abro " + app);
                c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                esperar(app, 0);
            }, 2500);
        }, 2500);
    }

    private void esperar(String app, int vez) {
        h.postDelayed(() -> {
            MediaController k = sesion(app);
            if (k != null && !suena(k)) k.getTransportControls().play();
            else if (k != null) {
                c.startActivity(new Intent(c, Principal.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            }
            if (vez < 6) esperar(app, vez + 1);
        }, 2000);
    }

    /** Directo al receptor de esa app, aunque no esté abierta. */
    private void tecla(String app, int k) {
        Intent i = new Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(app);
        for (ResolveInfo r : c.getPackageManager().queryBroadcastReceivers(i, 0)) {
            ComponentName n = new ComponentName(r.activityInfo.packageName, r.activityInfo.name);
            for (int a : new int[]{KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP})
                c.sendOrderedBroadcast(new Intent(Intent.ACTION_MEDIA_BUTTON).setComponent(n).addFlags(Intent.FLAG_RECEIVER_FOREGROUND | Intent.FLAG_INCLUDE_STOPPED_PACKAGES).putExtra(Intent.EXTRA_KEY_EVENT, new KeyEvent(a, k)), null);
            return;
        }
    }

    /** La app del último tema, si no hay nada abierto que sepa qué estaba sonando. */
    private String pendiente() {
        if (!conPermiso || actual != null && (suena(actual) || actual.getMetadata() != null && actual.getMetadata().getString(MediaMetadata.METADATA_KEY_TITLE) != null)) return null;
        return permiso() ? datos().getString("app", null) : null;
    }

    /** Manda la tecla a la app que suena; sin permiso, Android elige la última que se usó. */
    void tecla(int k) {
        String app = pendiente();
        if (app != null) {
            seguir(app);
            return;
        }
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
        Intent i = c.getPackageManager().getLaunchIntentForPackage(pendiente() != null ? pendiente() : actual == null ? SPOTIFY : actual.getPackageName());
        if (i != null) c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
}
