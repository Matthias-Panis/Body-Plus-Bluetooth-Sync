package com.scalesync.app.ui;

import android.content.Context;
import android.provider.Settings;

/** The palette of the phone, from its wallpaper or the color chosen in its settings. */
final class PhoneColors {
    private static final int[][] PALETTE = {
            {android.R.color.system_accent1_100, android.R.color.system_accent1_200, android.R.color.system_accent1_300, android.R.color.system_accent1_400, android.R.color.system_accent1_500, android.R.color.system_accent1_600, android.R.color.system_accent1_700, android.R.color.system_accent1_800, android.R.color.system_accent1_900},
            {android.R.color.system_accent2_100, android.R.color.system_accent2_200, android.R.color.system_accent2_300, android.R.color.system_accent2_400, android.R.color.system_accent2_500, android.R.color.system_accent2_600, android.R.color.system_accent2_700, android.R.color.system_accent2_800, android.R.color.system_accent2_900},
            {android.R.color.system_accent3_100, android.R.color.system_accent3_200, android.R.color.system_accent3_300, android.R.color.system_accent3_400, android.R.color.system_accent3_500, android.R.color.system_accent3_600, android.R.color.system_accent3_700, android.R.color.system_accent3_800, android.R.color.system_accent3_900},
    };

    private PhoneColors() { }

    /**
     * One shade (100 to 900) of accent row 1, 2 or 3. Samsung gives other apps duller colors than its own buttons have,
     * and keeps its own in this setting: 13 shades a row (0, 10, 50, 100, 200, ... 1000). Without it: Android's colors.
     */
    static int shade(Context c, int row, int shade) {
        try {
            String s = Settings.System.getString(c.getContentResolver(), "wallpapertheme_color");
            if (s != null && "1".equals(Settings.System.getString(c.getContentResolver(), "wallpapertheme_state"))) {
                String[] all = s.replaceAll("[\\[\\] ]", "").split(",");
                if (all.length >= 39) return Integer.parseInt(all[(row - 1) * 13 + 2 + shade / 100]) | 0xFF000000;
            }
        } catch (RuntimeException e) { /* not readable here, or in another form */ }
        return c.getColor(PALETTE[row - 1][shade / 100 - 1]);
    }
}
