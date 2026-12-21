package com.scalesync.app.protocol;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.*;

/** A pretend Body+ that follows the documented protocol. The flags make it misbehave. */
class FakeScale implements Conversation.Link {
    String key = "WITHINGSWITHINGSWITHINGSWITHINGS", mac = "00:24:e4:00:00:01";
    boolean setup, wifi = true, wrongProof, rejectKeys, loseOne, loseValues, loseFat, loseEnd, proved, syncOk, setupOk;
    long clock = 100;
    String session = ""; boolean sessionDone;
    List<WeighIn> stored = new ArrayList<>();
    Wpp.Assembler in = new Wpp.Assembler(), out = new Wpp.Assembler();
    Deque<Wpp.Frame> q = new ArrayDeque<>();
    byte[] mine = new byte[16];
    List<Integer> cmds = new ArrayList<>();

    void reply(byte[] frame) { // in 20-byte packets, as over Bluetooth
        for (int i = 0; i < frame.length; i += 20) q.addAll(out.add(Arrays.copyOfRange(frame, i, Math.min(frame.length, i + 20))));
    }
    byte[] probe() {
        return Wpp.tlv(Wpp.T_PROBE_REPLY, Wpp.join(Wpp.u16(1), Wpp.u16(5), Wpp.str("Body+ 01"), Wpp.str(mac), Wpp.str("0123456789abcdef"),
                Wpp.u32(1), Wpp.str("0a"), Wpp.u32(6), Wpp.u32(1651), Wpp.u32(1)));
    }
    public void clear() { q.clear(); }
    public Wpp.Frame receive(long ms) { return q.poll(); }
    public void send(byte[] raw) throws IOException { for (Wpp.Frame f : in.add(raw)) handle(f); }
    void handle(Wpp.Frame f) {
        cmds.add(f.cmd);
        boolean open = setup || proved;
        if (!open && f.cmd != Wpp.PROBE && f.cmd != Wpp.CHALLENGE) throw new AssertionError("command before proof: " + f.cmd);
        switch (f.cmd) {
            case Wpp.PROBE:
                if (setup) reply(Wpp.frame(Wpp.PROBE, probe(), Wpp.tlv(300, Wpp.u8(0))));
                else reply(Wpp.frame(Wpp.CHALLENGE, Wpp.tlv(Wpp.T_CHALLENGE, Wpp.join(Wpp.str(mac), Wpp.sized(mine)))));
                break;
            case Wpp.CHALLENGE: {
                byte[] a = Wpp.readSized(ByteBuffer.wrap(f.get(Wpp.T_ANSWER)));
                if (!Arrays.equals(a, Wpp.answer(mine, mac, key))) { reply(Wpp.frame(Wpp.ERROR, Wpp.tlv(Wpp.T_ERROR, new byte[6]))); break; }
                proved = true;
                ByteBuffer b = ByteBuffer.wrap(f.get(Wpp.T_CHALLENGE)); Wpp.readStr(b);
                byte[] theirs = Wpp.readSized(b);
                reply(Wpp.frame(Wpp.PROBE, Wpp.tlv(Wpp.T_ANSWER, Wpp.sized(Wpp.answer(theirs, mac, wrongProof ? "x" : key))), probe()));
                break; }
            case Wpp.FEATURE_MASK: reply(Wpp.frame(f.cmd, Wpp.tlv(Wpp.T_FEATURE_MASK, Wpp.u32(3)))); break;
            case Wpp.SCALE_SESSION:
                for (Wpp.Tlv t : f.tlvs) { if (t.type == Wpp.T_NULL) sessionDone = true; else session += Wpp.readStr(ByteBuffer.wrap(t.value)); }
                if (sessionDone) reply(Wpp.frame(f.cmd));
                break;
            case Wpp.TIME_SET: {
                long t = ByteBuffer.wrap(f.get(Wpp.T_TIME)).getInt() & 0xFFFFFFFFL;
                for (WeighIn w : stored) if (w.time < 1000000000L) w.time += t - clock;
                clock = t; reply(Wpp.frame(f.cmd, Wpp.tlv(1282, Wpp.u32(0)))); break; }
            case Wpp.KEYS_SET: {
                if (rejectKeys) { reply(Wpp.frame(Wpp.ERROR, Wpp.tlv(Wpp.T_ERROR, new byte[6]))); break; }
                ByteBuffer b = ByteBuffer.wrap(f.get(Wpp.T_ACCOUNT_KEY)); b.getInt(); key = Wpp.readStr(b); reply(Wpp.frame(f.cmd)); break; }
            case Wpp.STORED: {
                int a = f.get(Wpp.T_ACTION)[0];
                if (a == 0) reply(Wpp.frame(f.cmd, Wpp.tlv(Wpp.T_STATUS, Wpp.join(Wpp.u16(stored.size()), Wpp.u32(0), Wpp.u8(wifi ? 1 : 0)))));
                else if (a == 2) { stored.clear(); reply(Wpp.frame(f.cmd)); }
                else {
                    List<byte[]> t = new ArrayList<>();
                    for (int i = 0; i < stored.size() - (loseOne ? 1 : 0); i++) {
                        WeighIn w = stored.get(i);
                        long id = w.users.isEmpty() ? 0 : w.users.get(0);
                        t.add(Wpp.tlv(Wpp.T_META, Wpp.join(Wpp.u32(7), Wpp.u8(w.users.size()), Wpp.u8(3), Wpp.u32(id), Wpp.u32(0), Wpp.u32(0), Wpp.u8(0), Wpp.u32(w.time))));
                        t.add(Wpp.tlv(Wpp.T_META_EXT, Wpp.u8(3)));
                        for (Map.Entry<Integer, Double> e : w.values.entrySet()) if (!loseValues && !(loseFat && e.getKey() != 1))
                            t.add(Wpp.tlv(Wpp.T_DATA, Wpp.join(Wpp.u32(Math.round(e.getValue() * 1000)), Wpp.u16(e.getKey()), Wpp.u16(-3))));
                    }
                    reply(Wpp.frame(f.cmd | 0x4000)); // something of its own in between: must be skipped
                    reply(Wpp.frame(f.cmd, Wpp.join(t.toArray(new byte[0][]))));
                    if (!loseEnd) reply(Wpp.frame(f.cmd, Wpp.tlv(Wpp.T_NULL, new byte[0])));
                }
                break; }
            case Wpp.WIFI_SETTINGS: wifi = f.get(Wpp.T_WIFI_ENABLE)[0] != 0; reply(Wpp.frame(f.cmd)); break;
            case Wpp.SYNC_OK: syncOk = true; reply(Wpp.frame(f.cmd)); break;
            case Wpp.SETUP_OK: setupOk = true; reply(Wpp.frame(f.cmd)); break;
            case Wpp.DISCONNECT: reply(Wpp.frame(f.cmd)); break;
            default: throw new AssertionError("unknown command " + f.cmd);
        }
    }
    void weigh(long time, long user) {
        WeighIn w = new WeighIn(); w.time = time; if (user != 0) w.users.add(user);
        w.values.put(1, 80.123); w.values.put(8, 16.0); w.values.put(76, 60.5); w.values.put(77, 45.0); w.values.put(88, 3.1);
        stored.add(w);
    }
}
