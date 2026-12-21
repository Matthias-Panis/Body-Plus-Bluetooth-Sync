package com.scalesync.app.bluetooth;

import com.scalesync.app.protocol.Wpp;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Messages from the scale, waiting to be read by the thread that talks to it. */
final class FrameQueue {
    private static final Object LOST = new Object();
    private final BlockingQueue<Object> frames = new LinkedBlockingQueue<>(); // Wpp.Frame, or LOST
    private volatile boolean lost;

    void add(List<Wpp.Frame> list) { frames.addAll(list); }
    void lost() { lost = true; frames.add(LOST); }
    boolean isLost() { return lost; }

    Wpp.Frame receive(long millis) throws IOException {
        try {
            Object f = frames.poll(millis, TimeUnit.MILLISECONDS);
            if (f == LOST) { frames.add(LOST); throw new IOException("disconnected"); }
            return (Wpp.Frame) f;
        } catch (InterruptedException e) { throw new IOException("stopped"); }
    }

    void clear() {
        frames.clear();
        if (lost) frames.add(LOST);
    }
}
