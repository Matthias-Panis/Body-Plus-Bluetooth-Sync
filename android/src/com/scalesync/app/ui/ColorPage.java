package com.scalesync.app.ui;

import com.scalesync.app.R;

import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

/** Pick the color of the app from the palette of the phone. */
final class ColorPage implements Screen.Page {
    private final Ui ui;
    private final Rows rows;
    private final Screen screen;

    ColorPage(Ui ui, Rows rows, Screen screen) { this.ui = ui; this.rows = rows; this.screen = screen; }

    @Override public void draw(LinearLayout page, boolean busy) {
        rows.bar(page, "Color", new Runnable() { @Override public void run() { screen.open(Screen.SETTINGS); } });
        rows.state(ui.card(page), R.drawable.ic_palette, true, "Your phone's palette", "Changes along when you change the palette of your phone.");
        LinearLayout c = ui.card(page);
        for (int row = 0; row < Palette.ROWS.length; row++) {
            c.addView(ui.note(Palette.ROWS[row]));
            LinearLayout r = ui.box(false);
            for (int i = 0; i < Palette.SHADES; i++) {
                int n = row * Palette.SHADES + i + 1;
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ui.dp(52), 1);
                if (i > 0) p.leftMargin = ui.dp(8);
                r.addView(swatch(n, n == ui.palette.picked(), Palette.ROWS[row] + " color, shade " + (i + 1)), p);
            }
            c.addView(r);
        }
        c.addView(ui.note("The icon on your home screen keeps its own color."));
    }

    private View swatch(final int n, boolean on, String says) {
        FrameLayout f = new FrameLayout(ui.activity);
        f.setContentDescription(says);
        f.setSelected(on);
        ui.onTap(f, ui.round(ui.palette.color(n), 16), 16, new Runnable() {
            @Override public void run() { ui.palette.pick(n); screen.open(Screen.COLOR); }
        });
        if (on) {
            ImageView v = ui.icon(R.drawable.ic_check, ui.palette.onColor(n), 24);
            f.addView(v, new FrameLayout.LayoutParams(ui.dp(24), ui.dp(24), android.view.Gravity.CENTER));
        }
        return f;
    }
}
