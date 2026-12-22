package com.scalesync.app.ui;

import com.scalesync.app.protocol.Profile;
import com.scalesync.app.storage.Store;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;

import java.util.Calendar;
import java.util.Locale;

/** Asks for the details the scale needs. */
final class ProfileDialog {
    private ProfileDialog() { }

    /** saved: runs once your details are kept. */
    static void show(final Activity activity, final Store store, final Ui ui, final Runnable saved) {
        final Profile now = store.profile();
        boolean has = store.hasProfile();
        LinearLayout f = new LinearLayout(activity);
        f.setOrientation(LinearLayout.VERTICAL);
        f.setPadding(ui.dp(24), ui.dp(8), ui.dp(24), 0);
        f.addView(ui.note("The scale needs these to recognise you and work out body composition. They stay on this phone and the scale."));
        final EditText initials = ui.field(f, "Initials (up to 3 letters)", has ? now.initials : "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        int number = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL;
        final EditText height = ui.field(f, "Height in cm", has ? Ui.num(now.heightCm, 0) : "", number);
        final EditText born = ui.field(f, "Birth year", has ? String.valueOf(store.birthYear()) : "", InputType.TYPE_CLASS_NUMBER);
        final EditText weight = ui.field(f, "Current weight in kg", has ? Ui.num(now.weightKg, 1) : "", number);
        f.addView(ui.note("Sex (used in the body composition formula)"));
        RadioGroup g = new RadioGroup(activity);
        g.setOrientation(LinearLayout.HORIZONTAL);
        final RadioButton male = new RadioButton(activity), female = new RadioButton(activity);
        male.setId(View.generateViewId());
        female.setId(View.generateViewId());
        male.setText("Male  ");
        female.setText("Female");
        android.content.res.ColorStateList dots = new android.content.res.ColorStateList(new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{ui.color(com.scalesync.app.R.color.accent), ui.color(com.scalesync.app.R.color.mute)});
        male.setButtonTintList(dots);
        female.setButtonTintList(dots);
        g.addView(male);
        g.addView(female);
        if (has) g.check(now.sex == 1 ? female.getId() : male.getId());
        f.addView(g);
        ScrollView s = new ScrollView(activity);
        s.addView(f);
        final AlertDialog d = new AlertDialog.Builder(activity).setTitle("Your details").setView(s)
                .setNegativeButton("Cancel", null).setPositiveButton("Save", null).create();
        ui.show(d);
        d.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                double cm = Ui.read(height), kg = Ui.read(weight);
                int year = (int) Ui.read(born), age = Calendar.getInstance().get(Calendar.YEAR) - year;
                String who = initials.getText().toString().trim();
                if (!who.matches("[A-Za-z0-9]{1,3}")) { initials.setError("1 to 3 letters"); return; }
                if (cm < 90 || cm > 249) { height.setError("90 to 249"); return; }
                if (age < 18 || age > 99) { born.setError("The scale does this for ages 18 to 99"); return; }
                if (kg < 29 || kg > 180) { weight.setError("29 to 180"); return; }
                if (!male.isChecked() && !female.isChecked()) { ui.toast("Choose male or female"); return; }
                store.setProfile(who.toUpperCase(Locale.ROOT), cm, year, female.isChecked() ? 1 : 0, kg);
                d.dismiss();
                saved.run();
            }
        });
    }
}
