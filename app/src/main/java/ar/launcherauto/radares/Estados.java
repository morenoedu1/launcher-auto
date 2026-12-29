package ar.launcherauto.radares;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** Qué radares desactivaste y cuáles confirmaste, tanto propios como de Internet. */
final class Estados {
    /** Confirmado hace menos de esto, no se vuelve a preguntar. */
    private static final long VALE = 30L * 24 * 3600 * 1000;
    /** Cambia con cada respuesta, para que los avisos en marcha se enteren. */
    static final AtomicInteger cambios = new AtomicInteger();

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

    boolean confirmar(Iterable<String> ids) {
        SharedPreferences.Editor e = datos.edit();
        for (String id : ids) e.remove("no:" + id).putLong("visto:" + id, System.currentTimeMillis());
        return guardar(e);
    }

    boolean desactivar(Iterable<String> ids) {
        SharedPreferences.Editor e = datos.edit();
        for (String id : ids) e.putBoolean("no:" + id, true).remove("visto:" + id);
        return guardar(e);
    }

    /** Vuelve a estar como antes de contestar. */
    boolean olvidar(Iterable<String> ids) {
        SharedPreferences.Editor e = datos.edit();
        for (String id : ids) e.remove("no:" + id).remove("visto:" + id);
        return guardar(e);
    }

    /** Lo que se contestó en el auto. false si no quedó guardado. Llega por el hilo del servidor. */
    boolean delAuto(String estado, String id) {
        List<String> ids = Collections.singletonList(id);
        switch (estado) {
            case "sigue": return confirmar(ids);
            case "no": return desactivar(ids);
            case "olvidar": return olvidar(ids);
            default: return false;
        }
    }

    /** Espera a que esté escrito: el launcher borra su copia apenas le decimos que sí. */
    private static boolean guardar(SharedPreferences.Editor e) {
        boolean bien = e.commit();
        cambios.incrementAndGet();
        return bien;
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
