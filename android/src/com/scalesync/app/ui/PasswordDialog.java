package com.scalesync.app.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;

/** Asks for the backup's password: twice for a new one. */
final class PasswordDialog {
    interface Done { void password(char[] p); }
    private static final int SHORTEST = 8;

    private PasswordDialog() { }

    static void show(Activity activity, Ui ui, final boolean isNew, final Done done) {
        LinearLayout f = new LinearLayout(activity);
        f.setOrientation(LinearLayout.VERTICAL);
        f.setPadding(ui.dp(24), ui.dp(8), ui.dp(24), 0);
        if (isNew) f.addView(ui.note("The backup holds your weigh-ins, your details and the scale's key, locked with this password. If you forget it, nobody can open the backup."));
        int type = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD;
        final EditText first = ui.field(f, isNew ? "Password, at least " + SHORTEST + " characters" : "Password of the backup", "", type);
        final EditText again = isNew ? ui.field(f, "Same password again", "", type) : null;
        final AlertDialog d = new AlertDialog.Builder(activity).setTitle(isNew ? "Save backup" : "Restore backup").setView(f)
                .setNegativeButton("Cancel", null).setPositiveButton(isNew ? "Next" : "Restore", null).create();
        ui.show(d);
        d.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String p = first.getText().toString();
                if (isNew && p.length() < SHORTEST) { first.setError("At least " + SHORTEST + " characters"); return; }
                if (isNew && !p.equals(again.getText().toString())) { again.setError("Not the same"); return; }
                if (p.isEmpty()) return;
                d.dismiss();
                done.password(p.toCharArray());
            }
        });
    }
}
