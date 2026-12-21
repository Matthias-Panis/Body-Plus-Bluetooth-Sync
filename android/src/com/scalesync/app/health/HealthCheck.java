package com.scalesync.app.health;

import com.scalesync.app.storage.Store;
import com.scalesync.app.storage.WeighInStore;
import com.scalesync.app.weighins.Entry;

import android.content.Context;
import android.health.connect.HealthConnectManager;
import android.health.connect.ReadRecordsRequestUsingIds;
import android.health.connect.ReadRecordsResponse;
import android.health.connect.datatypes.WeightRecord;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Finds weigh-ins that were deleted in Health Connect itself. Looks up only this app's own
 * records, which Android allows with write access alone.
 */
public final class HealthCheck {
    private HealthCheck() { }

    /** Marks the ones that are gone. When Health Connect gives no clear answer, nothing changes. Not on the main thread. */
    public static void run(Context c) {
        synchronized (HealthWriter.class) { // not while one is being written
            Store log = new Store(c);
            WeighInStore store = new WeighInStore(c);
            List<Entry> written = new ArrayList<>();
            for (Entry e : store.all()) if (e.state == Entry.DONE && e.inHealth) written.add(e);
            HealthConnectManager hc = c.getSystemService(HealthConnectManager.class);
            if (written.isEmpty() || hc == null || !HealthWriter.may(c, HealthWriter.WEIGHT)) return;
            try {
                ReadRecordsRequestUsingIds.Builder<WeightRecord> q = new ReadRecordsRequestUsingIds.Builder<>(WeightRecord.class);
                for (Entry e : written) q.addClientRecordId(HealthWriter.id(e.time, "weight"));
                Answer<ReadRecordsResponse<WeightRecord>> answer = new Answer<>();
                hc.readRecords(q.build(), answer, answer);
                String err = answer.await();
                if (err != null) { log.log("Health Connect, check: " + err); return; }
                Set<String> there = new HashSet<>();
                for (WeightRecord r : answer.result().getRecords()) there.add(r.getMetadata().getClientRecordId());
                List<Long> gone = new ArrayList<>();
                for (Entry e : written) if (!there.contains(HealthWriter.id(e.time, "weight"))) gone.add(e.time);
                if (gone.isEmpty()) return;
                log.log("Health Connect, check: " + gone.size() + " of " + written.size() + " removed there");
                store.removedElsewhere(gone);
            } catch (Exception e) { log.log("Health Connect, check: " + e); }
        }
    }
}
