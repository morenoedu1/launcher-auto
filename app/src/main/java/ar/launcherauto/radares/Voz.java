package ar.launcherauto.radares;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.Log;

import java.util.Locale;
import java.util.function.BooleanSupplier;

/** Habla bajando un momento la música. Si el teléfono no tiene voz en español, hace un pitido. */
final class Voz {
    private final BooleanSupplier callado;
    private final AudioManager audio;
    private final AudioFocusRequest foco;
    private final TextToSpeech tts;
    private boolean lista, sinVoz;
    private String pendiente = "Avisos de radares prendidos.";

    /** callado se consulta cada vez, justo antes de sonar. */
    Voz(Context c, BooleanSupplier callado) {
        this.callado = callado;
        audio = c.getSystemService(AudioManager.class);
        AudioAttributes como = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
        foco = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(como).build();
        tts = new TextToSpeech(c, r -> preparar(r, como));
    }

    private void preparar(int resultado, AudioAttributes como) {
        sinVoz = resultado != TextToSpeech.SUCCESS || !idioma();
        if (sinVoz) {
            Log.w("Radares", "Sin voz en español: aviso con pitidos");
        } else {
            tts.setAudioAttributes(como);
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override
                public void onStart(String id) { }

                @Override
                public void onDone(String id) {
                    if (!tts.isSpeaking()) audio.abandonAudioFocusRequest(foco);
                }

                @Override
                @SuppressWarnings("deprecation")
                public void onError(String id) {
                    audio.abandonAudioFocusRequest(foco);
                }
            });
        }
        lista = true;
        if (pendiente != null) decir(pendiente);
        pendiente = null;
    }

    private boolean idioma() {
        for (Locale l : new Locale[]{new Locale("es", "AR"), new Locale("es", "US"), new Locale("es", "MX"), new Locale("es")}) {
            if (tts.setLanguage(l) >= TextToSpeech.LANG_AVAILABLE) return true;
        }
        return false;
    }

    void decir(String texto) {
        if (!lista) {
            pendiente = texto;
        } else if (callado.getAsBoolean()) {
            Log.i("Radares", "callado: " + texto);
        } else if (sinVoz) {
            ToneGenerator t = new ToneGenerator(AudioManager.STREAM_MUSIC, 100);
            t.startTone(ToneGenerator.TONE_PROP_BEEP2, 600);
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(t::release, 1000);
        } else {
            audio.requestAudioFocus(foco);
            // El aviso nuevo corta al anterior: el más cercano es el que importa.
            tts.speak(texto, TextToSpeech.QUEUE_FLUSH, null, "aviso");
        }
    }

    void cerrar() {
        tts.stop();
        tts.shutdown();
        audio.abandonAudioFocusRequest(foco);
    }
}
