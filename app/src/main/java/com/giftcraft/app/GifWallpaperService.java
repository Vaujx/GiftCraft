package com.giftcraft.app;

import android.graphics.Canvas;
import android.graphics.Movie;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;

import java.io.File;

/** Live wallpaper that plays the GIF chosen in the wallpaper editor. */
public class GifWallpaperService extends WallpaperService {

    @Override
    public Engine onCreateEngine() {
        return new GifEngine();
    }

    private class GifEngine extends Engine {
        private final Handler handler = new Handler(Looper.getMainLooper());
        private Movie movie;
        private WpParams params = new WpParams();
        private long t0;
        private boolean visible;

        private final Runnable frame = new Runnable() {
            @Override public void run() { drawFrame(); }
        };

        @Override
        public void onCreate(SurfaceHolder holder) {
            super.onCreate(holder);
            reload();
        }

        private void reload() {
            File f = new File(getFilesDir(), "wallpaper.gif");
            movie = f.exists() ? Movie.decodeFile(f.getPath()) : null;
            params = WpParams.load(GifWallpaperService.this);
        }

        @Override
        public void onVisibilityChanged(boolean v) {
            visible = v;
            handler.removeCallbacks(frame);
            if (v) {
                reload();
                t0 = SystemClock.uptimeMillis();
                drawFrame();
            }
        }

        @Override
        public void onSurfaceChanged(SurfaceHolder holder, int format, int width, int height) {
            super.onSurfaceChanged(holder, format, width, height);
            drawFrame();
        }

        @Override
        public void onSurfaceDestroyed(SurfaceHolder holder) {
            visible = false;
            handler.removeCallbacks(frame);
            super.onSurfaceDestroyed(holder);
        }

        @Override
        public void onDestroy() {
            visible = false;
            handler.removeCallbacks(frame);
            super.onDestroy();
        }

        private void drawFrame() {
            SurfaceHolder holder = getSurfaceHolder();
            Canvas c = null;
            try {
                c = holder.lockCanvas();
                if (c != null) {
                    WpParams.draw(c, movie, c.getWidth(), c.getHeight(), params,
                            SystemClock.uptimeMillis() - t0);
                }
            } finally {
                if (c != null) holder.unlockCanvasAndPost(c);
            }
            handler.removeCallbacks(frame);
            if (visible && movie != null && movie.duration() > 0) handler.postDelayed(frame, 33);
        }
    }
}
