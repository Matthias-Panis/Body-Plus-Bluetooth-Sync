package com.scalesync.app.ui;

import com.scalesync.app.bluetooth.ScaleScanner;
import com.scalesync.app.health.HealthWriter;
import com.scalesync.app.protocol.Conversation;
import com.scalesync.app.storage.Store;
import com.scalesync.app.sync.Edits;
import com.scalesync.app.sync.ScaleWatcher;
import com.scalesync.app.sync.Sync;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.WindowInsets;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/** Shows one page at a time, and does what the pages ask. */
public class MainActivity extends Activity implements Screen {
    private static final int REQ_BLUETOOTH = 1, REQ_HEALTH = 2, REQ_PICK = 3, REQ_SAVE = 4, REQ_OPEN = 5;
    private Store store;
    private ScrollView scroll;
    private LinearLayout page;
    private Ui ui;
    private BackupPage backup;
    private Page[] pages; // by the numbers in Screen
    private int now = HOME, homeScroll;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new Store(this);
        ui = new Ui(this, store);
        Rows rows = new Rows(ui);
        backup = new BackupPage(ui, rows, store, this, REQ_SAVE, REQ_OPEN);
        pages = new Page[]{new HomePage(ui, rows, store, this), new SettingsPage(ui, rows, store, this), new ScalePage(ui, rows, store, this), new HealthPage(ui, rows, this), backup, new ColorPage(ui, rows, this)};
        if (state != null) now = state.getInt("page", HOME);
        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(page);
        scroll.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets in) {
                android.graphics.Insets b = in.getInsets(WindowInsets.Type.systemBars());
                page.setPadding(ui.dp(12), ui.dp(8) + b.top, ui.dp(12), ui.dp(24) + b.bottom);
                return WindowInsets.CONSUMED;
            }
        });
        getWindow().setDecorFitsSystemWindows(false);
        setContentView(scroll);
    }

    @Override
    protected void onStart() {
        super.onStart();
        Sync.setListener(new Runnable() { @Override public void run() { draw(); } });
        ScaleWatcher.appOpen(this, true);
        Edits.updateHealth(this);
        ui.palette.refresh();
        draw();
    }

    @Override
    protected void onStop() {
        Sync.setListener(null);
        ScaleWatcher.appOpen(this, false);
        super.onStop();
    }

    // ---------------------------------------------------------------- screen

    private void draw() {
        page.removeAllViews();
        pages[now].draw(page, Sync.isRunning());
    }

    @Override public void open(int to) {
        if (now == HOME) homeScroll = scroll.getScrollY();
        now = to;
        draw();
        final int y = to == HOME ? homeScroll : 0;
        scroll.post(new Runnable() { @Override public void run() { scroll.scrollTo(0, y); } });
    }

    @Override public void onBackPressed() {
        if (now == HOME) super.onBackPressed(); else open(now == SETTINGS ? HOME : SETTINGS);
    }

    @Override protected void onSaveInstanceState(Bundle out) { super.onSaveInstanceState(out); out.putInt("page", now); }

    // ---------------------------------------------------------------- actions

    @Override public void test() { if (store.mac() == null) ScalePicker.pick(this, store, REQ_PICK); else Sync.byHand(this, Conversation.Mode.TEST); }
    @Override public void switchScale() { if (store.hasProfile()) confirmSwitch(); else editProfile(); }
    @Override public void sync() { Sync.byHand(this, Conversation.Mode.SYNC); }

    @Override public void askAccess() {
        if (!ScaleScanner.allowed(this)) requestPermissions(new String[]{Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.POST_NOTIFICATIONS}, REQ_BLUETOOTH);
        else requestPermissions(HealthWriter.ALL, REQ_HEALTH);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code == REQ_BLUETOOTH && ScaleScanner.allowed(this) && !HealthWriter.may(this, HealthWriter.WEIGHT)) askAccess();
        else if (code == REQ_BLUETOOTH && !ScaleScanner.allowed(this)) ui.toast("Allow Nearby devices for Body+ Bluetooth Sync in Android's settings");
        else if (code == REQ_HEALTH && !HealthWriter.may(this, HealthWriter.WEIGHT)) ui.toast("Allow Weight for Body+ Bluetooth Sync in Health Connect");
        ScaleWatcher.watch(this); // after a restored backup, access is what was missing
        Edits.updateHealth(this);
        draw();
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (code == REQ_SAVE || code == REQ_OPEN) backup.chosen(code, result, data);
    }

    @Override public void editProfile() {
        ProfileDialog.show(this, store, ui, new Runnable() {
            @Override public void run() { draw(); if (store.switched()) ui.toast("The scale gets this at the next weigh-in"); else if (store.tested()) confirmSwitch(); }
        });
    }

    private void confirmSwitch() {
        ui.show(new AlertDialog.Builder(this).setTitle("Switch the scale to this app?")
                .setMessage("The Withings app will no longer get weigh-ins, and other people's profiles on the scale are replaced by yours. "
                        + "To undo this, set the scale up again in the Withings app.\n\nHold the button under the scale until it shows Start app, then tap Switch.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Switch", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int b) { Sync.byHand(MainActivity.this, Conversation.Mode.SWITCH); }
                }).create());
    }

    /** Android's own screen, with a switch for each kind. */
    @Override public void notifications() {
        startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
    }

    @Override public void shareLog() {
        Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,
                "Body+ Bluetooth Sync, " + (AppVersion.isPreview(this) ? "preview" : "version") + " " + AppVersion.name(this) + ", built " + AppVersion.built(this) + ", Android " + android.os.Build.VERSION.RELEASE + ", " + android.os.Build.MODEL + "\n" + store.logText());
        startActivity(Intent.createChooser(i, "Share log"));
    }
}
