package ar.launcherauto;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.drawable.Drawable;
import android.location.Location;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import ar.launcherauto.motor.Buscador;
import ar.launcherauto.motor.Guia;
import ar.launcherauto.motor.Mapa;
import ar.launcherauto.motor.Motor;

/** La pantalla para elegir a dónde ir: guardados, recientes y búsqueda. */
final class Destinos {
    interface Elegido { void ir(Buscador.Lugar l); }

    private final Activity a;
    private final Navegacion n;
    private final SharedPreferences datos;
    private final Elegido elegido;
    private final double x, y;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final List<Buscador.Lugar> lista = new ArrayList<>();
    private boolean buscados;
    private AlertDialog d;
    private TextView nada;
    private final BaseAdapter filas = new BaseAdapter() {
        @Override public int getCount() { return lista.size(); }
        @Override public Object getItem(int i) { return lista.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public boolean areAllItemsEnabled() { return false; }
        @Override public boolean isEnabled(int i) { return !lista.get(i).tipo.equals("titulo"); }
        @Override public View getView(int i, View v, ViewGroup p) {
            float q = a.getResources().getDisplayMetrics().density;
            TextView t = (TextView) v;
            if (t == null) {
                t = new TextView(a);
                t.setTextColor(0xFFFFF7E6);
                t.setTextSize(20);
                t.setGravity(Gravity.CENTER_VERTICAL);
                t.setMinHeight((int) (64 * q));
                t.setPadding((int) (8 * q), (int) (6 * q), (int) (8 * q), (int) (6 * q));
                t.setCompoundDrawablePadding((int) (16 * q));
            }
            Buscador.Lugar l = lista.get(i);
            SpannableString s = new SpannableString(l.detalle.isEmpty() ? l.nombre : l.nombre + "\n" + l.detalle);
            if (!l.detalle.isEmpty()) {
                s.setSpan(new RelativeSizeSpan(.72f), l.nombre.length(), s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                s.setSpan(new ForegroundColorSpan(0xFFBDB8AC), l.nombre.length(), s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            t.setText(s);
            boolean titulo = l.tipo.equals("titulo");
            t.setTextSize(titulo ? 15 : 20);
            t.setTextColor(titulo ? 0xFFFFB02E : 0xFFFFF7E6);
            t.setMinHeight((int) ((titulo ? 38 : 64) * q));
            if (titulo) {
                t.setCompoundDrawables(null, null, null, null);
                return t;
            }
            Drawable ic = new Contorno(l.tipo.equals("aca") ? 3 : l.tipo.equals("guardado") ? icono(l.nombre) : l.tipo.equals("reciente") ? 10 : 24);
            ic.setBounds(0, 0, (int) (30 * q), (int) (30 * q));
            t.setCompoundDrawables(ic, null, null, null);
            return t;
        }
    };

    Destinos(Activity a, Navegacion n, SharedPreferences datos, double x, double y, Elegido e) {
        this.a = a;
        this.n = n;
        this.datos = datos;
        this.x = x;
        this.y = y;
        elegido = e;
    }

    /** Lo que se escribe o se dicta. */
    private EditText e;

    /** Para dictar en vez de escribir; null si no se puede. */
    Runnable dictar;

    AlertDialog mostrar() {
        n.buscar("zz", x, y, (l, f) -> { }); // que ya esté todo cargado cuando escriba
        float q = a.getResources().getDisplayMetrics().density;
        LinearLayout v = new LinearLayout(a);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding((int) (20 * q), (int) (10 * q), (int) (20 * q), 0);
        e = new EditText(a);
        e.setHint("Ciudad, esquina o lugar");
        e.setTextSize(20);
        e.setSingleLine();
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        LinearLayout arriba = new LinearLayout(a);
        arriba.addView(e, new LinearLayout.LayoutParams(0, (int) (56 * q), 1));
        if (dictar != null) {
            ImageView mic = new ImageView(a);
            mic.setImageDrawable(new Contorno(31));
            mic.setContentDescription("Decir el destino");
            mic.setPadding((int) (12 * q), (int) (9 * q), (int) (12 * q), (int) (9 * q));
            mic.setOnClickListener(z -> {
                d.dismiss();
                dictar.run();
            });
            arriba.addView(mic, new LinearLayout.LayoutParams((int) (64 * q), (int) (56 * q)));
        }
        v.addView(arriba);
        nada = new TextView(a);
        nada.setTextSize(16);
        nada.setTextColor(0xFFBDB8AC);
        nada.setPadding((int) (8 * q), (int) (12 * q), (int) (8 * q), (int) (12 * q));
        v.addView(nada);
        ListView l = new ListView(a);
        l.setMinimumHeight((int) (200 * q));
        l.setAdapter(filas);
        v.addView(l, new LinearLayout.LayoutParams(-1, 0, 1));
        l.setOnItemClickListener((p, w, i, id) -> {
            Buscador.Lugar z = lista.get(i);
            if (z.tipo.equals("aca")) { guardarAca(); return; }
            d.dismiss();
            elegido.ir(z);
        });
        l.setOnItemLongClickListener((p, w, i, id) -> {
            if (!lista.get(i).tipo.equals("aca")) menu(lista.get(i));
            return true;
        });
        Runnable busca = () -> buscar(e.getText().toString().trim());
        e.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int i, int j, int k) { }
            @Override public void onTextChanged(CharSequence s, int i, int j, int k) { }
            @Override public void afterTextChanged(Editable s) {
                h.removeCallbacks(busca);
                h.postDelayed(busca, 350);
            }
        });
        e.setOnEditorActionListener((t, i, k) -> {
            h.removeCallbacks(busca);
            busca.run();
            return true;
        });
        guardados();
        d = new AlertDialog.Builder(a).setTitle("¿A dónde vamos?").setView(v).setNegativeButton("Cerrar", null).create();
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
        d.show();
        d.getWindow().setLayout((int) (a.getResources().getDisplayMetrics().widthPixels * .7), WindowManager.LayoutParams.MATCH_PARENT);
        return d;
    }

    private void poner(List<Buscador.Lugar> l, String vacio) {
        lista.clear();
        lista.addAll(l);
        filas.notifyDataSetChanged();
        nada.setText(vacio);
        nada.setVisibility(l.isEmpty() ? View.VISIBLE : View.GONE);
    }

    interface PorVoz { void ir(Buscador.Lugar l); }

    /**
     * Con lo que entendió el micrófono, de la más probable a la menos. Si hay un solo lugar posible, directo; si no,
     * muestra la lista para elegir.
     */
    void porVoz(List<String> dichas, PorVoz seguro) {
        List<String> l = new ArrayList<>();
        for (String s : dichas) {
            String t = Buscador.pedido(s);
            if (!t.isEmpty() && !l.contains(t)) l.add(t);
            String u = t.replaceAll("(?i) (?:de|del) (?:la |los |las )?", " "); // "aeropuerto de Rosario"
            if (!u.equals(t) && !l.contains(u)) l.add(u);
        }
        if (l.isEmpty()) return;
        Log.i("Destino", "dicho: " + l);
        for (String t : l) for (Buscador.Lugar g : leer("guardados", "guardado")) if (Buscador.llano(g.nombre).equals(Buscador.llano(t))) { seguro.ir(g); return; }
        probar(l, 0, seguro);
    }

    private void probar(List<String> l, int i, PorVoz seguro) {
        String t = l.get(i);
        n.buscar(t, x, y, (r, fallo) -> {
            if (r.isEmpty() && i + 1 < l.size()) { probar(l, i + 1, seguro); return; }
            String k = Buscador.llano(t);
            boolean primero = !r.isEmpty() && Buscador.llano(r.get(0).nombre).equals(k), otro = r.size() > 1 && Buscador.llano(r.get(1).nombre).equals(k);
            if (r.size() == 1 || primero && !otro) { seguro.ir(r.get(0)); return; }
            mostrar();
            e.setText(r.isEmpty() ? l.get(0) : t); // al escribirlo, busca solo
        });
    }

    private void buscar(String s) {
        if (s.length() < 2) { guardados(); return; }
        buscados = true;
        if (lista.isEmpty()) nada.setText("Buscando…");
        n.buscar(s, x, y, (r, fallo) -> {
            // primero los guardados que se llaman así
            List<Buscador.Lugar> l = new ArrayList<>();
            for (Buscador.Lugar g : leer("guardados", "guardado")) if (g.nombre.toLowerCase(Locale.ROOT).contains(s.toLowerCase(Locale.ROOT))) l.add(g);
            l.addAll(r);
            poner(l, fallo ? "No se pudo buscar en el mapa" : s.matches("(?i).* (y|esquina) .*") ? "No encontré esa esquina. Puede que esas calles no se crucen, o que falte la ciudad: \"Moreno y Mitre, Rosario\"."
                : "No encontré nada. Probá con una esquina: \"Moreno y Mitre\", o agregá la ciudad: \"Moreno, Rosario\".");
        });
    }

    private void guardados() {
        buscados = false;
        List<Buscador.Lugar> l = new ArrayList<>(), g = leer("guardados", "guardado"), r = leer("recientes", "reciente");
        l.add(renglon("aca", "Guardar donde estoy ahora", "Como casa, trabajo o el nombre que quieras"));
        l.add(renglon("titulo", g.isEmpty() ? "LUGARES GUARDADOS: todavía ninguno" : "LUGARES GUARDADOS", ""));
        l.addAll(g);
        if (!r.isEmpty()) l.add(renglon("titulo", "RECIENTES", ""));
        l.addAll(r);
        if (!g.isEmpty() || !r.isEmpty()) l.add(renglon("titulo", "Dejá apretado un lugar para guardarlo, cambiarle el nombre o borrarlo", ""));
        poner(l, "");
    }

    private static Buscador.Lugar renglon(String tipo, String nombre, String detalle) {
        Buscador.Lugar l = new Buscador.Lugar();
        l.tipo = tipo;
        l.nombre = nombre;
        l.detalle = detalle;
        return l;
    }

    private static int icono(String nombre) {
        String s = nombre.toLowerCase(Locale.ROOT);
        return s.contains("casa") ? 29 : s.contains("trabajo") || s.contains("oficina") ? 30 : s.contains("taller") ? 28 : 3;
    }

    private static final String[] USUALES = {"Casa", "Trabajo", "Taller"};

    /** Guarda el punto donde está el auto, según el GPS de verdad y no el mapa. */
    void guardarAca() {
        Antena g = Antena.de(a);
        Location u = g.lugar;
        if (!g.hay() && !g.masOMenos() || u == null || u.hasAccuracy() && u.getAccuracy() > 60) {
            new AlertDialog.Builder(a).setTitle("Todavía no sé dónde estás").setMessage("Hace falta señal de GPS para guardar el punto justo. Cuando arriba diga \"GPS listo\", probá de nuevo.").setPositiveButton("Listo", null).show();
            return;
        }
        Buscador.Lugar p = renglon("", "", "");
        p.x = (u.getLongitude() + 180) * Mapa.UNI;
        p.y = (u.getLatitude() + 90) * Mapa.UNI;
        String[] o = new String[USUALES.length + 1];
        System.arraycopy(USUALES, 0, o, 0, USUALES.length);
        o[USUALES.length] = "Otro nombre…";
        new AlertDialog.Builder(a).setTitle("Guardar este punto como" + (u.hasAccuracy() ? " (precisión: " + Math.round(u.getAccuracy()) + " m)" : "")).setItems(o, (x, i) -> {
            if (i < USUALES.length) guardar(p, USUALES[i]);
            else nombrar(p);
        }).setNegativeButton("Cancelar", null).show();
    }

    /** Si ya hay otro con ese nombre, pregunta antes de cambiarlo de lugar. */
    private void guardar(Buscador.Lugar p, String nombre) {
        for (Buscador.Lugar g : leer("guardados", "")) if (g.nombre.equalsIgnoreCase(nombre) && !mismo(g, p)) {
            new AlertDialog.Builder(a).setTitle("Ya tenés guardado \"" + g.nombre + "\"").setMessage("¿Lo cambio a este punto?").setNegativeButton("No", null)
                    .setPositiveButton("Sí, cambiarlo", (x, w) -> anotar(p, nombre)).show();
            return;
        }
        anotar(p, nombre);
    }

    private void anotar(Buscador.Lugar p, String nombre) {
        Buscador.Lugar q = renglon("", nombre, "");
        q.x = p.x;
        q.y = p.y;
        List<Buscador.Lugar> l = leer("guardados", ""), r = leer("recientes", "");
        l.removeIf(z -> mismo(z, p) || z.nombre.equalsIgnoreCase(nombre));
        r.removeIf(z -> mismo(z, p));
        if (nombre.equalsIgnoreCase("casa")) l.add(0, q);
        else l.add(q);
        escribir("guardados", l);
        escribir("recientes", r);
        Toast.makeText(a, nombre + " quedó guardado", Toast.LENGTH_SHORT).show();
        if (d != null && !buscados) guardados();
    }

    private List<Buscador.Lugar> leer(String clave, String tipo) {
        List<Buscador.Lugar> l = new ArrayList<>();
        try {
            JSONArray j = new JSONArray(datos.getString(clave, "[]"));
            for (int i = 0; i < j.length(); i++) {
                JSONObject o = j.getJSONObject(i);
                Buscador.Lugar p = new Buscador.Lugar();
                p.nombre = o.getString("nombre");
                p.x = o.getDouble("x");
                p.y = o.getDouble("y");
                p.tipo = tipo;
                p.detalle = "A " + Motor.distancia(Math.hypot((p.x - x) * 111320 / Mapa.UNI * Math.cos(Math.toRadians(y / Mapa.UNI - 90)), (p.y - y) * Guia.KY));
                l.add(p);
            }
        } catch (JSONException e) {
            l.clear();
        }
        return l;
    }

    private void escribir(String clave, List<Buscador.Lugar> l) {
        JSONArray j = new JSONArray();
        try {
            for (Buscador.Lugar p : l) j.put(new JSONObject().put("nombre", p.nombre).put("x", p.x).put("y", p.y));
        } catch (JSONException e) {
            return;
        }
        datos.edit().putString(clave, j.toString()).apply();
    }

    /** El nombre del lugar guardado que está a menos de 150 metros, o vacío. */
    static String cercaDe(SharedPreferences datos, double lat, double lon) {
        try {
            JSONArray j = new JSONArray(datos.getString("guardados", "[]"));
            for (int i = 0; i < j.length(); i++) {
                JSONObject o = j.getJSONObject(i);
                double my = (o.getDouble("y") - (lat + 90) * Mapa.UNI) * Guia.KY, mx = (o.getDouble("x") - (lon + 180) * Mapa.UNI) * 111320 / Mapa.UNI * Math.cos(Math.toRadians(lat));
                if (Math.hypot(mx, my) < 150) return o.getString("nombre");
            }
        } catch (JSONException e) {
            return "";
        }
        return "";
    }

    private static boolean mismo(Buscador.Lugar a, Buscador.Lugar b) { return Math.abs(a.x - b.x) < 60 && Math.abs(a.y - b.y) < 60; }

    void anotarReciente(Buscador.Lugar p) {
        for (Buscador.Lugar g : leer("guardados", "")) if (mismo(g, p)) return;
        List<Buscador.Lugar> l = leer("recientes", "");
        l.removeIf(o -> mismo(o, p));
        l.add(0, p);
        while (l.size() > 8) l.remove(l.size() - 1);
        escribir("recientes", l);
    }

    private void menu(Buscador.Lugar p) {
        boolean g = p.tipo.equals("guardado");
        String[] o = g ? new String[]{"Cambiar el nombre", "Borrar"} : !p.tipo.equals("reciente") ? new String[]{"Guardar con un nombre"} : new String[]{"Guardar con un nombre", "Borrar"};
        new AlertDialog.Builder(a).setTitle(p.nombre).setItems(o, (x, i) -> {
            if (i == 1) {
                String k = g ? "guardados" : "recientes";
                List<Buscador.Lugar> l = leer(k, "");
                l.removeIf(z -> mismo(z, p));
                escribir(k, l);
                if (!buscados) guardados();
                else if (g) { lista.remove(p); filas.notifyDataSetChanged(); }
            } else nombrar(p);
        }).show();
    }

    private void nombrar(Buscador.Lugar p) {
        EditText e = new EditText(a);
        e.setText(p.nombre);
        e.setSelectAllOnFocus(true);
        e.setSingleLine();
        e.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        new AlertDialog.Builder(a).setTitle("Nombre del lugar").setView(e).setNegativeButton("Cancelar", null).setPositiveButton("Guardar", (x, w) -> {
            String s = e.getText().toString().trim();
            if (s.isEmpty()) return;
            guardar(p, s);
        }).show();
    }
}
