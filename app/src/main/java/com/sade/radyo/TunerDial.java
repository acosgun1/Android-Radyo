package com.sade.radyo;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/** Hi-Fi teması: dekoratif frekans skalası ve ibre (kanala göre konumlanır, gerçek frekans değildir). */
public class TunerDial extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float pos = 0.5f;

    public TunerDial(Context c) { super(c); }
    public TunerDial(Context c, AttributeSet a) { super(c, a); }

    void setSeed(String name) {
        float np = name == null ? 0.5f : 0.06f + 0.88f * ((name.hashCode() & 0x7fffffff) % 1000) / 1000f;
        if (Math.abs(np - pos) > 0.001f) { pos = np; invalidate(); }
    }

    @Override
    protected void onDraw(Canvas cv) {
        int col = Ui.a(getContext(), "cScreenText"), dim = Ui.a(getContext(), "cLcdDim");
        float w = getWidth(), h = getHeight();
        float base = h * 0.62f;
        p.setStrokeWidth(Ui.dp(getContext(), 1));
        p.setColor(dim);
        cv.drawLine(0, base, w, base, p);
        p.setTextSize(Ui.dp(getContext(), 11));
        p.setTypeface(Ui.tf(getContext(), false));
        p.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i <= 40; i++) {
            float x = w * (0.03f + 0.94f * i / 40f);
            boolean major = i % 8 == 0;
            p.setColor(major ? col : dim);
            cv.drawLine(x, base, x, base - (major ? h * 0.3f : h * 0.14f), p);
            if (major) cv.drawText(String.valueOf(88 + i / 2), x, h - 1, p);
        }
        float nx = w * (0.03f + 0.94f * pos);
        p.setColor(0xFFFF4B2D);
        p.setStrokeWidth(Ui.dp(getContext(), 2));
        cv.drawLine(nx, 0, nx, base + h * 0.1f, p);
    }
}
