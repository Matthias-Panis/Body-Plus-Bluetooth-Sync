package com.scalesync.app.ui;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Which build this is. The build script sets versionCode to the time of the build, in minutes since 1970. */
final class AppVersion {
    private AppVersion() { }

    static String preview(Context c) { return text(c).split(" · ")[0]; }
    static String name(Context c) { String s = text(c); return s.substring(s.lastIndexOf(' ') + 1); }

    static String text(Context c) {
        try {
            PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            String built = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ROOT).format(new Date(p.getLongVersionCode() * 60000));
            return "Preview " + built + " · version " + p.versionName;
        } catch (PackageManager.NameNotFoundException e) { return "Preview ?"; }
    }
}
