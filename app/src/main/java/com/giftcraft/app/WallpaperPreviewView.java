package com.giftcraft.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Movie;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

/** Full-screen live preview of the wallpaper: drag to move, pinch to zoom, double-tap to reset. */
public class WallpaperPreviewView extends View {
    interface Listener { void onTap(); }

    WpParams params = new WpParams();
    private Movie movie;
    private long t0 = SystemClock.uptimeMillis();
    private Listener listener;
    private final ScaleGestureDetector scale;
    private final GestureDetector gestures;

    public WallpaperPreviewView(Context c, AttributeSet a) {
        super(c, a);
        setLayerType(LAYER_TYPE_SOFTWARE, null); // Movie needs a software canvas

        scale = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) {
                params.zoom = Math.max(0.2f, Math.min(8f, params.zoom * d.getScaleFactor()));
                return true;
            }
        });
        gestures = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }

            @Override public boolean onScroll(MotionEvent e1, MotionEvent e2, float dx, float dy) {
                if (scale.isInProgress() || getWidth() == 0 || getHeight() == 0) return false;
                params.ox -= dx / getWidth();
                params.oy -= dy / getHeight();
                return true;
            }

            @Override public boolean onSingleTapConfirmed(MotionEvent e) {
                if (listener != null) listener.onTap();
                return true;
            }

            @Override public boolean onDoubleTap(MotionEvent e) {
                params.resetPlacement();
                return true;
            }
        });
    }

    void setListener(Listener l) { listener = l; }

    void setMovie(Movie m) {
        movie = m;
        t0 = SystemClock.uptimeMillis();
        invalidate();
    }

    long currentTime() { return SystemClock.uptimeMillis() - t0; }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        scale.onTouchEvent(e);
        gestures.onTouchEvent(e);
        return true;
    }

    @Override
    protected void onDraw(Canvas c) {
        WpParams.draw(c, movie, getWidth(), getHeight(), params, currentTime());
        postInvalidateOnAnimation();
    }
}
