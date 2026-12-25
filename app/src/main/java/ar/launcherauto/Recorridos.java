package ar.launcherauto;

import android.content.Context;
import android.content.SharedPreferences;
import android.location.Location;
import android.os.SystemClock;
import android.util.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import ar.launcherauto.motor.Viajes;
import ar.launcherauto.motor.Viajes.Viaje;

/** Guarda los recorridos en un archivo de texto: un renglón cada uno. Todo desde el hilo principal. */
final class Recorridos {
    private static Recorridos uno;

    static Recorridos de(Context c) {
        if (uno == null) uno = new Recorridos(c.getApplicationContext());
        return uno;
    }

    private final Context c;
    private final Viajes v = new Viajes();
    private long guarde;

    private Recorridos(Context c) {
        this.c = c;
        Viaje a = Viaje.leer(datos().getString("actual", ""));
        if (a != null) v.retomar(a);
    }

    private SharedPreferences datos() { return c.getSharedPreferences("recorridos", Context.MODE_PRIVATE); }
    private File archivo() { return new File(c.getFilesDir(), "recorridos.txt"); }

    void mover(Location l) {
        if (!Antena.delGps(l) || l.hasAccuracy() && l.getAccuracy() > 40) return;
        boolean habia = v.actual != null;
        anotar(v.mover(l.getTime(), l.getLatitude(), l.getLongitude(), l.getSpeed()));
        long t = SystemClock.elapsedRealtime();
        // el auto se apaga sin avisar: lo andado se guarda seguido
        if (v.actual != null && (!habia || t - guarde > 20000)) {
            guarde = t;
            datos().edit().putString("actual", v.actual.renglon()).apply();
        } else if (v.actual == null && habia) datos().edit().remove("actual").apply();
    }

    private void anotar(Viaje x) {
        if (x == null) return;
        try (FileOutputStream o = new FileOutputStream(archivo(), true)) {
            o.write((x.renglon() + "\n").getBytes(StandardCharsets.UTF_8));
            Log.i("Recorridos", "guardado: " + Math.round(x.metros) + " m");
        } catch (IOException e) {
            Log.w("Recorridos", e);
        }
    }

    Viaje actual() {
        Viaje x = v.cerrarSiQuieto(System.currentTimeMillis());
        if (x != null) {
            anotar(x);
            datos().edit().remove("actual").apply();
        }
        return v.actual;
    }

    /** Del más viejo al más nuevo. */
    List<Viaje> todos() {
        List<Viaje> l = new ArrayList<>();
        File f = archivo();
        if (!f.exists()) return l;
        byte[] b = new byte[(int) f.length()];
        try (FileInputStream i = new FileInputStream(f)) {
            for (int n = 0, k; n < b.length && (k = i.read(b, n, b.length - n)) > 0; ) n += k;
        } catch (IOException e) {
            Log.w("Recorridos", e);
            return l;
        }
        for (String s : new String(b, StandardCharsets.UTF_8).split("\n")) {
            Viaje x = Viaje.leer(s);
            if (x != null) l.add(x);
        }
        return l;
    }

    /** Pisa todo, por ejemplo con los nombres ya puestos. */
    void escribir(List<Viaje> l) {
        StringBuilder s = new StringBuilder();
        for (Viaje x : l) s.append(x.renglon()).append('\n');
        File n = new File(c.getFilesDir(), "recorridos.nuevo");
        try (FileOutputStream o = new FileOutputStream(n)) {
            o.write(s.toString().getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            Log.w("Recorridos", e);
            return;
        }
        if (!n.renameTo(archivo())) Log.w("Recorridos", "no se guardó");
    }

    void borrar() {
        if (!archivo().delete()) Log.i("Recorridos", "no había nada");
    }
}
