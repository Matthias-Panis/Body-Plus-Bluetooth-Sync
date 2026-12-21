package com.scalesync.app.storage;

import android.content.Context;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;

/** Everything needed to go on after a reinstall: your weigh-ins, your details and the scale's key. Not the log. */
public final class Backup {
    private Backup() { }

    /** Not on the main thread. */
    public static byte[] create(Context c, char[] password) throws IOException {
        try {
            JSONObject o = new JSONObject().put("app", "scale-sync").put("version", 1)
                    .put("settings", new Store(c).toBackup()).put("weighIns", new WeighInStore(c).toBackup());
            return Vault.lock(o.toString(), password);
        } catch (JSONException e) { throw new IOException("Could not make the backup.", e); }
    }

    /** Adds the weigh-ins that are missing here. Returns what happened, to show. Not on the main thread. */
    public static String restore(Context c, byte[] file, char[] password) throws IOException {
        String text = Vault.open(file, password);
        try {
            JSONObject o = new JSONObject(text);
            if (o.getInt("version") != 1) throw new IOException("This backup is from a newer version of the app.");
            JSONObject settings = o.getJSONObject("settings");
            Store store = new Store(c);
            int added = new WeighInStore(c).restore(o.getJSONArray("weighIns"));
            String said = "Backup restored: " + added + " weigh-in" + (added == 1 ? "" : "s") + " added.";
            // The scale here may have a newer key than the backup: the old one would lock us out.
            if (store.switched()) return said + " The scale's setup and your details on this phone were kept.";
            store.restore(settings);
            return said + " Your details and the scale's key are back. On a new phone you may have to set up the scale again.";
        } catch (JSONException e) { throw new IOException("This backup cannot be read.", e); }
    }
}
