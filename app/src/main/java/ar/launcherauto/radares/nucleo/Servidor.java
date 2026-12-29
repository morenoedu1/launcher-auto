package ar.launcherauto.radares.nucleo;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UnsupportedEncodingException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** HTTP mínimo, sólo para la red local: GET /radares.json, GET /avisar y GET /respuesta. Sin Android, para probarlo en una PC. */
public final class Servidor {
    public static final int PUERTO = 47321;
    private static final String RUTA = "/radares.json", AVISAR = "/avisar", RESPUESTA = "/respuesta";
    private static final int MAX_PEDIDO = 8192, ESPERA = 5000, REINTENTO = 5000;

    private final int puerto;
    private final Callable<String> json;
    private final Runnable alEntregar, alAvisar;
    private final Respuesta alResponder;
    private final ExecutorService hilos = new ThreadPoolExecutor(0, 4, 10, TimeUnit.SECONDS, new SynchronousQueue<>());
    private ServerSocket escucha;
    private boolean cerrado;

    /** Lo que se contestó en el auto sobre un radar. */
    public interface Respuesta {
        /** estado: "sigue", "no" u "olvidar". Devuelve true sólo si quedó guardado: el launcher ya no lo repite. */
        boolean guardar(String estado, String id);
    }

    /** json se pide en otro hilo, en cada pedido. alEntregar se llama, también en otro hilo, si se mandó completo. alAvisar, antes de contestar. */
    public Servidor(int puerto, Callable<String> json, Runnable alEntregar, Runnable alAvisar, Respuesta alResponder) {
        this.puerto = puerto;
        this.json = json;
        this.alEntregar = alEntregar;
        this.alAvisar = alAvisar;
        this.alResponder = alResponder;
    }

    public void abrir() {
        new Thread(this::atender, "servidor-radares").start();
    }

    public synchronized void cerrar() {
        cerrado = true;
        hilos.shutdownNow();
        notifyAll();
        try {
            if (escucha != null) escucha.close();
        } catch (IOException e) {
            // Ya estaba cerrado.
        }
    }

    private void atender() {
        while (true) {
            try {
                ServerSocket s = escuchar();
                if (s == null) return;
                while (true) recibir(s.accept());
            } catch (IOException e) {
                // El puerto estaba ocupado o se cortó: prueba de nuevo, salvo que lo hayan cerrado.
                if (!pausa()) return;
            }
        }
    }

    private synchronized ServerSocket escuchar() throws IOException {
        if (cerrado) return null;
        if (escucha != null) escucha.close();
        escucha = new ServerSocket();
        escucha.setReuseAddress(true);
        escucha.bind(new InetSocketAddress(puerto)); // Sin dirección: todas las interfaces.
        return escucha;
    }

    private synchronized boolean pausa() {
        try {
            if (!cerrado) wait(REINTENTO);
        } catch (InterruptedException e) {
            return false;
        }
        return !cerrado;
    }

    private void recibir(Socket s) throws IOException {
        if (!esLocal(s.getInetAddress())) {
            s.close();
            return;
        }
        try {
            hilos.execute(() -> responder(s));
        } catch (RejectedExecutionException e) {
            s.close(); // Demasiados a la vez.
        }
    }

    private void responder(Socket s) {
        try (Socket c = s) {
            String[] pedido = leer(c);
            if (pedido == null) return;
            int fin = pedido[1].indexOf('?');
            String ruta = fin < 0 ? pedido[1] : pedido[1].substring(0, fin);
            if (!ruta.equals(RUTA) && !ruta.equals(AVISAR) && !ruta.equals(RESPUESTA)) {
                mandar(c, "404 Not Found", "", "{\"error\":\"no existe\"}");
            } else if (!pedido[0].equals("GET")) {
                mandar(c, "405 Method Not Allowed", "Allow: GET\r\n", "{\"error\":\"solo GET\"}");
            } else if (ruta.equals(AVISAR)) {
                alAvisar.run();
                mandar(c, "200 OK", "", "{\"ok\":true}");
            } else if (ruta.equals(RESPUESTA)) {
                String estado = dato(pedido[1], "estado"), id = dato(pedido[1], "id");
                if (!estado.matches("sigue|no|olvidar") || !id.matches("[A-Za-z0-9-]{1,64}")) {
                    mandar(c, "400 Bad Request", "", "{\"error\":\"estado o id\"}");
                } else if (!alResponder.guardar(estado, id)) {
                    mandar(c, "500 Internal Server Error", "", "{\"error\":\"no se pudo guardar\"}");
                } else {
                    mandar(c, "200 OK", "", "ok"); // El launcher espera este texto, tal cual.
                }
            } else {
                String cuerpo;
                try {
                    cuerpo = json.call();
                } catch (Exception e) {
                    mandar(c, "500 Internal Server Error", "", "{\"error\":\"no se pudo leer\"}");
                    return;
                }
                mandar(c, "200 OK", "", cuerpo);
                alEntregar.run();
            }
        } catch (IOException e) {
            // El otro cortó o tardó demasiado.
        }
    }

    /** Un dato de la dirección, o "" si falta o viene mal escrito. */
    private static String dato(String url, String nombre) {
        int i = url.indexOf('?');
        if (i < 0) return "";
        for (String p : url.substring(i + 1).split("&")) {
            if (!p.startsWith(nombre + "=")) continue;
            try {
                return URLDecoder.decode(p.substring(nombre.length() + 1), "UTF-8");
            } catch (IllegalArgumentException | UnsupportedEncodingException e) {
                return "";
            }
        }
        return "";
    }

    /** {método, ruta}, o null si no es un pedido HTTP. */
    private static String[] leer(Socket s) throws IOException {
        long limite = System.nanoTime() + ESPERA * 1000000L;
        InputStream e = s.getInputStream();
        byte[] b = new byte[MAX_PEDIDO];
        int n = 0;
        while (true) {
            int falta = (int) ((limite - System.nanoTime()) / 1000000);
            if (falta <= 0 || n == b.length) return null;
            s.setSoTimeout(falta);
            int leidos = e.read(b, n, b.length - n);
            if (leidos < 0) return null;
            n += leidos;
            String t = new String(b, 0, n, StandardCharsets.ISO_8859_1);
            if (!t.contains("\r\n\r\n") && !t.contains("\n\n")) continue;
            String[] p = t.substring(0, t.indexOf('\n')).trim().split(" ");
            return p.length == 3 && p[2].startsWith("HTTP/1.") ? p : null;
        }
    }

    private static void mandar(Socket s, String estado, String extra, String cuerpo) throws IOException {
        byte[] c = cuerpo.getBytes(StandardCharsets.UTF_8);
        OutputStream o = s.getOutputStream();
        o.write(("HTTP/1.1 " + estado + "\r\nContent-Type: application/json; charset=utf-8\r\nContent-Length: " + c.length
                + "\r\nCache-Control: no-store\r\nConnection: close\r\n" + extra + "\r\n").getBytes(StandardCharsets.US_ASCII));
        o.write(c);
        o.flush();
    }

    /** Este mismo aparato o una red privada: 10/8, 172.16/12, 192.168/16, 169.254/16 y sus pares de IPv6. */
    static boolean esLocal(InetAddress a) {
        if (a.isLoopbackAddress() || a.isLinkLocalAddress()) return true;
        if (a instanceof Inet4Address) return a.isSiteLocalAddress();
        return (a.getAddress()[0] & 0xFE) == 0xFC;
    }
}
