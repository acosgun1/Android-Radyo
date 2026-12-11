package com.sade.radyo;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.res.ResourcesCompat;

/** Winamp penceresi baslik cubugu: [BASLIK] ||||seritler|||| [sag etiket] */
public class WinTitleBar extends LinearLayout {
    public WinTitleBar(Context c) { this(c, null); }

    public WinTitleBar(Context c, AttributeSet attrs) {
        super(c, attrs);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        Typeface tf = Ui.tf(c, false);
        boolean xp = Ui.num(c, "tbKind") == 1;
        int tcol = Ui.a(c, "cTbText");
        String title = "", right = null;
        int rightId = View.NO_ID;
        if (attrs != null) {
            TypedArray a = c.obtainStyledAttributes(attrs, R.styleable.WinTitleBar);
            title = a.getString(R.styleable.WinTitleBar_title);
            right = a.getString(R.styleable.WinTitleBar_right);
            rightId = a.getResourceId(R.styleable.WinTitleBar_rightId, View.NO_ID);
            a.recycle();
        }
        if (xp) { // Windows XP (Luna) mavi baslik cubugu
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0xFF3C8CF4, 0xFF0A5BD8, 0xFF0A4BC0});
            float r = Ui.dp(c, 5);
            g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
            setBackground(g);
            setPadding(Ui.dp(c, 4), Ui.dp(c, 3), Ui.dp(c, 4), Ui.dp(c, 3));
            TextView t = chip(c, Typeface.DEFAULT_BOLD, title == null ? "" : title, tcol, 13, 0f, View.NO_ID);
            t.setShadowLayer(1, 1, 1, 0xFF0A246A);
            addView(t, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
            if (right != null || rightId != View.NO_ID) {
                addView(chip(c, Typeface.DEFAULT, right == null ? "" : right, tcol, 12, 0f, rightId));
            }
            return;
        }
        if (Ui.num(c, "tbKind") >= 2) { // Hi-Fi / Braun: yazi + ince cizgi
            setPadding(Ui.dp(c, 2), 0, Ui.dp(c, 2), 0);
            addView(chip(c, tf, title == null ? "" : title, tcol, 15, 2f, View.NO_ID));
            View line = new View(c);
            line.setBackgroundColor(Ui.a(c, "cTbS1"));
            LayoutParams llp = new LayoutParams(0, Ui.dp(c, 1), 1);
            llp.setMargins(Ui.dp(c, 6), 0, Ui.dp(c, 6), 0);
            addView(line, llp);
            if (right != null || rightId != View.NO_ID) {
                addView(chip(c, tf, right == null ? "" : right, tcol, 14, 1f, rightId));
            }
            return;
        }
        addView(chip(c, tf, title == null ? "" : title, tcol, 15, 2f, View.NO_ID));
        View stripes = new StripeView(c);
        LayoutParams lp = new LayoutParams(0, Ui.dp(c, 13), 1);
        lp.setMargins(Ui.dp(c, 2), 0, Ui.dp(c, 2), 0);
        addView(stripes, lp);
        if (right != null || rightId != View.NO_ID) {
            addView(chip(c, tf, right == null ? "" : right, tcol, 14, 1f, rightId));
        }
    }

    private TextView chip(Context c, Typeface tf, String text, int color, float sp, float spacing, int id) {
        TextView t = new TextView(c);
        if (id != View.NO_ID) t.setId(id);
        t.setText(text);
        t.setTypeface(tf);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setLetterSpacing(spacing / 15f);
        t.setSingleLine(true);
        t.setIncludeFontPadding(false);
        t.setBackgroundColor(Ui.a(c, "cTbBg"));
        t.setPadding(Ui.dp(c, 6), Ui.dp(c, 1), Ui.dp(c, 6), Ui.dp(c, 1));
        return t;
    }
}
