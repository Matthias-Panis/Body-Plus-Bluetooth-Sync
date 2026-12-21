package com.scalesync.app.sync;

import com.scalesync.app.health.HealthCheck;
import com.scalesync.app.health.HealthWriter;
import com.scalesync.app.storage.Store;
import com.scalesync.app.storage.WeighInStore;

import android.content.Context;

/** Changes you make to the list, and bringing Health Connect up to date with them. */
public final class Edits {
    private Edits() { }

    public static void add(Context c, long time) { new WeighInStore(c).add(time); after(c); }
    public static void delete(Context c, long time) { new WeighInStore(c).delete(time); after(c); }

    public static void writeAgain(Context c) { new WeighInStore(c).writeAgain(); after(c); }

    private static void after(Context c) { Notifier.answered(c); Sync.changed(); updateHealth(c); }

    /** Also for weigh-ins that could not be written before, and to see which were removed from Health Connect elsewhere. */
    public static void updateHealth(Context context) {
        final Context c = context.getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                String err = HealthWriter.update(c);
                HealthCheck.run(c);
                if (err != null && new Store(c).switched()) new Store(c).setStatus(err, true);
                Sync.changed();
            }
        }).start();
    }
}
