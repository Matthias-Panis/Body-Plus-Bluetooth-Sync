package com.scalesync.app.sync;

import com.scalesync.app.bluetooth.ScaleScanner;
import com.scalesync.app.storage.Store;

import android.app.PendingIntent;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanSettings;
import android.companion.CompanionDeviceManager;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;

/** Decides when we listen for the scale: always, or only around the time the app is open. */
public final class ScaleWatcher {
    /** The screen may go off while you step on the scale. */
    private static final long LINGER_MS = 60000;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile boolean open; // the app is on screen, or was a moment ago
    private static Runnable closing;

    private ScaleWatcher() { }

    /** The app came on screen, or left it. Main thread only. */
    public static void appOpen(Context context, boolean on) {
        final Context c = context.getApplicationContext();
        if (closing != null) MAIN.removeCallbacks(closing);
        closing = null;
        if (on) { open = true; watch(c); return; }
        closing = new Runnable() { @Override public void run() { closing = null; open = false; settle(c); } };
        MAIN.postDelayed(closing, LINGER_MS);
    }

    public static void setBackground(Context context, boolean on) {
        Context c = context.getApplicationContext();
        new Store(c).setBackground(on);
        ListenService.stop(c); // it starts again below, with or without its notification
        watch(c);
    }

    /** After a sync: stops listening if it went on only for that. */
    static void settle(Context c) { if (!new Store(c).background()) ListenService.update(c, open || Sync.isRunning()); }

    /** Safe to call again; needed after a restart or after Bluetooth was off. */
    public static void watch(Context c) {
        Store store = new Store(c);
        if (!store.switched() || store.mac() == null || !ScaleScanner.allowed(c)) return;
        ListenService.update(c, open);
        wakeUps(c, store, store.background());
    }

    /** Has Android wake us when the scale is near or on the air over Low Energy, or no longer. */
    private static void wakeUps(Context c, Store store, boolean on) {
        CompanionDeviceManager cdm = c.getSystemService(CompanionDeviceManager.class);
        try { if (on) cdm.startObservingDevicePresence(store.mac()); else cdm.stopObservingDevicePresence(store.mac()); }
        catch (RuntimeException e) { if (on) store.log("watch: " + e); }
        BluetoothAdapter a = ScaleScanner.adapter(c);
        BluetoothLeScanner s = a == null ? null : a.getBluetoothLeScanner();
        if (s == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(c, 1, new Intent(c, ScanReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE); // Android adds the scan result
        try {
            s.stopScan(pi);
            if (!on) return;
            int rc = s.startScan(ScaleScanner.filter(store.mac()), new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_POWER).build(), pi);
            if (rc != 0) store.log("background scan: " + rc);
        } catch (RuntimeException e) { store.log("background scan: " + e); }
    }
}
