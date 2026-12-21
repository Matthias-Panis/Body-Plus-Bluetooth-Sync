package com.scalesync.app.ui;

import com.scalesync.app.storage.Store;

import android.widget.LinearLayout;

/** The setup steps, shown until they are done. */
final class SetupCard {
    interface Actions {
        void askAccess();
        void test();
        void switchScale();
        void open(int page);
    }

    private final Store store;
    private final Ui ui;
    private final Actions actions;

    SetupCard(Store store, Ui ui, Actions actions) { this.store = store; this.ui = ui; this.actions = actions; }

    void add(LinearLayout page, boolean access, boolean busy) {
        LinearLayout c = ui.card(page);
        c.addView(ui.title("Set up"));
        c.addView(ui.note((access ? "✓ " : "") + "1. Allow Bluetooth and writing to Health Connect."));
        if (!access) c.addView(ui.button("Allow access", !busy, true, new Runnable() { @Override public void run() { actions.askAccess(); } }));
        if (store.switched()) return;

        c.addView(ui.note((store.tested() ? "✓ " : "") + "2. Test the connection. Hold the button under the scale for 3 seconds until it shows Start app, then tap Test. "
                + "This only reads, and sets the scale's clock. Withings keeps working. The scale may show Setup failed afterwards: that is normal."));
        c.addView(ui.button("Test", access && !busy, !store.tested(), new Runnable() {
            @Override public void run() { actions.test(); }
        }));

        c.addView(ui.note("3. Switch the scale to this app. It gets this app's key and your details, and its Wi-Fi goes off, so it stops uploading to Withings. "
                + "To go back, set it up again in the Withings app."));
        c.addView(ui.button("Switch the scale", access && store.tested() && !busy, store.tested(), new Runnable() {
            @Override public void run() { actions.switchScale(); }
        }));
        c.addView(ui.note("Had this app before?"));
        c.addView(ui.button("Restore a backup", !busy, false, new Runnable() { @Override public void run() { actions.open(Screen.BACKUP); } }));
    }
}
