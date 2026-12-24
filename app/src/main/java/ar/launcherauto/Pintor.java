package ar.launcherauto;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

import ar.launcherauto.motor.Lienzo;

/** Dibuja en un Canvas de Android. */
final class Pintor implements Lienzo {
    Canvas c;
    Bitmap disco;
    private final Rect corte = new Rect();
    Drawable[] iconos = new Drawable[6];
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), t = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Path camino = new Path(), circulo = new Path();
    private final RectF q = new RectF();
    private final Typeface fina = Typeface.create("sans-serif", Typeface.NORMAL), gruesa = Typeface.create("sans-serif", Typeface.BOLD);

    @Override public void empezar() { camino.rewind(); camino.setFillType(Path.FillType.WINDING); }
    @Override public void mover(float x, float y) { camino.moveTo(x, y); }
    @Override public void linea(float x, float y) { camino.lineTo(x, y); }
    @Override public void curva(float a, float b, float x, float y) { camino.quadTo(a, b, x, y); }
    @Override public void cerrar() { camino.close(); }

    private Paint relleno(int color) {
        p.setStyle(Paint.Style.FILL);
        p.setShader(null);
        p.setColor(color);
        return p;
    }

    @Override public void pintar(int color) { if (!camino.isEmpty()) c.drawPath(camino, relleno(color)); }

    @Override public void pintar(int a, int b, float y0, float y1) {
        relleno(0xFF000000).setShader(new LinearGradient(0, y0, 0, y1, a, b, Shader.TileMode.CLAMP));
        c.drawPath(camino, p);
        p.setShader(null);
    }

    @Override public void pintarTextura(int[] px, int w, int h) {
        relleno(0xFF000000).setShader(new BitmapShader(Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        c.drawPath(camino, p);
        p.setShader(null);
    }

    @Override public void raya(float x0, float y0, float x1, float y1, float ancho, int color) {
        relleno(color).setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(ancho);
        p.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(x0, y0, x1, y1, p);
    }

    @Override public void textoGirado(String s, float x, float y, float grados, float tam, int color, int borde) {
        c.save();
        c.translate(x, y);
        c.rotate(grados);
        letra(tam, true).setTextAlign(Paint.Align.CENTER);
        t.setStyle(Paint.Style.STROKE);
        t.setStrokeWidth(5);
        t.setStrokeJoin(Paint.Join.ROUND);
        t.setColor(borde);
        c.drawText(s, 0, tam * .35f, t);
        t.setStyle(Paint.Style.FILL);
        t.setColor(color);
        c.drawText(s, 0, tam * .35f, t);
        c.restore();
    }

    @Override public boolean tapa(float x, float y, float w, float h) {
        Bitmap b = disco;
        if (b == null || b.isRecycled()) return false;
        float bw = b.getWidth(), bh = b.getHeight(), e = Math.max(w / bw, h / bh), u = w / e, v = h / e;
        corte.set((int) ((bw - u) / 2), (int) ((bh - v) / 2), (int) ((bw + u) / 2), (int) ((bh + v) / 2));
        q.set(x, y, x + w, y + h);
        p.setShader(null);
        p.setColor(0xFF000000);
        p.setFilterBitmap(true);
        c.drawBitmap(b, corte, q, p);
        return true;
    }

    @Override public void recortarTrazo() { c.save(); c.clipPath(camino); }

    @Override public void ovalo(float x, float y, float a, float b, int color) {
        q.set(x - a, y - b, x + a, y + b);
        c.drawOval(q, relleno(color));
    }

    @Override public void caja(float x, float y, float w, float h, float r, int color) {
        q.set(x, y, x + w, y + h);
        c.drawRoundRect(q, r, r, relleno(color));
    }

    @Override public void arco(float x, float y, float r, float ancho, float desde, float barrido, int color) {
        q.set(x - r, y - r, x + r, y + r);
        relleno(color).setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(ancho);
        p.setStrokeCap(Paint.Cap.ROUND);
        c.drawArc(q, desde, barrido, false, p);
    }

    private Paint letra(float tam, boolean negrita) {
        t.setTypeface(negrita ? gruesa : fina);
        t.setTextSize(tam);
        return t;
    }

    @Override public void texto(String s, float x, float y, float tam, boolean negrita, int alin, int color) {
        letra(tam, negrita).setColor(color);
        t.setTextAlign(alin == 0 ? Paint.Align.LEFT : alin == 1 ? Paint.Align.CENTER : Paint.Align.RIGHT);
        c.drawText(s, x, y + tam * .35f, t);
    }

    @Override public float ancho(String s, float tam, boolean negrita) { return letra(tam, negrita).measureText(s); }

    /** Se carga una vez del instalador. */
    static Typeface tecno;

    private Paint letraTecno(float tam) {
        t.setTypeface(tecno != null ? tecno : gruesa);
        t.setTextSize(tam);
        return t;
    }

    @Override public void tecno(String s, float x, float y, float tam, int alin, int color) {
        letraTecno(tam).setColor(color);
        t.setTextAlign(alin == 0 ? Paint.Align.LEFT : alin == 1 ? Paint.Align.CENTER : Paint.Align.RIGHT);
        c.drawText(s, x, y + tam * .35f, t);
    }

    @Override public float anchoTecno(String s, float tam) { return letraTecno(tam).measureText(s); }

    @Override public void icono(int i, float x, float y, float l) {
        Drawable d = iconos[i];
        if (d == null) return;
        d.setBounds(Math.round(x - l / 2), Math.round(y - l / 2), Math.round(x + l / 2), Math.round(y + l / 2));
        d.draw(c);
    }

    @Override public void recortarCirculo(float x, float y, float r) {
        c.save();
        circulo.rewind();
        circulo.addCircle(x, y, r, Path.Direction.CW);
        c.clipPath(circulo);
    }

    @Override public void guardar(float x, float y, float e) { c.save(); c.translate(x, y); c.scale(e, e); }
    @Override public void volver() { c.restore(); }
}
