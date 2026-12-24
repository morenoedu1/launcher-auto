package ar.launcherauto.radares;

import android.content.Context;
import android.util.AtomicFile;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Los radares guardados en el teléfono. El candado es de la clase porque el servidor lee desde otro hilo. */
final class Almacen {
    private final AtomicFile archivo;

    Almacen(Context c) {
        archivo = new AtomicFile(new File(c.getFilesDir(), "radares.json"));
    }

    List<Radar> todos() throws IOException, JSONException {
        synchronized (Almacen.class) {
            return leer();
        }
    }

    private List<Radar> leer() throws IOException, JSONException {
        List<Radar> lista = new ArrayList<>();
        if (!archivo.getBaseFile().exists()) return lista;
        JSONArray a = new JSONObject(new String(archivo.readFully(), StandardCharsets.UTF_8)).getJSONArray("radares");
        for (int i = 0; i < a.length(); i++) lista.add(Radar.deJson(a.getJSONObject(i)));
        return lista;
    }

    /** Cambia cada vez que se guarda algo. */
    long cambio() {
        return archivo.getBaseFile().lastModified();
    }

    Radar buscar(String id) throws IOException, JSONException {
        for (Radar r : todos()) if (r.id.equals(id)) return r;
        return null;
    }

    /** Agrega el radar, o reemplaza al que tenga el mismo id. */
    void guardar(Radar nuevo) throws IOException, JSONException {
        synchronized (Almacen.class) {
            List<Radar> lista = leer();
            for (int i = 0; i < lista.size(); i++) {
                if (lista.get(i).id.equals(nuevo.id)) {
                    lista.set(i, nuevo);
                    escribir(lista);
                    return;
                }
            }
            lista.add(nuevo);
            escribir(lista);
        }
    }

    void borrar(String id) throws IOException, JSONException {
        synchronized (Almacen.class) {
            List<Radar> lista = leer();
            lista.removeIf(r -> r.id.equals(id));
            escribir(lista);
        }
    }

    static String texto(List<Radar> lista) throws JSONException {
        return json(lista).toString(1);
    }

    /** Lo mismo que se guarda, más los id de los desactivados. Es lo que lee el launcher. */
    String paraElLauncher(Estados estados) throws IOException, JSONException {
        return json(todos()).put("desactivados", new JSONArray(estados.idsDesactivados())).toString();
    }

    private static JSONObject json(List<Radar> lista) throws JSONException {
        JSONArray a = new JSONArray();
        for (Radar r : lista) a.put(r.aJson());
        return new JSONObject().put("version", 1).put("radares", a);
    }

    private void escribir(List<Radar> lista) throws IOException, JSONException {
        byte[] datos = texto(lista).getBytes(StandardCharsets.UTF_8);
        FileOutputStream s = archivo.startWrite();
        try {
            s.write(datos);
            archivo.finishWrite(s);
        } catch (IOException e) {
            archivo.failWrite(s);
            throw e;
        }
    }
}
