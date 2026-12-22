package com.scalesync.app.ui;

import com.scalesync.app.R;

import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/** The bigger parts of a page: its title bar, menu rows, switches and small tiles. */
final class Rows {
    interface Checked { void checked(boolean on); }
    private final Ui ui;

    Rows(Ui ui) { this.ui = ui; }

    /** The title of a page behind another one. */
    void bar(LinearLayout page, String title, final Runnable back) {
        LinearLayout b = ui.box(false);
        b.setPadding(0, ui.dp(12), 0, ui.dp(6));
        b.addView(ui.roundButton(R.drawable.ic_back, "Back", true, back));
        TextView t = ui.text(title, 26, R.color.ink, 700);
        t.setPadding(ui.dp(12), 0, 0, 0);
        t.setAccessibilityHeading(true);
        b.addView(t, Ui.fill());
        page.addView(b);
    }

    /** A row that opens something: icon, name, what it is set to now. attention: a red dot. */
    void menu(LinearLayout card, int icon, String name, String now, boolean attention, Runnable run) {
        LinearLayout r = ui.box(false);
        r.setMinimumHeight(ui.dp(60));
        r.setPadding(ui.dp(14), ui.dp(8), ui.dp(10), ui.dp(8));
        r.addView(ui.icon(icon, ui.color(R.color.accent), 22));
        LinearLayout t = ui.box(true);
        t.setPadding(ui.dp(16), 0, ui.dp(8), 0);
        t.addView(ui.text(name, 15.5f, R.color.ink, 500));
        TextView s = ui.text(now, 12.5f, R.color.mute, 400);
        s.setSingleLine();
        s.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.addView(s);
        r.addView(t, Ui.fill());
        if (attention) {
            View dot = new View(ui.activity);
            dot.setBackground(ui.round(ui.color(R.color.bad), 4));
            r.addView(dot, new LinearLayout.LayoutParams(ui.dp(8), ui.dp(8)));
        }
        r.addView(ui.icon(R.drawable.ic_next, ui.color(R.color.mute), 18));
        ui.onTap(r, null, 16, run);
        card.addView(r);
    }

    void toggle(LinearLayout card, String name, String about, boolean checked, boolean on, final Checked run) {
        LinearLayout r = ui.box(false);
        LinearLayout t = ui.box(true);
        t.addView(ui.text(name, 15, R.color.ink, 500));
        t.addView(ui.text(about, 12.5f, R.color.mute, 400));
        t.setPadding(0, 0, ui.dp(14), 0);
        r.addView(t, Ui.fill());
        final Switch s = new Switch(ui.activity);
        // The first state of both is "on".
        StateListDrawable track = (StateListDrawable) ui.activity.getDrawable(R.drawable.switch_track).mutate();
        ((GradientDrawable) track.getStateDrawable(0)).setColor(ui.color(R.color.accent));
        StateListDrawable thumb = (StateListDrawable) ui.activity.getDrawable(R.drawable.switch_thumb).mutate();
        ((GradientDrawable) ((LayerDrawable) thumb.getStateDrawable(0)).getDrawable(0)).setColor(ui.color(R.color.on_accent));
        s.setTrackDrawable(track);
        s.setThumbDrawable(thumb);
        s.setSwitchMinWidth(ui.dp(56));
        s.setBackground(null);
        s.setContentDescription(name);
        s.setChecked(checked);
        s.setEnabled(on);
        s.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean now) { run.checked(now); }
        });
        r.addView(s);
        if (on) r.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { s.toggle(); } });
        card.addView(r);
    }

    /** An icon in the accent color, with a name and a line under it. */
    void state(LinearLayout card, int icon, boolean good, String name, String line) {
        LinearLayout r = ui.box(false);
        r.addView(ui.badge(icon, 44, 14, ui.color(good ? R.color.accent : R.color.field), ui.color(good ? R.color.on_accent : R.color.mute)));
        LinearLayout t = ui.box(true);
        t.setPadding(ui.dp(14), 0, 0, 0);
        t.addView(ui.text(name, 17, R.color.ink, 700));
        t.addView(ui.text(line, 13, R.color.mute, 400));
        r.addView(t, Ui.fill());
        card.addView(r);
    }

    /** Two small tiles next to each other. */
    void stats(LinearLayout card, String name1, String value1, String unit1, String name2, String value2, String unit2) {
        LinearLayout r = ui.box(false);
        r.addView(stat(name1, value1, unit1), Ui.fill());
        LinearLayout.LayoutParams p = Ui.fill();
        p.leftMargin = ui.dp(10);
        r.addView(stat(name2, value2, unit2), p);
        LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(-1, -2);
        q.topMargin = ui.dp(10);
        card.addView(r, q);
    }

    private View stat(String name, String value, String unit) {
        LinearLayout t = ui.box(true);
        t.setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12));
        t.setBackground(ui.round(ui.color(R.color.field), 16));
        t.addView(ui.text(name, 12.5f, R.color.mute, 500));
        t.addView(amount(value, unit, 22, 13));
        return t;
    }

    /** A number with its unit, smaller, behind it. */
    LinearLayout amount(String value, String unit, float size, float unitSize) {
        LinearLayout l = ui.box(false);
        l.setGravity(android.view.Gravity.TOP);
        l.setBaselineAligned(true);
        l.addView(ui.text(value, size, R.color.ink, 700));
        TextView u = ui.text(unit, unitSize, R.color.mute, 500);
        u.setPadding(ui.dp(5), 0, 0, 0);
        l.addView(u);
        return l;
    }
}
