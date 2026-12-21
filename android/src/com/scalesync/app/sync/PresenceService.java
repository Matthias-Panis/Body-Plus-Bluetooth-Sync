package com.scalesync.app.sync;

import android.companion.AssociationInfo;
import android.companion.CompanionDeviceService;

/** Android starts this when the scale appears after a weigh-in. Makes sure we listen; the scale calls again if we were too late. */
public class PresenceService extends CompanionDeviceService {
    @Override public void onDeviceAppeared(AssociationInfo a) { ScaleWatcher.watch(this); }
    @Override public void onDeviceDisappeared(AssociationInfo a) { }
}
