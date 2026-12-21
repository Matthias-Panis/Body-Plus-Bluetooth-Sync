package com.scalesync.app.ui;

import com.scalesync.app.bluetooth.BleLink;
import com.scalesync.app.protocol.Conversation;
import com.scalesync.app.storage.Store;
import com.scalesync.app.sync.Sync;

import android.app.Activity;
import android.bluetooth.le.ScanFilter;
import android.companion.AssociationInfo;
import android.companion.AssociationRequest;
import android.companion.BluetoothLeDeviceFilter;
import android.companion.CompanionDeviceManager;
import android.content.IntentSender;
import android.os.ParcelUuid;

import java.util.Locale;

/** Finds your scale the first time, then runs the test. */
final class ScalePicker {
    private ScalePicker() { }

    /** Android's own window to pick the scale. It also lets the app sync while it is closed. */
    static void pick(final Activity activity, final Store store, final int requestCode) {
        store.setStatus("Looking for the scale…", false);
        Sync.changed();
        AssociationRequest q = new AssociationRequest.Builder().setSingleDevice(false).addDeviceFilter(
                new BluetoothLeDeviceFilter.Builder().setScanFilter(new ScanFilter.Builder().setServiceUuid(new ParcelUuid(BleLink.SERVICE)).build()).build()).build();
        activity.getSystemService(CompanionDeviceManager.class).associate(q, activity.getMainExecutor(), new CompanionDeviceManager.Callback() {
            @Override public void onAssociationPending(IntentSender s) {
                try { activity.startIntentSenderForResult(s, requestCode, null, 0, 0, 0); }
                catch (IntentSender.SendIntentException e) { failed("could not open Android's window"); }
            }
            @Override public void onAssociationCreated(AssociationInfo a) {
                if (a.getDeviceMacAddress() == null) { failed("no address"); return; }
                store.setMac(a.getDeviceMacAddress().toString().toUpperCase(Locale.ROOT));
                Sync.byHand(activity, Conversation.Mode.TEST);
            }
            @Override public void onFailure(CharSequence why) { failed(String.valueOf(why)); }
            private void failed(String why) {
                store.log("pick scale: " + why);
                store.setStatus("No scale chosen. Hold the button underneath until it shows Start app, then tap Test again.", true);
                Sync.changed();
            }
        });
    }
}
