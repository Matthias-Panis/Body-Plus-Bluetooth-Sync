package com.scalesync.app.sync;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Starts watching for the scale again after a restart or an update of this app. */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) { ScaleWatcher.watch(c); }
}
