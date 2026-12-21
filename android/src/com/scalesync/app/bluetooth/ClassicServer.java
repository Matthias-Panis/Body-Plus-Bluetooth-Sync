package com.scalesync.app.bluetooth;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Offers the services Withings devices look for when they call the phone over classic Bluetooth. */
public final class ClassicServer {
    public interface Listener {
        /** Someone called. On its own thread, which may be kept busy. */
        void onCall(BluetoothSocket call, String service);
        /** A service ended by itself, such as when Bluetooth went off. */
        void onStopped(String service, Exception why);
    }

    // The Withings app offers the first one, and a second that depends on the device. A Body+ (WBS05) used the first;
    // the others are for scales that do not.
    private static final String[] SERVICES = {"00000001-E1BA-DFB7-C7F0-DA2B149DE289", "00009999-0000-1000-8000-00805F9B34FB",
            "00009998-0000-1000-8000-00805F9B34FB", "00009994-0000-1000-8000-00805F9B34FB", "00009993-0000-1000-8000-00805F9B34FB",
            "00009992-0000-1000-8000-00805F9B34FB", "00009990-0000-1000-8000-00805F9B34FB"};

    private final List<BluetoothServerSocket> open = new ArrayList<>();
    private final Listener listener;
    private volatile boolean closed;

    public ClassicServer(BluetoothAdapter adapter, Listener listener) throws IOException {
        this.listener = listener;
        try {
            // Not "secure", as in the Withings app: older scales cannot do that. The scale proves itself with our key.
            for (String id : SERVICES) open.add(adapter.listenUsingInsecureRfcommWithServiceRecord("Withings", UUID.fromString(id)));
        } catch (IOException | RuntimeException e) { close(); throw e; }
        for (int i = 0; i < SERVICES.length; i++) {
            final BluetoothServerSocket s = open.get(i);
            final String id = SERVICES[i].substring(0, 8);
            new Thread(new Runnable() { @Override public void run() { accept(s, id); } }, "scale-listen-" + id).start();
        }
    }

    private void accept(BluetoothServerSocket s, final String id) {
        try {
            while (true) {
                final BluetoothSocket call = s.accept();
                new Thread(new Runnable() { @Override public void run() { listener.onCall(call, id); } }, "scale-call").start();
            }
        } catch (IOException | RuntimeException e) { if (!closed) listener.onStopped(id, e); }
    }

    public void close() {
        closed = true;
        for (BluetoothServerSocket s : open) try { s.close(); } catch (IOException ignored) { }
    }
}
