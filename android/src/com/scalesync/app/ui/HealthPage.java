package com.scalesync.app.ui;

import com.scalesync.app.R;
import com.scalesync.app.health.HealthWriter;
import com.scalesync.app.storage.WeighInStore;
import com.scalesync.app.sync.Edits;
import com.scalesync.app.weighins.Entry;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.health.connect.HealthConnectManager;
import android.widget.LinearLayout;

/** What this app may write to Health Connect, and where to change that. Android keeps the switches itself. */
final class HealthPage implements Screen.Page {
    private static final String[] NAMES = {"Weight", "Body fat", "Lean body mass", "Body water", "Bone mass"}; // as HealthWriter.ALL
    private final Ui ui;
    private final Rows rows;
    private final Screen screen;

    HealthPage(Ui ui, Rows rows, Screen screen) { this.ui = ui; this.rows = rows; this.screen = screen; }

    /** In a few words. */
    static String status(Context c) {
        if (!HealthWriter.may(c, HealthWriter.WEIGHT)) return "Not connected";
        int off = 0;
        for (String p : HealthWriter.ALL) if (!HealthWriter.may(c, p)) off++;
        return off == 0 ? "Connected" : "Connected, " + off + " of " + NAMES.length + " off";
    }

    @Override public void draw(LinearLayout page, boolean busy) {
        rows.bar(page, "Health Connect", new Runnable() { @Override public void run() { screen.open(Screen.SETTINGS); } });
        int waiting = 0, written = 0;
        for (Entry e : new WeighInStore(ui.activity).all()) { if (e.state == Entry.PENDING) waiting++; if (e.state == Entry.DONE) written++; }
        boolean weight = HealthWriter.may(ui.activity, HealthWriter.WEIGHT);
        LinearLayout c = ui.card(page);
        rows.state(c, R.drawable.ic_heart, weight, status(ui.activity), written + (written == 1 ? " weigh-in" : " weigh-ins") + " written" + (waiting > 0 ? ", " + waiting + " waiting" : ""));
        if (!weight) c.addView(ui.note("Weight has to be on, or nothing is written."));

        c = ui.card(page);
        c.addView(ui.title("Writes"));
        for (int i = 0; i < NAMES.length; i++) {
            boolean on = HealthWriter.may(ui.activity, HealthWriter.ALL[i]);
            LinearLayout r = ui.box(false);
            r.setPadding(0, ui.dp(8), 0, 0);
            r.addView(ui.text(NAMES[i], 15, on ? R.color.ink : R.color.mute, 400), Ui.fill());
            if (on) r.addView(ui.icon(R.drawable.ic_check, ui.color(R.color.accent), 18)); else r.addView(ui.text("Off", 13.5f, R.color.mute, 400));
            c.addView(r);
        }
        c.addView(ui.button("Choose what to write", true, !weight, new Runnable() { @Override public void run() { openAccess(); } }));

        c = ui.card(page);
        c.addView(ui.title("Write again"));
        c.addView(ui.note("After turning on more kinds, to add them to earlier weigh-ins too. It makes no doubles."));
        c.addView(ui.button("Write all weigh-ins again", weight && written > 0 && !busy, false, new Runnable() {
            @Override public void run() { Edits.writeAgain(ui.activity); ui.toast("Writing them again"); }
        }));
    }

    private void openAccess() {
        Activity a = ui.activity;
        Intent mine = new Intent(HealthConnectManager.ACTION_MANAGE_HEALTH_PERMISSIONS).putExtra(Intent.EXTRA_PACKAGE_NAME, a.getPackageName());
        try { a.startActivity(mine); }
        catch (ActivityNotFoundException | SecurityException e) {
            try { a.startActivity(new Intent("android.health.connect.action.HEALTH_HOME_SETTINGS")); }
            catch (ActivityNotFoundException | SecurityException x) { ui.toast("Open Health Connect in Android's settings"); }
        }
    }
}
