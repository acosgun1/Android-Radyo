package com.sade.radyo;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Winamp 2.x gorunumu: kabartmali tuslar, seritli baslik, monospace yazi. */
final class Winamp {
    private Winamp() { }

    static final int LIGHT = 0xFFA9B2C6, DARK = 0xFF151820, GREEN = 0xFF2DFF3A;

    /** Kabartmali (raised) veya basili (inset) dikdortgen. */
    static Drawable bevel(Context c, int top, int bottom, boolean raised) {
        int e = Ui.dp(c, 2);
        GradientDrawable outer = new GradientDrawable();
        outer.setColor(raised ? DARK : LIGHT);
        GradientDrawable edge = new GradientDrawable();
        edge.setColor(raised ? LIGHT : DARK);
        GradientDrawable fill = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bottom});
        LayerDrawable ld = new LayerDrawable(new Drawable[]{outer, edge, fill});
        ld.setLayerInset(1, 0, 0, e, e);
        ld.setLayerInset(2, e, e, e, e);
        return ld;
    }

    static Drawable button(Context c, boolean raised) {
        return raised ? bevel(c, 0xFF7B8397, 0xFF3D4455, true) : bevel(c, 0xFF2B303D, 0xFF4A5163, false);
    }

    static Drawable lcd(Context c) {
        return bevel(c, 0xFF000000, 0xFF000000, false);
    }

    /** Baslik cubugu deseni: dikey seritler. */
    static final class Stripes extends Drawable {
        private final Paint p = new Paint();
        private final float w;

        Stripes(Context c) {
            w = Ui.dp(c, 2);
        }

        @Override
        public void draw(Canvas cv) {
            android.graphics.Rect b = getBounds();
            p.setColor(0xFF3A4153);
            cv.drawRect(b, p);
            p.setColor(0xFF6B7590);
            boolean on = true;
            for (float x = b.left; x < b.right; x += w, on = !on) {
                if (on) cv.drawRect(x, b.top + w, Math.min(x + w, b.right), b.bottom - w, p);
            }
            p.setColor(LIGHT);
            cv.drawRect(b.left, b.top, b.right, b.top + w / 2, p);
            p.setColor(DARK);
            cv.drawRect(b.left, b.bottom - w / 2, b.right, b.bottom, p);
        }

        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    static Typeface mono(boolean bold) {
        return Typeface.create(Typeface.MONOSPACE, bold ? Typeface.BOLD : Typeface.NORMAL);
    }

    /** Agaci Winamp gorunumune cevirir (tekrar cagrilabilir). */
    static void skin(View v) {
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            Typeface cur = t.getTypeface();
            if (cur != null && cur.isMonospace()) { /* zaten */ } else {
                t.setTypeface(mono(cur != null && cur.isBold()));
            }
        }
        if ("topbar".equals(v.getTag()) && v instanceof LinearLayout) skinTopbar((LinearLayout) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) skin(g.getChildAt(i));
        }
    }

    private static void skinTopbar(LinearLayout bar) {
        Context c = bar.getContext();
        bar.setTag("topbar_done");
        bar.setBackground(new Stripes(c));
        bar.setPadding(Ui.dp(c, 6), Ui.dp(c, 6), Ui.dp(c, 6), Ui.dp(c, 6));
        if (bar.getChildCount() == 0 || !(bar.getChildAt(0) instanceof TextView)) return;
        TextView title = (TextView) bar.getChildAt(0);
        title.setAllCaps(true);
        title.setLetterSpacing(0.15f);
        title.setTextSize(11);
        title.setTypeface(mono(true));
        title.setTextColor(0xFFE8ECF5);
        title.setBackgroundColor(0xFF2B303D);
        title.setPadding(Ui.dp(c, 8), Ui.dp(c, 2), Ui.dp(c, 8), Ui.dp(c, 2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        title.setLayoutParams(lp);
        View spacer = new View(c);
        bar.addView(spacer, 1, new LinearLayout.LayoutParams(0, 1, 1));
    }
}
