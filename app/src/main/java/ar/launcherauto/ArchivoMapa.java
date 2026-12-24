package ar.launcherauto;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.util.Log;

import java.io.BufferedReader;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;

import ar.launcherauto.motor.Mapa;

/** El mapa viene en el instalador grande y se guarda aparte, para que las actualizaciones pesen poco. */
final class ArchivoMapa {
    private final Context c;
    private String version = "";
    private long largo;

    ArchivoMapa(Context c) {
        this.c = c;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getAssets().open("mapa.txt")))) {
            String[] t = r.readLine().trim().split(" ");
            version = t[0];
            largo = Long.parseLong(t[1]);
        } catch (IOException e) {
            Log.w("Mapa", e);
        }
    }

    private File guardado() { return new File(c.getFilesDir(), "calles-" + version + ".bin"); }

    private boolean listo() { return largo > 0 && guardado().length() == largo; }

    /** La versión del mapa que ya quedó guardada aparte, o null. */
    String version() { return listo() ? version : null; }

    Mapa.Fuente abrir() throws IOException {
        if (listo()) return fuente(new FileInputStream(guardado()).getChannel(), 0);
        AssetFileDescriptor a;
        try {
            a = c.getAssets().openFd("calles.bin");
        } catch (FileNotFoundException e) {
            throw new IOException("Falta el archivo del mapa");
        }
        new Thread(this::guardar).start();
        return fuente(new FileInputStream(a.getFileDescriptor()).getChannel(), a.getStartOffset());
    }

    private static Mapa.Fuente fuente(FileChannel canal, long base) {
        return (pos, bytes) -> {
            ByteBuffer d = ByteBuffer.wrap(bytes);
            while (d.hasRemaining()) if (canal.read(d, base + pos + d.position()) < 0) throw new EOFException();
        };
    }

    private void guardar() {
        File t = new File(c.getFilesDir(), "calles.tmp");
        if (c.getFilesDir().getUsableSpace() < largo + 300000000L) return; // sin lugar, seguimos con el del instalador
        try {
            try (InputStream e = c.getAssets().open("calles.bin"); FileOutputStream s = new FileOutputStream(t)) {
                byte[] b = new byte[262144];
                for (int n; (n = e.read(b)) > 0; ) s.write(b, 0, n);
                s.getFD().sync();
            }
            if (t.length() != largo || !t.renameTo(guardado())) throw new IOException("quedó incompleto");
            File[] l = c.getFilesDir().listFiles((d, n) -> n.startsWith("calles-") && !n.equals(guardado().getName()));
            if (l != null) for (File f : l) f.delete();
            Log.i("Mapa", "Mapa guardado");
        } catch (IOException e) {
            Log.w("Mapa", e);
            t.delete();
        }
    }
}
