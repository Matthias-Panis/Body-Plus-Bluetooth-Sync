package com.scalesync.app.bluetooth;

import com.scalesync.app.protocol.Conversation;
import com.scalesync.app.protocol.Wpp;

import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.os.SystemClock;

import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** The Bluetooth LE connection to the scale, with calls that wait. Use from one background thread. */
public final class BleLink extends BluetoothGattCallback implements Conversation.Link {
    public static final UUID SERVICE = UUID.fromString("00000020-5749-5448-0005-000000000000");
    private static final UUID CHANNEL = UUID.fromString("00000024-5749-5448-0005-000000000000");
    private static final UUID CCCD = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
    private static final int CONNECT = 1, SERVICES = 2, MTU = 3, NOTIFY = 4, WRITE = 5, LOST = 9;

    private final BlockingQueue<int[]> events = new LinkedBlockingQueue<>(); // {what, status}
    private final FrameQueue frames = new FrameQueue();
    private final Wpp.Assembler assembler = new Wpp.Assembler();
    private final Context context;
    private final BluetoothDevice device;
    private final Conversation.Sink log;
    private BluetoothGatt gatt;
    private BluetoothGattCharacteristic channel;
    private volatile int mtu = 23;

    public BleLink(Context context, BluetoothDevice device, Conversation.Sink log) { this.context = context; this.device = device; this.log = log; }

    /** firstTime: Android asks to pair, so give you time to answer. */
    public void open(boolean firstTime) throws IOException {
        gatt = device.connectGatt(context, false, this, BluetoothDevice.TRANSPORT_LE);
        if (gatt == null) throw new IOException("Bluetooth is off.");
        await(CONNECT, 20000, "connect");
        SystemClock.sleep(1500); // the scale needs a moment before the first question
        gatt.requestMtu(185);
        await(MTU, 5000, null);
        if (!gatt.discoverServices()) throw new IOException("Could not look up the scale's services.");
        await(SERVICES, 15000, "services");
        BluetoothGattService s = gatt.getService(SERVICE);
        channel = s == null ? null : s.getCharacteristic(CHANNEL);
        if (channel == null) throw new Conversation.Problem("This does not look like a Body+ (WBS05).");
        gatt.setCharacteristicNotification(channel, true);
        BluetoothGattDescriptor d = channel.getDescriptor(CCCD);
        if (d == null) throw new IOException("The scale has no notifications.");
        // The scale refuses this until paired. Android then pairs by itself and tries again; pairing
        // before being refused makes the scale go silent, so createBond() is not used.
        for (int attempt = 0; ; attempt++) {
            int rc = gatt.writeDescriptor(d, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
            int status = rc != 0 ? -rc : await(NOTIFY, firstTime ? 60000 : 20000, null);
            if (status == 0 && rc == 0) break;
            log.log("notify: status " + status + ", bond " + device.getBondState());
            if (attempt >= 2) throw new Conversation.Problem("Pairing with the scale did not work. Accept the pairing request when Android asks.");
            long until = SystemClock.elapsedRealtime() + (firstTime ? 40000 : 10000);
            while (device.getBondState() == BluetoothDevice.BOND_BONDING && SystemClock.elapsedRealtime() < until && !frames.isLost()) SystemClock.sleep(250);
            if (frames.isLost()) throw new IOException("disconnected while pairing");
            SystemClock.sleep(500);
        }
        log.log("connected, mtu " + mtu);
    }

    /** Waits for one event and returns its status. With a name, a bad status or no answer is an error. */
    private int await(int what, long millis, String name) throws IOException {
        long until = SystemClock.elapsedRealtime() + millis;
        while (true) {
            int[] e;
            try { e = events.poll(Math.max(0, until - SystemClock.elapsedRealtime()), TimeUnit.MILLISECONDS); }
            catch (InterruptedException x) { throw new IOException("stopped"); }
            if (e == null) { if (name == null) return -1; throw new IOException(name + ": no answer"); }
            if (e[0] == LOST) throw new IOException("disconnected (" + e[1] + ")");
            if (e[0] != what) continue;
            if (name != null && e[1] != 0) throw new IOException(name + ": status " + e[1]);
            return e[1];
        }
    }

    @Override public void send(byte[] frame) throws IOException {
        int size = Math.max(20, mtu - 3);
        for (int i = 0; i < frame.length; i += size) {
            byte[] part = java.util.Arrays.copyOfRange(frame, i, Math.min(frame.length, i + size));
            int rc = gatt.writeCharacteristic(channel, part, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
            if (rc != 0) throw new IOException("write refused (" + rc + ")");
            await(WRITE, 10000, "write");
        }
    }

    @Override public Wpp.Frame receive(long millis) throws IOException { return frames.receive(millis); }

    @Override public void clear() { frames.clear(); }

    public void close() {
        if (gatt == null) return;
        gatt.disconnect();
        gatt.close();
        gatt = null;
    }

    // ---------------------------------------------------------------- from Android, on its own thread

    @Override public void onConnectionStateChange(BluetoothGatt g, int status, int state) {
        if (state == BluetoothProfile.STATE_CONNECTED) events.add(new int[]{CONNECT, status});
        else if (state == BluetoothProfile.STATE_DISCONNECTED) { events.add(new int[]{LOST, status}); frames.lost(); }
    }
    @Override public void onMtuChanged(BluetoothGatt g, int size, int status) { if (status == 0) mtu = size; events.add(new int[]{MTU, status}); }
    @Override public void onServicesDiscovered(BluetoothGatt g, int status) { events.add(new int[]{SERVICES, status}); }
    @Override public void onDescriptorWrite(BluetoothGatt g, BluetoothGattDescriptor d, int status) { events.add(new int[]{NOTIFY, status}); }
    @Override public void onCharacteristicWrite(BluetoothGatt g, BluetoothGattCharacteristic c, int status) { events.add(new int[]{WRITE, status}); }
    @Override public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic c, byte[] value) { frames.add(assembler.add(value)); }
}
