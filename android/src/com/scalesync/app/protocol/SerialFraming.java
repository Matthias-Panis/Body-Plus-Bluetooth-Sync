package com.scalesync.app.protocol;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * How WPP messages are wrapped over classic Bluetooth: 0x01 0x01, length u16, data. 0x01 0x00 starts over.
 * From github.com/TomAnthony/YourOwnWeigh (MIT).
 */
public final class SerialFraming {
    public static final byte[] RESET = {1, 0};
    private byte[] buf = new byte[0];
    private Wpp.Assembler assembler = new Wpp.Assembler();
    private boolean sawReset;

    public static byte[] wrap(byte[] data) { return Wpp.join(new byte[]{1, 1}, Wpp.u16(data.length), data); }

    /** The scale has sent a reset. */
    public boolean sawReset() { return sawReset; }

    /** Takes bytes as they come in, cut anywhere, and returns the messages that are complete. */
    public List<Wpp.Frame> add(byte[] bytes) {
        List<Wpp.Frame> out = new ArrayList<>();
        buf = Wpp.join(buf, bytes);
        while (buf.length >= 2) {
            if (buf[0] != 1 || buf[1] < 0 || buf[1] > 1) { buf = new byte[0]; break; }
            if (buf[1] == 0) {
                sawReset = true;
                assembler = new Wpp.Assembler();
                buf = Arrays.copyOfRange(buf, 2, buf.length);
                continue;
            }
            if (buf.length < 4) break;
            int end = 4 + ((buf[2] & 0xFF) << 8 | buf[3] & 0xFF);
            if (buf.length < end) break;
            out.addAll(assembler.add(Arrays.copyOfRange(buf, 4, end)));
            buf = Arrays.copyOfRange(buf, end, buf.length);
        }
        return out;
    }
}
