package ar.launcherauto;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import ar.launcherauto.radares.nucleo.Zona;

/** Lo que se contestó a "¿sigue ahí el radar?". Queda en el estéreo y se le pasa al teléfono. */
final class Respuestas {
    /** Confirmado hace menos de esto, no se vuelve a preguntar. */
    private static final long VALE = 30L * 24 * 3600 * 1000;

    private Respuestas() { }

    private static SharedPreferences datos(Context c) { return c.getSharedPreferences("respuestas", Context.MODE_PRIVATE); }

    static boolean pregunta(Context c) { return c.getSharedPreferences("launcher", Context.MODE_PRIVATE).getBoolean("preguntarRadares", true); }

    /** Los que ya no están. */
    static Set<String> sacados(Context c) { return new HashSet<>(datos(c).getStringSet("no", new HashSet<>())); }

    /** Sin internet el estéreo no está con el teléfono, y entonces pregunta él. */
    static boolean hayQuePreguntar(Context c, List<Zona> l) {
        if (!pregunta(c) || !hayInternet(c)) return false;
        for (Zona z : l) if (System.currentTimeMillis() - datos(c).getLong("visto:" + z.id, 0) > VALE) return true;
        return false;
    }

    private static boolean hayInternet(Context c) {
        android.net.ConnectivityManager m = c.getSystemService(android.net.ConnectivityManager.class);
        android.net.NetworkCapabilities n = m.getNetworkCapabilities(m.getActiveNetwork());
        return n != null && n.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }

    static void confirmar(Context c, Iterable<String> ids) { anotar(c, ids, "sigue"); }
    static void sacar(Context c, Iterable<String> ids) { anotar(c, ids, "no"); }
    /** Como antes de contestar. */
    static void olvidar(Context c, Iterable<String> ids) { anotar(c, ids, "olvidar"); }

    private static synchronized void anotar(Context c, Iterable<String> ids, String estado) {
        Set<String> no = sacados(c), p = new HashSet<>(datos(c).getStringSet("pendientes", new HashSet<>()));
        SharedPreferences.Editor e = datos(c).edit();
        for (String id : ids) {
            if (estado.equals("no")) no.add(id);
            else no.remove(id);
            if (estado.equals("sigue")) e.putLong("visto:" + id, System.currentTimeMillis());
            else e.remove("visto:" + id);
            p.removeIf(x -> x.endsWith("|" + id));
            p.add(estado + "|" + id);
        }
        e.putStringSet("no", no).putStringSet("pendientes", p).commit();
        DelTelefono.cambios++; // que los avisos vuelvan a leer la lista
        if (Radares.prendido(c)) DelTelefono.pedir(c);
    }

    static synchronized List<String> pendientes(Context c) { return new ArrayList<>(datos(c).getStringSet("pendientes", new HashSet<>())); }

    static synchronized void entregada(Context c, String r) {
        Set<String> p = new HashSet<>(datos(c).getStringSet("pendientes", new HashSet<>()));
        p.remove(r);
        datos(c).edit().putStringSet("pendientes", p).commit();
    }
}
