package com.giftcraft.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/** Chunky 20-block progress bar. */
public class PixelBar extends View {
    private static final int N = 20;
    private final Paint paint = new Paint();
    private int pct;
    private final int ink, panel, accent;

    public PixelBar(Context c, AttributeSet a) {
        super(c, a);
        ink = c.getColor(R.color.px_ink);
        panel = c.getColor(R.color.px_panel);
        accent = c.getColor(R.color.px_accent);
    }

    public void setProgress(int p) {
        pct = Math.max(0, Math.min(100, p));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float b = Px.dp(getContext(), 2);
        paint.setColor(ink);
        c.drawRect(0, 0, w, h, paint);
        float gap = Px.dp(getContext(), 2);
        float inner = w - 2 * b - gap * (N + 1);
        float cw = inner / N;
        int filled = pct * N / 100;
        for (int i = 0; i < N; i++) {
            float x = b + gap + i * (cw + gap);
            paint.setColor(i < filled ? accent : panel);
            c.drawRect(x, b + gap, x + cw, h - b - gap, paint);
        }
    }
}
