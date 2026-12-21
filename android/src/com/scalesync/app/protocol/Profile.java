package com.scalesync.app.protocol;

import java.util.Locale;

/** Who uses the scale. The scale needs this to recognise you and to work out body composition. */
public final class Profile {
    public long id;
    public String initials = "ME";
    public double heightCm;
    public double ageYears;
    public int sex; // 0 male, 1 female: Withings' numbers
    public double weightKg;
    public long weightAt;

    /**
     * What Withings' server would answer when the scale asks who its users are, made on the phone.
     * Field values follow github.com/TomAnthony/YourOwnWeigh (MIT), which does this for the Body+.
     */
    public String sessionJson(long now, int zoneSeconds, long featureMask) {
        String who = initials.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        if (who.isEmpty()) who = "ME";
        if (who.length() > 3) who = who.substring(0, 3);
        String user = String.format(Locale.ROOT,
                "{\"id\":%d,\"sn\":\"%s\",\"fn\":\"%s\",\"ht\":%.2f,\"agt\":%.1f,\"sx\":%d,\"wt\":%.2f,\"fm\":3,\"cr\":%d,\"att\":0,\"cs\":\"2,1\"}",
                id, who, who, heightCm / 100, ageYears, sex, weightKg, weightAt);
        return String.format(Locale.ROOT,
                "{\"sessionid\":\"%08x-%08x\",\"syp\":{\"utc\":%d},\"ctp\":{\"goff\":%d,\"dst\":0,\"ngoff\":%d},"
                + "\"ind\":{\"stp\":0,\"fm\":%d,\"ws\":0,\"tmp\":11,\"w\":1},\"sp\":{\"users\":[%s]}}",
                now, id, now, zoneSeconds, zoneSeconds, featureMask, user);
    }
}
