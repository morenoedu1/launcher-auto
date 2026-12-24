package ar.launcherauto.radares;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Qué radares desactivaste y cuáles confirmaste, tanto propios como de Internet. */
final class Estados {
    /** Confirmado hace menos de esto, no se vuelve a preguntar. */
    private static final long VALE = 30L * 24 * 3600 * 1000;
    /** Cambia con cada respuesta, para que los avisos en marcha se enteren. */
    static int cambios;

    private final SharedPreferences datos;

    Estados(Context c) {
        datos = c.getSharedPreferences("estados", Context.MODE_PRIVATE);
    }

    boolean activo(Radar r) {
        return !datos.getBoolean("no:" + r.id, false);
    }

    boolean hayQuePreguntar(String id) {
        return System.currentTimeMillis() - datos.getLong("visto:" + id, 0) > VALE;
    }

    void confirmar(Iterable<String> ids) {
        SharedPreferences.Editor e = datos.edit();
        for (String id : ids) e.remove("no:" + id).putLong("visto:" + id, System.currentTimeMillis());
        e.apply();
        cambios++;
    }

    void desactivar(Iterable<String> ids) {
        SharedPreferences.Editor e = datos.edit();
        for (String id : ids) e.putBoolean("no:" + id, true).remove("visto:" + id);
        e.apply();
        cambios++;
    }

    /** Vuelve a estar como antes de contestar. */
    void olvidar(Iterable<String> ids) {
        SharedPreferences.Editor e = datos.edit();
        for (String id : ids) e.remove("no:" + id).remove("visto:" + id);
        e.apply();
        cambios++;
    }

    /** Propios y de Internet ("osm..."). */
    List<String> idsDesactivados() {
        List<String> l = new ArrayList<>();
        for (String clave : datos.getAll().keySet()) if (clave.startsWith("no:")) l.add(clave.substring(3));
        Collections.sort(l);
        return l;
    }

    List<Radar> desactivados(List<Radar> lista) {
        List<Radar> l = new ArrayList<>();
        for (Radar r : lista) if (!activo(r)) l.add(r);
        return l;
    }
}
