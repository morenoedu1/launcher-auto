package ar.launcherauto;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.List;

/** Dice las indicaciones con grabaciones que vienen en la app, bajando un momento la música. */
final class Locutor {
    static final float[] VOLUMENES = {0, .3f, .6f, 1};
    private final Context c;
    private final AudioManager audio;
    private final AudioAttributes como = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
    private final AudioFocusRequest foco;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final ArrayDeque<String> cola = new ArrayDeque<>();
    private MediaPlayer m;

    Locutor(Context c) {
        this.c = c.getApplicationContext();
        audio = c.getSystemService(AudioManager.class);
        foco = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(como).build();
    }

    static int volumen(Context c) { return Math.max(0, Math.min(3, c.getSharedPreferences("launcher", Context.MODE_PRIVATE).getInt("volumen", 2))); }

    /** Desde cualquier hilo. Lo nuevo corta lo que se estaba diciendo. */
    void decir(List<String> frases) {
        if (frases.isEmpty()) return;
        Log.i("Indicaciones", String.join(" ", frases));
        h.post(() -> {
            callar();
            if (volumen(c) == 0) return;
            cola.addAll(frases);
            audio.requestAudioFocus(foco);
            seguir();
        });
    }

    private void seguir() {
        String f = cola.poll();
        if (f == null) {
            callar();
            return;
        }
        MediaPlayer n = new MediaPlayer();
        m = n;
        try (AssetFileDescriptor a = c.getAssets().openFd("voz/" + f + ".ogg")) {
            n.setAudioAttributes(como);
            n.setDataSource(a.getFileDescriptor(), a.getStartOffset(), a.getLength());
            float v = VOLUMENES[volumen(c)];
            n.setVolume(v, v);
            n.setOnCompletionListener(x -> {
                x.release();
                if (m == x) { m = null; seguir(); }
            });
            n.setOnErrorListener((x, q, e) -> {
                Log.w("Indicaciones", "No sonó " + f + ": " + q + " " + e);
                return false;
            });
            n.prepare();
            n.start();
        } catch (IOException | IllegalStateException e) {
            Log.w("Indicaciones", "No sonó " + f, e);
            n.release();
            m = null;
            seguir();
        }
    }

    void callar() {
        cola.clear();
        if (m != null) m.release();
        m = null;
        audio.abandonAudioFocusRequest(foco);
    }
}
