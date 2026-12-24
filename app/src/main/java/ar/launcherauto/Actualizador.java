package ar.launcherauto;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Busca versiones nuevas en GitHub, las baja y le pide a Android que las instale. */
final class Actualizador {
    private static final String LISTA = "https://api.github.com/repos/morenoedu1/launcher-auto/releases?per_page=40", HECHO = "ar.launcherauto.INSTALADO";

    static final class Version {
        String nombre, enlace;
        long largo;
    }

    interface Respuesta { void lista(Version nueva, String error); }

    private final Activity a;
    private final Handler h = new Handler(Looper.getMainLooper());
    private AlertDialog cartel;
    private boolean bajando;
    private final BroadcastReceiver resultado = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            int s = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            if (s == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                cerrar();
                a.startActivity(i.<Intent>getParcelableExtra(Intent.EXTRA_INTENT));
            } else if (s != PackageInstaller.STATUS_SUCCESS && s != PackageInstaller.STATUS_FAILURE_ABORTED) {
                aviso("No se pudo instalar", i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
            }
        }
    };

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    Actualizador(Activity a) {
        this.a = a;
        if (Build.VERSION.SDK_INT >= 33) a.registerReceiver(resultado, new IntentFilter(HECHO), Context.RECEIVER_NOT_EXPORTED);
        else a.registerReceiver(resultado, new IntentFilter(HECHO));
    }

    void terminar() {
        a.unregisterReceiver(resultado);
        cerrar();
    }

    private void cerrar() {
        if (cartel != null) cartel.dismiss();
        cartel = null;
    }

    private void aviso(String titulo, String texto) {
        cerrar();
        if (!a.isFinishing()) cartel = new AlertDialog.Builder(a).setTitle(titulo).setMessage(texto).setPositiveButton("Listo", null).show();
    }

    static String actual(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "0";
        }
    }

    private static int numero(String v) { return Integer.parseInt(v.substring(v.lastIndexOf('.') + 1)); }

    private static HttpURLConnection abrir(String u) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent", "launcher-auto");
        return c;
    }

    /** Busca una versión más nueva que la instalada. Contesta en el hilo de la pantalla. */
    void buscar(String mapaGuardado, Respuesta r) {
        boolean estereo = new Musica(a).conPermiso;
        int mia = numero(actual(a));
        new Thread(() -> {
            Version v = null;
            String error = null;
            try {
                HttpURLConnection c = abrir(LISTA);
                int s = c.getResponseCode();
                if (s == 404) throw new IOException("El repositorio de GitHub todavía es privado, así que el launcher no puede ver las versiones nuevas.");
                if (s != 200) throw new IOException("GitHub contestó con el error " + s + ". Probá más tarde.");
                ByteArrayOutputStream b = new ByteArrayOutputStream();
                try (InputStream e = c.getInputStream()) {
                    byte[] t = new byte[16384];
                    for (int n; (n = e.read(t)) > 0; ) b.write(t, 0, n);
                }
                v = elegir(new String(b.toByteArray(), StandardCharsets.UTF_8), mia, estereo, mapaGuardado);
            } catch (Exception e) {
                Log.w("Actualizar", e);
                error = e instanceof java.net.UnknownHostException || e instanceof java.net.SocketTimeoutException ? "No hay internet. Conectá el estéreo y probá de nuevo." : e.getMessage();
            }
            Version f = v;
            String g = error;
            h.post(() -> { if (!a.isFinishing()) r.lista(f, g); });
        }).start();
    }

    static Version elegir(String json, int mia, boolean estereo, String mapaGuardado) throws Exception {
        JSONArray l = new JSONArray(json);
        Version v = null;
        int mejor = mia;
        for (int i = 0; i < l.length(); i++) {
            JSONObject o = l.getJSONObject(i);
            String t = o.getString("tag_name");
            if (!t.matches("v\\d+\\.\\d+\\.\\d+") || o.optBoolean("draft") || numero(t) <= mejor) continue;
            Matcher m = Pattern.compile("mapa:([0-9a-f]+)").matcher(o.optString("body"));
            // si las calles son las mismas que ya están guardadas, alcanza con la descarga chica
            boolean chica = m.find() && m.group(1).equals(mapaGuardado);
            String busco = (estereo ? "launcher-estereo" : "launcher-telefono") + (chica ? "-sin-mapa" : "") + ".apk";
            JSONArray as = o.getJSONArray("assets");
            for (int j = 0; j < as.length(); j++) {
                JSONObject x = as.getJSONObject(j);
                if (!x.getString("name").equals(busco)) continue;
                v = new Version();
                v.nombre = t.substring(1);
                v.enlace = x.getString("browser_download_url");
                v.largo = x.getLong("size");
                mejor = numero(t);
            }
        }
        return v;
    }

    static String peso(long b) { return b > 1500000 ? Math.round(b / 1e6) + " MB" : Math.max(1, Math.round(b / 1e3)) + " KB"; }

    void instalar(Version v) {
        if (bajando) return;
        if (!a.getPackageManager().canRequestPackageInstalls()) {
            cerrar();
            cartel = new AlertDialog.Builder(a).setTitle("Falta un permiso").setMessage("Android pide que autorices al launcher a instalar sus actualizaciones. Activalo en la pantalla que sigue, volvé y tocá Actualizar otra vez.")
                    .setNegativeButton("Ahora no", null).setPositiveButton("Ir al permiso", (d, w) -> {
                        try {
                            a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + a.getPackageName())));
                        } catch (Exception e) {
                            aviso("Este equipo no muestra esa pantalla", "Bajá la versión nueva desde GitHub e instalala a mano.");
                        }
                    }).show();
            return;
        }
        bajando = true;
        cerrar();
        cartel = new AlertDialog.Builder(a).setTitle("Actualizando").setMessage("Bajando " + peso(v.largo) + "…").setCancelable(false).show();
        new Thread(() -> {
            PackageInstaller p = a.getPackageManager().getPackageInstaller();
            int id = -1;
            try {
                PackageInstaller.SessionParams q = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                q.setAppPackageName(a.getPackageName());
                q.setSize(v.largo);
                id = p.createSession(q);
                try (PackageInstaller.Session s = p.openSession(id)) {
                    HttpURLConnection c = abrir(v.enlace);
                    if (c.getResponseCode() != 200) throw new IOException("GitHub contestó con el error " + c.getResponseCode());
                    try (InputStream e = c.getInputStream(); OutputStream o = s.openWrite("launcher", 0, v.largo)) {
                        byte[] t = new byte[65536];
                        long va = 0;
                        int dicho = -1;
                        for (int n; (n = e.read(t)) > 0; ) {
                            o.write(t, 0, n);
                            va += n;
                            int por = (int) (va * 100 / v.largo);
                            if (por != dicho) {
                                dicho = por;
                                h.post(() -> { if (cartel != null) cartel.setMessage("Bajando " + peso(v.largo) + ": " + por + " %"); });
                            }
                        }
                        if (va != v.largo) throw new IOException("La descarga se cortó. Probá de nuevo.");
                        s.fsync(o);
                    }
                    Intent i = new Intent(HECHO).setPackage(a.getPackageName());
                    s.commit(PendingIntent.getBroadcast(a, id, i, PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0)).getIntentSender());
                }
            } catch (Exception e) {
                Log.w("Actualizar", e);
                if (id >= 0) try { p.abandonSession(id); } catch (Exception x) { Log.w("Actualizar", x); }
                h.post(() -> aviso("No se pudo actualizar", e.getMessage() == null ? "Se cortó la conexión." : e.getMessage()));
            } finally {
                bajando = false;
            }
        }).start();
    }
}
