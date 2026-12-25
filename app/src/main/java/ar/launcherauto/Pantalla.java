package ar.launcherauto;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.Choreographer;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;

import ar.launcherauto.motor.Guia;
import ar.launcherauto.motor.Motor;

/** La pantalla del launcher: redibuja el mapa unas 30 veces por segundo. */
@SuppressLint("ViewConstructor")
final class Pantalla extends View implements Choreographer.FrameCallback {
    interface Toque { void boton(int i, boolean largo); }

    final Pintor pintor = new Pintor();
    private final Motor motor;
    private final Guia guia;
    private final GestureDetector gestos;
    private Bitmap fondo;
    private boolean fondoViejo = true, viva;
    private float escala = 1, dx, dy;
    private long ultimo;
    double porSegundo;

    Pantalla(Context c, Motor m, Guia g, final Toque toque) {
        super(c);
        motor = m;
        guia = g;
        gestos = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onSingleTapUp(MotionEvent e) { avisar(e, false); return true; }
            @Override public void onLongPress(MotionEvent e) { avisar(e, true); }
            private void avisar(MotionEvent e, boolean largo) {
                int i = Motor.tocar((e.getX() - dx) / escala, (e.getY() - dy) / escala);
                if (i >= 0) toque.boton(i, largo);
            }
        });
        setContentDescription("Mapa con tu auto y accesos a tus apps");
    }

    void rehacerFondo() { fondoViejo = true; invalidate(); }

    void andar(boolean si) {
        if (si == viva) return;
        viva = si;
        ultimo = 0;
        if (si) Choreographer.getInstance().postFrameCallback(this);
        else Choreographer.getInstance().removeFrameCallback(this);
    }

    @Override public void doFrame(long t) {
        if (!viva) return;
        Choreographer.getInstance().postFrameCallback(this);
        if (t - ultimo > 28_000_000L) invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int a, int b) {
        escala = Math.min(w / 1280f, h / 720f);
        dx = (w - 1280 * escala) / 2;
        dy = (h - 720 * escala) / 2;
        fondo = null;
        fondoViejo = true;
    }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        if (fondo == null) fondo = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        if (fondoViejo) {
            fondoViejo = false;
            fondo.eraseColor(0);
            Canvas f = new Canvas(fondo);
            f.translate(dx, dy);
            f.scale(escala, escala);
            pintor.c = f;
            motor.fondo(pintor, -dx / escala, -dy / escala, (w - dx) / escala, (h - dy) / escala);
        }
        long t = System.nanoTime();
        double dt = ultimo == 0 ? .03 : Math.min(.25, (t - ultimo) / 1e9);
        ultimo = t;
        porSegundo += (1 / Math.max(.005, dt) - porSegundo) * .05;
        guia.avanzar(dt);
        boolean entero = motor.entero();
        if (!entero) c.drawBitmap(fondo, 0, 0, null);
        c.save();
        c.translate(dx, dy);
        c.scale(escala, escala);
        pintor.c = c;
        motor.mapa(pintor, dt);
        if (entero) {
            c.restore();
            c.drawBitmap(fondo, 0, 0, null);
            c.save();
            c.translate(dx, dy);
            c.scale(escala, escala);
        }
        motor.frente(pintor);
        c.restore();
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) motor.apretado = Motor.tocar((e.getX() - dx) / escala, (e.getY() - dy) / escala);
        else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) motor.apretado = -1;
        return gestos.onTouchEvent(e);
    }
}
