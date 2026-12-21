package com.scalesync.app.protocol;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.List;

/**
 * One talk with the scale, from hello to goodbye. No Android code here, so it can be tested on a PC.
 *
 * TEST only reads. SWITCH gives the scale this app's own key and turns off its Wi-Fi. SYNC collects
 * weigh-ins after that. Weigh-ins are only deleted from the scale once Sink.save has kept them.
 */
public final class Conversation {
    public enum Mode { TEST, SWITCH, SYNC }

    public interface Link {
        void send(byte[] frame) throws IOException;
        /** The next frame, or null when nothing came within the time. Throws when disconnected. */
        Wpp.Frame receive(long millis) throws IOException;
        /** Forgets frames that came in late, before asking something new. */
        void clear();
    }

    public interface Sink {
        /** Must have written the weigh-ins to storage when it returns. */
        void save(List<WeighIn> list) throws IOException;
        void log(String line);
    }

    public static final class Result {
        public String name = "", mac = "";
        public long firmware;
        public int found;
        public boolean wifiOff, profileSent, keySet;
    }

    /** Something the user can act on; the message is shown as it is. */
    public static final class Problem extends IOException {
        public Problem(String message) { super(message); }
    }

    private final Link link;
    private final Sink sink;

    public Conversation(Link link, Sink sink) { this.link = link; this.sink = sink; }

    public Result run(Mode mode, String key, long accountId, Profile profile, long now, int zoneSeconds) throws IOException {
        Result r = new Result();
        boolean challenged = hello(r, key);
        if (mode == Mode.SWITCH && challenged) {
            sink.log("scale is not in setup mode, but it already knows our key");
        }
        // The key goes first: when the scale refuses it, the profiles already on the scale are still there.
        if (mode == Mode.SWITCH && !challenged) setKey(accountId, key);
        // Before any delete: a scale without users refuses to delete.
        if (mode != Mode.TEST) sendProfile(r, profile, now, zoneSeconds);

        // Also puts right the times of weigh-ins stored while the clock was wrong (after a battery change).
        ask("time", Wpp.frame(Wpp.TIME_SET, Wpp.tlv(Wpp.T_TIME,
                Wpp.join(Wpp.u32(now), Wpp.u32(zoneSeconds), Wpp.u32(0), Wpp.u32(zoneSeconds)))));

        r.keySet = mode != Mode.TEST;

        int[] state = state();
        if (state[0] > 0) {
            StoredReader.Batch got = new StoredReader(link, sink).readAll();
            r.found = got.list.size();
            if (!got.list.isEmpty()) sink.save(got.list);
            boolean all = got.complete && got.list.size() >= state[0];
            if (mode != Mode.TEST && all) ask("delete", Wpp.stored(Wpp.DELETE_ALL));
            else if (mode != Mode.TEST) sink.log("got " + got.list.size() + " of " + state[0] + (got.complete ? "" : ", cut short") + ", leaving them on the scale");
        }

        if (mode != Mode.TEST && state[1] != 0) {
            ask("wifi off", Wpp.frame(Wpp.WIFI_SETTINGS, Wpp.tlv(Wpp.T_WIFI_ENABLE, Wpp.u8(0))));
            state = state();
        }
        r.wifiOff = state[1] == 0;
        goodbye(mode == Mode.SWITCH);
        return r;
    }

    private void setKey(long accountId, String key) throws IOException {
        Wpp.Frame f = ask("key", Wpp.frame(Wpp.KEYS_SET,
                Wpp.tlv(Wpp.T_ACCOUNT_KEY, Wpp.join(Wpp.u32(accountId), Wpp.str(key))),
                Wpp.tlv(Wpp.T_ADV_KEY, Wpp.str(key))));
        if (f != null && f.cmd != Wpp.ERROR) return;
        goodbye(false);
        if (f == null) throw new Problem("The scale did not confirm this app's key. Its Wi-Fi is still on. Try Switch again.");
        throw new Problem("The scale did not accept this app's key. Its Wi-Fi is still on and its users are unchanged.");
    }

    /** Says who we are. True when the scale asked for the key first (it does outside setup mode). */
    private boolean hello(Result r, String key) throws IOException {
        Wpp.Frame f = ask("hello", Wpp.frame(Wpp.PROBE,
                Wpp.tlv(Wpp.T_APP, Wpp.join(Wpp.u8(1), Wpp.u8(1), Wpp.u32(7050201))),
                Wpp.tlv(Wpp.T_OS_VERSION, Wpp.u16(35))));
        if (f == null) throw new Problem("The scale connected but did not answer.");
        boolean challenged = false;
        byte[] ch = f.get(Wpp.T_CHALLENGE);
        if (ch != null) {
            challenged = true;
            if (key == null) throw new Problem("The scale is not in setup mode. Hold the button underneath until it shows Start app.");
            ByteBuffer b = ByteBuffer.wrap(ch);
            String mac = Wpp.readStr(b);
            byte[] theirs = Wpp.readSized(b), ours = new byte[16];
            new SecureRandom().nextBytes(ours);
            f = ask("answer", Wpp.frame(Wpp.CHALLENGE,
                    Wpp.tlv(Wpp.T_ANSWER, Wpp.sized(Wpp.answer(theirs, mac, key))),
                    Wpp.tlv(Wpp.T_CHALLENGE, Wpp.join(Wpp.str(mac), Wpp.sized(ours)))));
            if (f == null || f.get(Wpp.T_PROBE_REPLY) == null)
                throw new Problem("The scale does not know this app's key. Do step 3 again.");
            byte[] a = f.get(Wpp.T_ANSWER);
            if (a == null || !Arrays.equals(Wpp.readSized(ByteBuffer.wrap(a)), Wpp.answer(ours, mac, key)))
                throw new Problem("The scale could not prove it knows this app's key.");
        }
        byte[] p = f.get(Wpp.T_PROBE_REPLY);
        if (p == null) throw new Problem("The scale gave an answer this app does not know.");
        ByteBuffer b = ByteBuffer.wrap(p);
        b.getShort();
        b.getShort();
        r.name = Wpp.readStr(b);
        r.mac = Wpp.readStr(b);
        Wpp.readStr(b); // the scale's own secret, not needed
        b.getInt();
        Wpp.readStr(b);
        b.getInt();
        r.firmware = b.getInt() & 0xFFFFFFFFL;
        sink.log("scale: " + r.name + ", firmware " + r.firmware + (challenged ? "" : ", setup mode"));
        return challenged;
    }

    /** Failing here must not cost a weigh-in: the scale then keeps the users it has. */
    private void sendProfile(Result r, Profile p, long now, int zoneSeconds) throws IOException {
        Wpp.Frame f = ask("features", Wpp.frame(Wpp.FEATURE_MASK));
        byte[] m = f == null ? null : f.get(Wpp.T_FEATURE_MASK);
        long mask = m == null || m.length < 4 ? 0 : ByteBuffer.wrap(m).getInt() & 0xFFFFFFFFL;
        List<byte[]> frames = Wpp.sessionFrames(p.sessionJson(now, zoneSeconds, mask));
        for (int i = 0; i < frames.size() - 1; i++) link.send(frames.get(i));
        f = ask("profile", frames.get(frames.size() - 1));
        r.profileSent = f != null && f.cmd != Wpp.ERROR;
    }

    /** {weigh-ins on the scale, Wi-Fi set up}. */
    private int[] state() throws IOException {
        Wpp.Frame f = ask("state", Wpp.stored(Wpp.GET_STATE));
        byte[] s = f == null ? null : f.get(Wpp.T_STATUS);
        if (s == null || s.length < 7) throw new Problem("The scale did not say how many weigh-ins it holds.");
        ByteBuffer b = ByteBuffer.wrap(s);
        int count = b.getShort();
        b.getInt();
        int wifi = b.get();
        sink.log("weigh-ins on scale: " + count + ", Wi-Fi " + (wifi == 0 ? "off" : "on"));
        return new int[]{count, wifi};
    }

    /** Always ends with SYNC_OK: without it the scale ignores us the next time. */
    private void goodbye(boolean setup) {
        try {
            ask("sync ok", Wpp.frame(Wpp.SYNC_OK));
            if (setup) ask("setup ok", Wpp.frame(Wpp.SETUP_OK));
            ask("bye", Wpp.frame(Wpp.DISCONNECT));
        } catch (IOException e) { sink.log("scale hung up: " + e.getMessage()); }
    }

    private Wpp.Frame ask(String what, byte[] frame) throws IOException {
        link.clear();
        link.send(frame);
        long until = System.nanoTime() + 8000000000L;
        while (true) {
            long left = (until - System.nanoTime()) / 1000000;
            Wpp.Frame f = left <= 0 ? null : link.receive(left);
            if (f == null) { sink.log(what + ": no answer"); return null; }
            if (f.fromScale) continue;
            sink.log(FrameLog.line(what, f));
            return f;
        }
    }
}
