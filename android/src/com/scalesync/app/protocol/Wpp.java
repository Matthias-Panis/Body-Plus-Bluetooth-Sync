package com.scalesync.app.protocol;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/**
 * WPP, the message format Withings scales speak. No Android code here, so it can be tested on a PC.
 * Protocol facts from github.com/totruok/openwithings (MIT), observed on a Body+ with firmware 1651.
 *
 * Frame: 0x01, command u16, length u16, then TLVs (type u16, length u16, value). Big-endian.
 */
public final class Wpp {
    public static final int ERROR = 256, PROBE = 257, WIFI_SETTINGS = 265, SCALE_SESSION = 269, STORED = 271, DISCONNECT = 272,
            SETUP_OK = 275, SYNC_OK = 277, CHALLENGE = 296, FEATURE_MASK = 305, KEYS_SET = 308, TIME_SET = 1281;
    public static final int T_NULL = 256, T_PROBE_REPLY = 257, T_WIFI_ENABLE = 270, T_ERROR = 272, T_SESSION = 274, T_ACTION = 276,
            T_STATUS = 277, T_META = 278, T_DATA = 279, T_CHALLENGE = 290, T_ANSWER = 291, T_APP = 298, T_META_EXT = 299,
            T_FEATURE_MASK = 307, T_ACCOUNT_KEY = 309, T_ADV_KEY = 310, T_TIME = 1281, T_OS_VERSION = 2344;
    public static final int GET_STATE = 0, GET_ALL = 1, DELETE_ALL = 2;

    private Wpp() { }

    public static final class Tlv {
        public final int type;
        public final byte[] value;
        public Tlv(int type, byte[] value) { this.type = type; this.value = value; }
    }

    public static final class Frame {
        public final int cmd;
        /** Sent by the scale on its own, not as an answer. */
        public final boolean fromScale;
        public final List<Tlv> tlvs;
        public Frame(int raw, List<Tlv> tlvs) { this.cmd = raw & 0x3FFF; this.fromScale = (raw & 0x4000) != 0; this.tlvs = tlvs; }
        public byte[] get(int type) {
            for (Tlv t : tlvs) if (t.type == type) return t.value;
            return null;
        }
    }

    // ---------------------------------------------------------------- writing

    public static byte[] join(byte[]... parts) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        for (byte[] p : parts) o.write(p, 0, p.length);
        return o.toByteArray();
    }

    public static byte[] tlv(int type, byte[] value) {
        return ByteBuffer.allocate(4 + value.length).putShort((short) type).putShort((short) value.length).put(value).array();
    }

    public static byte[] frame(int cmd, byte[]... tlvs) {
        byte[] body = join(tlvs);
        return ByteBuffer.allocate(5 + body.length).put((byte) 1).putShort((short) cmd).putShort((short) body.length).put(body).array();
    }

    /** Bytes with their length in front, as strings and byte arrays are sent. */
    public static byte[] sized(byte[] b) { return join(new byte[]{(byte) b.length}, b); }
    public static byte[] str(String s) { return sized(s.getBytes(StandardCharsets.UTF_8)); }
    public static byte[] u8(int v) { return new byte[]{(byte) v}; }
    public static byte[] u16(int v) { return ByteBuffer.allocate(2).putShort((short) v).array(); }
    public static byte[] u32(long v) { return ByteBuffer.allocate(4).putInt((int) v).array(); }

    public static byte[] stored(int action) { return frame(STORED, tlv(T_ACTION, new byte[]{(byte) action, 0})); }

    /** SHA1(challenge + mac + key): proves to the scale (and the scale to us) that both know the key. */
    public static byte[] answer(byte[] challenge, String mac, String key) {
        try {
            return MessageDigest.getInstance("SHA-1").digest(join(challenge, mac.getBytes(StandardCharsets.UTF_8), key.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    /** The user list, cut into the small pieces the scale takes: at most 64 bytes a piece, 200 a message. */
    public static List<byte[]> sessionFrames(String bodyJson) {
        byte[] all = ("{\"status\":0,\"body\":" + bodyJson + "}\\0").getBytes(StandardCharsets.US_ASCII);
        List<byte[]> tlvs = new ArrayList<>();
        for (int i = 0; i < all.length; i += 64) {
            byte[] piece = new byte[Math.min(64, all.length - i)];
            System.arraycopy(all, i, piece, 0, piece.length);
            tlvs.add(tlv(T_SESSION, sized(piece)));
        }
        tlvs.add(tlv(T_NULL, new byte[0]));
        List<byte[]> out = new ArrayList<>();
        byte[] cur = new byte[0];
        for (byte[] t : tlvs) {
            if (cur.length > 0 && 5 + cur.length + t.length > 200) { out.add(frame(SCALE_SESSION, cur)); cur = new byte[0]; }
            cur = join(cur, t);
        }
        out.add(frame(SCALE_SESSION, cur));
        return out;
    }

    // ---------------------------------------------------------------- reading

    /** Puts Bluetooth packets back together into frames. */
    public static final class Assembler {
        private byte[] buf = new byte[0];
        public List<Frame> add(byte[] packet) {
            List<Frame> out = new ArrayList<>();
            buf = join(buf, packet);
            while (buf.length >= 5) {
                if (buf[0] != 1) { buf = new byte[0]; break; }
                ByteBuffer b = ByteBuffer.wrap(buf);
                b.get();
                int cmd = b.getShort() & 0xFFFF, len = b.getShort() & 0xFFFF;
                if (buf.length < 5 + len) break;
                List<Tlv> tlvs = new ArrayList<>();
                int end = 5 + len;
                while (b.position() + 4 <= end) {
                    int type = b.getShort() & 0xFFFF, n = b.getShort() & 0xFFFF;
                    if (b.position() + n > end) break;
                    byte[] v = new byte[n];
                    b.get(v);
                    tlvs.add(new Tlv(type, v));
                }
                out.add(new Frame(cmd, tlvs));
                byte[] rest = new byte[buf.length - end];
                System.arraycopy(buf, end, rest, 0, rest.length);
                buf = rest;
            }
            return out;
        }
    }

    public static byte[] readSized(ByteBuffer b) {
        byte[] v = new byte[b.get() & 0xFF];
        b.get(v);
        return v;
    }
    public static String readStr(ByteBuffer b) { return new String(readSized(b), StandardCharsets.UTF_8); }

    public static String hex(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(String.format("%02x", x & 0xFF));
        return s.toString();
    }
}
