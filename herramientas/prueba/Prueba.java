import ar.launcherauto.motor.*;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;

/** Dibuja el launcher en una PC, sin Android, para revisar cómo queda. */
public class Prueba implements Lienzo {
    final Graphics2D g;
    final Deque<Object[]> pila = new ArrayDeque<>();
    Path2D p;

    Prueba(Graphics2D g) {
        this.g = g;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }

    public void empezar() { p = new Path2D.Float(Path2D.WIND_NON_ZERO); }
    public void mover(float x, float y) { p.moveTo(x, y); }
    public void linea(float x, float y) { p.lineTo(x, y); }
    public void curva(float a, float b, float x, float y) { p.quadTo(a, b, x, y); }
    public void cerrar() { p.closePath(); }
    public void pintar(int c) { g.setColor(new Color(c, true)); g.fill(p); }
    public void pintar(int a, int b, float y0, float y1) { g.setPaint(new GradientPaint(0, y0, new Color(a, true), 0, y1, new Color(b, true))); g.fill(p); }
    public void pintarTextura(int[] px, int w, int h) {
        BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        im.setRGB(0, 0, w, h, px, 0, w);
        g.setPaint(new TexturePaint(im, new Rectangle(0, 0, w, h)));
        g.fill(p);
    }
    public void raya(float a, float b, float c, float d, float w, int k) {
        g.setColor(new Color(k, true));
        g.setStroke(new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Float(a, b, c, d));
    }
    public void textoGirado(String s, float x, float y, float a, float t, int c, int b) {
        AffineTransform o = g.getTransform();
        g.translate(x, y);
        g.rotate(Math.toRadians(a));
        int fa = fam; fam = 0; Shape f = f(t, true).createGlyphVector(g.getFontRenderContext(), s).getOutline(-ancho(s, t, true) / 2, t * .34f); fam = fa;
        g.setColor(new Color(b, true));
        g.setStroke(new BasicStroke(5, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(f);
        g.setColor(new Color(c, true));
        g.fill(f);
        g.setTransform(o);
    }
    static boolean conTapa;
    public boolean tapa(float x, float y, float w, float h) {
        if (!conTapa) return false;
        g.setPaint(new GradientPaint(x, y, new Color(0x5B2A86), x + w, y + h, new Color(0xFF6F91)));
        g.fill(new Rectangle2D.Float(x, y, w, h));
        for (int i = 0; i < 6; i++) ovalo(x + 40 + i * 74, y + (i % 2) * h, 46, 46, 0x99FFC75F);
        return true;
    }
    public void recortarTrazo() { pila.push(new Object[]{g.getClip(), g.getTransform()}); g.clip(p); }
    public void ovalo(float x, float y, float a, float b, int c) { g.setColor(new Color(c, true)); g.fill(new Ellipse2D.Float(x - a, y - b, 2 * a, 2 * b)); }
    public void brillo(float cx, float cy, float rx, float ry, int color) {
        int f = color >>> 24, b = color & 0xFFFFFF;
        AffineTransform v = g.getTransform();
        g.translate(cx, cy);
        g.scale(rx / 100, ry / 100);
        g.setPaint(new RadialGradientPaint(0, 0, 100, new float[]{0, .4f, .75f, 1}, new Color[]{new Color(color, true), new Color(f * 11 / 20 << 24 | b, true), new Color(f * 3 / 20 << 24 | b, true), new Color(b, true)}));
        g.fill(new Ellipse2D.Float(-100, -100, 200, 200));
        g.setTransform(v);
    }
    public void caja(float x, float y, float w, float h, float r, int c) { g.setColor(new Color(c, true)); g.fill(new RoundRectangle2D.Float(x, y, w, h, 2 * r, 2 * r)); }
    public void arco(float x, float y, float r, float w, float d, float b, int c) {
        g.setColor(new Color(c, true));
        g.setStroke(new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Arc2D.Float(x - r, y - r, 2 * r, 2 * r, -d, -b, Arc2D.OPEN));
    }
    Font f(float t, boolean n) {
        if (fam > 0 && fam < 4) {
            String s = new String[]{"", "dm", "crimson", "mono"}[fam];
            if (letras[fam] == null) letras[fam] = new Font[]{leer(s), leer(s + "-gruesa"), leer(fam == 1 ? s + "-hora" : fam == 2 ? s + "-gruesa" : s)};
            return letras[fam][n ? 1 : 0].deriveFont(t * (fam == 2 ? 1.15f : fam == 3 ? .92f : 1));
        }
        return new Font("SansSerif", n ? Font.BOLD : Font.PLAIN, 10).deriveFont(t * .93f); }
    public void texto(String s, float x, float y, float t, boolean n, int al, int c) {
        g.setColor(new Color(c, true));
        g.setFont(f(t, n));
        g.drawString(s, x - ancho(s, t, n) * al / 2, y + t * .34f);
    }
    public float ancho(String s, float t, boolean n) { return (float) g.getFontMetrics(f(t, n)).getStringBounds(s, g).getWidth(); }
    static Font tecno;
    public void tecno(String s, float x, float y, float t, int al, int c) {
        if (fam > 0 && fam < 4) { f(t, true); g.setColor(new Color(c, true)); g.setFont(letras[fam][2].deriveFont(t * (fam == 2 ? 1.15f : fam == 3 ? .92f : 1))); g.drawString(s, x - (float) g.getFontMetrics().getStringBounds(s, g).getWidth() * al / 2, y + t * .35f); return; }
        if (fam == 4 || tecno == null) { texto(s, x, y, t, true, al, c); return; }
        g.setColor(new Color(c, true));
        g.setFont(tecno.deriveFont(t));
        g.drawString(s, x - anchoTecno(s, t) * al / 2, y + t * .35f);
    }
    int fam;
    public void familia(int i) { fam = i; }
    static Font[][] letras = new Font[4][];
    static Font leer(String n) { try { return Font.createFont(Font.TRUETYPE_FONT, new File("app/src/main/assets/letras/" + n + ".ttf")); } catch (Exception e) { throw new RuntimeException(e); } }
    /** Las imágenes de los estilos, pasadas a PNG en esta carpeta. */
    static String imagenes;
    static final Map<String, BufferedImage> hechas = new HashMap<>();
    public void imagen(String n, float x, float y, float w, float h) {
        try {
            BufferedImage im = hechas.get(n);
            if (im == null) hechas.put(n, im = ImageIO.read(new File(imagenes, n + ".png")));
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(im, new AffineTransform(w / im.getWidth(), 0, 0, h / im.getHeight(), x, y), null);
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
    public void auto(String n, float x, float y, float w, float h) {
        try {
            BufferedImage im = hechas.get("auto/" + n);
            if (im == null) hechas.put("auto/" + n, im = ImageIO.read(new File("app/src/main/assets/auto/" + n + ".png")));
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(im, new AffineTransform(w / im.getWidth(), 0, 0, h / im.getHeight(), x, y), null);
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
    public float anchoTecno(String s, float t) { return fam > 0 || tecno == null ? ancho(s, t, true) : (float) g.getFontMetrics(tecno.deriveFont(t)).getStringBounds(s, g).getWidth(); }
    public void icono(int i, float x, float y, float l) { caja(x - l / 2, y - l / 2, l, l, l * .24f, new int[]{0xFFF5A623, 0xFFE8473B, 0xFF4FD183, 0xFF5AA9FF, 0xFFC3CCD4, 0xFFA98BFF}[i]); }
    public void recortarCirculo(float x, float y, float r) { pila.push(new Object[]{g.getClip(), g.getTransform()}); g.clip(new Ellipse2D.Float(x - r, y - r, 2 * r, 2 * r)); }
    public void guardar(float x, float y, float e) { pila.push(new Object[]{g.getClip(), g.getTransform()}); g.translate(x, y); g.scale(e, e); }
    public void volver() { Object[] o = pila.pop(); g.setTransform((AffineTransform) o[1]); g.setClip((Shape) o[0]); }

    public static void main(String[] a) throws Exception {
        RandomAccessFile r = new RandomAccessFile(a[0], "r");
        Paquete paq = new Paquete((pos, b) -> { r.seek(pos); r.readFully(b); });
        Mapa m = new Mapa(paq.fino(), null);
        Red red = new Red(paq);
        String dir = a[1];
        File ft = new File("app/src/main/assets/tecno.ttf");
        if (ft.exists()) tecno = Font.createFont(Font.TRUETYPE_FONT, ft);
        for (int c = 2; c + 2 < a.length; c += 3) {
            Guia u = new Guia(m);
            u.ubicar(Double.parseDouble(a[c]), Double.parseDouble(a[c + 1]));
            if (!u.empezarSimulacion()) throw new Exception("no hay calles en " + a[c] + "," + a[c + 1]);
            Motor o = new Motor(m, u);
            Navegador nav = null;
            if (c / 3 % 3 != 1) {
                Ruta ru = red.buscar(u.x, u.y, Double.NaN, u.x + (c / 3 % 3 == 0 ? 6000 : 60000), u.y + (c / 3 % 3 == 0 ? 4000 : 60000));
                if (ru != null) { ru.destino = "Destino de prueba"; nav = new Navegador(ru); u.simularRuta(ru); o.nav = nav; }
            }
            o.nombres = new String[]{"Radio", "YouTube", "Spotify", "Maps", "Aplicaciones del sistema", null};
            int tema = c / 3 % 3;
            conTapa = tema != 1;
            o.metal = 0xFFA9AFB6; o.dia = "Jueves"; o.fecha = "24 de dic"; o.temperatura = tema == 1 ? null : tema == 0 ? 31 : 7; o.radarCerca = tema == 0 ? null : tema == 1 ? new double[]{320, 60, 0, 1} : new double[]{480, 0, 1, 0}; o.hayNueva = tema == 1; o.cancion = tema == 1 ? null : "Canción de ejemplo"; o.artista = tema == 1 ? "Tocá acá para conectarla" : "Artista"; o.sonando = tema == 0; o.avance = tema == 1 ? -1 : .4;
            if (tema == 1) { o.cuero = 0xFF4A1620; o.metal = 0xFF565C64; o.detalle = 0xFFFF6257; o.costura = 0xFFE4E5E8; }
            if (tema == 2) { o.deNoche = true; o.cuero = 0xFF24262A; o.detalle = 0xFF4DA3FF; o.costura = 0xFF4DA3FF; }
            o.radares = tema != 1;
            o.hora = "14:40"; o.estado = "Simulación"; o.colorEstado = 0xFF8BE0AB; o.internet = c % 2 == 0;
            String[] pk = {"com.navradio", "com.google.android.youtube", "com.spotify.music", "com.google.android.apps.maps", "", ""};
            for (int i = 0; i < 6; i++) o.contorno[i] = i == 4 ? Iconos.TODAS : i == 5 ? -1 : Iconos.para(pk[i], o.nombres[i]);
            if (tema == 1) for (int i = 0; i < 6; i++) { o.nombres[i] = Iconos.NOMBRES[i * 4 + 3 > 26 ? 26 : i * 4 + 3]; o.contorno[i] = i * 4 + 3 > 26 ? 26 : i * 4 + 3; }
            BufferedImage base = new BufferedImage(1280, 720, BufferedImage.TYPE_INT_RGB);
            Graphics2D gb = base.createGraphics();
            o.fondo(new Prueba(gb), 0, 0, 1280, 720);
            gb.dispose();
            BufferedImage im = new BufferedImage(1280, 720, BufferedImage.TYPE_INT_RGB);
            StringBuilder rec = new StringBuilder();
            String ult = "";
            int cuadros = 30 * Integer.parseInt(a[c + 2]), foto = 0;
            long t0 = System.nanoTime();
            for (int i = 1; i <= cuadros; i++) {
                u.avanzar(1 / 30.);
                if (nav != null && i % 30 == 0) { double[] z = u.simulado(); java.util.List<String> voz = nav.mover(z[0], z[1], z[2]); if (!voz.isEmpty()) rec.append("\n    " + Math.round(nav.s) + " m: " + voz); if (nav.perdido) throw new Exception("se perdió en " + nav.s); }
                Graphics2D g = im.createGraphics();
                Prueba l = new Prueba(g);
                if (i % 3 == 0 || i == cuadros) { g.drawImage(base, 0, 0, null); o.cuadro(l, i % 3 == 0 ? .1 : .033); }
                g.dispose();
                if (u.nombre != null && !u.nombre.equals(ult)) { ult = u.nombre; rec.append(" > ").append(ult); }
                if (i % (cuadros / 3) == 0) ImageIO.write(im, "png", new File(dir, "vista-" + (c / 3) + "-" + foto++ + ".png"));
            }
            System.out.printf("Recorrido%s%n%.1f ms por cuadro%n", rec, (System.nanoTime() - t0) / 1e6 / (cuadros / 3));
        }
    }
}
