package com.scalesync.app.sync;

import com.scalesync.app.protocol.Conversation;
import com.scalesync.app.protocol.WeighIn;
import com.scalesync.app.storage.Store;
import com.scalesync.app.storage.WeighInStore;
import com.scalesync.app.weighins.Entry;

import android.content.Context;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Keeps what one talk with the scale brings, and remembers what was new. */
final class Saver implements Conversation.Sink {
    private final Store store;
    private final WeighInStore weighIns;
    private final boolean hold;
    final List<Entry> fresh = new ArrayList<>();

    /** hold: a weigh-in read during setup waits until you add it. */
    Saver(Context c, boolean hold) { store = new Store(c); weighIns = new WeighInStore(c); this.hold = hold; }

    @Override public void save(List<WeighIn> list) throws IOException { fresh.addAll(weighIns.save(list, hold)); }
    @Override public void log(String line) { store.log(line); }
}
