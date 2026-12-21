package com.scalesync.app.weighins;

import com.scalesync.app.protocol.WeighIn;

import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** A weigh-in as the app keeps it, and what should happen to it. */
public final class Entry {
    /**
     * PENDING: to be written to Health Connect. DONE: written. HELD: not clearly yours, waits for you.
     * SKIPPED: a better one was close by. DELETED: kept as a marker, so it does not come back from the scale.
     * REMOVED: was in Health Connect, but deleted there by you. Other apps cannot: Health Connect lets an app delete only its own records.
     */
    public static final int PENDING = 0, DONE = 1, HELD = 2, SKIPPED = 3, DELETED = 4, REMOVED = 5;
    /** Who stood on the scale. UNSURE: the scale did not say, but the weight could be yours. */
    public static final int YOU = 0, UNSURE = 1, OTHER = 2;

    public long time;
    public int state, who;
    /** It is in Health Connect now, whatever the state says it should be. */
    public boolean inHealth;
    /** You added it yourself, so the rules leave it alone. */
    public boolean chosen;
    public Map<Integer, Double> values = new TreeMap<>();

    public double get(int type) { Double v = values.get(type); return v == null ? 0 : v; }
    public double kg() { return get(WeighIn.WEIGHT); }
    public boolean hasFat() { return get(WeighIn.FAT) > 0 && get(WeighIn.FAT) < kg(); }
    public double fatPercent() { return hasFat() ? get(WeighIn.FAT) / kg() * 100 : 0; }

    /** It counts as one of your weigh-ins. */
    public boolean counts() { return state == PENDING || state == DONE; }
    public boolean asksYou() { return state == HELD && who == UNSURE; }

    /** Such as "70,0 kg · 20,0% fat". */
    public String summary() {
        String s = String.format(Locale.getDefault(), "%.1f kg", kg());
        return hasFat() ? s + String.format(Locale.getDefault(), "  ·  %.1f%% fat", fatPercent()) : s;
    }
}
