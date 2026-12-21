package com.scalesync.app.bluetooth;

import com.scalesync.app.protocol.Conversation;
import com.scalesync.app.protocol.SerialFraming;
import com.scalesync.app.protocol.Wpp;

import android.bluetooth.BluetoothSocket;
import android.os.SystemClock;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

/** The classic Bluetooth connection the scale makes to the phone after a weigh-in. */
public final class ClassicLink implements Conversation.Link {
    private final BluetoothSocket socket;
    private final Conversation.Sink log;
    private final FrameQueue frames = new FrameQueue();
    private final SerialFraming framing = new SerialFraming();
    private volatile boolean reset;

    public ClassicLink(BluetoothSocket socket, Conversation.Sink log) { this.socket = socket; this.log = log; }

    public void open() throws IOException {
        new Thread(new Runnable() { @Override public void run() { read(); } }, "scale-read").start();
        write(SerialFraming.RESET);
        // Not every firmware answers the reset, so a missing answer is fine.
        long until = SystemClock.elapsedRealtime() + 1000;
        while (!reset && !frames.isLost() && SystemClock.elapsedRealtime() < until) SystemClock.sleep(20);
        SystemClock.sleep(250);
        log.log("connected over classic Bluetooth" + (reset ? "" : ", no answer to reset"));
    }

    private void read() {
        byte[] buf = new byte[1024];
        boolean first = true;
        try {
            InputStream in = socket.getInputStream();
            int n;
            while ((n = in.read(buf)) > 0) {
                if (first) log.log("first bytes: " + n + ", starting " + Wpp.hex(Arrays.copyOf(buf, Math.min(n, 2))));
                first = false;
                frames.add(framing.add(Arrays.copyOf(buf, n)));
                if (framing.sawReset()) reset = true;
            }
        } catch (IOException e) { /* the scale hung up, or we did */ }
        frames.lost();
    }

    private void write(byte[] bytes) throws IOException {
        socket.getOutputStream().write(bytes);
        socket.getOutputStream().flush();
    }

    @Override public void send(byte[] frame) throws IOException { write(SerialFraming.wrap(frame)); }
    @Override public Wpp.Frame receive(long millis) throws IOException { return frames.receive(millis); }
    @Override public void clear() { frames.clear(); }

    public void close() { try { socket.close(); } catch (IOException ignored) { } }
}
