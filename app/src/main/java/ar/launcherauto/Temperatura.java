package ar.launcherauto;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.provider.Settings;
import android.util.Log;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** La temperatura de afuera que mide el auto, como la publica el estéreo para su barra de arriba. */
final class Temperatura extends BroadcastReceiver {
    private static final String NWD = "com.nwd.android.ACTION_STATUSBAR_STRING", CANBUS = "com.canbus.temperature", AJUSTE = "car_config_out_temp";
    private static final long VIEJA = 3 * 3600000L;
    private static final Pattern GRADOS = Pattern.compile("(-?\\d{1,3})(?:[.,]\\d+)?\\s*(℃|°\\s*C?|º\\s*C?|℉|°\\s*F)");

    private final Context c;
    private final SharedPreferences datos;
    private String crudo = "nada todavía";

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    Temperatura(Context c, SharedPreferences datos) {
        this.c = c;
        this.datos = datos;
        IntentFilter f = new IntentFilter(NWD);
        f.addAction(CANBUS);
        c.registerReceiver(this, f);
    }

    void terminar() { c.unregisterReceiver(this); }

    @Override public void onReceive(Context x, Intent i) {
        Object o = i.getExtras() == null ? null : i.getExtras().get(NWD.equals(i.getAction()) ? "extra_string" : "temperature");
        if (o == null) return;
        crudo = o.toString();
        Log.i("Temperatura", "llegó: " + crudo);
        anotar(CANBUS.equals(i.getAction()) && crudo.matches("-?\\d+([.,]\\d+)?") ? crudo + "°" : crudo);
    }

    private void anotar(String s) {
        Integer g = leer(s);
        if (g != null) datos.edit().putInt("temperatura", g).putLong("temperaturaCuando", System.currentTimeMillis()).apply();
    }

    static Integer leer(String s) {
        Matcher m = GRADOS.matcher(s);
        if (!m.find()) return null;
        int g = Integer.parseInt(m.group(1));
        if (m.group(2).contains("F") || m.group(2).equals("℉")) g = Math.round((g - 32) / 1.8f);
        return g < -40 || g > 60 ? null : g;
    }

    /** Grados, o null si el auto no avisó hace un buen rato. */
    Integer actual() {
        String s = Settings.System.getString(c.getContentResolver(), AJUSTE);
        if (s != null) {
            Integer g = leer(s.matches("-?\\d+([.,]\\d+)?") ? s + "°" : s);
            if (g != null) return g;
        }
        long hace = System.currentTimeMillis() - datos.getLong("temperaturaCuando", 0);
        return hace >= 0 && hace < VIEJA ? datos.getInt("temperatura", 0) : null;
    }

    /** Lo que se ve desde acá, para averiguar cómo la publica cada estéreo. */
    String detalle() {
        StringBuilder b = new StringBuilder("Último aviso del estéreo: ").append(crudo).append("\n");
        for (android.net.Uri u : new android.net.Uri[]{Settings.System.CONTENT_URI, Settings.Global.CONTENT_URI}) {
            try (Cursor q = c.getContentResolver().query(u, new String[]{"name", "value"}, null, null, null)) {
                while (q != null && q.moveToNext()) {
                    String n = String.valueOf(q.getString(0)), v = String.valueOf(q.getString(1));
                    if (n.toLowerCase().contains("temp") || GRADOS.matcher(v).find()) b.append("\n").append(n).append(" = ").append(v.length() > 60 ? v.substring(0, 60) : v);
                }
            } catch (RuntimeException e) {
                Log.w("Temperatura", e);
            }
        }
        return b.toString();
    }
}
