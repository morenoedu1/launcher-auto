package ar.launcherauto;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import android.util.Log;
import android.widget.Toast;

import java.util.Locale;

/** Habla bajando un momento la música. Si el equipo no puede hablar en español, avisa con pitidos. */
final class Voz {
    private final Context c;
    private final AudioManager audio;
    private final AudioFocusRequest foco;
    private final TextToSpeech tts;
    private final Handler h = new Handler(Looper.getMainLooper());
    private boolean lista, sinVoz, cerrada;
    private int cuantos, pedido;
    /** Si la voz no arrancó enseguida, no esperamos más. */
    private final Runnable tarde = () -> {
        Log.w("Radares", "La voz no arrancó: pitidos");
        pitar(cuantos);
    };

    Voz(Context c) {
        this.c = c;
        audio = c.getSystemService(AudioManager.class);
        AudioAttributes como = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
        foco = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(como).build();
        tts = new TextToSpeech(c, r -> h.post(() -> preparar(r, como)));
    }

    private void preparar(int resultado, AudioAttributes como) {
        if (cerrada) return;
        sinVoz = resultado != TextToSpeech.SUCCESS || !idioma();
        lista = true;
        if (sinVoz) {
            Log.w("Radares", "Sin voz en español: aviso con pitidos");
            Toast.makeText(c, "Este equipo no tiene voz en español: los radares se avisan con pitidos", Toast.LENGTH_LONG).show();
            pitar(1);
            return;
        }
        tts.setAudioAttributes(como);
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) { h.removeCallbacks(tarde); }
            @Override public void onDone(String id) { h.post(() -> { if (id.equals("" + pedido)) audio.abandonAudioFocusRequest(foco); }); }
            @Override public void onError(String id) {
                h.post(() -> {
                    if (!id.equals("" + pedido)) return;
                    h.removeCallbacks(tarde);
                    pitar(cuantos);
                });
            }
        });
        decir("Avisos de radares prendidos.", 1);
    }

    private boolean idioma() {
        for (Locale l : new Locale[]{new Locale("es", "AR"), new Locale("es", "US"), new Locale("es", "MX"), new Locale("es", "ES"), new Locale("es")}) {
            if (tts.setLanguage(l) < TextToSpeech.LANG_AVAILABLE) continue;
            Voice v = tts.getVoice();
            if (v == null || v.getFeatures() == null || !v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)) return true;
        }
        return false;
    }

    void decir(String texto, int pitidos) {
        h.removeCallbacks(tarde);
        cuantos = pitidos;
        if (!lista || sinVoz) { pitar(pitidos); return; }
        audio.requestAudioFocus(foco);
        h.postDelayed(tarde, 2500);
        // el aviso nuevo corta al anterior: el más cercano es el que importa
        if (tts.speak(texto, TextToSpeech.QUEUE_FLUSH, null, "" + ++pedido) != TextToSpeech.SUCCESS) {
            h.removeCallbacks(tarde);
            pitar(pitidos);
        }
    }

    private void pitar(int n) {
        if (cerrada) return;
        audio.requestAudioFocus(foco);
        ToneGenerator t;
        try {
            t = new ToneGenerator(AudioManager.STREAM_MUSIC, 100);
        } catch (RuntimeException e) {
            Log.w("Radares", "No se pudo pitar", e);
            return;
        }
        for (int i = 0; i < n; i++) h.postDelayed(() -> t.startTone(ToneGenerator.TONE_DTMF_9, 260), 150 + i * 430L);
        h.postDelayed(() -> {
            t.release();
            audio.abandonAudioFocusRequest(foco);
        }, 500 + n * 430L);
    }

    void cerrar() {
        cerrada = true;
        h.removeCallbacks(tarde);
        tts.stop();
        tts.shutdown();
        audio.abandonAudioFocusRequest(foco);
    }
}
