package com.scalesync.app.sync;

import com.scalesync.app.R;
import com.scalesync.app.storage.Store;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.IBinder;

/** Shows a notification for the seconds a sync takes, so Android does not stop it halfway. */
public class SyncService extends Service {
    private static SyncService current; // main thread only

    /**
     * Ends the notification. When a sync was over before Android even made the service, onStartCommand
     * ends it: stopping it any earlier, before startForeground, would crash the app.
     */
    public static void finish() { if (current != null) current.stopSelf(); }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public void onCreate() {
        super.onCreate();
        current = this;
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("sync", "Syncing", NotificationManager.IMPORTANCE_LOW));
        Notification n = new Notification.Builder(this, "sync").setSmallIcon(R.drawable.ic_launcher_fg)
                .setContentTitle("Syncing with your scale").build();
        try { startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE); }
        catch (RuntimeException e) { new Store(this).log("foreground: " + e.getClass().getSimpleName()); stopSelf(); }
    }

    @Override
    public void onDestroy() {
        current = null;
        super.onDestroy();
    }

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        if (!Sync.isRunning()) stopSelf();
        return START_NOT_STICKY;
    }
}
