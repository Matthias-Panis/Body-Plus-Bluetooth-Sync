package com.scalesync.app.weighins;

import com.scalesync.app.protocol.Profile;
import com.scalesync.app.protocol.WeighIn;

import java.util.*;

/** Checks whose a weigh-in is, and which one of a session counts. */
public class RulesTest {
    static final long NOW = 1797886800L, ME = 12345678;
    static int n;
    static void ok(boolean b, String what) { if (!b) throw new AssertionError(what); n++; System.out.println("ok   " + what); }
    static WeighIn w(int minute, double kg, double fat, long... users) {
        WeighIn w = new WeighIn(); w.time = NOW + minute * 60; w.values.put(1, kg); if (fat > 0) w.values.put(8, fat);
        for (long u : users) w.users.add(u); return w;
    }
    static List<Entry> read(List<Entry> all, WeighIn... list) { Profile p = new Profile(); p.id = ME; p.weightKg = 80; return Rules.merge(all, Arrays.asList(list), p, NOW + 3600, false); }
    static String states(List<Entry> all) { StringBuilder s = new StringBuilder(); for (Entry e : all) s.append("PDHSXR".charAt(e.state)); return s.toString(); }

    public static void main(String[] a) {
        List<Entry> all = new ArrayList<>();
        read(all, w(0, 82.5, 0, ME), w(2, 80, 14, ME), w(9, 80, 14, ME), w(13, 80.1, 0, ME), w(14, 80, 14, ME), w(18, 80, 0, ME));
        ok(states(all).equals("SPSSPS"), "six weigh-ins in two sessions: the best of each counts");

        all.clear(); read(all, w(0, 80, 0, ME)); all.get(0).state = Entry.DONE; all.get(0).inHealth = true;
        read(all, w(3, 80, 14, ME));
        ok(states(all).equals("SP") && all.get(0).inHealth, "a better one later replaces one already written");
        read(all, w(6, 80, 0, ME)); ok(states(all).equals("SPS"), "a worse one later does not");

        all.clear(); read(all, w(0, 80, 14, ME), w(30, 81, 0, ME)); ok(states(all).equals("PP"), "separate sessions both count");

        all.clear(); read(all, w(0, 81, 0)); ok(states(all).equals("H") && all.get(0).asksYou(), "nameless and near your weight: asks you");
        all.clear(); read(all, w(0, 60, 0)); ok(states(all).equals("H") && !all.get(0).asksYou(), "nameless and far off: waits without asking");
        all.clear(); read(all, w(0, 80, 14, 999)); ok(states(all).equals("H") && !all.get(0).asksYou(), "someone the scale knows: not yours");
        all.clear(); read(all, w(0, 80.5, 0), w(1, 80, 14, ME)); ok(states(all).equals("SP"), "nameless right next to yours: no question");
        all.clear(); read(all, w(0, 83, 0), w(1, 80, 14, ME)); ok(states(all).equals("HP"), "nameless next to yours but 3 kg off: still asks");

        all.clear(); read(all, w(0, 80.5, 0), w(1, 80.4, 14)); Rules.add(all, all.get(1));
        ok(states(all).equals("SP") && all.get(1).chosen, "saying yes to one settles the other of the session");
        read(all, w(3, 80, 14, ME)); ok(states(all).equals("SPS"), "what you added yourself stays");
        Rules.add(all, all.get(0)); ok(states(all).equals("PPS"), "you can still add a skipped one");

        all.clear(); read(all, w(0, 80, 14, ME)); all.get(0).state = Entry.DELETED;
        ok(read(all, w(0, 80, 14, ME)).isEmpty() && states(all).equals("X"), "a deleted one does not come back from the scale");
        read(all, w(1, 80, 0, ME)); ok(states(all).equals("XP"), "a deleted one does not push others out");

        all.clear(); read(all, w(0, 80, 0, ME)); all.get(0).state = Entry.REMOVED;
        ok(read(all, w(0, 80, 14, ME)).isEmpty() && states(all).equals("R"), "one removed in Health Connect is not written again");
        read(all, w(1, 80, 0, ME)); ok(states(all).equals("RP"), "a removed one does not push others out");
        Rules.add(all, all.get(0)); ok(states(all).equals("PS"), "you can put a removed one back");

        all.clear(); read(all, w(0, 80, 0, ME)); all.get(0).state = Entry.DONE; all.get(0).inHealth = true;
        ok(read(all, w(0, 80, 0, ME)).isEmpty() && states(all).equals("D"), "the same one again changes nothing");
        ok(read(all, w(0, 80, 14, ME)).size() == 1 && states(all).equals("P") && all.get(0).hasFat(), "a fuller read is written again");

        all.clear(); Profile p = new Profile(); p.id = ME; p.weightKg = 80;
        Rules.merge(all, Arrays.asList(w(0, 80, 14, ME)), p, NOW + 3600, true); ok(states(all).equals("H") && !all.get(0).asksYou(), "read during setup: nothing added by itself");
        all.clear(); read(all, w(0, 80, 14, ME), w(15, 80, 14, ME), w(30, 80, 14, ME)); all.get(0).state = Entry.DONE; all.get(1).state = Entry.DELETED; all.get(2).state = Entry.REMOVED;
        List<Entry> here = new ArrayList<>(); read(here, w(50, 80, 14, ME));
        ok(Rules.restore(here, all) == 2 && states(here).equals("PXRP") && here.get(0).time == NOW, "a backup brings back the missing ones, in order");
        List<Entry> old = new ArrayList<>(); read(old, w(50, 80, 14, ME)); here.get(3).state = Entry.DELETED;
        ok(Rules.restore(here, old) == 0 && states(here).equals("PXRX"), "a backup does not undo what was deleted here");
        here.clear(); read(here, w(0, 80, 14)); old.clear(); read(old, w(0, 80, 14, ME)); old.get(0).state = Entry.DONE;
        ok(Rules.restore(here, old) == 1 && states(here).equals("P"), "a backup answers what was still waiting here");
        System.out.println(n + " checks passed");
    }
}
