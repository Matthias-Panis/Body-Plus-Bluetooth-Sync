package com.scalesync.app.ui;

import com.scalesync.app.storage.Backup;
import com.scalesync.app.storage.Store;
import com.scalesync.app.sync.Edits;
import com.scalesync.app.sync.ScaleWatcher;
import com.scalesync.app.sync.Sync;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ContentResolver;
import android.content.Intent;
import android.net.Uri;
import android.widget.LinearLayout;

import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;

/** Saves and restores a backup, in a file you choose with Android's own file window. */
final class BackupPage implements Screen.Page {
    private static final int LARGEST = 5000000;
    private final Activity activity;
    private final Ui ui;
    private final Rows rows;
    private final Store store;
    private final Screen screen;
    private final int saveCode, openCode;
    private byte[] ready; // locked already, waits for you to choose where it goes
    private boolean busy;

    BackupPage(Ui ui, Rows rows, Store store, Screen screen, int saveCode, int openCode) {
        this.activity = ui.activity;
        this.ui = ui;
        this.rows = rows;
        this.store = store;
        this.screen = screen;
        this.saveCode = saveCode;
        this.openCode = openCode;
    }

    @Override public void draw(LinearLayout page, boolean syncing) {
        rows.bar(page, "Backup", new Runnable() { @Override public void run() { screen.open(Screen.SETTINGS); } });
        LinearLayout c;
        if (store.switched()) {
            c = ui.card(page);
            c.addView(ui.title("Save"));
            c.addView(ui.note("Your weigh-ins, details and the scale's key in one file, locked with a password you choose."));
            c.addView(ui.button("Save backup", !busy, true, new Runnable() { @Override public void run() { save(); } }));
        }
        c = ui.card(page);
        c.addView(ui.title("Restore"));
        c.addView(ui.note(store.switched() ? "Adds the weigh-ins that are missing here. What is here stays."
                : "Brings back your weigh-ins, details and the scale's key from an earlier install."));
        c.addView(ui.button("Restore backup", !busy && !syncing, false, new Runnable() {
            @Override public void run() { open(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), openCode); }
        }));
    }

    private void save() {
        PasswordDialog.show(activity, ui, true, new PasswordDialog.Done() {
            @Override public void password(final char[] p) {
                work(new Job() {
                    @Override public String run() throws IOException {
                        final byte[] made = Backup.create(activity, p);
                        activity.runOnUiThread(new Runnable() {
                            @Override public void run() {
                                ready = made;
                                String name = "body-plus-sync-" + new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date()) + ".backup";
                                open(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                                        .setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE, name), saveCode);
                            }
                        });
                        return null;
                    }
                });
            }
        });
    }

    private void open(Intent i, int code) {
        try { activity.startActivityForResult(i, code); } catch (ActivityNotFoundException e) { ui.toast("This phone has no file window"); }
    }

    /** From the activity, once you chose a file. */
    void chosen(int code, int result, Intent data) {
        final byte[] made = ready;
        if (code == saveCode) ready = null;
        if (result != Activity.RESULT_OK || data == null || data.getData() == null) return;
        final Uri file = data.getData();
        if (code == openCode) { askAndRestore(file); return; }
        if (made == null) { ui.toast("Android closed the app in between, so the file is empty. Save the backup again."); return; }
        work(new Job() {
            @Override public String run() throws IOException {
                ContentResolver r = activity.getContentResolver();
                try (OutputStream out = r.openOutputStream(file, "wt")) {
                    if (out == null) throw new FileNotFoundException();
                    out.write(made);
                }
                if (!Arrays.equals(made, read(file))) throw new IOException("The file is not complete. Save the backup again.");
                return "Backup saved and checked.";
            }
        });
    }

    private void askAndRestore(final Uri file) {
        PasswordDialog.show(activity, ui, false, new PasswordDialog.Done() {
            @Override public void password(final char[] p) {
                work(new Job() {
                    @Override public String run() throws IOException {
                        if (Sync.isRunning()) throw new IOException("Busy with the scale. Try again in a moment.");
                        String said = Backup.restore(activity, read(file), p);
                        new Store(activity).setStatus(said, false);
                        ScaleWatcher.watch(activity);
                        Edits.updateHealth(activity);
                        return "Backup restored.";
                    }
                });
            }
        });
    }

    private byte[] read(Uri file) throws IOException {
        try (InputStream in = activity.getContentResolver().openInputStream(file)) {
            if (in == null) throw new FileNotFoundException();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) {
                out.write(b, 0, n);
                if (out.size() > LARGEST) throw new IOException("This is not a Body+ Bluetooth Sync backup.");
            }
            return out.toByteArray();
        }
    }

    /** Returns what to tell you, or null. */
    private interface Job { String run() throws IOException; }

    private void work(final Job job) {
        busy = true;
        Sync.changed();
        new Thread(new Runnable() {
            @Override public void run() {
                String said;
                try { said = job.run(); }
                catch (FileNotFoundException | RuntimeException e) { new Store(activity).log("backup: " + e.getClass().getSimpleName()); said = "That file could not be used."; }
                catch (IOException e) { new Store(activity).log("backup: " + e.getMessage()); said = e.getMessage(); }
                final String tell = said;
                activity.runOnUiThread(new Runnable() { @Override public void run() { busy = false; if (tell != null) ui.toast(tell); Sync.changed(); } });
            }
        }, "backup").start();
    }
}
