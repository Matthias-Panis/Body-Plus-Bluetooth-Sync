package com.scalesync.app.ui;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Which build this is. The build script sets versionCode to the time of the build, in minutes since 1970,
 * and ends versionName with -preview unless it is an official build.
 */
final class AppVersion {
    private static final String PREVIEW = "-preview";

    private AppVersion() { }

    static boolean isPreview(Context c) { return info(c).versionName.endsWith(PREVIEW); }
    /** Such as 0.1 */
    static String name(Context c) { return info(c).versionName.replace(PREVIEW, ""); }
    /** Such as 31/01/2026 12:00 */
    static String built(Context c) { return new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ROOT).format(new Date(info(c).getLongVersionCode() * 60000)); }

    private static PackageInfo info(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0); }
        catch (PackageManager.NameNotFoundException e) { throw new IllegalStateException(e); } // it is this app
    }
}
