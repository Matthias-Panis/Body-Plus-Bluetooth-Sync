package com.scalesync.app.protocol;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** One weigh-in as the scale stored it. Values are in kg, by Withings type number. */
public final class WeighIn {
    public static final int WEIGHT = 1, FAT = 8, MUSCLE = 76, WATER = 77, BONE = 88;
    /** Seconds since 1970. */
    public long time;
    /** The scale's user ids; empty when it did not recognise who stood on it. */
    public final List<Long> users = new ArrayList<>();
    public final Map<Integer, Double> values = new TreeMap<>();

    public double get(int type) { Double v = values.get(type); return v == null ? 0 : v; }
}
