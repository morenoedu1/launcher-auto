package ar.launcherauto.radares;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.widget.TextView;

final class Vistas {
    static final int AMBAR = 0xFFFFB020, GRIS = 0xFF262B33, BLANCO = 0xFFFFFFFF, OSCURO = 0xFF14171C, SUAVE = 0xFFB4BCC8;

    static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static TextView texto(Context c, String t, int sp, int color) {
        TextView v = new TextView(c);
        v.setText(t);
        v.setTextSize(sp);
        v.setTextColor(color);
        return v;
    }

    static TextView boton(Context c, String t, int sp, boolean fuerte, Runnable accion) {
        TextView v = texto(c, t, sp, fuerte ? OSCURO : BLANCO);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(c, 10), dp(c, 8), dp(c, 10), dp(c, 8));
        GradientDrawable g = new GradientDrawable();
        g.setColor(fuerte ? AMBAR : GRIS);
        g.setCornerRadius(dp(c, 16));
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF), g, null));
        v.setOnClickListener(x -> accion.run());
        return v;
    }
}
