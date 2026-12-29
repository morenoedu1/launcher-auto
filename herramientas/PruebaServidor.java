package ar.launcherauto.radares.nucleo;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

/** Está en el mismo paquete para poder probar esLocal. */
public class PruebaServidor {
    static int puerto;
    static void ver(boolean ok, String que) {
        if (!ok) throw new AssertionError(que);
        System.out.println("bien: " + que);
    }
    static String pedir(String texto) throws IOException {
        try (Socket s = new Socket(InetAddress.getLoopbackAddress(), puerto)) {
            s.setSoTimeout(8000);
            s.getOutputStream().write(texto.getBytes(StandardCharsets.UTF_8));
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] t = new byte[4096];
            for (int n; (n = s.getInputStream().read(t)) > 0; ) b.write(t, 0, n);
            return new String(b.toByteArray(), StandardCharsets.UTF_8);
        }
    }
    static boolean local(String ip) throws IOException { return Servidor.esLocal(InetAddress.getByName(ip)); }

    public static void main(String[] x) throws Exception {
        for (String ip : new String[]{"127.0.0.1", "10.1.2.3", "172.16.0.1", "172.31.9.9", "192.168.43.7", "169.254.1.1", "::1", "fe80::1", "fd12::5", "::ffff:192.168.1.2"})
            ver(local(ip), "acepta " + ip);
        for (String ip : new String[]{"8.8.8.8", "172.32.0.1", "172.15.0.1", "192.169.0.1", "100.64.0.1", "11.0.0.1", "2800:810::1", "::ffff:8.8.8.8"})
            ver(!local(ip), "rechaza " + ip);

        try (ServerSocket libre = new ServerSocket(0)) { puerto = libre.getLocalPort(); }
        String[] llego = {""};
        AtomicInteger entregas = new AtomicInteger(), avisar = new AtomicInteger();
        String[] cuerpo = {"{\"nota\":\"ñandú\"}"};
        Servidor s = new Servidor(puerto, () -> {
            if (cuerpo[0] == null) throw new IOException("roto");
            return cuerpo[0];
        }, entregas::incrementAndGet, avisar::incrementAndGet, (estado, id) -> {
            llego[0] = estado + " " + id;
            return !id.equals("falla");
        });
        s.abrir();
        Thread.sleep(300);
        String host = " HTTP/1.1\r\nHost: x\r\n\r\n";
        String r = pedir("GET /radares.json" + host);
        ver(r.startsWith("HTTP/1.1 200 OK\r\n") && r.endsWith("\r\n\r\n" + cuerpo[0]) && r.contains("Content-Length: 18\r\n"), "200 con el JSON y el largo en bytes");
        Thread.sleep(100);
        ver(entregas.get() == 1, "cuenta la entrega");
        for (String ruta : new String[]{"/", "/otra", "/radares.json/", "/../radares.json", "/RADARES.JSON"})
            ver(pedir("GET " + ruta + host).startsWith("HTTP/1.1 404 "), "404 en " + ruta);
        ver(pedir("POST /otra" + host).startsWith("HTTP/1.1 404 "), "404 en otra ruta con POST");
        ver(pedir("POST /radares.json" + host).startsWith("HTTP/1.1 405 "), "no deja escribir");
        ver(avisar.get() == 0, "nada de eso toca el silencio");
        r = pedir("GET /avisar" + host);
        ver(r.startsWith("HTTP/1.1 200 OK\r\n") && avisar.get() == 1, "200 en /avisar, y ya está hecho al contestar");
        ver(entregas.get() == 1, "/avisar no cuenta como pedido de radares");
        ver(pedir("POST /avisar" + host).startsWith("HTTP/1.1 405 ") && avisar.get() == 1, "/avisar sólo con GET");
        ver(pedir("GET /avisar/" + host).startsWith("HTTP/1.1 404 ") && avisar.get() == 1, "404 en /avisar/");
        // Igual que lo pide el launcher, con HTTP/1.0.
        String viejo = " HTTP/1.0\r\nHost: launcher\r\n\r\n";
        for (String e : new String[]{"sigue", "no", "olvidar"}) {
            r = pedir("GET /respuesta?estado=" + e + "&id=osm123" + viejo);
            ver(r.startsWith("HTTP/1.1 200 OK\r\n") && r.endsWith("\r\n\r\nok") && llego[0].equals(e + " osm123"), "respuesta " + e);
        }
        String propio = "0f8fad5b-d9cb-469f-a165-70867728950e";
        ver(pedir("GET /respuesta?id=" + propio + "&estado=no" + viejo).endsWith("\r\n\r\nok") && llego[0].equals("no " + propio), "respuesta de uno propio, en otro orden");
        llego[0] = "";
        for (String mal : new String[]{"", "?", "?estado=no", "?id=osm1", "?estado=otro&id=osm1", "?estado=no&id=", "?estado=no&id=a%20b", "?estado=no&id=%zz", "?estado=no&id=" + "a".repeat(65)})
            ver(pedir("GET /respuesta" + mal + viejo).startsWith("HTTP/1.1 400 ") && llego[0].isEmpty(), "400 en respuesta" + mal);
        ver(pedir("POST /respuesta?estado=no&id=osm1" + viejo).startsWith("HTTP/1.1 405 ") && llego[0].isEmpty(), "respuesta sólo con GET");
        r = pedir("GET /respuesta?estado=no&id=falla" + viejo);
        ver(r.startsWith("HTTP/1.1 500 ") && !r.endsWith("ok"), "si no se guardó no dice ok, así el launcher reintenta");
        ver(entregas.get() == 1 && avisar.get() == 1, "las respuestas no tocan el silencio");
        ver(pedir("cualquier cosa\r\n\r\n").isEmpty(), "corta si no es HTTP");
        long t = System.nanoTime();
        ver(pedir("GET /rad").isEmpty() && System.nanoTime() - t < 7e9, "corta al que se queda colgado");
        cuerpo[0] = null;
        ver(pedir("GET /radares.json" + host).startsWith("HTTP/1.1 500 "), "500 si no se puede leer");
        ver(entregas.get() == 1, "sólo cuentan las entregas buenas");
        s.cerrar();
        Thread.sleep(100);
        try {
            pedir("GET /radares.json" + host);
            throw new AssertionError("siguió abierto");
        } catch (ConnectException e) {
            ver(true, "al apagar deja de escuchar");
        }
        // Si el puerto está ocupado, espera a que se libere.
        cuerpo[0] = "{}";
        ServerSocket otro = new ServerSocket(puerto);
        Servidor s2 = new Servidor(puerto, () -> "{}", () -> { }, () -> { }, (estado, id) -> true);
        s2.abrir();
        Thread.sleep(300);
        otro.close();
        Thread.sleep(5500);
        ver(pedir("GET /radares.json" + host).startsWith("HTTP/1.1 200 "), "se recupera si el puerto estaba ocupado");
        s2.cerrar();
    }
}
