package com.sade.radyo;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/** Winamp baslik cubugunun dikey seritli dolgusu. */
public class StripeView extends View {
    private final Paint p = new Paint();

    public StripeView(Context c) { super(c); }
    public StripeView(Context c, AttributeSet a) { super(c, a); }

    @Override
    protected void onDraw(Canvas cv) {
        float w = Ui.dp(getContext(), 2);
        p.setColor(Ui.a(getContext(), "cTbS1"));
        cv.drawRect(0, 0, getWidth(), getHeight(), p);
        p.setColor(Ui.a(getContext(), "cTbS2"));
        boolean on = true;
        for (float x = 0; x < getWidth(); x += w, on = !on) {
            if (on) cv.drawRect(x, 0, Math.min(x + w, getWidth()), getHeight(), p);
        }
    }
}
