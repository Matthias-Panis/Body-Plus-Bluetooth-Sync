package com.scalesync.app.weighins;

import com.scalesync.app.protocol.Profile;
import com.scalesync.app.protocol.WeighIn;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Decides whose a weigh-in is and which ones go to Health Connect. No Android code, so it can be tested on a PC. */
public final class Rules {
    /** Weigh-ins no further apart than this are one session, of which the best counts. */
    static final int SESSION_SECONDS = 300;
    /** Without a name from the scale, a weight this close to your last could be you. */
    static final double COULD_BE_YOU_KG = 5;
    /** In one session, a nameless weigh-in this close to yours is you again. */
    static final double SAME_PERSON_KG = 1.5;

    private Rules() { }

    /**
     * Adds what the scale sent to all, oldest first. hold: read during setup, so nothing is added by itself.
     * Returns the entries that are new, or fuller than before.
     */
    public static List<Entry> merge(List<Entry> all, List<WeighIn> fromScale, Profile me, long now, boolean hold) {
        List<Entry> fresh = new ArrayList<>();
        double lastKg = me.weightKg;
        for (WeighIn w : fromScale) {
            Entry e = find(all, w.time);
            if (e != null) {
                // Read before, but cut short that time: keep the fuller one, and write it again.
                if (e.state == Entry.DELETED || e.state == Entry.REMOVED || w.values.size() <= e.values.size()) continue;
                e.values = w.values;
                if (e.state == Entry.DONE) e.state = Entry.PENDING;
                fresh.add(e);
                continue;
            }
            e = new Entry();
            e.time = w.time;
            e.values = w.values;
            boolean usable = !hold && e.kg() > 0 && w.time > now - 400L * 86400 && w.time < now + 600;
            e.who = usable ? who(w, me.id, lastKg) : Entry.OTHER;
            e.state = e.who == Entry.YOU ? Entry.PENDING : Entry.HELD;
            if (e.who == Entry.YOU) lastKg = e.kg();
            all.add(e);
            fresh.add(e);
        }
        sort(all);
        if (!hold) pickBest(all, fresh);
        return fresh;
    }

    /**
     * Adds what a backup has and all has not. What is here is newer, so it stays, unless it was still waiting for you.
     * Written ones are written again: Health Connect on this phone may not have them, and twice does no harm.
     * Returns how many came back.
     */
    public static int restore(List<Entry> all, List<Entry> backup) {
        int added = 0;
        for (Entry b : backup) {
            Entry here = find(all, b.time);
            if (here != null && (here.state != Entry.HELD || b.state == Entry.HELD)) continue;
            if (here != null) all.remove(here);
            if (b.state == Entry.DONE) b.state = Entry.PENDING;
            all.add(b);
            if (b.state != Entry.DELETED) added++;
        }
        sort(all);
        return added;
    }

    private static void sort(List<Entry> all) {
        Collections.sort(all, new Comparator<Entry>() {
            @Override public int compare(Entry a, Entry b) { return Long.compare(a.time, b.time); }
        });
    }

    private static int who(WeighIn w, long myId, double lastKg) {
        if (w.users.size() == 1) return w.users.get(0) == myId ? Entry.YOU : Entry.OTHER;
        return lastKg > 0 && Math.abs(w.get(WeighIn.WEIGHT) - lastKg) <= COULD_BE_YOU_KG ? Entry.UNSURE : Entry.OTHER;
    }

    /** You said this one is yours. */
    public static void add(List<Entry> all, Entry e) {
        e.who = Entry.YOU;
        e.chosen = true;
        e.state = Entry.PENDING;
        pickBest(all, Collections.singletonList(e));
    }

    /** Keeps the best weigh-in of each session that has a changed one. Sessions without changes stay as they are. */
    private static void pickBest(List<Entry> all, List<Entry> changed) {
        List<Entry> session = new ArrayList<>();
        for (Entry e : all) {
            boolean unsure = e.who == Entry.UNSURE && e.state != Entry.DELETED;
            boolean yours = e.who == Entry.YOU && (e.counts() || e.state == Entry.SKIPPED);
            if (!unsure && !yours) continue;
            if (!session.isEmpty() && e.time - session.get(session.size() - 1).time > SESSION_SECONDS) {
                settle(session, changed);
                session.clear();
            }
            session.add(e);
        }
        settle(session, changed);
    }

    private static void settle(List<Entry> session, List<Entry> changed) {
        if (Collections.disjoint(session, changed)) return;
        Entry best = null;
        for (Entry e : session) if (e.who == Entry.YOU && (best == null || better(e, best))) best = e;
        if (best == null) return;
        for (Entry e : session) {
            if (e.chosen || e == best) { if (e.state == Entry.SKIPPED) e.state = Entry.PENDING; }
            else if (e.who == Entry.YOU || Math.abs(e.kg() - best.kg()) <= SAME_PERSON_KG) e.state = Entry.SKIPPED;
        }
    }

    /** Yours by your own word first, then with body fat, then the latest. */
    public static boolean better(Entry a, Entry b) {
        if (a.chosen != b.chosen) return a.chosen;
        if (a.hasFat() != b.hasFat()) return a.hasFat();
        return a.time > b.time;
    }

    public static Entry find(List<Entry> all, long time) {
        for (Entry e : all) if (e.time == time) return e;
        return null;
    }
}
