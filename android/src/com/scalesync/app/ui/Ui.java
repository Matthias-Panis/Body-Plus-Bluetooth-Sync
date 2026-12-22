package com.scalesync.app.ui;

import com.scalesync.app.R;
import com.scalesync.app.storage.Store;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** The look of the app, after Better Health's style.css: cards, texts, buttons, icons. Colors are in res/values*. Rows has the bigger parts. */
final class Ui {
    private static final Typeface FONT = Typeface.create("roboto", Typeface.NORMAL);
    final Activity activity;

    final Palette palette;

    Ui(Activity activity, Store store) { this.activity = activity; palette = new Palette(this, store); }

    // ---------------------------------------------------------------- numbers

    int dp(float v) { return Math.round(v * activity.getResources().getDisplayMetrics().density); }
    void toast(String s) { Toast.makeText(activity, s, Toast.LENGTH_LONG).show(); }
    static String num(double v, int digits) { return String.format(Locale.getDefault(), "%." + digits + "f", v); }
    static String when(long t) { return new SimpleDateFormat("EEE d MMM HH:mm", Locale.getDefault()).format(new Date(t * 1000)); }
    static double read(EditText e) {
        try { return Double.parseDouble(e.getText().toString().trim().replace(',', '.')); } catch (NumberFormatException x) { return 0; }
    }

    // ---------------------------------------------------------------- colors and shapes

    /** The accent is the one you picked. */
    int color(int id) { return id == R.color.accent ? palette.accent() : id == R.color.on_accent ? palette.onAccent() : activity.getColor(id); }
    boolean night() { return (activity.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES; }
    /** The accent, thinned: behind icons and quiet buttons. */
    int soft() { return color(R.color.accent) & 0xFFFFFF | (night() ? 36 : 26) << 24; }

    GradientDrawable round(int argb, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(argb);
        d.setCornerRadius(dp(radius));
        return d;
    }
    /** Shows a touch. fill may be null. */
    private Drawable touch(Drawable fill, float radius) { return new RippleDrawable(ColorStateList.valueOf(soft()), fill, round(0xFFFFFFFF, radius)); }

    void onTap(View v, Drawable fill, float radius, final Runnable run) {
        v.setBackground(touch(fill, radius));
        v.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View x) { run.run(); } });
    }

    // ---------------------------------------------------------------- layout

    LinearLayout box(boolean vertical) {
        LinearLayout l = new LinearLayout(activity);
        l.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        if (!vertical) l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    /** Takes the width that is left in a horizontal box. */
    static LinearLayout.LayoutParams fill() { return new LinearLayout.LayoutParams(0, -2, 1); }

    /** A rounded card, added to the page. */
    LinearLayout card(LinearLayout page) { return card(page, 18, 16); }
    LinearLayout card(LinearLayout page, float side, float top) {
        LinearLayout c = box(true);
        c.setPadding(dp(side), dp(top), dp(side), dp(top));
        GradientDrawable d = round(color(R.color.card), 22);
        if (night()) d.setStroke(dp(1), color(R.color.edge)); else c.setElevation(dp(1));
        c.setBackground(d);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(10);
        page.addView(c, p);
        return c;
    }

    // ---------------------------------------------------------------- texts

    TextView text(String s, float size, int color, boolean bold) { return text(s, size, color, bold ? 700 : 400); }
    TextView text(String s, float size, int color, int weight) {
        TextView t = new TextView(activity);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color(color));
        t.setTypeface(Typeface.create(FONT, weight, false));
        t.setFontFeatureSettings("tnum");
        return t;
    }
    TextView title(String s) { return text(s, 16, R.color.ink, 700); }
    TextView note(String s) {
        TextView t = text(s, 13.5f, R.color.mute, 400);
        t.setLineSpacing(0, 1.15f);
        t.setPadding(0, dp(8), 0, dp(2));
        return t;
    }

    // ---------------------------------------------------------------- icons and buttons

    ImageView icon(int drawable, int argb, float size) {
        ImageView v = new ImageView(activity);
        v.setImageResource(drawable);
        v.setImageTintList(ColorStateList.valueOf(argb));
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(size), dp(size)));
        return v;
    }
    /** An icon in a small rounded square. */
    ImageView badge(int drawable, float size, float radius, int back, int front) {
        ImageView v = icon(drawable, front, size);
        int p = dp(size * .22f);
        v.setPadding(p, p, p, p);
        v.setBackground(round(back, radius));
        return v;
    }
    ImageView softBadge(int drawable, float size, float radius) { return badge(drawable, size, radius, soft(), color(R.color.accent)); }

    ImageView roundButton(int drawable, String says, boolean quiet, final Runnable run) {
        ImageView v = icon(drawable, color(quiet ? R.color.ink : R.color.accent), 44);
        v.setPadding(dp(12), dp(12), dp(12), dp(12));
        v.setContentDescription(says);
        onTap(v, round(quiet ? color(R.color.field) : soft(), 22), 22, run);
        return v;
    }

    /** main: the one thing to do here, filled. Others are quiet. */
    TextView button(String s, boolean on, boolean main, final Runnable run) {
        TextView b = text(s, main ? 16 : 14.5f, main ? R.color.on_accent : R.color.accent, main ? 700 : 600);
        b.setGravity(Gravity.CENTER);
        onTap(b, round(main ? color(R.color.accent) : soft(), 26), 26, run);
        b.setEnabled(on);
        b.setAlpha(on ? 1f : .45f);
        b.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View v, android.view.accessibility.AccessibilityNodeInfo i) {
                super.onInitializeAccessibilityNodeInfo(v, i);
                i.setClassName("android.widget.Button");
            }
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(main ? 52 : 46));
        p.topMargin = dp(10);
        b.setLayoutParams(p);
        return b;
    }

    /** Shows it with its buttons in the accent: its theme only knows Android's own. */
    AlertDialog show(AlertDialog d) {
        d.show();
        for (int b : new int[]{AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL})
            if (d.getButton(b) != null) d.getButton(b).setTextColor(color(R.color.accent));
        return d;
    }

    EditText field(LinearLayout f, String label, String value, int type) {
        f.addView(note(label));
        EditText e = new EditText(activity);
        e.setInputType(type);
        e.setText(value);
        e.setTextSize(16);
        e.setTextColor(color(R.color.ink));
        e.setTypeface(Typeface.create(FONT, 600, false));
        e.setBackground(round(color(R.color.field), 12));
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        e.setContentDescription(label);
        e.setHighlightColor(soft());
        Drawable cursor = e.getTextCursorDrawable();
        if (cursor != null) { cursor = cursor.mutate(); cursor.setTint(color(R.color.accent)); e.setTextCursorDrawable(cursor); }
        f.addView(e, new LinearLayout.LayoutParams(-1, dp(46)));
        return e;
    }
}
