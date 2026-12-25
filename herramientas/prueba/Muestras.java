import ar.launcherauto.motor.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;

import javax.imageio.ImageIO;

/** Dibuja la pantalla completa en cada estilo y color. Uso: Muestras calles.bin imágenes_png salida [escala] [estilo] */
public class Muestras {
    public static void main(String[] a) throws Exception {
        RandomAccessFile r = new RandomAccessFile(a[0], "r");
        Paquete p = new Paquete((pos, b) -> { r.seek(pos); r.readFully(b); });
        Prueba.imagenes = a[1];
        Prueba.tecno = Font.createFont(Font.TRUETYPE_FONT, new File("app/src/main/assets/tecno.ttf"));
        double e = a.length > 3 ? Double.parseDouble(a[3]) : 1;
        java.util.List<Estilo> l = Estilo.leer(new FileInputStream("app/src/main/assets/estilos/tabla.txt"));
        l.add(null); // el aluminio de siempre
        for (Estilo t : l) {
            if (a.length > 4 && (t == null || !t.id.equals(a[4]))) continue;
            Mapa m = new Mapa(p.fino(), null);
            Guia u = new Guia(m);
            u.ubicar(-33.7456, -61.9688);
            u.empezarSimulacion();
            Motor o = new Motor(m, u);
            Ruta ru = new Red(p).buscar(u.x, u.y, Double.NaN, u.x + 6000, u.y + 4000);
            ru.destino = "Destino";
            boolean sin = a.length > 5;
            if (!sin) o.nav = new Navegador(ru);
            u.simularRuta(ru);
            Estilo n = null;
            for (Estilo k : l) if (t != null && k != null && k.id.equals(t.id) && k.color.equals(t.noche)) n = k;
            o.vestir(t, n);
            if (t != null) o.detalle = t.detalle;
            o.nombres = new String[]{"Radio", "YouTube", "Spotify", "Maps", "Todas", sin ? null : "Android Auto"};
            int[] ic = {0, 1, 2, 3, 4, 17};
            System.arraycopy(ic, 0, o.contorno, 0, 6);
            o.deNoche = o.esNoche = Boolean.getBoolean("noche");
            o.dia = "Jueves"; o.fecha = "24 de dic"; o.hora = "14:40"; o.temperatura = 31; o.estado = "GPS listo"; o.colorEstado = 0xFF8BE0AB; o.internet = true;
            o.radares = !sin; o.cancion = "Canción de ejemplo"; o.artista = "Artista"; o.sonando = true; o.avance = .4; Prueba.conTapa = !sin;
            BufferedImage im = new BufferedImage((int) (1280 * e), (int) (720 * e), BufferedImage.TYPE_INT_RGB);
            for (int i = 1; i <= 1410; i++) {
                u.avanzar(1 / 30.);
                if (o.nav != null && i % 30 == 0) { double[] z = u.simulado(); o.nav.mover(z[0], z[1], z[2]); }
                if (i % 3 != 0 || i < 1290) continue;
                Graphics2D g = im.createGraphics();
                g.scale(e, e);
                Prueba d = new Prueba(g);
                if (!o.entero()) o.fondo(d, 0, 0, 1280, 720);
                o.mapa(d, .1);
                if (o.entero()) o.fondo(d, 0, 0, 1280, 720);
                o.frente(d);
                g.dispose();
            }
            ImageIO.write(im, "png", new File(a[2], (t == null ? "aluminio" : t.id + "-" + t.color) + ".png"));
        }
    }
}
