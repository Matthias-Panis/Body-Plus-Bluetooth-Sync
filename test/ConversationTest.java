package com.scalesync.app.protocol;

import java.io.IOException;
import java.util.*;

/** Runs the real conversation code against a pretend Body+ that follows the documented protocol. */
public class ConversationTest {
    static class Sink implements Conversation.Sink {
        List<WeighIn> saved = new ArrayList<>(); StringBuilder log = new StringBuilder(); boolean fail;
        public void save(List<WeighIn> l) throws IOException { if (fail) throw new IOException("disk full"); saved.addAll(l); }
        public void log(String s) { log.append(s).append('\n'); }
    }
    static final long NOW = 1797886800L;
    static final String KEY = "abcdefghijklmnopqrstuvwxyz012345";
    static Profile me() { Profile p = new Profile(); p.id = 12345678; p.initials = "abc"; p.heightCm = 170; p.ageYears = 40.5; p.weightKg = 80; p.weightAt = NOW; return p; }
    static Conversation.Result go(FakeScale s, Sink k, Conversation.Mode m, String key) throws IOException { return new Conversation(s, k).run(m, key, 5, me(), NOW, 3600); }
    static int n;
    static void ok(boolean b, String what) { if (!b) throw new AssertionError(what); n++; System.out.println("ok   " + what); }
    static String problem(FakeScale s, Sink k, Conversation.Mode m, String key) { try { go(s, k, m, key); } catch (IOException e) { return e.getMessage(); } return null; }

    public static void main(String[] a) throws Exception {
        // Expected bytes made with openwithings' own Python code (see run-tests.sh).
        if (a.length == 3) {
        ok(Wpp.hex(Wpp.stored(1)).equals(a[0]), "read-all message matches openwithings");
        ok(Wpp.hex(Wpp.answer("0123456789abcdef".getBytes(), "00:24:e4:00:00:01", KEY)).equals(a[1]), "key proof matches openwithings");
        StringBuilder sf = new StringBuilder(); for (byte[] f : Wpp.sessionFrames(me().sessionJson(NOW, 3600, 3))) sf.append(Wpp.hex(f)).append(',');
        ok(sf.toString().equals(a[2]), "profile messages match openwithings");
        } else System.out.println("skip comparison with openwithings (set OPENWITHINGS)");

        FakeScale s = new FakeScale(); s.setup = true; s.weigh(NOW - 60, 0); Sink k = new Sink();
        String before = s.key; Conversation.Result r = go(s, k, Conversation.Mode.TEST, null);
        ok(r.firmware == 1651 && r.found == 1 && k.saved.size() == 1, "test reads the scale");
        ok(s.wifi && s.key.equals(before) && s.stored.size() == 1 && s.session.isEmpty() && !s.setupOk && s.syncOk, "test changes nothing on the scale");
        ok(!s.cmds.contains(Wpp.KEYS_SET) && !s.cmds.contains(Wpp.WIFI_SETTINGS), "test never sends key or Wi-Fi commands");

        s = new FakeScale(); s.setup = true; s.weigh(40, 0); k = new Sink();
        r = go(s, k, Conversation.Mode.SWITCH, KEY);
        ok(s.key.equals(KEY) && !s.wifi && r.wifiOff && r.profileSent && s.setupOk && s.syncOk, "switch sets key, profile and turns Wi-Fi off");
        ok(k.saved.get(0).time == NOW - 60 && s.stored.isEmpty(), "weigh-in from before the clock was set gets the right time");
        ok(s.session.contains("\"sn\":\"ABC\"") && s.session.endsWith("}\\0"), "scale gets the whole profile");
        ok(!k.log.toString().contains(KEY) && !k.log.toString().contains(Wpp.hex(KEY.getBytes())) && !k.log.toString().contains("0123456789abcdef"), "log holds no secrets");

        s.setup = false; s.weigh(NOW + 100, 12345678); k = new Sink();
        go(s, k, Conversation.Mode.SYNC, KEY);
        WeighIn w = k.saved.get(0);
        ok(s.proved && w.users.contains(12345678L) && Math.abs(w.get(1) - 80.123) < 1e-9 && w.get(8) == 16 && w.get(77) == 45, "later weigh-in syncs with body composition");

        s = new FakeScale(); s.key = KEY; s.weigh(NOW, 0); k = new Sink(); k.fail = true;
        ok("disk full".equals(problem(s, k, Conversation.Mode.SYNC, KEY)) && s.stored.size() == 1, "failed save leaves the weigh-in on the scale");
        s = new FakeScale(); s.key = KEY; s.loseOne = true; s.weigh(NOW, 0); s.weigh(NOW + 9, 0); k = new Sink();
        go(s, k, Conversation.Mode.SYNC, KEY); ok(s.stored.size() == 2, "incomplete read deletes nothing");
        s = new FakeScale(); s.key = KEY; s.loseValues = true; s.loseEnd = true; s.weigh(NOW, 0); k = new Sink();
        go(s, k, Conversation.Mode.SYNC, KEY); ok(s.stored.size() == 1 && k.saved.isEmpty(), "weigh-in without values is neither saved nor deleted");
        s = new FakeScale(); s.key = KEY; s.loseFat = true; s.loseEnd = true; s.weigh(NOW, 0); k = new Sink();
        go(s, k, Conversation.Mode.SYNC, KEY); ok(s.stored.size() == 1 && k.saved.size() == 1, "list cut short is saved but not deleted");
        s.loseFat = false; s.loseEnd = false; s.proved = false;
        go(s, k, Conversation.Mode.SYNC, KEY); ok(s.stored.isEmpty() && k.saved.get(1).get(8) == 16, "next full read brings the rest, then deletes");
        s = new FakeScale(); s.setup = true; s.rejectKeys = true;
        ok(problem(s, new Sink(), Conversation.Mode.SWITCH, KEY).contains("did not accept") && s.wifi && s.syncOk, "refused key leaves Wi-Fi on");
        ok(s.session.isEmpty(), "refused key leaves the scale's users alone");
        ok(problem(new FakeScale(), new Sink(), Conversation.Mode.TEST, null).contains("setup mode"), "asks for the button when not in setup mode");
        ok(problem(new FakeScale(), new Sink(), Conversation.Mode.SYNC, KEY).contains("does not know"), "wrong key is reported");
        s = new FakeScale(); s.key = KEY; s.wrongProof = true;
        ok(problem(s, new Sink(), Conversation.Mode.SYNC, KEY).contains("prove"), "an impostor scale is refused");

        byte[] one = SerialFraming.wrap(Wpp.stored(0)), two = SerialFraming.wrap(Wpp.stored(1));
        byte[] stream = Wpp.join(SerialFraming.RESET, one, two); SerialFraming sf2 = new SerialFraming(); List<Wpp.Frame> got = new ArrayList<>();
        for (byte x : stream) got.addAll(sf2.add(new byte[]{x}));
        ok(sf2.sawReset() && got.size() == 2 && got.get(1).get(Wpp.T_ACTION)[0] == 1, "classic Bluetooth: messages survive being cut anywhere");
        SerialFraming sf3 = new SerialFraming(); byte[] f = Wpp.stored(1);
        got = sf3.add(Wpp.join(SerialFraming.wrap(Arrays.copyOf(f, 4)), SerialFraming.wrap(Arrays.copyOfRange(f, 4, f.length))));
        ok(got.size() == 1 && got.get(0).cmd == Wpp.STORED, "classic Bluetooth: one message over two packets");
        sf3 = new SerialFraming(); got = sf3.add(Wpp.join(SerialFraming.wrap(Arrays.copyOf(f, 4)), SerialFraming.RESET, SerialFraming.wrap(f)));
        ok(got.size() == 1, "classic Bluetooth: a reset drops half a message");
        System.out.println(n + " checks passed");
    }
}
