package com.scalesync.app.storage;

import com.scalesync.app.protocol.Profile;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;

/** Everything the app keeps, in its private storage: settings and a log. WeighInStore has the weigh-ins. */
public final class Store {
    private static final Object LOCK = new Object();
    private static final int LOG_CHARS = 40000;
    private final SharedPreferences p;

    public Store(Context c) { p = c.getApplicationContext().getSharedPreferences("scale", Context.MODE_PRIVATE); }

    public String mac() { return p.getString("mac", null); }
    public void setMac(String m) { p.edit().putString("mac", m).apply(); }
    public boolean switched() { return p.getBoolean("switched", false); }
    public void setSwitched(boolean b) { p.edit().putBoolean("switched", b).apply(); }
    public boolean tested() { return p.getBoolean("tested", false); }
    public void setTested() { p.edit().putBoolean("tested", true).apply(); }
    /** Listen for the scale while the app is closed too. Off until you turn it on: it needs a lasting notification. */
    public boolean background() { return p.getBoolean("background", false); }
    public void setBackground(boolean b) { p.edit().putBoolean("background", b).commit(); }
    /** The color you picked for the app, from 1. 0: none yet, the theme's own. */
    public int color() { return p.getInt("color", 0); }
    public void setColor(int n) { p.edit().putInt("color", n).apply(); }
    public String status() { return p.getString("status", ""); }
    public boolean statusBad() { return p.getBoolean("statusBad", false); }
    public void setStatus(String s, boolean bad) { p.edit().putString("status", s).putBoolean("statusBad", bad).apply(); }

    /** This app's own key for the scale, made here once. Written to disk before the scale gets it. */
    public String key() throws IOException {
        synchronized (LOCK) {
            String k = p.getString("key", null);
            if (k != null) return k;
            String abc = "abcdefghijklmnopqrstuvwxyz0123456789";
            SecureRandom r = new SecureRandom();
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < 32; i++) s.append(abc.charAt(r.nextInt(abc.length())));
            if (!p.edit().putString("key", s.toString()).commit()) throw new IOException("Could not save the key.");
            return s.toString();
        }
    }

    // ---------------------------------------------------------------- profile

    public boolean hasProfile() { return p.contains("height"); }

    public void setProfile(String initials, double heightCm, int birthYear, int sex, double weightKg) {
        SharedPreferences.Editor e = p.edit().putString("initials", initials).putFloat("height", (float) heightCm)
                .putInt("birthYear", birthYear).putInt("sex", sex).putFloat("weight", (float) weightKg)
                .putLong("weightAt", System.currentTimeMillis() / 1000);
        if (!p.contains("userId")) e.putLong("userId", 10000000 + new SecureRandom().nextInt(80000000));
        e.commit();
    }
    public int birthYear() { return p.getInt("birthYear", 0); }

    public Profile profile() {
        Profile f = new Profile();
        f.id = p.getLong("userId", 0);
        f.initials = p.getString("initials", "ME");
        f.heightCm = p.getFloat("height", 0);
        f.ageYears = Integer.parseInt(new SimpleDateFormat("yyyy", Locale.ROOT).format(new Date())) - birthYear();
        f.sex = p.getInt("sex", 0);
        f.weightKg = p.getFloat("weight", 0);
        f.weightAt = p.getLong("weightAt", 0);
        return f;
    }

    /** A newer weigh-in of yours: the scale uses your weight to tell people apart. */
    void setWeight(double kg, long time) {
        if (time > p.getLong("weightAt", 0)) p.edit().putFloat("weight", (float) kg).putLong("weightAt", time).commit();
    }

    // ---------------------------------------------------------------- backup

    private static final String[] TEXTS = {"mac", "key", "initials"}, FLAGS = {"switched", "tested", "background"},
            WHOLE = {"birthYear", "sex", "color"}, LONGS = {"userId", "weightAt"}, DECIMALS = {"height", "weight"};

    JSONObject toBackup() throws JSONException {
        JSONObject o = new JSONObject();
        for (String k : p.getAll().keySet())
            if (in(TEXTS, k) || in(FLAGS, k) || in(WHOLE, k) || in(LONGS, k)) o.put(k, p.getAll().get(k));
            else if (in(DECIMALS, k)) o.put(k, (double) p.getFloat(k, 0));
        return o;
    }

    void restore(JSONObject o) throws JSONException, IOException {
        SharedPreferences.Editor e = p.edit();
        for (String k : TEXTS) if (o.has(k)) e.putString(k, o.getString(k));
        for (String k : FLAGS) if (o.has(k)) e.putBoolean(k, o.getBoolean(k));
        for (String k : WHOLE) if (o.has(k)) e.putInt(k, o.getInt(k));
        for (String k : LONGS) if (o.has(k)) e.putLong(k, o.getLong(k));
        for (String k : DECIMALS) if (o.has(k)) e.putFloat(k, (float) o.getDouble(k));
        if (!e.commit()) throw new IOException("Could not save the settings.");
    }

    private static boolean in(String[] all, String k) { return Arrays.asList(all).contains(k); }

    // ---------------------------------------------------------------- log

    public void log(String line) {
        synchronized (LOCK) {
            String s = p.getString("log", "") + new SimpleDateFormat("dd/MM HH:mm:ss ", Locale.ROOT).format(new Date()) + line + "\n";
            if (s.length() > LOG_CHARS) s = s.substring(s.length() - LOG_CHARS);
            p.edit().putString("log", s).apply();
        }
    }
    public String logText() { return p.getString("log", ""); }
}
