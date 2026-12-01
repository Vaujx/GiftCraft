package com.giftcraft.app;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small helpers for the pixel look: font, dialogs, single-choice checkboxes, typewriter text. */
final class Px {
    private Px() { }

    static final Typeface FONT = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD);

    interface IntCb { void on(int index); }

    static float dp(Context c, float v) {
        return v * c.getResources().getDisplayMetrics().density;
    }

    /** Theme override: 0 = follow system, 1 = light, 2 = dark. */
    static Context themed(Context base) {
        SharedPreferences sp = base.getSharedPreferences("gc", Context.MODE_PRIVATE);
        int mode = sp.getInt("theme", 0);
        if (mode == 0) return base;
        Configuration c = new Configuration(base.getResources().getConfiguration());
        c.uiMode = (c.uiMode & ~Configuration.UI_MODE_NIGHT_MASK)
                | (mode == 2 ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO);
        return base.createConfigurationContext(c);
    }

    /** Apply the monospace pixel font to every TextView under root. */
    static void font(View v) {
        if (v instanceof TextView) ((TextView) v).setTypeface(FONT);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) font(g.getChildAt(i));
        }
    }

    static CheckBox check(Context c, String label, boolean on) {
        CheckBox cb = new CheckBox(c);
        cb.setText(label);
        cb.setChecked(on);
        cb.setButtonDrawable(R.drawable.px_check);
        cb.setButtonTintList(null);
        cb.setTextColor(c.getColor(R.color.px_ink));
        cb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        cb.setTypeface(FONT);
        cb.setPadding((int) dp(c, 6), (int) dp(c, 4), 0, (int) dp(c, 4));
        return cb;
    }

    /** A row of checkboxes where exactly one is always ticked. */
    static CheckBox[] checks(Context c, LinearLayout row, String[] labels, int selected, final IntCb cb) {
        final CheckBox[] boxes = new CheckBox[labels.length];
        row.removeAllViews();
        for (int i = 0; i < labels.length; i++) {
            CheckBox b = check(c, labels[i], i == selected);
            b.setTag(Integer.valueOf(i));
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    int idx = (Integer) v.getTag();
                    for (int j = 0; j < boxes.length; j++) boxes[j].setChecked(j == idx);
                    if (cb != null) cb.on(idx);
                }
            });
            boxes[i] = b;
            row.addView(b, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        return boxes;
    }

    /** Pixel-style dialog. labels[0] is the primary button. */
    static Dialog dialog(Activity a, String title, View body, String[] labels, final Runnable[] actions) {
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(R.drawable.box_shadow);
        int p = (int) dp(a, 16);
        int s = (int) dp(a, 4);
        box.setPadding(p, p, p + s, p + s);

        TextView t = new TextView(a);
        t.setText(title);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        t.setTextColor(a.getColor(R.color.px_ink));
        box.addView(t);

        if (body != null) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = (int) dp(a, 12);
            box.addView(body, lp);
        }

        LinearLayout btns = new LinearLayout(a);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bl.topMargin = (int) dp(a, 16);
        box.addView(btns, bl);

        for (int i = 0; i < labels.length; i++) {
            Button b = new Button(a, null, 0, i == 0 ? R.style.PxBtnPrimary : R.style.PxBtnSecondary);
            b.setText(labels[i]);
            final int idx = i;
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    d.dismiss();
                    if (actions != null && idx < actions.length && actions[idx] != null) actions[idx].run();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.leftMargin = i == 0 ? 0 : (int) dp(a, 8);
            btns.addView(b, lp);
        }

        font(box);
        d.setContentView(box);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            DisplayMetrics dm = a.getResources().getDisplayMetrics();
            w.setLayout((int) (dm.widthPixels * 0.92f), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        return d;
    }

    /** Types text out one character at a time, with a trailing underscore cursor. */
    static void typewrite(final Handler h, final TextView tv, final String s, final long step, final Runnable done) {
        final int[] i = {0};
        h.post(new Runnable() {
            @Override public void run() {
                if (i[0] < s.length()) {
                    i[0]++;
                    tv.setText(s.substring(0, i[0]) + "_");
                    h.postDelayed(this, step);
                } else {
                    tv.setText(s);
                    if (done != null) done.run();
                }
            }
        });
    }
}
