package ar.launcherauto;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import java.util.List;

/** Lista de apps con su ícono y su nombre, con renglones altos para tocar en el auto. */
final class ListaApps extends BaseAdapter {
    private final Context c;
    private final PackageManager pm;
    private final List<ResolveInfo> l;
    private final int extra;

    /** Con conTodas, el primer renglón es "Todas las apps". */
    ListaApps(Context c, List<ResolveInfo> l, boolean conTodas) {
        this.c = c;
        this.l = l;
        pm = c.getPackageManager();
        extra = conTodas ? 1 : 0;
    }

    @Override public int getCount() { return l.size() + extra; }
    @Override public Object getItem(int i) { return i; }
    @Override public long getItemId(int i) { return i; }

    @Override public View getView(int i, View v, ViewGroup p) {
        TextView t = (TextView) v;
        float d = c.getResources().getDisplayMetrics().density;
        if (t == null) {
            t = new TextView(c);
            t.setTextAppearance(android.R.style.TextAppearance_Material_Subhead);
            t.setTextColor(0xFFFFF7E6);
            t.setTextSize(20);
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setMinHeight((int) (64 * d));
            t.setPadding((int) (24 * d), 0, (int) (24 * d), 0);
            t.setCompoundDrawablePadding((int) (18 * d));
        }
        boolean todas = i < extra;
        Drawable ic = todas ? c.getDrawable(R.drawable.todas) : l.get(i - extra).loadIcon(pm);
        if (ic != null) ic.setBounds(0, 0, (int) (44 * d), (int) (44 * d));
        t.setCompoundDrawables(ic, null, null, null);
        t.setText(todas ? "Todas las apps" : l.get(i - extra).loadLabel(pm));
        return t;
    }
}
