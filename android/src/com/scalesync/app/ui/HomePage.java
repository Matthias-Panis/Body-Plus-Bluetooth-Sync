package com.scalesync.app.ui;

import com.scalesync.app.R;
import com.scalesync.app.bluetooth.ScaleScanner;
import com.scalesync.app.health.HealthWriter;
import com.scalesync.app.storage.Store;
import com.scalesync.app.storage.WeighInStore;
import com.scalesync.app.weighins.Entry;

import android.view.animation.Animation;
import android.view.animation.LinearInterpolator;
import android.view.animation.RotateAnimation;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Your latest weigh-in and the list, or the setup steps until they are done. */
final class HomePage implements Screen.Page {
    private final Ui ui;
    private final Store store;
    private final Screen screen;
    private final SetupCard setup;
    private final WeighInCards weighIns;

    HomePage(Ui ui, Rows rows, Store store, Screen screen) {
        this.ui = ui;
        this.store = store;
        this.screen = screen;
        setup = new SetupCard(store, ui, screen);
        weighIns = new WeighInCards(ui, rows);
    }

    @Override public void draw(LinearLayout page, boolean busy) {
        header(page, busy);
        String status = store.status();
        if (!status.isEmpty()) {
            TextView t = ui.text(status, 13, store.statusBad() ? R.color.bad : R.color.mute, store.statusBad() ? 500 : 400);
            t.setPadding(ui.dp(6), ui.dp(8), ui.dp(6), ui.dp(4));
            page.addView(t);
        }
        boolean access = ScaleScanner.allowed(ui.activity) && HealthWriter.may(ui.activity, HealthWriter.WEIGHT);
        if (!store.switched() || !access) setup.add(page, access, busy);
        List<Entry> all = new WeighInStore(ui.activity).all();
        weighIns.addLatest(page, all);
        if (store.switched() && !store.background()) hint(page);
        weighIns.addList(page, all);
    }

    private void header(LinearLayout page, boolean busy) {
        LinearLayout h = ui.box(false);
        h.setPadding(ui.dp(6), ui.dp(14), ui.dp(2), 0);
        LinearLayout t = ui.box(true);
        TextView name = ui.text("Body+ Bluetooth Sync", 21, R.color.ink, 700);
        name.setAccessibilityHeading(true);
        t.addView(name);
        if (AppVersion.isPreview(ui.activity)) {
            TextView build = ui.text("Preview " + AppVersion.built(ui.activity), 11.5f, R.color.mute, 600);
            build.setPadding(ui.dp(8), ui.dp(2), ui.dp(8), ui.dp(2));
            build.setBackground(ui.round(ui.color(R.color.field), 8));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.topMargin = ui.dp(4);
            t.addView(build, p);
        }
        h.addView(t, Ui.fill());
        if (store.switched()) {
            ImageView sync = ui.roundButton(R.drawable.ic_sync, busy ? "Busy with the scale" : "Sync now", false, new Runnable() { @Override public void run() { screen.sync(); } });
            sync.setEnabled(!busy);
            LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(ui.dp(44), ui.dp(44));
            q.rightMargin = ui.dp(8);
            h.addView(sync, q);
            if (busy) spin(sync);
        }
        h.addView(ui.roundButton(R.drawable.ic_gear, "Settings", false, new Runnable() { @Override public void run() { screen.open(Screen.SETTINGS); } }));
        page.addView(h);
    }

    private static void spin(ImageView v) {
        RotateAnimation a = new RotateAnimation(0, 360, Animation.RELATIVE_TO_SELF, .5f, Animation.RELATIVE_TO_SELF, .5f);
        a.setDuration(900);
        a.setRepeatCount(Animation.INFINITE);
        a.setInterpolator(new LinearInterpolator());
        v.startAnimation(a);
    }

    private void hint(LinearLayout page) {
        LinearLayout b = ui.box(false);
        b.setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12));
        b.setBackground(ui.round(ui.soft(), 16));
        b.addView(ui.badge(R.drawable.ic_scale, 32, 16, ui.color(R.color.accent), ui.color(R.color.on_accent)));
        TextView t = ui.text("Keep this app open and step on the scale. Weigh-ins still on the scale come along.", 13.5f, R.color.ink, 400);
        t.setPadding(ui.dp(12), 0, 0, 0);
        b.addView(t, Ui.fill());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = ui.dp(10);
        page.addView(b, p);
    }
}
