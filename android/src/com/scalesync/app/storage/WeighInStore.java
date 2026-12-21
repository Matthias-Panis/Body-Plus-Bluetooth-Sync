package com.scalesync.app.storage;

import com.scalesync.app.protocol.WeighIn;
import com.scalesync.app.weighins.Entry;
import com.scalesync.app.weighins.Rules;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** The weigh-ins on this phone, oldest first. Every change is on disk when the call returns. */
public final class WeighInStore {
    private static final Object LOCK = new Object();
    private static final int KEEP = 400;
    private final SharedPreferences p;
    private final Store store;

    public WeighInStore(Context c) {
        p = c.getApplicationContext().getSharedPreferences("scale", Context.MODE_PRIVATE);
        store = new Store(c);
    }

    public List<Entry> all() {
        synchronized (LOCK) {
            List<Entry> out = new ArrayList<>();
            try {
                JSONArray a = new JSONArray(p.getString("weighIns", "[]"));
                for (int i = 0; i < a.length(); i++) out.add(fromJson(a.getJSONObject(i)));
            } catch (JSONException e) { throw new IllegalStateException("weigh-ins not readable", e); } // rather than write over them
            return out;
        }
    }

    /** Keeps what the scale sent. Returns the entries that are new or fuller than before. */
    public List<Entry> save(List<WeighIn> fromScale, boolean hold) throws IOException {
        synchronized (LOCK) {
            List<Entry> all = all();
            List<Entry> fresh = Rules.merge(all, fromScale, store.profile(), System.currentTimeMillis() / 1000, hold);
            while (all.size() > KEEP) all.remove(0);
            if (!write(all)) throw new IOException("Could not save the weigh-in.");
            keepWeight(all);
            return fresh;
        }
    }

    /** You said this one is yours. */
    public void add(long time) {
        synchronized (LOCK) {
            List<Entry> all = all();
            Entry e = Rules.find(all, time);
            if (e == null || e.state == Entry.DELETED) return;
            Rules.add(all, e);
            write(all);
            keepWeight(all);
        }
    }

    /** You said this one is not yours: it stays in the list, but is not asked about again. */
    public void notYou(long time) {
        synchronized (LOCK) {
            List<Entry> all = all();
            Entry e = Rules.find(all, time);
            if (e == null || !e.asksYou()) return;
            e.who = Entry.OTHER;
            write(all);
        }
    }

    /** Gone from the list now; HealthWriter takes it out of Health Connect. */
    public void delete(long time) {
        synchronized (LOCK) {
            List<Entry> all = all();
            Entry e = Rules.find(all, time);
            if (e == null) return;
            if (e.state == Entry.REMOVED) e.inHealth = true; // its body fat and such may still be there
            e.state = Entry.DELETED;
            write(all);
        }
    }

    /** These are no longer in Health Connect, though we did not take them out. */
    public void removedElsewhere(List<Long> times) {
        synchronized (LOCK) {
            List<Entry> all = all();
            for (Entry e : all) if (e.state == Entry.DONE && times.contains(e.time)) { e.state = Entry.REMOVED; e.inHealth = false; }
            write(all);
        }
    }

    /** What Health Connect has now. */
    public void setInHealth(long time, boolean in) {
        synchronized (LOCK) {
            List<Entry> all = all();
            Entry e = Rules.find(all, time);
            if (e == null) return;
            e.inHealth = in;
            if (in && e.state == Entry.PENDING) e.state = Entry.DONE;
            write(all);
        }
    }

    /** Has HealthWriter write everything again, such as after you allowed more kinds. */
    public void writeAgain() {
        synchronized (LOCK) {
            List<Entry> all = all();
            for (Entry e : all) if (e.state == Entry.DONE) e.state = Entry.PENDING;
            write(all);
        }
    }

    JSONArray toBackup() throws JSONException {
        JSONArray a = new JSONArray();
        for (Entry e : all()) a.put(toJson(e));
        return a;
    }

    /** Returns how many were added. */
    int restore(JSONArray backup) throws JSONException, IOException {
        List<Entry> old = new ArrayList<>();
        for (int i = 0; i < backup.length(); i++) old.add(fromJson(backup.getJSONObject(i)));
        synchronized (LOCK) {
            List<Entry> all = all();
            int added = Rules.restore(all, old);
            while (all.size() > KEEP) all.remove(0);
            if (!write(all)) throw new IOException("Could not save the weigh-ins.");
            return added;
        }
    }

    private void keepWeight(List<Entry> all) {
        for (int i = all.size() - 1; i >= 0; i--) if (all.get(i).counts()) { store.setWeight(all.get(i).kg(), all.get(i).time); return; }
    }

    private boolean write(List<Entry> all) {
        JSONArray a = new JSONArray();
        try { for (Entry e : all) a.put(toJson(e)); } catch (JSONException x) { throw new IllegalStateException(x); }
        return p.edit().putString("weighIns", a.toString()).commit();
    }

    private static JSONObject toJson(Entry e) throws JSONException {
        JSONObject v = new JSONObject();
        for (Map.Entry<Integer, Double> x : e.values.entrySet()) v.put(String.valueOf(x.getKey()), x.getValue());
        return new JSONObject().put("time", e.time).put("state", e.state).put("who", e.who).put("inHealth", e.inHealth).put("chosen", e.chosen).put("v", v);
    }

    /** Weigh-ins from the first test builds have only time, state and v. */
    private static Entry fromJson(JSONObject o) throws JSONException {
        Entry e = new Entry();
        e.time = o.getLong("time");
        e.state = o.getInt("state");
        e.who = o.optInt("who", e.state == Entry.HELD ? Entry.OTHER : Entry.YOU);
        e.inHealth = o.optBoolean("inHealth", e.state == Entry.DONE);
        e.chosen = o.optBoolean("chosen");
        JSONObject v = o.getJSONObject("v");
        for (Iterator<String> i = v.keys(); i.hasNext(); ) { String k = i.next(); e.values.put(Integer.parseInt(k), v.getDouble(k)); }
        return e;
    }
}
