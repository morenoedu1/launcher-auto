package ar.launcherauto.radares;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import ar.launcherauto.radares.nucleo.Punto;

/** Los radares de OpenStreetMap que vienen dentro del instalador. No se modifican. */
final class DeInternet {
    private static List<Radar> lista;

    static List<Radar> todos(Context c) {
        if (lista != null) return lista;
        List<Radar> l = new ArrayList<>();
        try (InputStream s = c.getAssets().open("osm.json")) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] t = new byte[8192];
            for (int n; (n = s.read(t)) > 0; ) b.write(t, 0, n);
            JSONArray a = new JSONArray(new String(b.toByteArray(), StandardCharsets.UTF_8));
            for (int i = 0; i < a.length(); i++) {
                JSONArray x = a.getJSONArray(i);
                Radar r = new Radar();
                r.id = "osm" + x.getLong(0);
                r.lat = x.getDouble(1);
                r.lon = x.getDouble(2);
                r.tipo = x.getString(3);
                r.limite = x.getInt(4);
                l.add(r);
            }
        } catch (IOException | JSONException e) {
            throw new IllegalStateException("osm.json viene mal en el instalador", e);
        }
        return lista = Collections.unmodifiableList(l);
    }

    static List<Radar> cercanos(Context c, double lat, double lon, int cuantos) {
        List<Radar> l = new ArrayList<>(todos(c));
        l.sort((a, b) -> Double.compare(Punto.distancia(lat, lon, a.lat, a.lon), Punto.distancia(lat, lon, b.lat, b.lon)));
        return l.subList(0, Math.min(cuantos, l.size()));
    }
}
