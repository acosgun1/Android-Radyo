package com.sade.radyo;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.View;

import java.util.Random;

/** Winamp temasi: sahte spektrum cubugu (yayindan analiz yapmaz). */
public class Spectrum extends View {
    private static final int BARS = 14;
    private final float[] h = new float[BARS], target = new float[BARS];
    private final Paint paint = new Paint();
    private final Random rnd = new Random();
    private boolean active;
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            for (int i = 0; i < BARS; i++) {
                if (active && rnd.nextInt(3) == 0) target[i] = 0.15f + rnd.nextFloat() * 0.85f;
                if (!active) target[i] = 0.04f;
                h[i] += (target[i] - h[i]) * 0.45f;
            }
            invalidate();
            if (isAttachedToWindow()) postDelayed(this, 80);
        }
    };

    Spectrum(Context c) {
        super(c);
    }

    public Spectrum(Context c, android.util.AttributeSet a) {
        super(c, a);
    }

    void setActive(boolean a) {
        active = a;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        post(tick);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(tick);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onSizeChanged(int w, int hgt, int ow, int oh) {
        Context c = getContext();
        int a = Ui.a(c, "cSpecA"), b = Ui.a(c, "cSpecB"), d = Ui.a(c, "cSpecC");
        paint.setShader(Ui.flag(c, "specSmooth")
                ? new LinearGradient(0, 0, 0, hgt, new int[]{a, b, d}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP)
                : new LinearGradient(0, 0, 0, hgt, new int[]{a, a, b, b, d, d},
                        new float[]{0f, 0.15f, 0.15f, 0.4f, 0.4f, 1f}, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas cv) {
        float gap = Ui.dp(getContext(), 2), bw = (getWidth() - gap * (BARS - 1)) / BARS;
        for (int i = 0; i < BARS; i++) {
            float x = i * (bw + gap), top = getHeight() * (1f - h[i]);
            cv.drawRect(x, top, x + bw, getHeight(), paint);
        }
    }
}
