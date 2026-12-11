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
        Typeface tf = ResourcesCompat.getFont(c, R.font.vt323);
        String title = "", right = null;
        int rightId = View.NO_ID;
        if (attrs != null) {
            TypedArray a = c.obtainStyledAttributes(attrs, R.styleable.WinTitleBar);
            title = a.getString(R.styleable.WinTitleBar_title);
            right = a.getString(R.styleable.WinTitleBar_right);
            rightId = a.getResourceId(R.styleable.WinTitleBar_rightId, View.NO_ID);
            a.recycle();
        }
        addView(chip(c, tf, title == null ? "" : title, 0xFFE8ECF5, 15, 2f, View.NO_ID));
        View stripes = new StripeView(c);
        LayoutParams lp = new LayoutParams(0, Ui.dp(c, 13), 1);
        lp.setMargins(Ui.dp(c, 2), 0, Ui.dp(c, 2), 0);
        addView(stripes, lp);
        if (right != null || rightId != View.NO_ID) {
            addView(chip(c, tf, right == null ? "" : right, 0xFFE8ECF5, 14, 1f, rightId));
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
        t.setBackgroundColor(0xFF2B303D);
        t.setPadding(Ui.dp(c, 6), Ui.dp(c, 1), Ui.dp(c, 6), Ui.dp(c, 1));
        return t;
    }
}
