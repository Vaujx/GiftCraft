package com.giftcraft.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

import java.util.Random;

/**
 * A pixel-art gift box on a 20x20 grid. The lid pops open, light spills out and
 * confetti flies. playOnce() leaves it open (welcome); loop() repeats (loading).
 */
public class PixelGiftView extends View {
    private static final int G = 20;
    private static final float CYCLE = 2.6f; // seconds per loop
    private static final int N = 16;

    private final Paint p = new Paint();
    private final int ink, box, boxDark, lid, ribbon;
    private final int[] conf = new int[3];
    private final float[] sx = new float[N], vx = new float[N], vy = new float[N];
    private final int[] size = new int[N];

    private float phase;
    private boolean holdOpen;
    private ValueAnimator anim;
    private int cell, ox, oy;

    public PixelGiftView(Context c) { this(c, null); }

    public PixelGiftView(Context c, AttributeSet a) {
        super(c, a);
        p.setAntiAlias(false);
        p.setStyle(Paint.Style.FILL);
        ink = c.getColor(R.color.px_ink);
        box = c.getColor(R.color.px_box);
        boxDark = c.getColor(R.color.px_box_dark);
        lid = c.getColor(R.color.px_lid);
        ribbon = c.getColor(R.color.px_ribbon);
        conf[0] = c.getColor(R.color.px_c1);
        conf[1] = c.getColor(R.color.px_c2);
        conf[2] = c.getColor(R.color.px_c3);
        Random r = new Random(7);
        for (int i = 0; i < N; i++) {
            sx[i] = 8 + r.nextInt(5);
            vx[i] = (r.nextFloat() - 0.5f) * 13f;
            vy[i] = -(6f + r.nextFloat() * 7f);
            size[i] = r.nextInt(3) == 0 ? 2 : 1;
        }
    }

    public void playOnce() {
        stop();
        holdOpen = true;
        anim = ValueAnimator.ofFloat(0f, 0.97f);
        anim.setDuration((long) (0.97f * CYCLE * 1000));
        anim.setInterpolator(new LinearInterpolator());
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator a) {
                phase = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        anim.start();
    }

    public void loop() {
        stop();
        holdOpen = false;
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration((long) (CYCLE * 1000));
        anim.setInterpolator(new LinearInterpolator());
        anim.setRepeatCount(ValueAnimator.INFINITE);
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator a) {
                phase = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        anim.start();
    }

    public void stop() {
        if (anim != null) {
            anim.cancel();
            anim = null;
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }

    // ------------------------------------------------------------ animation
    private int raise() {
        float t = phase;
        if (holdOpen && t >= 0.45f) return 5;
        if (t < 0.20f) return 0;
        if (t < 0.45f) {
            float k = (t - 0.20f) / 0.25f;
            k = 1f - (1f - k) * (1f - k);
            return Math.round(k * 5f);
        }
        if (t < 0.80f) return 5;
        if (t < 0.95f) {
            float k = (t - 0.80f) / 0.15f;
            return Math.round((1f - k) * 5f);
        }
        return 0;
    }

    private void rc(Canvas c, int x, int y, int w, int h, int color) {
        p.setColor(color);
        c.drawRect(ox + x * cell, oy + y * cell, ox + (x + w) * cell, oy + (y + h) * cell, p);
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        cell = Math.max(1, Math.min(w, h) / G);
        ox = (w - cell * G) / 2;
        oy = (h - cell * G) / 2;

        final int r = raise();
        final boolean open = r >= 2;
        final boolean shaking = phase >= 0.05f && phase < 0.20f;
        final int sh = (shaking && ((int) (phase * 60f) % 2 == 0)) ? 1 : 0;
        final int ld = r >= 3 ? 1 : 0; // lid slides sideways a touch once lifted
        final boolean flicker = ((int) (phase * 24f) % 2) == 0;

        // light spilling from the open box
        if (open) {
            for (int k = 0; k < 4; k++) {
                if (k == 3 && flicker) continue;
                rc(c, 6 + k + sh, 11 - k, 8 - 2 * k, 1, ribbon);
            }
        }

        // body
        rc(c, 3 + sh, 11, 14, 9, ink);
        rc(c, 4 + sh, 12, 12, 7, box);
        rc(c, 14 + sh, 12, 2, 7, boxDark);
        rc(c, 4 + sh, 18, 12, 1, boxDark);
        rc(c, 9 + sh, 12, 2, 7, ribbon);
        if (open) rc(c, 4 + sh, 12, 12, 1, ink);

        // lid
        final int ly = 9 - r;
        rc(c, 2 + sh + ld, ly - 1, 16, 5, ink);
        rc(c, 3 + sh + ld, ly, 14, 3, lid);
        rc(c, 15 + sh + ld, ly, 2, 3, box);
        rc(c, 9 + sh + ld, ly, 2, 3, ribbon);

        // bow
        final int by = ly - 2;
        rc(c, 5 + sh + ld, by - 1, 5, 4, ink);
        rc(c, 10 + sh + ld, by - 1, 5, 4, ink);
        rc(c, 6 + sh + ld, by, 3, 2, ribbon);
        rc(c, 11 + sh + ld, by, 3, 2, ribbon);
        rc(c, 9 + sh + ld, by + 1, 2, 2, boxDark);

        // confetti
        float ts = (phase - 0.30f) * CYCLE;
        if (ts > 0f && ts < 1.6f) {
            for (int i = 0; i < N; i++) {
                float x = sx[i] + vx[i] * ts;
                float y = 10f + vy[i] * ts + 7f * ts * ts;
                if (x >= 0 && x < G - 1 && y >= 0 && y < 17) {
                    rc(c, (int) x, (int) y, size[i], size[i], conf[i % 3]);
                }
            }
        }
    }
}
