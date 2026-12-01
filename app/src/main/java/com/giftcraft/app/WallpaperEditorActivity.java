package com.giftcraft.app;

import android.app.Activity;
import android.app.WallpaperManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Movie;
import android.net.Uri;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/** Freely position / zoom a GIF and set it as a live wallpaper or a still image. */
public class WallpaperEditorActivity extends Activity {
    private static final int REQ_PICK = 21;
    private static final int[] BGS = {0xFF000000, 0xFFFFFFFF, 0xFFFF5C8A, 0xFFFFC93C};
    private static final float[] SPEEDS = {0.5f, 1f, 2f};

    private WallpaperPreviewView view;
    private View panel;
    private WpParams params;
    private Movie movie;
    private File src;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(Px.themed(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_wallpaper);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);

        src = new File(getFilesDir(), "wallpaper.gif");
        params = WpParams.load(this);
        view = findViewById(R.id.preview);
        panel = findViewById(R.id.panel);
        view.params = params;
        view.setListener(new WallpaperPreviewView.Listener() {
            @Override public void onTap() {
                panel.setVisibility(panel.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
            }
        });

        int bgSel = 0;
        for (int i = 0; i < BGS.length; i++) if (BGS[i] == params.bg) bgSel = i;
        int spSel = 1;
        for (int i = 0; i < SPEEDS.length; i++) if (SPEEDS[i] == params.speed) spSel = i;

        Px.checks(this, (LinearLayout) findViewById(R.id.rowMode),
                new String[]{"FILL", "FIT"}, params.mode, new Px.IntCb() {
                    @Override public void on(int i) { params.mode = i; params.save(WallpaperEditorActivity.this); }
                });
        Px.checks(this, (LinearLayout) findViewById(R.id.rowBg),
                new String[]{"BLACK", "WHITE", "PINK", "GOLD"}, bgSel, new Px.IntCb() {
                    @Override public void on(int i) { params.bg = BGS[i]; params.save(WallpaperEditorActivity.this); }
                });
        Px.checks(this, (LinearLayout) findViewById(R.id.rowSpeed),
                new String[]{"0.5x", "1x", "2x"}, spSel, new Px.IntCb() {
                    @Override public void on(int i) { params.speed = SPEEDS[i]; params.save(WallpaperEditorActivity.this); }
                });

        ((Button) findViewById(R.id.btnPickGif)).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pick(); }
        });
        ((Button) findViewById(R.id.btnReset)).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { params.resetPlacement(); }
        });
        ((Button) findViewById(R.id.btnBack)).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        ((Button) findViewById(R.id.btnLive)).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setLive(); }
        });
        ((Button) findViewById(R.id.btnStill)).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { chooseStillTarget(); }
        });

        Px.font(panel);

        Uri incoming = getIntent().getData();
        if (incoming != null) {
            importGif(incoming);
        } else if (src.exists()) {
            loadMovie();
        } else {
            pick();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        params.save(this);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    // ------------------------------------------------------------- loading
    private void pick() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/gif");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(Intent.createChooser(i, "Choose a GIF"), REQ_PICK);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_PICK && res == RESULT_OK && data != null && data.getData() != null) {
            importGif(data.getData());
        } else if (req == REQ_PICK && movie == null && !src.exists()) {
            finish(); // nothing chosen and nothing saved
        }
    }

    /** Copies the GIF into app storage so the live wallpaper can always read it. */
    private void importGif(final Uri uri) {
        new Thread(new Runnable() {
            @Override public void run() {
                File tmp = new File(getFilesDir(), "wallpaper.tmp");
                try (InputStream in = getContentResolver().openInputStream(uri);
                     FileOutputStream out = new FileOutputStream(tmp)) {
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    out.flush();
                    if (src.exists()) src.delete();
                    if (!tmp.renameTo(src)) throw new Exception("rename failed");
                    runOnUiThread(new Runnable() {
                        @Override public void run() { loadMovie(); }
                    });
                } catch (Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() { toast("Couldn't open that GIF"); }
                    });
                }
            }
        }).start();
    }

    private void loadMovie() {
        Movie m = Movie.decodeFile(src.getPath());
        if (m == null || m.width() <= 0) {
            toast("That file isn't a readable GIF");
            return;
        }
        movie = m;
        view.setMovie(m);
    }

    // ---------------------------------------------------------- set wallpaper
    private void setLive() {
        if (movie == null) {
            toast("Pick a GIF first");
            return;
        }
        params.save(this);
        Intent i = new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER);
        i.putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                new ComponentName(this, GifWallpaperService.class));
        try {
            startActivity(i);
            toast("Tap SET WALLPAPER on the next screen");
        } catch (Exception e) {
            try {
                startActivity(new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER));
                toast("Choose Gift Craft in the list");
            } catch (Exception e2) {
                toast("Live wallpapers aren't supported on this device");
            }
        }
    }

    private void chooseStillTarget() {
        if (movie == null) {
            toast("Pick a GIF first");
            return;
        }
        TextView t = new TextView(this);
        t.setText("Uses the frame you see right now.");
        t.setTextColor(getColor(R.color.px_dim));
        t.setTextSize(12);
        Px.dialog(this, "SET STILL WALLPAPER", t,
                new String[]{"HOME", "LOCK", "BOTH"},
                new Runnable[]{
                        new Runnable() { @Override public void run() { setStill(WallpaperManager.FLAG_SYSTEM); } },
                        new Runnable() { @Override public void run() { setStill(WallpaperManager.FLAG_LOCK); } },
                        new Runnable() { @Override public void run() {
                            setStill(WallpaperManager.FLAG_SYSTEM | WallpaperManager.FLAG_LOCK); } }
                }).show();
    }

    private void setStill(final int which) {
        params.save(this);
        final WpParams p = params.copy();
        final long t = view.currentTime();
        DisplayMetrics dm = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getRealMetrics(dm);
        final int W = dm.widthPixels, H = dm.heightPixels;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    Movie m = Movie.decodeFile(src.getPath()); // own copy: Movie isn't thread-safe
                    Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
                    WpParams.draw(new Canvas(bmp), m, W, H, p, t);
                    WallpaperManager.getInstance(WallpaperEditorActivity.this).setBitmap(bmp, null, true, which);
                    runOnUiThread(new Runnable() {
                        @Override public void run() { toast("Wallpaper set"); }
                    });
                } catch (Throwable e) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() { toast("Couldn't set the wallpaper"); }
                    });
                }
            }
        }).start();
    }
}
