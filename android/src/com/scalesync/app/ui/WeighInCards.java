package com.scalesync.app.ui;

import com.scalesync.app.R;
import com.scalesync.app.protocol.WeighIn;
import com.scalesync.app.sync.Edits;
import com.scalesync.app.weighins.Entry;

import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** The latest weigh-in, and the list of them. */
final class WeighInCards {
    private static final int STEP = 10;
    private final Ui ui;
    private final Rows rows;
    private int limit = STEP;

    WeighInCards(Ui ui, Rows rows) { this.ui = ui; this.rows = rows; }

    /** Your latest weight, with your latest body composition even when that is from an earlier weigh-in. */
    void addLatest(LinearLayout page, List<Entry> all) {
        Entry last = null, body = null;
        for (Entry e : all) if (e.counts()) { last = e; if (e.hasFat()) body = e; }
        if (last == null) return;
        LinearLayout c = ui.card(page);
        LinearLayout top = ui.box(false);
        top.addView(ui.softBadge(R.drawable.ic_scale, 24, 8));
        TextView name = ui.text("Weight", 12.5f, R.color.mute, 500);
        name.setPadding(ui.dp(8), 0, 0, 0);
        top.addView(name, Ui.fill());
        top.addView(ui.text(Ui.when(last.time), 12.5f, R.color.mute, 400));
        c.addView(top);
        LinearLayout big = rows.amount(Ui.num(last.kg(), 1), "kg", 38, 15);
        big.setPadding(0, ui.dp(4), 0, 0);
        c.addView(big);
        if (body == null) { c.addView(ui.note("Weight only. For body fat, step on barefoot and stay on until the scale is done.")); return; }
        rows.stats(c, "Body fat", Ui.num(body.fatPercent(), 1), "%", "Muscle", Ui.num(body.get(WeighIn.MUSCLE), 1), "kg");
        rows.stats(c, "Water", Ui.num(body.get(WeighIn.WATER), 1), "kg", "Bone", Ui.num(body.get(WeighIn.BONE), 1), "kg");
        if (body != last) c.addView(ui.note("Body composition from " + Ui.when(body.time)));
    }

    void addList(final LinearLayout page, final List<Entry> all) {
        final LinearLayout c = ui.card(page);
        fill(c, all);
    }

    private void fill(final LinearLayout c, final List<Entry> all) {
        c.removeAllViews();
        c.addView(ui.title("Weigh-ins"));
        int shown = 0, more = 0;
        for (int i = all.size() - 1; i >= 0; i--) {
            if (all.get(i).state == Entry.DELETED) continue;
            if (shown >= limit) { more++; continue; }
            if (shown++ > 0) {
                View line = new View(ui.activity);
                line.setBackgroundColor(ui.color(R.color.line));
                c.addView(line, new LinearLayout.LayoutParams(-1, ui.dp(1)));
            }
            c.addView(row(all.get(i)));
        }
        if (shown == 0) c.addView(ui.note("None yet."));
        if (more > 0) c.addView(ui.button("Show older", true, false, new Runnable() { @Override public void run() { limit += 3 * STEP; fill(c, all); } }));
    }

    private View row(final Entry e) {
        LinearLayout r = ui.box(false);
        r.setPadding(0, ui.dp(11), 0, ui.dp(11));
        boolean lit = e.counts() || e.asksYou();
        r.addView(lit ? ui.softBadge(icon(e), 40, 12) : ui.badge(icon(e), 40, 12, ui.color(R.color.field), ui.color(R.color.mute)));
        LinearLayout t = ui.box(true);
        t.setPadding(ui.dp(12), 0, ui.dp(8), 0);
        t.addView(ui.text(Ui.num(e.kg(), 1) + " kg", 15, e.counts() ? R.color.ink : R.color.mute, 700));
        t.addView(ui.text(Ui.when(e.time), 12.5f, R.color.mute, 400));
        t.addView(ui.text(state(e), 12.5f, e.asksYou() ? R.color.accent : R.color.mute, e.asksYou() ? 600 : 400));
        r.addView(t, Ui.fill());
        if (e.hasFat()) {
            LinearLayout f = ui.box(true);
            f.setGravity(Gravity.END);
            f.addView(ui.text(Ui.num(e.fatPercent(), 1) + "%", 15, e.counts() ? R.color.ink : R.color.mute, 700));
            f.addView(ui.text("body fat", 12.5f, R.color.mute, 400));
            r.addView(f);
        }
        ui.onTap(r, null, 12, new Runnable() {
            @Override public void run() {
                WeighInDialog.show(ui.activity, e, new WeighInDialog.Actions() {
                    @Override public void add() { Edits.add(ui.activity, e.time); }
                    @Override public void delete() { Edits.delete(ui.activity, e.time); }
                });
            }
        });
        return r;
    }

    private static int icon(Entry e) {
        if (e.state == Entry.DONE) return R.drawable.ic_check;
        if (e.state == Entry.PENDING) return R.drawable.ic_sync;
        return e.asksYou() ? R.drawable.ic_ask : R.drawable.ic_minus;
    }

    private static String state(Entry e) {
        if (e.state == Entry.DONE) return "In Health Connect";
        if (e.state == Entry.PENDING) return "Waiting for Health Connect";
        if (e.state == Entry.SKIPPED) return "Not added, a better one was close by";
        if (e.state == Entry.REMOVED) return "Removed from Health Connect";
        return e.asksYou() ? "Is this you? Tap to answer" : "Not added";
    }
}
