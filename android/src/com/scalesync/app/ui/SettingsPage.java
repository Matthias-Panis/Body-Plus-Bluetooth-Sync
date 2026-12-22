package com.scalesync.app.ui;

import com.scalesync.app.R;
import com.scalesync.app.health.HealthWriter;
import com.scalesync.app.protocol.Profile;
import com.scalesync.app.storage.Store;

import android.widget.LinearLayout;

/** The menu into the other pages, and what the app is. */
final class SettingsPage implements Screen.Page {
    private final Ui ui;
    private final Rows rows;
    private final Store store;
    private final Screen screen;

    SettingsPage(Ui ui, Rows rows, Store store, Screen screen) { this.ui = ui; this.rows = rows; this.store = store; this.screen = screen; }

    @Override public void draw(LinearLayout page, boolean busy) {
        rows.bar(page, "Settings", go(Screen.HOME));
        LinearLayout c = ui.card(page, 6, 6);
        if (store.switched()) rows.menu(c, R.drawable.ic_scale, "Scale", store.background() ? "Syncs in the background" : "Syncs while the app is open", false, go(Screen.SCALE));
        rows.menu(c, R.drawable.ic_heart, "Health Connect", HealthPage.status(ui.activity), !HealthWriter.may(ui.activity, HealthWriter.WEIGHT), go(Screen.HEALTH));
        rows.menu(c, R.drawable.ic_user, "Your details", details(), false, new Runnable() { @Override public void run() { screen.editProfile(); } });
        rows.menu(c, R.drawable.ic_bell, "Notifications", "Which ones you get, and their sound", false, new Runnable() { @Override public void run() { screen.notifications(); } });
        rows.menu(c, R.drawable.ic_palette, "Color", "From your phone's palette", false, go(Screen.COLOR));
        rows.menu(c, R.drawable.ic_backup, "Backup", store.switched() ? "Save or restore" : "Restore", false, go(Screen.BACKUP));
        c = ui.card(page, 6, 6);
        rows.menu(c, R.drawable.ic_share, "Share log", "For when something does not work. Has no keys", false, new Runnable() { @Override public void run() { screen.shareLog(); } });
        c = ui.card(page);
        rows.state(c, R.drawable.ic_scale, true, "Body+ Bluetooth Sync", "Your weigh-ins stay on this phone. Version " + AppVersion.name(ui.activity) + ".");
    }

    private String details() {
        if (!store.hasProfile()) return "Not filled in yet";
        Profile p = store.profile();
        return p.initials + " · " + Ui.num(p.heightCm, 0) + " cm · " + store.birthYear();
    }

    private Runnable go(final int page) { return new Runnable() { @Override public void run() { screen.open(page); } }; }
}
