package com.sade.radyo;

import android.content.Context;
import android.graphics.Typeface;

import androidx.core.content.res.ResourcesCompat;

/** Winamp temasi yardimcilari. */
final class Winamp {
    private Winamp() { }

    static final int GREEN = 0xFF2DFF3A, YELLOW = 0xFFFFD02D, METAL_TEXT = 0xFFE8ECF5, DIM = 0xFF5D667C;

    static Typeface mono(Context c, boolean bold) {
        Typeface base = ResourcesCompat.getFont(c, R.font.vt323);
        return base == null ? Typeface.MONOSPACE : Typeface.create(base, bold ? Typeface.BOLD : Typeface.NORMAL);
    }
}
