package com.scalesync.app.ui;

import com.scalesync.app.storage.Store;
import com.scalesync.app.sync.ScaleWatcher;

import android.widget.LinearLayout;

/** When to listen for the scale, and setting it up again. */
final class ScalePage implements Screen.Page {
    private final Ui ui;
    private final Rows rows;
    private final Store store;
    private final Screen screen;

    ScalePage(Ui ui, Rows rows, Store store, Screen screen) { this.ui = ui; this.rows = rows; this.store = store; this.screen = screen; }

    @Override public void draw(LinearLayout page, boolean busy) {
        rows.bar(page, "Scale", new Runnable() { @Override public void run() { screen.open(Screen.SETTINGS); } });
        LinearLayout c = ui.card(page);
        rows.toggle(c, "Sync in the background", "Also with the app closed. Android then shows a notification that stays.", store.background(), !busy, new Rows.Checked() {
            @Override public void checked(boolean on) { ScaleWatcher.setBackground(ui.activity, on); }
        });
        c = ui.card(page);
        c.addView(ui.title("Missing a weigh-in?"));
        c.addView(ui.note("It is still on the scale. Open this app and step on the scale again: it brings the missing ones too."));
        c = ui.card(page);
        c.addView(ui.title("Set up again"));
        c.addView(ui.note("Only when the scale no longer syncs, or after you used it with the Withings app."));
        c.addView(ui.button("Set up the scale again", !busy, false, new Runnable() { @Override public void run() { screen.switchScale(); } }));
    }
}
