package com.scalesync.app.ui;

import android.widget.LinearLayout;

/** What the pages can ask of the activity. */
interface Screen extends SetupCard.Actions {
    int HOME = 0, SETTINGS = 1, SCALE = 2, HEALTH = 3, BACKUP = 4, COLOR = 5;

    interface Page { void draw(LinearLayout page, boolean busy); }

    void open(int page);
    void sync();
    void editProfile();
    void notifications();
    void shareLog();
}
