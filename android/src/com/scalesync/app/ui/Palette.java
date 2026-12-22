package com.scalesync.app.ui;

import com.scalesync.app.storage.Store;

/** The colors you can pick for the app: numbered from 1, four shades of each row of the phone's palette. */
final class Palette {
    static final String[] ROWS = {"Main", "Second", "Third"};
    static final int SHADES = 4;
    private static final int DEFAULT = 2; // the color of the phone's own buttons
    private static final int[] DARK = {200, 300, 400, 500}, LIGHT = {500, 600, 700, 800}; // only what reads well on the page
    private final Ui ui;
    private final Store store;
    private int accent, onAccent;

    Palette(Ui ui, Store store) { this.ui = ui; this.store = store; refresh(); }

    int picked() { int n = store.color(); return n >= 1 && n <= ROWS.length * SHADES ? n : DEFAULT; }
    void pick(int n) { store.setColor(n); refresh(); }
    /** Also when the app comes back: the phone's palette may have changed. */
    void refresh() { accent = color(picked()); onAccent = onColor(picked()); }

    int accent() { return accent; }
    /** What is drawn on the accent. */
    int onAccent() { return onAccent; }

    int color(int n) { return PhoneColors.shade(ui.activity, row(n), shade(n)); }
    int onColor(int n) {
        int s = shade(n);
        return !ui.night() || s >= 500 ? 0xFFFFFFFF : PhoneColors.shade(ui.activity, row(n), s == 200 ? 800 : 900);
    }

    private int row(int n) { return (n - 1) / SHADES + 1; }
    private int shade(int n) { return (ui.night() ? DARK : LIGHT)[(n - 1) % SHADES]; }
}
