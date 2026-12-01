package com.giftcraft.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Movie;

/** Wallpaper placement settings, shared by the editor preview and the live wallpaper service. */
final class WpParams {
    static final int FILL = 0, FIT = 1;

    int mode = FILL;
    float zoom = 1f, ox = 0f, oy = 0f;
    int bg = 0xFF000000;
    float speed = 1f;

    static WpParams load(Context c) {
        SharedPreferences sp = c.getSharedPreferences("gc", Context.MODE_PRIVATE);
        WpParams p = new WpParams();
        p.mode = sp.getInt("wp_mode", FILL);
        p.zoom = sp.getFloat("wp_zoom", 1f);
        p.ox = sp.getFloat("wp_ox", 0f);
        p.oy = sp.getFloat("wp_oy", 0f);
        p.bg = sp.getInt("wp_bg", 0xFF000000);
        p.speed = sp.getFloat("wp_speed", 1f);
        return p;
    }

    void save(Context c) {
        c.getSharedPreferences("gc", Context.MODE_PRIVATE).edit()
                .putInt("wp_mode", mode).putFloat("wp_zoom", zoom)
                .putFloat("wp_ox", ox).putFloat("wp_oy", oy)
                .putInt("wp_bg", bg).putFloat("wp_speed", speed).apply();
    }

    void resetPlacement() {
        zoom = 1f;
        ox = 0f;
        oy = 0f;
    }

    WpParams copy() {
        WpParams p = new WpParams();
        p.mode = mode; p.zoom = zoom; p.ox = ox; p.oy = oy; p.bg = bg; p.speed = speed;
        return p;
    }

    /** Draws the GIF (at time tMs) onto a W x H canvas using these settings. */
    static void draw(Canvas cv, Movie m, int W, int H, WpParams p, long tMs) {
        cv.drawColor(p.bg);
        if (m == null || W <= 0 || H <= 0) return;
        int mw = m.width(), mh = m.height();
        if (mw <= 0 || mh <= 0) return;
        float base = (p.mode == FILL)
                ? Math.max(W / (float) mw, H / (float) mh)
                : Math.min(W / (float) mw, H / (float) mh);
        float s = base * p.zoom;
        int dur = m.duration();
        m.setTime(dur > 0 ? (int) (((long) (tMs * p.speed)) % dur) : 0);
        cv.save();
        cv.translate(W / 2f + p.ox * W, H / 2f + p.oy * H);
        cv.scale(s, s);
        cv.translate(-mw / 2f, -mh / 2f);
        m.draw(cv, 0f, 0f);
        cv.restore();
    }
}
