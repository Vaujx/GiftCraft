package com.giftcraft.app;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.graphics.RectF;
import android.graphics.drawable.AnimatedImageDrawable;
import android.graphics.drawable.Drawable;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int REQ_VIDEO = 1001;
    private static final int REQ_TREE = 1002;
    private static final String GITHUB = "https://github.com/vaujx/GiftCraft";
    private static final String TAGLINE = "unwrap any video moment\nand turn it into a gif.";
    private static final int MAX_GIF_MS = 30000;
    private static final int MIN_CLIP_MS = 500;

    private static final int[] SIZES = {240, 360, 480, 640};
    private static final int[] FPS = {8, 12, 16, 20};
    private static final float[] RATIOS = {0f, 1f, 16f / 9f, 9f / 16f, 4f / 3f};
    private static final String[] THEME_LABELS = {"AUTO", "LIGHT", "DARK"};

    private SharedPreferences prefs;
    private VideoView video;
    private CropOverlayView overlay;
    private SeekBar sbStart, sbEnd;
    private TextView tvStart, tvEnd, tvHint, tvStatus, tvSave;
    private Button btnPick, btnPreview, btnCreate, btnTheme;
    private CheckBox cbLoop, cbDither;
    private View loading, welcome;
    private PixelGiftView loadGift, welcomeGift;
    private PixelBar loadBar;
    private TextView loadSub;

    private int sizeIdx = 2, fpsIdx = 1;
    private Uri videoUri;
    private long durationMs;
    private int vw, vh;
    private boolean welcomeDone;
    private volatile boolean cancelled;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable stopAtEnd = new Runnable() {
        @Override public void run() {
            if (!video.isPlaying()) return;
            if (video.getCurrentPosition() >= endMs()) {
                video.pause();
                video.seekTo((int) startMs());
            } else {
                handler.postDelayed(this, 50);
            }
        }
    };

    private abstract static class Seek implements SeekBar.OnSeekBarChangeListener {
        abstract void changed(int p, boolean user);
        @Override public void onProgressChanged(SeekBar s, int p, boolean u) { changed(p, u); }
        @Override public void onStartTrackingTouch(SeekBar s) { }
        @Override public void onStopTrackingTouch(SeekBar s) { }
    }

    // ------------------------------------------------------------ lifecycle
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(Px.themed(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);
        prefs = getSharedPreferences("gc", MODE_PRIVATE);

        video = findViewById(R.id.video);
        overlay = findViewById(R.id.overlay);
        sbStart = findViewById(R.id.sbStart);
        sbEnd = findViewById(R.id.sbEnd);
        tvStart = findViewById(R.id.tvStart);
        tvEnd = findViewById(R.id.tvEnd);
        tvHint = findViewById(R.id.tvHint);
        tvStatus = findViewById(R.id.tvStatus);
        tvSave = findViewById(R.id.tvSave);
        btnPick = findViewById(R.id.btnPick);
        btnPreview = findViewById(R.id.btnPreview);
        btnCreate = findViewById(R.id.btnCreate);
        btnTheme = findViewById(R.id.btnTheme);
        loading = findViewById(R.id.loading);
        loadGift = findViewById(R.id.loadGift);
        loadBar = findViewById(R.id.loadBar);
        loadSub = findViewById(R.id.loadSub);
        welcome = findViewById(R.id.welcome);
        welcomeGift = findViewById(R.id.welcomeGift);

        buildOptions();
        setupControls();
        setEditingEnabled(false);
        btnTheme.setText(THEME_LABELS[prefs.getInt("theme", 0)]);
        refreshSaveLabel();
        Px.font(findViewById(android.R.id.content));

        if (b == null) {
            welcome.post(new Runnable() {
                @Override public void run() { playWelcome(); }
            });
        } else {
            welcome.setVisibility(View.GONE);
            String u = b.getString("uri");
            if (u != null) loadVideo(Uri.parse(u));
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (videoUri != null) out.putString("uri", videoUri.toString());
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (video != null && video.isPlaying()) video.pause();
    }

    @Override
    public void onBackPressed() {
        if (welcome.getVisibility() == View.VISIBLE && welcomeDone) {
            dismissWelcome();
        } else if (loading.getVisibility() == View.VISIBLE) {
            cancelled = true;
        } else {
            super.onBackPressed();
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    private void openGithub() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB)));
        } catch (Exception e) {
            toast(GITHUB);
        }
    }

    // --------------------------------------------------------------- welcome
    private void playWelcome() {
        final TextView title = findViewById(R.id.welcomeTitle);
        final TextView tag = findViewById(R.id.welcomeTag);
        final Button start = findViewById(R.id.btnStart);
        final TextView git = findViewById(R.id.welcomeGit);

        title.setText("");
        tag.setText("");
        start.setAlpha(0f);
        start.setEnabled(false);
        git.setAlpha(0f);

        welcomeGift.playOnce(); // pixel gift opens, confetti flies

        handler.postDelayed(new Runnable() {
            @Override public void run() {
                Px.typewrite(handler, title, "GIFT CRAFT", 70, new Runnable() {
                    @Override public void run() {
                        Px.typewrite(handler, tag, TAGLINE, 30, new Runnable() {
                            @Override public void run() { showStart(); }
                        });
                    }
                });
            }
        }, 1500);

        start.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dismissWelcome(); }
        });
        git.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openGithub(); }
        });
        // tap anywhere to skip the intro
        welcome.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (welcomeDone) return;
                handler.removeCallbacksAndMessages(null);
                title.setText("GIFT CRAFT");
                tag.setText(TAGLINE);
                showStart();
            }
        });
    }

    private void showStart() {
        welcomeDone = true;
        Button start = findViewById(R.id.btnStart);
        start.setEnabled(true);
        start.animate().alpha(1f).setDuration(250).start();
        findViewById(R.id.welcomeGit).animate().alpha(1f).setDuration(250).start();
    }

    private void dismissWelcome() {
        welcome.animate().alpha(0f).setDuration(250).withEndAction(new Runnable() {
            @Override public void run() {
                welcome.setVisibility(View.GONE);
                welcomeGift.stop();
            }
        }).start();
    }

    // -------------------------------------------------------------- controls
    private long startMs() { return sbStart.getProgress() * 100L; }
    private long endMs() { return sbEnd.getProgress() * 100L; }

    private void buildOptions() {
        Px.checks(this, (LinearLayout) findViewById(R.id.rowRatio),
                new String[]{"FREE", "1:1", "16:9", "9:16", "4:3"}, 0, new Px.IntCb() {
                    @Override public void on(int i) { overlay.setRatio(RATIOS[i]); }
                });
        Px.checks(this, (LinearLayout) findViewById(R.id.rowSize),
                new String[]{"240", "360", "480", "640"}, sizeIdx, new Px.IntCb() {
                    @Override public void on(int i) { sizeIdx = i; }
                });
        Px.checks(this, (LinearLayout) findViewById(R.id.rowFps),
                new String[]{"8", "12", "16", "20"}, fpsIdx, new Px.IntCb() {
                    @Override public void on(int i) { fpsIdx = i; }
                });
        LinearLayout flags = findViewById(R.id.rowFlags);
        cbLoop = Px.check(this, "LOOP FOREVER", true);
        cbDither = Px.check(this, "DITHER", true);
        flags.addView(cbLoop, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.3f));
        flags.addView(cbDither, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
    }

    private void setupControls() {
        final int minGap = MIN_CLIP_MS / 100;
        final int maxGap = MAX_GIF_MS / 100;

        sbStart.setOnSeekBarChangeListener(new Seek() {
            @Override void changed(int p, boolean user) {
                if (user) {
                    if (p > sbEnd.getProgress() - minGap) {
                        p = Math.max(0, sbEnd.getProgress() - minGap);
                        sbStart.setProgress(p);
                    }
                    if (sbEnd.getProgress() - p > maxGap) sbEnd.setProgress(p + maxGap);
                    video.seekTo(p * 100);
                }
                tvStart.setText(String.format(Locale.US, "IN  %.1fs", p / 10f));
            }
        });
        sbEnd.setOnSeekBarChangeListener(new Seek() {
            @Override void changed(int p, boolean user) {
                if (user) {
                    if (p < sbStart.getProgress() + minGap) {
                        p = Math.min(sbEnd.getMax(), sbStart.getProgress() + minGap);
                        sbEnd.setProgress(p);
                    }
                    if (p - sbStart.getProgress() > maxGap) sbStart.setProgress(p - maxGap);
                    video.seekTo(p * 100);
                }
                tvEnd.setText(String.format(Locale.US, "OUT %.1fs", p / 10f));
            }
        });

        btnPick.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                i.setType("video/*");
                i.addCategory(Intent.CATEGORY_OPENABLE);
                startActivityForResult(Intent.createChooser(i, "Choose a video"), REQ_VIDEO);
            }
        });
        btnPreview.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (videoUri == null) return;
                video.seekTo((int) startMs());
                video.start();
                handler.removeCallbacks(stopAtEnd);
                handler.postDelayed(stopAtEnd, 100);
            }
        });
        btnCreate.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (videoUri == null) return;
                if (video.isPlaying()) video.pause();
                cancelled = false;
                setBusy(true);
                new Thread(new Runnable() {
                    @Override public void run() { convert(); }
                }).start();
            }
        });
        findViewById(R.id.btnCancel).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { cancelled = true; }
        });

        findViewById(R.id.btnWall).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, WallpaperEditorActivity.class));
            }
        });
        btnTheme.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                prefs.edit().putInt("theme", (prefs.getInt("theme", 0) + 1) % 3).apply();
                recreate();
            }
        });
        findViewById(R.id.btnInfo).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showAbout(); }
        });

        findViewById(R.id.btnSaveChange).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                try {
                    startActivityForResult(i, REQ_TREE);
                } catch (Exception e) {
                    toast("No folder picker available on this device");
                }
            }
        });
        findViewById(R.id.btnSaveReset).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                prefs.edit().remove("save_tree").apply();
                refreshSaveLabel();
            }
        });
    }

    private void showAbout() {
        TextView t = new TextView(this);
        t.setText("pixel-simple video to gif maker.\ncrop it, trim it, craft it,\nthen wallpaper it.\n\n" + GITHUB);
        t.setTextColor(getColor(R.color.px_ink));
        t.setTextSize(12);
        Px.dialog(this, "GIFT CRAFT v1.0", t,
                new String[]{"GITHUB", "CLOSE"},
                new Runnable[]{new Runnable() { @Override public void run() { openGithub(); } }, null}).show();
    }

    private void setEditingEnabled(boolean on) {
        sbStart.setEnabled(on);
        sbEnd.setEnabled(on);
        btnPreview.setEnabled(on);
        btnCreate.setEnabled(on);
        btnPreview.setAlpha(on ? 1f : 0.4f);
        btnCreate.setAlpha(on ? 1f : 0.4f);
    }

    private void setBusy(boolean busy) {
        loading.setVisibility(busy ? View.VISIBLE : View.GONE);
        if (busy) {
            loadBar.setProgress(0);
            loadSub.setText("getting ready...");
            loadGift.loop(); // looping pixel gift box
        } else {
            loadGift.stop();
        }
    }

    // ------------------------------------------------------- save location
    private void refreshSaveLabel() {
        String s = prefs.getString("save_tree", null);
        tvSave.setText(s == null ? "Pictures/GiftCraft" : treeLabel(s));
    }

    private String treeLabel(String s) {
        try {
            String id = DocumentsContract.getTreeDocumentId(Uri.parse(s)); // e.g. primary:Download/GIFs
            int c = id.indexOf(':');
            String vol = c < 0 ? id : id.substring(0, c);
            String path = c < 0 ? "" : id.substring(c + 1);
            if (vol.equals("primary")) vol = "Internal";
            return path.isEmpty() ? vol : vol + "/" + path;
        } catch (Exception e) {
            return s;
        }
    }

    // ----------------------------------------------------------- video load
    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        if (req == REQ_VIDEO) {
            loadVideo(data.getData());
        } else if (req == REQ_TREE) {
            Uri tree = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(tree,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            } catch (Exception ignored) { }
            prefs.edit().putString("save_tree", tree.toString()).apply();
            refreshSaveLabel();
        }
    }

    private static void releaseQuietly(MediaMetadataRetriever r) {
        try {
            r.release();
        } catch (Exception ignored) {
        }
    }

    private void loadVideo(Uri uri) {
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(this, uri);
            int w = Integer.parseInt(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH));
            int h = Integer.parseInt(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));
            String rotStr = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION);
            int rot = rotStr == null ? 0 : Integer.parseInt(rotStr);
            durationMs = Long.parseLong(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
            if (rot == 90 || rot == 270) {
                int t = w; w = h; h = t;
            }
            vw = w;
            vh = h;
        } catch (Exception e) {
            toast("Couldn't read that video");
            return;
        } finally {
            releaseQuietly(r);
        }
        if (durationMs < 600) {
            toast("That video is too short");
            return;
        }

        videoUri = uri;
        tvHint.setVisibility(View.GONE);
        video.setVideoURI(uri);
        video.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override public void onPrepared(MediaPlayer mp) { video.seekTo(1); }
        });
        overlay.setVideoSize(vw, vh);

        int maxP = (int) (durationMs / 100);
        sbStart.setMax(maxP);
        sbEnd.setMax(maxP);
        sbStart.setProgress(0);
        sbEnd.setProgress(Math.min(maxP, 100)); // default: first 10 seconds
        tvStart.setText("IN  0.0s");
        tvEnd.setText(String.format(Locale.US, "OUT %.1fs", sbEnd.getProgress() / 10f));
        setEditingEnabled(true);
        tvStatus.setText(String.format(Locale.US, "%.1fs  /  %d x %d", durationMs / 1000f, vw, vh));
    }

    // -------------------------------------------------------------- convert
    private static int clampInt(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static class Out {
        Uri uri;
        boolean tree;
        boolean fellBack;
    }

    private Out createOutput(String name) throws IOException {
        Out o = new Out();
        String treeStr = prefs.getString("save_tree", null);
        if (treeStr != null) {
            try {
                Uri tree = Uri.parse(treeStr);
                Uri parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree));
                Uri u = DocumentsContract.createDocument(getContentResolver(), parent, "image/gif", name);
                if (u != null) {
                    o.uri = u;
                    o.tree = true;
                    return o;
                }
            } catch (Exception ignored) { }
            o.fellBack = true; // chosen folder not writable any more
        }
        ContentValues cv = new ContentValues();
        cv.put(MediaStore.Images.Media.DISPLAY_NAME, name);
        cv.put(MediaStore.Images.Media.MIME_TYPE, "image/gif");
        cv.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/GiftCraft");
        cv.put(MediaStore.Images.Media.IS_PENDING, 1);
        o.uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
        if (o.uri == null) throw new IOException("Couldn't create the output file");
        return o;
    }

    private void deleteOutput(Out o) {
        try {
            if (o.tree) DocumentsContract.deleteDocument(getContentResolver(), o.uri);
            else getContentResolver().delete(o.uri, null, null);
        } catch (Exception ignored) { }
    }

    private void convert() {
        final long startMs = startMs(), endMs = endMs();
        final RectF c = overlay.getCropFractions();
        final int fps = FPS[fpsIdx];
        final int targetW = SIZES[sizeIdx];
        final boolean loop = cbLoop.isChecked();
        final boolean dither = cbDither.isChecked();

        MediaMetadataRetriever r = new MediaMetadataRetriever();
        Out o = null;
        OutputStream out = null;
        boolean ok = false;
        try {
            r.setDataSource(this, videoUri);

            int cropX = Math.round(c.left * vw), cropY = Math.round(c.top * vh);
            int cropW = Math.max(2, Math.round(c.width() * vw));
            int cropH = Math.max(2, Math.round(c.height() * vh));
            int outW = Math.min(targetW, cropW);
            int outH = Math.max(2, Math.round(outW * (float) cropH / cropW));
            float scale = outW / (float) cropW;
            int scaledW = Math.max(2, Math.round(vw * scale));
            int scaledH = Math.max(2, Math.round(vh * scale));

            long stepUs = 1000000L / fps;
            long startUs = startMs * 1000L, endUs = endMs * 1000L;
            final int total = (int) Math.max(1, (endUs - startUs) / stepUs);
            int delayCs = Math.max(2, Math.round(100f / fps));

            String name = "GiftCraft_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".gif";
            o = createOutput(name);
            out = new BufferedOutputStream(getContentResolver().openOutputStream(o.uri), 1 << 16);

            GifEncoder enc = new GifEncoder(out, outW, outH, delayCs, loop, dither);
            int[] pixels = new int[outW * outH];
            int written = 0;

            for (int i = 0; i < total; i++) {
                if (cancelled) throw new InterruptedIOException("cancelled");
                Bitmap full = r.getScaledFrameAtTime(startUs + i * stepUs,
                        MediaMetadataRetriever.OPTION_CLOSEST, scaledW, scaledH);
                if (full != null) {
                    float sx = full.getWidth() / (float) vw;
                    float sy = full.getHeight() / (float) vh;
                    int x = clampInt(Math.round(cropX * sx), 0, full.getWidth() - 2);
                    int y = clampInt(Math.round(cropY * sy), 0, full.getHeight() - 2);
                    int w = Math.max(2, Math.min(Math.round(cropW * sx), full.getWidth() - x));
                    int h = Math.max(2, Math.min(Math.round(cropH * sy), full.getHeight() - y));

                    Bitmap piece = Bitmap.createBitmap(full, x, y, w, h);
                    Bitmap fin = (w == outW && h == outH) ? piece
                            : Bitmap.createScaledBitmap(piece, outW, outH, true);
                    fin.getPixels(pixels, 0, outW, 0, 0, outW, outH);
                    enc.addFrame(pixels);
                    written++;

                    if (piece != fin) piece.recycle();
                    if (full != fin && full != piece) full.recycle();
                    fin.recycle();
                }
                final int done = i + 1;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        loadBar.setProgress(done * 100 / total);
                        loadSub.setText("frame " + done + " / " + total);
                    }
                });
            }
            if (written == 0) throw new IOException("No frames could be read from this video");

            enc.finish();
            out.close();
            out = null;

            if (!o.tree) {
                ContentValues done = new ContentValues();
                done.put(MediaStore.Images.Media.IS_PENDING, 0);
                getContentResolver().update(o.uri, done, null, null);
            }
            ok = true;

            final Uri result = o.uri;
            final boolean fellBack = o.fellBack;
            final String where = (o.tree) ? treeLabel(prefs.getString("save_tree", "")) : "Pictures/GiftCraft";
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    setBusy(false);
                    tvStatus.setText("saved to " + where);
                    if (fellBack) toast("Chosen folder wasn't writable - saved to Pictures/GiftCraft");
                    showResult(result);
                }
            });
        } catch (Throwable t) {
            final String msg;
            if (t instanceof InterruptedIOException) msg = "Cancelled";
            else if (t instanceof OutOfMemoryError) msg = "Not enough memory - try a smaller size or shorter clip.";
            else msg = "Something went wrong: " + t.getMessage();
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    setBusy(false);
                    tvStatus.setText("");
                    toast(msg);
                }
            });
        } finally {
            try { if (out != null) out.close(); } catch (IOException ignored) { }
            releaseQuietly(r);
            if (!ok && o != null && o.uri != null) deleteOutput(o);
        }
    }

    // --------------------------------------------------------------- result
    private void showResult(final Uri uri) {
        ImageView iv = new ImageView(this);
        iv.setAdjustViewBounds(true);
        iv.setMaxHeight((int) Px.dp(this, 320));
        try {
            Drawable d = ImageDecoder.decodeDrawable(ImageDecoder.createSource(getContentResolver(), uri));
            iv.setImageDrawable(d);
            if (d instanceof AnimatedImageDrawable) {
                AnimatedImageDrawable a = (AnimatedImageDrawable) d;
                a.setRepeatCount(AnimatedImageDrawable.REPEAT_INFINITE);
                a.start();
            }
        } catch (IOException ignored) { }

        Px.dialog(this, "YOUR GIF IS READY", iv,
                new String[]{"SHARE", "WALLPAPER", "CLOSE"},
                new Runnable[]{
                        new Runnable() { @Override public void run() {
                            Intent s = new Intent(Intent.ACTION_SEND);
                            s.setType("image/gif");
                            s.putExtra(Intent.EXTRA_STREAM, uri);
                            s.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            startActivity(Intent.createChooser(s, "Share GIF"));
                        } },
                        new Runnable() { @Override public void run() {
                            Intent i = new Intent(MainActivity.this, WallpaperEditorActivity.class);
                            i.setData(uri);
                            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            startActivity(i);
                        } },
                        null
                }).show();
    }
}
