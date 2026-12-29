package ar.launcherauto;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.RouteInfo;
import android.os.SystemClock;
import android.util.AtomicFile;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import ar.launcherauto.radares.nucleo.Zona;

/**
 * Los radares que se marcan en el teléfono. El estéreo usa el internet del teléfono, así que el teléfono es la puerta
 * de salida de la red: se los pide directo a él, sin nube. También prueba en el mismo equipo.
 */
final class DelTelefono {
    static final int PUERTO = 47321;
    private static final int TOPE = 2_000_000;
    private static volatile boolean buscando;
    /** Cambia cuando llega algo distinto. */
    static volatile int cambios;

    private DelTelefono() { }

    private static AtomicFile archivo(Context c) { return new AtomicFile(new File(c.getFilesDir(), "del-telefono.json")); }

    static void pedir(Context x) {
        Context c = x.getApplicationContext();
        if (buscando) return;
        buscando = true;
        new Thread(() -> {
            try {
                for (InetAddress d : dondes(c)) {
                    String s;
                    try {
                        s = traer(d, "/radares.json");
                        leer(s, new ArrayList<>(), new HashSet<>()); // que esté sano antes de guardarlo
                    } catch (IOException | JSONException e) {
                        continue;
                    }
                    c.getSharedPreferences("launcher", Context.MODE_PRIVATE).edit().putLong("telefonoCuando", System.currentTimeMillis()).apply();
                    if (!s.equals(guardado(c))) {
                        guardar(c, s);
                        cambios++;
                        Log.i("Radares", "llegaron los del teléfono");
                    }
                    contarle(c, d);
                    break;
                }
            } finally {
                buscando = false;
                // los apagaron mientras llegaba la respuesta: ese pedido también lo dejó callado
                if (!Radares.prendido(c)) soltar(c);
            }
        }).start();
    }

    /** Le pasa lo que se contestó en el auto. Lo que no reciba queda para la próxima. */
    private static void contarle(Context c, InetAddress d) {
        for (String r : Respuestas.pendientes(c)) {
            try {
                int i = r.indexOf('|');
                if (!traer(d, "/respuesta?estado=" + r.substring(0, i) + "&id=" + URLEncoder.encode(r.substring(i + 1), "UTF-8")).trim().equals("ok")) return;
                Respuestas.entregada(c, r);
            } catch (IOException e) {
                return; // la app del teléfono todavía no lo entiende, o se cortó
            }
        }
    }

    /** Acá ya no se avisa: que el teléfono vuelva a avisar ahora, sin esperar los 11 minutos. */
    static void soltar(Context x) {
        Context c = x.getApplicationContext();
        new Thread(() -> {
            for (int i = 0; i < 3 && !Radares.prendido(c); i++) {
                for (InetAddress d : dondes(c)) {
                    try {
                        traer(d, "/avisar");
                        Log.i("Radares", "el teléfono vuelve a avisar");
                        return;
                    } catch (IOException e) {
                        Log.i("Radares", "sin respuesta de " + d.getHostAddress());
                    }
                }
                SystemClock.sleep(3000);
            }
        }).start();
    }

    private static List<InetAddress> dondes(Context c) {
        List<InetAddress> l = new ArrayList<>();
        ConnectivityManager m = c.getSystemService(ConnectivityManager.class);
        LinkProperties p = m.getLinkProperties(m.getActiveNetwork());
        if (p != null) for (RouteInfo r : p.getRoutes()) if (r.isDefaultRoute() && r.getGateway() instanceof Inet4Address && !r.getGateway().isAnyLocalAddress()) l.add(r.getGateway());
        l.add(InetAddress.getLoopbackAddress());
        return l;
    }

    private static String traer(InetAddress d, String que) throws IOException {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(d, PUERTO), 1500);
            s.setSoTimeout(4000);
            s.getOutputStream().write(("GET " + que + " HTTP/1.0\r\nHost: launcher\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] t = new byte[8192];
            InputStream e = s.getInputStream();
            for (int n; (n = e.read(t)) > 0; ) {
                b.write(t, 0, n);
                if (b.size() > TOPE) throw new IOException("demasiado largo");
            }
            String r = new String(b.toByteArray(), StandardCharsets.UTF_8);
            int i = r.indexOf("\r\n\r\n");
            if (i < 0 || !r.startsWith("HTTP/1.") || !r.substring(8, Math.min(13, r.length())).trim().startsWith("200")) throw new IOException("otra cosa contesta ahí");
            return r.substring(i + 4);
        }
    }

    private static void guardar(Context c, String s) {
        AtomicFile a = archivo(c);
        FileOutputStream o = null;
        try {
            o = a.startWrite();
            o.write(s.getBytes(StandardCharsets.UTF_8));
            a.finishWrite(o);
        } catch (IOException e) {
            Log.w("Radares", e);
            if (o != null) a.failWrite(o);
        }
    }

    private static String guardado(Context c) {
        try {
            return archivo(c).getBaseFile().exists() ? new String(archivo(c).readFully(), StandardCharsets.UTF_8) : null;
        } catch (IOException e) {
            return null;
        }
    }

    private static void leer(String s, List<Zona> zonas, Set<String> no) throws JSONException {
        JSONObject o = new JSONObject(s);
        JSONArray d = o.optJSONArray("desactivados");
        for (int i = 0; d != null && i < d.length(); i++) no.add(d.getString(i));
        JSONArray a = o.getJSONArray("radares");
        for (int i = 0; i < a.length(); i++) {
            JSONObject r = a.getJSONObject(i);
            String t = r.getString("tipo"), id = r.getString("id");
            if (t.equals("pendiente") || no.contains(id)) continue;
            zonas.add(new Zona(id, r.getDouble("lat"), r.getDouble("lon"), r.optDouble("rumbo", Double.NaN), r.optInt("limite", 0), t.equals("camara")));
        }
    }

    /** Carga los guardados en la lista, y en no los que el teléfono desactivó. Devuelve cuántos propios hay. */
    static int cargar(Context c, List<Zona> zonas, Set<String> no) {
        String s = guardado(c);
        if (s == null) return -1;
        int antes = zonas.size();
        try {
            leer(s, zonas, no);
        } catch (JSONException e) {
            Log.w("Radares", e);
        }
        return zonas.size() - antes;
    }
}
