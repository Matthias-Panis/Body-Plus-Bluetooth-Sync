package com.scalesync.app.bluetooth;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanFilter;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.Context;
import android.content.pm.PackageManager;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Bluetooth access, and looking for the scale. */
public final class ScaleScanner {
    private ScaleScanner() { }

    public static boolean allowed(Context c) {
        return c.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
                && c.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED;
    }

    /** The phone's Bluetooth, or null when it is off. */
    public static BluetoothAdapter adapter(Context c) {
        BluetoothManager m = c.getSystemService(BluetoothManager.class);
        BluetoothAdapter a = m == null ? null : m.getAdapter();
        return a != null && a.isEnabled() ? a : null;
    }

    /** Waits until the scale is on the air. Counting down seen from elsewhere ends the wait early. */
    public static boolean onAir(BluetoothAdapter a, String mac, long millis, final CountDownLatch seen) {
        BluetoothLeScanner s = a.getBluetoothLeScanner();
        if (s == null) return false;
        ScanCallback cb = new ScanCallback() {
            @Override public void onScanResult(int type, ScanResult r) { seen.countDown(); }
        };
        s.startScan(filter(mac), new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), cb);
        try { return seen.await(millis, TimeUnit.MILLISECONDS); }
        catch (InterruptedException e) { return false; }
        finally { try { s.stopScan(cb); } catch (RuntimeException ignored) { } }
    }

    public static List<ScanFilter> filter(String mac) {
        return Collections.singletonList(new ScanFilter.Builder().setDeviceAddress(mac).build());
    }
}
