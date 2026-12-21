package com.scalesync.app.sync;

import com.scalesync.app.bluetooth.BleLink;
import com.scalesync.app.bluetooth.ClassicLink;
import com.scalesync.app.bluetooth.ScaleScanner;
import com.scalesync.app.health.HealthWriter;
import com.scalesync.app.protocol.Conversation;
import com.scalesync.app.storage.Store;
import com.scalesync.app.weighins.Entry;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.io.IOException;
import java.util.List;
import java.util.TimeZone;
import java.util.concurrent.CountDownLatch;

/** Runs one sync at a time on its own thread. */
public final class Sync {
    private static final Object LOCK = new Object();
    private static boolean running;
    private static long quietUntil;
    private static CountDownLatch waiting; // set while Sync now waits for the scale
    private static boolean handOver; // the scale called while we waited: that call does the sync
    private static Runnable listener;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Sync() { }

    public static boolean isRunning() { synchronized (LOCK) { return running; } }
    /** Called on the main thread whenever something changed on screen. */
    public static void setListener(Runnable r) { listener = r; }
    public static void changed() { MAIN.post(new Runnable() { @Override public void run() { if (listener != null) listener.run(); } }); }

    /** Android saw the scale while the app was closed. */
    public static void scaleSeen(Context c, String why) {
        if (new Store(c).switched()) start(c, Conversation.Mode.SYNC, why, false);
    }

    /** You asked for it on the screen: waits for the scale to come on the air. */
    public static void byHand(Context context, Conversation.Mode mode) { start(context, mode, "by hand", true); }

    /** The scale called us, over classic Bluetooth. Runs on the caller's thread until the talk is over. */
    static void called(Context context, BluetoothSocket call) {
        final Context c = context.getApplicationContext();
        final Store store = new Store(c);
        if (!store.switched() || !takeOver()) { store.log("the scale called, but we were busy"); try { call.close(); } catch (IOException ignored) { } return; }
        store.log("---- SYNC (the scale called)");
        store.setStatus("Talking to the scale…", false);
        changed();
        Saver sink = new Saver(c, false);
        ClassicLink link = new ClassicLink(call, sink);
        try {
            link.open();
            talk(c, store, Conversation.Mode.SYNC, link, sink);
        } catch (IOException | RuntimeException e) {
            store.log(e instanceof Conversation.Problem ? e.getMessage() : "call: " + e);
            // Weigh-ins may have been saved before it failed.
            Notifier.synced(c, sink.fresh, HealthWriter.update(c));
            String what = e instanceof Conversation.Problem ? e.getMessage() : "The connection to the scale dropped. A weigh-in that is missing comes with the next one.";
            store.setStatus(what, true);
            Notifier.problem(c, what);
        } finally {
            link.close();
            synchronized (LOCK) { running = false; LOCK.notifyAll(); }
            ScaleWatcher.settle(c);
            changed();
        }
    }

    /** True when we may talk now. A Sync now that is still waiting for the scale steps aside. */
    private static boolean takeOver() {
        synchronized (LOCK) {
            if (running && waiting == null) return false;
            if (running) {
                handOver = true;
                waiting.countDown();
                long until = SystemClock.elapsedRealtime() + 3000;
                try { while (running && SystemClock.elapsedRealtime() < until) LOCK.wait(200); } catch (InterruptedException e) { return false; }
                if (running) return false;
            }
            return running = true;
        }
    }

    /** why: what started it, for the log. */
    private static void start(Context context, final Conversation.Mode mode, final String why, final boolean byHand) {
        final Context c = context.getApplicationContext();
        synchronized (LOCK) {
            if (running) return;
            if (!byHand && SystemClock.elapsedRealtime() < quietUntil) return;
            running = true;
        }
        // Keeps the app alive while it talks. If Android does not allow it now, the sync still gets a try.
        try { c.startForegroundService(new Intent(c, SyncService.class)); }
        catch (RuntimeException e) { new Store(c).log("no foreground service: " + e.getClass().getSimpleName()); }
        new Thread(new Runnable() {
            @Override public void run() {
                boolean ok = false;
                try { ok = work(c, mode, why, byHand); }
                catch (Throwable t) {
                    Store s = new Store(c);
                    s.log("stopped: " + t);
                    s.setStatus("Something went wrong. Share the log to see what.", true);
                } finally {
                    synchronized (LOCK) { running = false; quietUntil = SystemClock.elapsedRealtime() + (ok ? 15000 : 4000); LOCK.notifyAll(); }
                    MAIN.post(new Runnable() { @Override public void run() { SyncService.finish(); } });
                    ScaleWatcher.settle(c);
                    changed();
                }
            }
        }, "scale-sync").start();
        changed();
    }

    private static boolean work(Context c, final Conversation.Mode mode, String why, boolean byHand) throws IOException {
        final Store store = new Store(c);
        store.log("---- " + mode + " (" + why + ")");
        if (!ScaleScanner.allowed(c)) { store.setStatus("Bluetooth access is off.", true); return false; }
        BluetoothAdapter a = ScaleScanner.adapter(c);
        if (a == null) { store.setStatus("Bluetooth is off.", true); return false; }
        BluetoothDevice device = a.getRemoteDevice(store.mac());
        Saver sink = new Saver(c, mode != Conversation.Mode.SYNC);
        boolean sync = mode == Conversation.Mode.SYNC;
        String error = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            // After a failed try, wait until the scale is really on the air again.
            if (byHand || attempt > 0) {
                store.setStatus(attempt > 0 ? "Trying again…" : sync ? "Step on the scale now…" : "Looking for the scale…", false);
                changed();
                CountDownLatch seen = new CountDownLatch(1);
                synchronized (LOCK) { waiting = sync ? seen : null; handOver = false; }
                boolean found = ScaleScanner.onAir(a, store.mac(), byHand && attempt == 0 ? 60000 : 20000, seen);
                synchronized (LOCK) { waiting = null; if (handOver) return false; }
                if (!found) {
                    store.log("attempt " + (attempt + 1) + ": scale not on the air");
                    if (error == null) error = sync ? "The scale was not found. Tap Sync now, then step on the scale." : "The scale was not found. Hold the button underneath until it shows Start app, then try again.";
                    break;
                }
            }
            BleLink link = new BleLink(c, device, sink);
            try {
                store.setStatus("Talking to the scale…", false);
                changed();
                link.open(device.getBondState() != BluetoothDevice.BOND_BONDED);
                talk(c, store, mode, link, sink);
                return true;
            } catch (Conversation.Problem e) {
                store.log(e.getMessage());
                error = e.getMessage();
                break;
            } catch (IOException | RuntimeException e) {
                store.log("attempt " + (attempt + 1) + ": " + e);
                error = "The connection to the scale dropped. Try again.";
            } finally { link.close(); }
            SystemClock.sleep(2500);
        }
        // Weigh-ins may have been saved before it failed.
        HealthWriter.update(c);
        store.setStatus(error, true);
        return false;
    }

    private static void talk(Context c, Store store, Conversation.Mode mode, Conversation.Link link, Saver sink) throws IOException {
        long now = System.currentTimeMillis();
        Conversation.Result r = new Conversation(link, sink).run(mode,
                mode == Conversation.Mode.TEST && !store.switched() ? null : store.key(),
                store.profile().id + 1, store.profile(), now / 1000, TimeZone.getDefault().getOffset(now) / 1000);
        finish(c, store, mode, r, sink.fresh);
    }

    private static void finish(Context c, Store store, Conversation.Mode mode, Conversation.Result r, List<Entry> fresh) {
        if (mode == Conversation.Mode.TEST) {
            store.setTested();
            store.setStatus("It works: " + r.name + ", firmware " + r.firmware + ", " + r.found + " weigh-in" + (r.found == 1 ? "" : "s")
                    + " on the scale. Your Withings setup is unchanged.", false);
            return;
        }
        if (mode == Conversation.Mode.SWITCH) { store.setSwitched(true); ScaleWatcher.watch(c); }
        String err = HealthWriter.update(c);
        if (mode == Conversation.Mode.SYNC) Notifier.synced(c, fresh, err);
        if (!r.wifiOff) store.setStatus("Synced, but the scale's Wi-Fi is still on, so it can still upload to Withings.", true);
        else if (err != null) store.setStatus(err, true);
        else if (!r.profileSent) store.setStatus("Synced, but the scale did not take your details, so it may only measure weight.", true);
        else if (mode == Conversation.Mode.SWITCH) store.setStatus("Switched. The scale's Wi-Fi is off. Weigh yourself barefoot, twice if the first shows only weight.", false);
        else store.setStatus(r.found == 0 ? "Synced, nothing new." : "Synced.", false);
    }
}
