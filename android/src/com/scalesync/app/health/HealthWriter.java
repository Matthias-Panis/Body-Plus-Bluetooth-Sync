package com.scalesync.app.health;

import com.scalesync.app.protocol.WeighIn;
import com.scalesync.app.storage.Store;
import com.scalesync.app.storage.WeighInStore;
import com.scalesync.app.weighins.Entry;

import android.content.Context;
import android.content.pm.PackageManager;
import android.health.connect.HealthConnectManager;
import android.health.connect.InsertRecordsResponse;
import android.health.connect.RecordIdFilter;
import android.health.connect.datatypes.BodyFatRecord;
import android.health.connect.datatypes.BodyWaterMassRecord;
import android.health.connect.datatypes.BoneMassRecord;
import android.health.connect.datatypes.Device;
import android.health.connect.datatypes.LeanBodyMassRecord;
import android.health.connect.datatypes.Metadata;
import android.health.connect.datatypes.Record;
import android.health.connect.datatypes.WeightRecord;
import android.health.connect.datatypes.units.Mass;
import android.health.connect.datatypes.units.Percentage;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Writes saved weigh-ins to Health Connect. Each has a fixed id, so writing one twice cannot double it. */
public final class HealthWriter {
    public static final String WEIGHT = "android.permission.health.WRITE_WEIGHT", FAT = "android.permission.health.WRITE_BODY_FAT",
            LEAN = "android.permission.health.WRITE_LEAN_BODY_MASS", WATER = "android.permission.health.WRITE_BODY_WATER_MASS",
            BONE = "android.permission.health.WRITE_BONE_MASS";
    public static final String[] ALL = {WEIGHT, FAT, LEAN, WATER, BONE};

    private static final String NOT_THERE = "not available";

    private HealthWriter() { }

    public static boolean may(Context c, String permission) { return c.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED; }

    /**
     * Makes Health Connect match the list: writes what is waiting, takes out what no longer counts.
     * Returns null, or what went wrong. Not on the main thread.
     */
    public static synchronized String update(Context c) {
        Store log = new Store(c);
        WeighInStore store = new WeighInStore(c);
        String problem = null;
        for (Entry e : store.all()) {
            boolean write = e.state == Entry.PENDING, remove = e.inHealth && !e.counts();
            if (!write && !remove) continue;
            if (!may(c, WEIGHT)) return "Health Connect access is off, so it is not up to date.";
            String err = write ? write(c, e) : remove(c, e.time);
            if (err == null) { store.setInHealth(e.time, write); continue; }
            log.log("Health Connect, " + (write ? "write: " : "remove: ") + err);
            if (err.equals(NOT_THERE) || err.equals(Answer.NO_ANSWER)) return "Health Connect did not answer. It is tried again at the next sync.";
            // Go on: one it refuses must not hold up the others.
            problem = "Health Connect refused to " + (write ? "add" : "remove") + " a weigh-in. It is tried again at the next sync.";
        }
        return problem;
    }

    private static String write(Context c, Entry e) {
        try {
            HealthConnectManager hc = c.getSystemService(HealthConnectManager.class);
            if (hc == null) return NOT_THERE;
            long time = e.time;
            Instant at = Instant.ofEpochSecond(time);
            double kg = e.kg(), fat = e.get(WeighIn.FAT), water = e.get(WeighIn.WATER), bone = e.get(WeighIn.BONE);
            List<Record> out = new ArrayList<>();
            out.add(new WeightRecord.Builder(meta(time, "weight"), at, Mass.fromGrams(kg * 1000)).build());
            if (e.hasFat()) {
                if (may(c, FAT)) out.add(new BodyFatRecord.Builder(meta(time, "fat"), at, Percentage.fromValue(Math.round(e.fatPercent() * 10) / 10.0)).build());
                if (may(c, LEAN)) out.add(new LeanBodyMassRecord.Builder(meta(time, "lean"), at, Mass.fromGrams((kg - fat) * 1000)).build());
            }
            if (water > 0 && may(c, WATER)) out.add(new BodyWaterMassRecord.Builder(meta(time, "water"), at, Mass.fromGrams(water * 1000)).build());
            if (bone > 0 && may(c, BONE)) out.add(new BoneMassRecord.Builder(meta(time, "bone"), at, Mass.fromGrams(bone * 1000)).build());
            Answer<InsertRecordsResponse> answer = new Answer<>();
            hc.insertRecords(out, answer, answer);
            return answer.await();
        } catch (Exception x) { return x.toString(); }
    }

    /** Only ever this app's own records: they are looked up by the ids it gave them. */
    private static String remove(Context c, long time) {
        try {
            HealthConnectManager hc = c.getSystemService(HealthConnectManager.class);
            if (hc == null) return NOT_THERE;
            List<RecordIdFilter> ids = new ArrayList<>();
            ids.add(RecordIdFilter.fromClientRecordId(WeightRecord.class, id(time, "weight")));
            if (may(c, FAT)) ids.add(RecordIdFilter.fromClientRecordId(BodyFatRecord.class, id(time, "fat")));
            if (may(c, LEAN)) ids.add(RecordIdFilter.fromClientRecordId(LeanBodyMassRecord.class, id(time, "lean")));
            if (may(c, WATER)) ids.add(RecordIdFilter.fromClientRecordId(BodyWaterMassRecord.class, id(time, "water")));
            if (may(c, BONE)) ids.add(RecordIdFilter.fromClientRecordId(BoneMassRecord.class, id(time, "bone")));
            Answer<Void> answer = new Answer<>();
            hc.deleteRecords(ids, answer, answer);
            return answer.await();
        } catch (Exception x) { return x.toString(); }
    }

    static String id(long time, String what) { return "scale-" + time + "-" + what; }

    private static Metadata meta(long time, String what) {
        Device d = new Device.Builder().setManufacturer("Withings").setModel("Body+").setType(Device.DEVICE_TYPE_SCALE).build();
        return new Metadata.Builder().setClientRecordId(id(time, what)).setDevice(d)
                .setRecordingMethod(Metadata.RECORDING_METHOD_AUTOMATICALLY_RECORDED).build();
    }
}
