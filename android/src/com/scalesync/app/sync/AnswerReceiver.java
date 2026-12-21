package com.scalesync.app.sync;

import com.scalesync.app.health.HealthWriter;
import com.scalesync.app.storage.WeighInStore;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Your answer to "Is this you?" in the notification. After No the weigh-in stays in the list, not added. */
public class AnswerReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(final Context c, Intent i) {
        final long time = i.getLongExtra("time", 0);
        final boolean yes = i.getBooleanExtra("yes", false);
        final PendingResult result = goAsync();
        Notifier.dropQuestion(c);
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    if (yes) { new WeighInStore(c).add(time); String err = HealthWriter.update(c); if (err != null) Notifier.problem(c, err); }
                    else new WeighInStore(c).notYou(time);
                    Sync.changed();
                } finally { result.finish(); }
            }
        }).start();
    }
}
