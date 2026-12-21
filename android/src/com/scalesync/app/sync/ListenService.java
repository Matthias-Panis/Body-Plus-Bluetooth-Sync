package com.scalesync.app.sync;

import com.scalesync.app.R;
import com.scalesync.app.bluetooth.ClassicServer;
import com.scalesync.app.bluetooth.ScaleScanner;
import com.scalesync.app.storage.Store;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothSocket;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.os.IBinder;

import java.io.IOException;

/**
 * Answers the scale. After a weigh-in a scale that is paired over classic Bluetooth calls the phone and looks
 * for our service at once, so it has to be there already: starting it when the call comes in is too late.
 */
public class ListenService extends Service implements ClassicServer.Listener {
    private final BroadcastReceiver bluetooth = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            int state = i.getIntExtra(BluetoothAdapter.EXTRA_STATE, 0);
            if (state == BluetoothAdapter.STATE_ON) listen();
            else if (state == BluetoothAdapter.STATE_TURNING_OFF) hangUp();
        }
    };
    private ClassicServer server; // main thread only

    /**
     * Listens all the time when you turned that on, with the notification Android wants for it. Otherwise only while
     * needed, without one. Safe to call again. When Android does not allow it now, opening the app starts it.
     */
    static void update(Context c, boolean needed) {
        Intent i = new Intent(c, ListenService.class);
        try {
            if (new Store(c).background()) c.startForegroundService(i);
            else if (needed) c.startService(i);
            else c.stopService(i);
        } catch (RuntimeException e) { new Store(c).log("listening: " + e.getClass().getSimpleName()); }
    }

    static void stop(Context c) { c.stopService(new Intent(c, ListenService.class)); }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public void onCreate() {
        super.onCreate();
        if (new Store(this).background() && !showNotification()) return;
        registerReceiver(bluetooth, new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED), Context.RECEIVER_EXPORTED);
        listen();
    }

    private boolean showNotification() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("listen", "Waiting for the scale", NotificationManager.IMPORTANCE_MIN));
        PendingIntent open = PendingIntent.getActivity(this, 2, getPackageManager().getLaunchIntentForPackage(getPackageName()), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, "listen").setSmallIcon(R.drawable.ic_launcher_fg)
                .setContentTitle("Ready for your scale").setContentIntent(open).setOngoing(true).build();
        try { startForeground(2, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE); }
        catch (RuntimeException e) { new Store(this).log("listening: " + e.getClass().getSimpleName()); stopSelf(); return false; }
        return true;
    }

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        if (server == null) listen();
        return new Store(this).background() ? START_STICKY : START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        try { unregisterReceiver(bluetooth); } catch (IllegalArgumentException ignored) { }
        hangUp();
        super.onDestroy();
    }

    private void listen() {
        BluetoothAdapter a = ScaleScanner.allowed(this) ? ScaleScanner.adapter(this) : null;
        if (server != null || a == null) return;
        try { server = new ClassicServer(a, this); }
        catch (IOException | RuntimeException e) { new Store(this).log("listening: " + e); return; }
        new Store(this).log("listening for the scale");
    }

    private void hangUp() {
        if (server != null) server.close();
        server = null;
    }

    @Override public void onCall(BluetoothSocket call, String service) {
        Store store = new Store(this);
        if (!call.getRemoteDevice().getAddress().equalsIgnoreCase(store.mac())) { try { call.close(); } catch (IOException ignored) { } return; }
        store.log("the scale called on " + service);
        Sync.called(this, call);
    }

    @Override public void onStopped(String service, Exception why) { new Store(this).log("stopped listening on " + service + ": " + why); }
}
