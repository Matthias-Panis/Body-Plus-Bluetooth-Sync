package com.scalesync.app.sync;

import android.bluetooth.le.BluetoothLeScanner;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** The background scan saw the scale. */
public class ScanReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (i.hasExtra(BluetoothLeScanner.EXTRA_ERROR_CODE) || !i.hasExtra(BluetoothLeScanner.EXTRA_LIST_SCAN_RESULT)) return;
        Sync.scaleSeen(c, "background scan");
    }
}
