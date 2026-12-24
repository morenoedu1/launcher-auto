package ar.launcherauto;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import ar.launcherauto.motor.Buscador;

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
            Drawable ic = new Contorno(l.detalle.equals("Guardado") ? 3 : l.detalle.equals("Reciente") ? 10 : 24);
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

    AlertDialog mostrar() {
        n.buscar("zz", x, y, (l, f) -> { }); // que ya esté todo cargado cuando escriba
        float q = a.getResources().getDisplayMetrics().density;
        LinearLayout v = new LinearLayout(a);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding((int) (20 * q), (int) (10 * q), (int) (20 * q), 0);
        EditText e = new EditText(a);
        e.setHint("Ciudad, esquina o lugar");
        e.setTextSize(20);
        e.setSingleLine();
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        v.addView(e, new LinearLayout.LayoutParams(-1, (int) (56 * q)));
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
            d.dismiss();
            elegido.ir(lista.get(i));
        });
        l.setOnItemLongClickListener((p, w, i, id) -> {
            menu(lista.get(i));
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

    private void buscar(String s) {
        if (s.length() < 2) { guardados(); return; }
        buscados = true;
        if (lista.isEmpty()) nada.setText("Buscando…");
        n.buscar(s, x, y, (l, fallo) -> poner(l, fallo ? "No se pudo buscar en el mapa" : s.matches("(?i).* (y|esquina) .*") ? "No encontré esa esquina. Puede que esas calles no se crucen, o que falte la ciudad: \"Moreno y Mitre, Rosario\"."
                : "No encontré nada. Probá con una esquina: \"Moreno y Mitre\", o agregá la ciudad: \"Moreno, Rosario\"."));
    }

    private void guardados() {
        buscados = false;
        List<Buscador.Lugar> l = leer("guardados", "Guardado");
        l.addAll(leer("recientes", "Reciente"));
        poner(l, "Escribí una ciudad, una esquina como \"Moreno y Mitre\", o un lugar. Dejando apretado un resultado, lo guardás con nombre: casa, trabajo, o el que quieras.");
    }

    private List<Buscador.Lugar> leer(String clave, String detalle) {
        List<Buscador.Lugar> l = new ArrayList<>();
        try {
            JSONArray j = new JSONArray(datos.getString(clave, "[]"));
            for (int i = 0; i < j.length(); i++) {
                JSONObject o = j.getJSONObject(i);
                Buscador.Lugar p = new Buscador.Lugar();
                p.nombre = o.getString("nombre");
                p.x = o.getDouble("x");
                p.y = o.getDouble("y");
                p.detalle = detalle;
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
        boolean g = !buscados && p.detalle.equals("Guardado");
        String[] o = g ? new String[]{"Cambiar el nombre", "Borrar"} : buscados ? new String[]{"Guardar con un nombre"} : new String[]{"Guardar con un nombre", "Borrar"};
        new AlertDialog.Builder(a).setTitle(p.nombre).setItems(o, (x, i) -> {
            if (i == 1) {
                String k = g ? "guardados" : "recientes";
                List<Buscador.Lugar> l = leer(k, "");
                l.removeIf(z -> mismo(z, p));
                escribir(k, l);
                guardados();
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
            Buscador.Lugar q = new Buscador.Lugar();
            q.nombre = s;
            q.x = p.x;
            q.y = p.y;
            List<Buscador.Lugar> l = leer("guardados", ""), r = leer("recientes", "");
            l.removeIf(z -> mismo(z, p));
            r.removeIf(z -> mismo(z, p));
            l.add(q);
            escribir("guardados", l);
            escribir("recientes", r);
            Toast.makeText(a, s + " quedó guardado", Toast.LENGTH_SHORT).show();
            if (!buscados) guardados();
        }).show();
    }
}
