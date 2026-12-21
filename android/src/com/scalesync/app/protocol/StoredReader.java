package com.scalesync.app.protocol;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/** Reads the weigh-ins the scale holds. */
final class StoredReader {
    static final class Batch {
        /** Only weigh-ins that have a weight. */
        final List<WeighIn> list = new ArrayList<>();
        /** The scale said it was done and every weigh-in has a weight. Only then is it safe to delete them. */
        boolean complete;
    }

    private final Conversation.Link link;
    private final Conversation.Sink sink;

    StoredReader(Conversation.Link link, Conversation.Sink sink) { this.link = link; this.sink = sink; }

    Batch readAll() throws IOException {
        List<WeighIn> all = new ArrayList<>();
        WeighIn cur = null;
        boolean end = false;
        long wait = 8000;
        link.clear();
        link.send(Wpp.stored(Wpp.GET_ALL));
        while (!end) {
            Wpp.Frame f = link.receive(wait);
            if (f == null) break;
            if (f.fromScale) continue;
            sink.log(FrameLog.line("read", f));
            if (f.cmd == Wpp.ERROR) break;
            for (Wpp.Tlv t : f.tlvs) {
                if (t.type == Wpp.T_META) { cur = meta(t.value); all.add(cur); }
                else if (t.type == Wpp.T_DATA && cur != null) value(cur, t.value);
                else if (t.type == Wpp.T_NULL) end = true; // the scale ends every list with this
            }
            wait = 3000;
        }
        Batch b = new Batch();
        for (WeighIn w : all) if (w.get(WeighIn.WEIGHT) > 0) b.list.add(w);
        b.complete = end && b.list.size() == all.size();
        return b;
    }

    private static void value(WeighIn w, byte[] v) {
        ByteBuffer b = ByteBuffer.wrap(v);
        int raw = b.getInt(), type = b.getShort() & 0xFFFF, exp = b.getShort();
        w.values.put(type, exp < 0 ? raw / Math.pow(10, -exp) : raw * Math.pow(10, exp));
    }

    private static WeighIn meta(byte[] v) {
        WeighIn w = new WeighIn();
        ByteBuffer b = ByteBuffer.wrap(v);
        b.getInt();
        int known = b.get() & 0xFF, n = b.get() & 0xFF;
        for (int i = 0; i < n; i++) {
            long id = b.getInt() & 0xFFFFFFFFL;
            if (i < known && id != 0) w.users.add(id);
        }
        b.get();
        w.time = b.getInt() & 0xFFFFFFFFL;
        return w;
    }
}
