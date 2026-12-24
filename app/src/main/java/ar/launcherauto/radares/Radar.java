package ar.launcherauto.radares;

import org.json.JSONException;
import org.json.JSONObject;

import ar.launcherauto.radares.nucleo.Punto;

final class Radar {
    static final String IDA = "ida", VUELTA = "vuelta", AMBOS = "ambos";
    static final String RADAR = "radar", CAMARA = "camara", PENDIENTE = "pendiente";

    String id, tipo = PENDIENTE, sentido = AMBOS;
    double lat, lon;
    /** Hacia dónde iba yo al marcarlo. NaN si estaba parado. */
    double rumboMarcado = Double.NaN;
    /** Velocidad máxima en km/h. 0 si no tiene. */
    int limite;
    long creado;

    /** Hacia dónde van los autos que controla. NaN: los dos lados. */
    double rumbo() {
        if (sentido.equals(IDA)) return rumboMarcado;
        if (sentido.equals(VUELTA)) return Punto.opuesto(rumboMarcado);
        return Double.NaN;
    }

    String titulo() {
        if (tipo.equals(PENDIENTE)) return "Falta completar";
        if (tipo.equals(CAMARA)) return "Cámara";
        return limite > 0 ? "Radar · " + limite + " km/h" : "Radar · sin velocidad";
    }

    String detalle() {
        double r = rumbo();
        return Double.isNaN(r) ? "Los dos lados" : "Yendo hacia el " + Punto.cardinal(r);
    }

    JSONObject aJson() throws JSONException {
        JSONObject j = new JSONObject();
        j.put("id", id).put("lat", lat).put("lon", lon).put("tipo", tipo).put("sentido", sentido);
        if (!Double.isNaN(rumboMarcado)) j.put("rumboMarcado", rumboMarcado);
        if (!Double.isNaN(rumbo())) j.put("rumbo", rumbo());
        if (limite > 0) j.put("limite", limite);
        return j.put("creado", creado);
    }

    static Radar deJson(JSONObject j) throws JSONException {
        Radar r = new Radar();
        r.id = j.getString("id");
        r.lat = j.getDouble("lat");
        r.lon = j.getDouble("lon");
        r.tipo = j.getString("tipo");
        r.sentido = j.getString("sentido");
        r.rumboMarcado = j.optDouble("rumboMarcado", Double.NaN);
        r.limite = j.optInt("limite", 0);
        r.creado = j.getLong("creado");
        return r;
    }
}
