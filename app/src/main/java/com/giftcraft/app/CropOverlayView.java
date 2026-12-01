package com.giftcraft.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/** Pixel-style crop box drawn over the video (aspect-fit, centred). Optional ratio lock. */
public class CropOverlayView extends View {
    private static final int NONE = 0, MOVE = 1, TL = 2, TR = 3, BL = 4, BR = 5;
    private static final float MIN = 0.12f;

    private final Paint dim = new Paint();
    private final Paint border = new Paint();
    private final Paint grid = new Paint();
    private final Paint fill = new Paint();

    private final RectF crop = new RectF(0.1f, 0.1f, 0.9f, 0.9f);
    private final RectF content = new RectF();
    private float aspect = 0f;
    private float ratio = 0f;      // 0 = free, otherwise width / height of the crop box
    private boolean ratioDirty;
    private int mode = NONE;
    private float lastX, lastY;
    private final float density;
    private final int accent, ink;

    public CropOverlayView(Context c, AttributeSet a) {
        super(c, a);
        density = c.getResources().getDisplayMetrics().density;
        accent = c.getColor(R.color.px_accent);
        ink = c.getColor(R.color.px_ink);
        dim.setColor(0xAA000000);
        border.setColor(accent);
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(3f * density);
        grid.setColor(0x88FFFFFF);
        grid.setStyle(Paint.Style.STROKE);
        grid.setStrokeWidth(1f * density);
        fill.setStyle(Paint.Style.FILL);
    }

    public void setVideoSize(int w, int h) {
        aspect = (h == 0) ? 0f : (float) w / h;
        crop.set(0.1f, 0.1f, 0.9f, 0.9f);
        ratioDirty = ratio > 0f;
        invalidate();
    }

    /** r = 0 for free crop, or width/height (e.g. 1, 16/9, 9/16). */
    public void setRatio(float r) {
        ratio = r;
        ratioDirty = r > 0f;
        invalidate();
    }

    public RectF getCropFractions() {
        return new RectF(crop);
    }

    private void computeContent() {
        float W = getWidth(), H = getHeight();
        if (aspect <= 0 || W == 0 || H == 0) {
            content.setEmpty();
            return;
        }
        float cw, ch;
        if (W / H > aspect) {
            ch = H;
            cw = H * aspect;
        } else {
            cw = W;
            ch = W / aspect;
        }
        content.set((W - cw) / 2f, (H - ch) / 2f, (W + cw) / 2f, (H + ch) / 2f);
    }

    private RectF cropPx() {
        return new RectF(
                content.left + crop.left * content.width(),
                content.top + crop.top * content.height(),
                content.left + crop.right * content.width(),
                content.top + crop.bottom * content.height());
    }

    /** Make the box match 'ratio', centred on where it is now, as large as fits (up to 80%). */
    private void fitRatio() {
        float cw = content.width(), ch = content.height();
        float bw, bh;
        if (cw / ch > ratio) {
            bh = ch * 0.8f;
            bw = bh * ratio;
        } else {
            bw = cw * 0.8f;
            bh = bw / ratio;
        }
        float fw = Math.min(1f, bw / cw), fh = Math.min(1f, bh / ch);
        float cx = (crop.left + crop.right) / 2f, cy = (crop.top + crop.bottom) / 2f;
        float l = Math.max(0f, Math.min(1f - fw, cx - fw / 2f));
        float t = Math.max(0f, Math.min(1f - fh, cy - fh / 2f));
        crop.set(l, t, l + fw, t + fh);
    }

    @Override
    protected void onDraw(Canvas c) {
        computeContent();
        if (content.isEmpty()) return;
        if (ratioDirty) {
            fitRatio();
            ratioDirty = false;
        }
        RectF r = cropPx();
        c.drawRect(content.left, content.top, content.right, r.top, dim);
        c.drawRect(content.left, r.bottom, content.right, content.bottom, dim);
        c.drawRect(content.left, r.top, r.left, r.bottom, dim);
        c.drawRect(r.right, r.top, content.right, r.bottom, dim);

        float tw = r.width() / 3f, th = r.height() / 3f;
        for (int i = 1; i < 3; i++) {
            c.drawLine(r.left + tw * i, r.top, r.left + tw * i, r.bottom, grid);
            c.drawLine(r.left, r.top + th * i, r.right, r.top + th * i, grid);
        }
        c.drawRect(r, border);

        float hs = 7f * density; // half-size of square handles
        float[][] pts = {{r.left, r.top}, {r.right, r.top}, {r.left, r.bottom}, {r.right, r.bottom}};
        for (float[] pt : pts) {
            fill.setColor(ink);
            c.drawRect(pt[0] - hs - 2 * density, pt[1] - hs - 2 * density,
                    pt[0] + hs + 2 * density, pt[1] + hs + 2 * density, fill);
            fill.setColor(accent);
            c.drawRect(pt[0] - hs, pt[1] - hs, pt[0] + hs, pt[1] + hs, fill);
        }
    }

    private boolean near(float x, float y, float px, float py) {
        float s = 30f * density;
        return Math.abs(x - px) < s && Math.abs(y - py) < s;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (content.isEmpty()) return false;
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                RectF r = cropPx();
                if (near(x, y, r.left, r.top)) mode = TL;
                else if (near(x, y, r.right, r.top)) mode = TR;
                else if (near(x, y, r.left, r.bottom)) mode = BL;
                else if (near(x, y, r.right, r.bottom)) mode = BR;
                else if (r.contains(x, y)) mode = MOVE;
                else mode = NONE;
                lastX = x;
                lastY = y;
                if (mode != NONE) getParent().requestDisallowInterceptTouchEvent(true);
                return mode != NONE;
            }
            case MotionEvent.ACTION_MOVE: {
                if (mode == NONE) return false;
                float dx = (x - lastX) / content.width();
                float dy = (y - lastY) / content.height();
                lastX = x;
                lastY = y;
                apply(dx, dy);
                if (ratio > 0f && mode != MOVE) enforceRatio();
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                mode = NONE;
                return true;
        }
        return super.onTouchEvent(e);
    }

    private void apply(float dx, float dy) {
        switch (mode) {
            case MOVE: {
                float w = crop.width(), h = crop.height();
                float l = Math.max(0, Math.min(1 - w, crop.left + dx));
                float t = Math.max(0, Math.min(1 - h, crop.top + dy));
                crop.set(l, t, l + w, t + h);
                break;
            }
            case TL:
                crop.left = Math.max(0, Math.min(crop.right - MIN, crop.left + dx));
                crop.top = Math.max(0, Math.min(crop.bottom - MIN, crop.top + dy));
                break;
            case TR:
                crop.right = Math.min(1, Math.max(crop.left + MIN, crop.right + dx));
                crop.top = Math.max(0, Math.min(crop.bottom - MIN, crop.top + dy));
                break;
            case BL:
                crop.left = Math.max(0, Math.min(crop.right - MIN, crop.left + dx));
                crop.bottom = Math.min(1, Math.max(crop.top + MIN, crop.bottom + dy));
                break;
            case BR:
                crop.right = Math.min(1, Math.max(crop.left + MIN, crop.right + dx));
                crop.bottom = Math.min(1, Math.max(crop.top + MIN, crop.bottom + dy));
                break;
        }
    }

    /** Keep width/height locked while a corner is dragged (the opposite corner stays put). */
    private void enforceRatio() {
        float cw = content.width(), ch = content.height();
        boolean top = (mode == TL || mode == TR);
        boolean left = (mode == TL || mode == BL);

        float h = crop.width() * cw / ratio / ch;      // desired height fraction
        if (top) crop.top = crop.bottom - h; else crop.bottom = crop.top + h;

        if (crop.top < 0f) crop.top = 0f;
        if (crop.bottom > 1f) crop.bottom = 1f;
        if (crop.height() < h - 0.0001f) {             // hit an edge: shrink the width instead
            float w = crop.height() * ch * ratio / cw;
            if (left) crop.left = crop.right - w; else crop.right = crop.left + w;
        }
    }
}
