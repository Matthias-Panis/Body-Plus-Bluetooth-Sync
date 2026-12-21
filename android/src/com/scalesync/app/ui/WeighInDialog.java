package com.scalesync.app.ui;

import com.scalesync.app.weighins.Entry;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;

/** What you can do with one weigh-in: add it, or delete it. */
final class WeighInDialog {
    interface Actions {
        void add();
        void delete();
    }

    private WeighInDialog() { }

    static void show(Activity activity, Entry e, final Actions actions) {
        AlertDialog.Builder b = new AlertDialog.Builder(activity).setTitle(e.summary()).setMessage(Ui.when(e.time) + "\n\n" + about(e))
                .setNegativeButton("Cancel", null)
                .setNeutralButton("Delete", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) { actions.delete(); }
                });
        if (!e.counts()) b.setPositiveButton(e.asksYou() ? "Yes, add it" : "Add", new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int which) { actions.add(); }
        });
        b.show();
    }

    private static String about(Entry e) {
        String delete = " This cannot be undone.";
        if (e.counts()) return "Delete removes it here and from Health Connect." + delete;
        if (e.state == Entry.SKIPPED) return "You weighed in more than once within a few minutes, so only the best one was added.\n\nDelete removes it from this list." + delete;
        if (e.state == Entry.REMOVED) return "It was deleted in Health Connect. Add puts it back.\n\nDelete removes it from this list, and anything left of it in Health Connect." + delete;
        if (e.asksYou()) return "The scale did not recognise who stood on it, but the weight is close to yours. Is this you?\n\nDelete removes it from this list." + delete;
        return "It was read during setup, or it does not look like yours. If the Withings app already put it in Health Connect, adding it makes a double.\n\nDelete removes it from this list." + delete;
    }
}
