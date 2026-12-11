package com.sade.radyo;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.widget.ImageView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;

import java.util.function.Consumer;

/** Tasarimdaki dinamik arka planlar. */
final class Ui {
    private Ui() { }

    static int c(Context ctx, int res) {
        try {
            String n = ctx.getResources().getResourceEntryName(res);
            int attr = ctx.getResources().getIdentifier("c_" + n, "attr", ctx.getPackageName());
            android.util.TypedValue tv = new android.util.TypedValue();
            if (attr != 0 && ctx.getTheme().resolveAttribute(attr, tv, true)
                    && tv.type >= android.util.TypedValue.TYPE_FIRST_COLOR_INT
                    && tv.type <= android.util.TypedValue.TYPE_LAST_COLOR_INT) return tv.data;
        } catch (Exception ignored) { }
        return androidx.core.content.ContextCompat.getColor(ctx, res);
    }

    static boolean win(Context ctx) {
        android.util.TypedValue tv = new android.util.TypedValue();
        int attr = ctx.getResources().getIdentifier("isWinamp", "attr", ctx.getPackageName());
        return attr != 0 && ctx.getTheme().resolveAttribute(attr, tv, true) && tv.data != 0;
    }

    private static boolean resolve(Context ctx, String name, android.util.TypedValue tv) {
        int attr = ctx.getResources().getIdentifier(name, "attr", ctx.getPackageName());
        return attr != 0 && ctx.getTheme().resolveAttribute(attr, tv, true);
    }

    /** Tema renk ozelligi (cLcdText gibi). */
    static int a(Context ctx, String name) {
        android.util.TypedValue tv = new android.util.TypedValue();
        return resolve(ctx, name, tv) ? tv.data : 0xFFFF00FF;
    }

    /** Tema kaynak ozelligi (dBtn gibi) -> drawable kaynak kimligi. */
    static int res(Context ctx, String name) {
        android.util.TypedValue tv = new android.util.TypedValue();
        return resolve(ctx, name, tv) ? tv.resourceId : 0;
    }

    static boolean flag(Context ctx, String name) {
        android.util.TypedValue tv = new android.util.TypedValue();
        return resolve(ctx, name, tv) && tv.data != 0;
    }

    static int num(Context ctx, String name) {
        android.util.TypedValue tv = new android.util.TypedValue();
        return resolve(ctx, name, tv) ? tv.data : 0;
    }

    static String str(Context ctx, String name, String def) {
        android.util.TypedValue tv = new android.util.TypedValue();
        if (resolve(ctx, name, tv) && tv.string != null) return tv.string.toString();
        return def;
    }

    /** Temanin ana yazi tipi: Winamp'ta VT323, digerlerinde sistem. */
    static android.graphics.Typeface tf(Context ctx, boolean bold) {
        if (flag(ctx, "monoFont")) return Winamp.mono(ctx, bold);
        return bold ? android.graphics.Typeface.DEFAULT_BOLD : android.graphics.Typeface.DEFAULT;
    }

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable box(Context c, int fill, float radius, float stroke, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(win(c) ? 0 : dp(c, radius));
        if (stroke > 0) g.setStroke(dp(c, stroke), strokeColor);
        return g;
    }

    /** CSS linear-gradient(90deg, from, to) */
    static GradientDrawable hGradient(Context c, int from, int to, float radius, float stroke, int strokeColor) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{from, to});
        g.setCornerRadius(win(c) ? 0 : dp(c, radius));
        if (stroke > 0) g.setStroke(dp(c, stroke), strokeColor);
        return g;
    }

    /** Sol kenari 4dp renkli kart (favoriler). */
    static Drawable leftBorderCard(Context c, int leftColor, Drawable inner, float radius) {
        GradientDrawable left = box(c, leftColor, radius, 0, 0);
        GradientDrawable hole = box(c, c(c, R.color.bg), radius, 0, 0);
        LayerDrawable ld = new LayerDrawable(new Drawable[]{left, hole, inner});
        int l = dp(c, 4);
        ld.setLayerInset(1, l, 0, 0, 0);
        ld.setLayerInset(2, l, 0, 0, 0);
        return ld;
    }

    static GradientDrawable innerCard(Context c, int from, int to, int border) {
        float r = win(c) ? 0 : dp(c, 11), rl = win(c) ? 0 : dp(c, 8);
        GradientDrawable g = from == to
                ? new GradientDrawable()
                : new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{from, to});
        if (from == to) g.setColor(from);
        g.setCornerRadii(new float[]{rl, r, r, r, r, r, rl, r});
        g.setStroke(dp(c, 1), border);
        return g;
    }

    /** Kanal logosunu yukler; onResult(true) logo gorundu, false: emoji gosterilmeli. */
    static void loadLogo(ImageView iv, Station s, Consumer<Boolean> onResult) {
        Context c = iv.getContext();
        Glide.with(c).clear(iv);
        iv.setImageDrawable(null);
        onResult.accept(false);
        if (s == null || !s.logo.startsWith("http")) return;
        Glide.with(c).load(s.logo).fitCenter().listener(new RequestListener<Drawable>() {
            @Override
            public boolean onLoadFailed(GlideException e, Object model, Target<Drawable> t, boolean first) {
                onResult.accept(false);
                return false;
            }

            @Override
            public boolean onResourceReady(Drawable r, Object model, Target<Drawable> t, DataSource d, boolean first) {
                onResult.accept(true);
                return false;
            }
        }).into(iv);
    }
}
