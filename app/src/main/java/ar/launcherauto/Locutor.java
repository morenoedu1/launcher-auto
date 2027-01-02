package ar.launcherauto;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.media.SoundPool;
import android.media.audiofx.LoudnessEnhancer;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.List;

import ar.launcherauto.radares.nucleo.Frases;

/**
 * Todo lo que suena: las indicaciones, los avisos de radares y la campanita de exceso de velocidad. Usa grabaciones
 * que vienen en la app y baja un momento la música. Es uno solo para que nunca hablen dos cosas a la vez.
 */
final class Locutor {
    static final int VIAJE = 0, RADAR = 1;
    private static final float[] VOLUMENES = {0, .3f, .6f, 1};

    private static final class Frase {
        final String archivo;
        final int tipo;

        Frase(String archivo, int tipo) {
            this.archivo = archivo;
            this.tipo = tipo;
        }
    }

    private static Locutor uno;

    static synchronized Locutor de(Context c) {
        if (uno == null) uno = new Locutor(c.getApplicationContext());
        return uno;
    }

    private final Context c;
    private final AudioManager audio;
    private final AudioAttributes como = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
    private final AudioFocusRequest foco, pausa;
    private AudioFocusRequest tengo;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final ArrayDeque<Frase> cola = new ArrayDeque<>();
    private Frase ahora;
    private MediaPlayer m;

    private Locutor(Context c) {
        this.c = c;
        audio = c.getSystemService(AudioManager.class);
        foco = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(como).build();
        pausa = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(como).build();
        campanas = new SoundPool.Builder().setMaxStreams(3).setAudioAttributes(como).build();
        try (AssetFileDescriptor a = c.getAssets().openFd("sonidos/campana_pasado.wav"); AssetFileDescriptor b = c.getAssets().openFd("sonidos/pip.wav")) {
            campana = campanas.load(a, 1);
            pip = campanas.load(b, 1);
        } catch (IOException e) {
            Log.w("Indicaciones", "No sonó la campanita", e);
        }
    }

    /** El de las indicaciones, de 0 a 3. */
    static int volumen(Context c) { return Math.max(0, Math.min(3, c.getSharedPreferences("launcher", Context.MODE_PRIVATE).getInt("volumen", 2))); }

    static boolean radaresHablados(Context c) { return c.getSharedPreferences("launcher", Context.MODE_PRIVATE).getBoolean("radaresHablados", true); }

    /** Para los avisos y las indicaciones. Android no deja elegir cuánto baja la música: o la baja él, o se pausa y sigue sola al terminar. */
    static boolean pausaMusica(Context c) { return c.getSharedPreferences("launcher", Context.MODE_PRIVATE).getBoolean("radaresPausan", true); }

    /** Metros que se adelantan todos los avisos, porque la posición del GPS llega tarde. */
    static int adelanto(Context c) { return c.getSharedPreferences("launcher", Context.MODE_PRIVATE).getInt("adelanto", 30); }

    /** Cuánto más fuerte que lo normal habla: 0, 1 o 2. Vale para los radares, y para las indicaciones si están en alto. */
    static int fuerza(Context c) { return Math.max(0, Math.min(2, c.getSharedPreferences("launcher", Context.MODE_PRIVATE).getInt("radaresFuerza", 1))); }

    private void pedir(AudioFocusRequest r) {
        h.removeCallbacks(soltarYa);
        AudioFocusRequest antes = tengo;
        tengo = r;
        audio.requestAudioFocus(r);
        if (antes != null && antes != r) audio.abandonAudioFocusRequest(antes);
    }

    void indicar(List<String> frases) {
        if (!frases.isEmpty() && volumen(c) > 0) decir(VIAJE, frases, "voz/%s.ogg");
        if (!frases.isEmpty()) Log.i("Indicaciones", String.join(" ", frases));
    }

    /** Segundos desde que se pide cada aviso, a 500, 300, 150 y 50 metros, hasta que se termina de oír el número. */
    double[] habla() {
        if (!radaresHablados(c)) return new double[]{.4, .4, .4, .4};
        return new double[]{.2 + dura("sonidos/campana1.wav") + dura("voz/radar_500.ogg"), .45 + dura("voz/faltan_300.ogg"), .45 + dura("voz/faltan_150.ogg"), .45 + dura("voz/faltan_50.ogg")};
    }

    private double dura(String archivo) {
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try (AssetFileDescriptor a = c.getAssets().openFd(archivo)) {
            r.setDataSource(a.getFileDescriptor(), a.getStartOffset(), a.getLength());
            return Integer.parseInt(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)) / 1000.;
        } catch (IOException | RuntimeException e) {
            Log.w("Indicaciones", "No pude medir " + archivo);
            return 1.2;
        } finally {
            try { r.release(); } catch (Exception e) { Log.w("Indicaciones", e); }
        }
    }

    /** Justo en el radar: pip pip pip, y nada más. */
    void pasando() {
        Log.i("Indicaciones", "radar: pip pip pip");
        h.post(() -> {
            sacar(RADAR);
            if (tengo == null) pedir(foco);
            campanas.play(pip, 1, 1, 2, 0, 1);
            h.postDelayed(() -> { if (ahora == null) empezar(); }, 900);
        });
    }

    /** La frase, con una campanita antes si es el primer aviso; o sólo campanitas: una, dos o tres según lo cerca que esté. */
    void radar(String texto) {
        if (radaresHablados(c)) {
            List<String> l = Frases.clips(texto);
            Log.i("Indicaciones", "radar: " + String.join(" ", l));
            h.post(() -> {
                sacar(RADAR);
                for (int i = l.size() - 1; i >= 0; i--) cola.addFirst(new Frase("voz/" + l.get(i) + ".ogg", RADAR));
                if (!texto.startsWith("A ") && !texto.matches("\\S+ a (50|100|150|200) metros.*") && !sonando) cola.addFirst(new Frase("sonidos/campana1.wav", RADAR));
                empezar();
            });
        } else decir(RADAR, Collections.singletonList("campana" + Frases.toques(texto)), "sonidos/%s.wav");
    }

    void radaresPrendidos() {
        if (radaresHablados(c)) decir(RADAR, Collections.singletonList("prendidos"), "voz/%s.ogg");
        else decir(RADAR, Collections.singletonList("campana1"), "sonidos/%s.wav");
    }

    /** Lo nuevo reemplaza a lo que quedaba del mismo tipo, y espera a que termine lo del otro. */
    private void decir(int tipo, List<String> nombres, String donde) {
        h.post(() -> {
            sacar(tipo);
            for (String n : nombres) cola.add(new Frase(String.format(donde, n), tipo));
            empezar();
        });
    }

    void callar(int tipo) {
        h.post(() -> {
            sacar(tipo);
            empezar();
        });
    }

    private void sacar(int tipo) {
        cola.removeIf(f -> f.tipo == tipo);
        if (ahora == null || ahora.tipo != tipo) return;
        ahora = null;
        if (m != null) m.release();
        m = null;
    }

    private void empezar() {
        if (ahora != null) return;
        // a la música le lleva un instante callarse: sin esta espera se pierde la primera palabra
        if (tengo != pausa && !cola.isEmpty() && cola.peek().archivo.startsWith("voz/") && pausaMusica(c)) {
            pedir(pausa);
            h.postDelayed(() -> { if (ahora == null) seguir(); }, 350);
        } else seguir();
    }

    private void seguir() {
        Frase f = ahora = cola.poll();
        if (f != null) ultimo = f.tipo;
        if (f == null) {
            soltar();
            return;
        }
        pedir(pausaMusica(c) ? pausa : foco);
        MediaPlayer n = new MediaPlayer();
        m = n;
        try (AssetFileDescriptor a = c.getAssets().openFd(f.archivo)) {
            n.setAudioAttributes(como);
            n.setDataSource(a.getFileDescriptor(), a.getStartOffset(), a.getLength());
            float v = f.tipo == RADAR ? 1 : VOLUMENES[volumen(c)];
            n.setVolume(v, v);
            if (v == 1 && f.archivo.startsWith("voz/") && fuerza(c) > 0) reforzar(n);
            n.setOnCompletionListener(x -> {
                x.release();
                soltarRefuerzo();
                if (m == x) { m = null; seguir(); }
            });
            n.setOnErrorListener((x, q, e) -> {
                Log.w("Indicaciones", "No sonó " + f.archivo + ": " + q + " " + e);
                return false;
            });
            n.prepare();
            n.start();
        } catch (IOException | IllegalStateException e) {
            Log.w("Indicaciones", "No sonó " + f.archivo, e);
            n.release();
            m = null;
            seguir();
        }
    }

    private LoudnessEnhancer refuerzo;

    private void reforzar(MediaPlayer n) {
        soltarRefuerzo();
        try {
            refuerzo = new LoudnessEnhancer(n.getAudioSessionId());
            refuerzo.setTargetGain(fuerza(c) * 600);
            refuerzo.setEnabled(true);
        } catch (RuntimeException e) {
            Log.w("Indicaciones", "este equipo no deja reforzar la voz");
        }
    }

    private void soltarRefuerzo() {
        if (refuerzo != null) refuerzo.release();
        refuerzo = null;
    }

    private void soltar() {
        soltarRefuerzo();
        if (ahora != null) return;
        if (sonando) { if (tengo == pausa) pedir(foco); return; } // la campanita sigue: que vuelva la música, baja
        // los avisos de radar vienen seguidos: que la música no arranque y se corte entre uno y otro
        if (tengo == pausa && ultimo == RADAR) {
            h.removeCallbacks(soltarYa);
            h.postDelayed(soltarYa, 1500);
        } else dejarFoco();
    }

    private int ultimo;
    private final Runnable soltarYa = this::soltarSiCallo;

    private void soltarSiCallo() { if (ahora == null && !sonando) dejarFoco(); }

    private void dejarFoco() {
        if (tengo != null) audio.abandonAudioFocusRequest(tengo);
        tengo = null;
    }

    // ---- la campanita de ir pasado de velocidad ----
    private final SoundPool campanas;
    private int campana, pip, cada, toques;
    private long hasta;
    private boolean sonando;
    private final Runnable otro = this::repetir;

    /** Campanita repetida cada tantos milisegundos; 0 la corta. Si dejan de llamarla, se calla sola. */
    void alarma(int ms) {
        h.post(() -> {
            cada = ms;
            hasta = SystemClock.elapsedRealtime() + 2600;
            if (ms > 0 && !sonando) {
                sonando = true;
                toques = 0;
                if (ahora == null) pedir(foco);
                repetir();
            }
        });
    }

    private void repetir() {
        if (cada == 0 || SystemClock.elapsedRealtime() > hasta) {
            sonando = false;
            soltar();
            return;
        }
        if (ahora == null) { // mientras se habla, no suena
            // empieza bajito y llega a todo el volumen al sexto toque
            float v = Math.min(1, .25f + .15f * toques++);
            campanas.play(campana, v, v, 1, 0, 1);
        }
        h.postDelayed(otro, cada);
    }
}
