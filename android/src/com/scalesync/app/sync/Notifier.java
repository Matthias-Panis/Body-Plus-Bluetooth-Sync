package com.scalesync.app.sync;

import com.scalesync.app.R;
import com.scalesync.app.storage.WeighInStore;
import com.scalesync.app.weighins.Entry;
import com.scalesync.app.weighins.Rules;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import java.util.List;

/** Tells you what a sync brought. Each kind can be turned off in Android's settings for the app. */
final class Notifier {
    private static final int RESULT = 10, PROBLEM = 11, ASK = 12;
    /** Plays a sound, or vibrates. The first one, "result", was silent, and Android does not let an app make a channel louder. */
    private static final String ARRIVED = "arrived";

    private Notifier() { }

    /** healthProblem: null, or why Health Connect is not up to date. */
    static void synced(Context c, List<Entry> fresh, String healthProblem) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.cancel(PROBLEM);
        nm.deleteNotificationChannel("result");
        Entry yours = null, unsure = null;
        for (Entry e : fresh) {
            if (e.counts() && (yours == null || e.time > yours.time)) yours = e;
            if (e.asksYou() && (unsure == null || Rules.better(e, unsure))) unsure = e;
        }
        if (yours != null) show(c, RESULT, ARRIVED, "New weigh-ins", NotificationManager.IMPORTANCE_DEFAULT,
                builder(c, ARRIVED, yours.summary(), healthProblem == null ? "In Health Connect" : healthProblem));
        else if (healthProblem != null) problem(c, healthProblem);
        if (unsure != null) ask(c, unsure);
    }

    static void problem(Context c, String what) {
        show(c, PROBLEM, "problem", "Problems", NotificationManager.IMPORTANCE_DEFAULT, builder(c, "problem", "Body+ Bluetooth Sync needs a look", what));
    }

    private static void ask(Context c, Entry e) {
        Notification.Builder b = builder(c, "ask", "Is this you? " + e.summary(), "The scale did not recognise who stood on it.");
        b.addAction(new Notification.Action.Builder(null, "Yes, add it", answer(c, e.time, true)).build());
        b.addAction(new Notification.Action.Builder(null, "No", answer(c, e.time, false)).build());
        show(c, ASK, "ask", "Is this you?", NotificationManager.IMPORTANCE_DEFAULT, b);
    }

    /** Takes the question away once it is answered, here or in the app. */
    static void answered(Context c) {
        for (Entry e : new WeighInStore(c).all()) if (e.asksYou()) return;
        c.getSystemService(NotificationManager.class).cancel(ASK);
    }
    static void dropQuestion(Context c) { c.getSystemService(NotificationManager.class).cancel(ASK); }

    private static PendingIntent answer(Context c, long time, boolean yes) {
        Intent i = new Intent(c, AnswerReceiver.class).putExtra("time", time).putExtra("yes", yes);
        return PendingIntent.getBroadcast(c, yes ? 3 : 4, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static Notification.Builder builder(Context c, String channel, String title, String text) {
        PendingIntent open = PendingIntent.getActivity(c, 2, c.getPackageManager().getLaunchIntentForPackage(c.getPackageName()), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(c, channel).setSmallIcon(R.drawable.ic_launcher_fg).setContentTitle(title).setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text)).setContentIntent(open).setAutoCancel(true)
                .setVisibility(Notification.VISIBILITY_PRIVATE); // your weight stays off a locked screen that hides private things
    }

    private static void show(Context c, int id, String channel, String name, int importance, Notification.Builder b) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel(channel, name, importance);
        ch.enableVibration(true); // for a phone on vibrate
        nm.createNotificationChannel(ch);
        nm.notify(id, b.build());
    }
}
