package ar.launcherauto;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

import ar.launcherauto.motor.Iconos;

/** Un ícono de contorno para mostrar en las listas. */
final class Contorno extends Drawable {
    private final Pintor p = new Pintor();
    private final int i;

    Contorno(int i) { this.i = i; }

    @Override public void draw(Canvas c) {
        p.c = c;
        Iconos.dibujar(p, i, "", getBounds().exactCenterX(), getBounds().exactCenterY(), getBounds().width(), 0xFFFFF7E6);
    }

    @Override public void setAlpha(int a) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
