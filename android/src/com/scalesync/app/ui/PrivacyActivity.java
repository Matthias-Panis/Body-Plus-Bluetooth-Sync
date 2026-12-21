package com.scalesync.app.ui;

import com.scalesync.app.R;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;

/** Required by Health Connect: explains what the app writes and why. */
public class PrivacyActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        TextView t = new TextView(this);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        t.setPadding(pad, pad * 2, pad, pad);
        t.setTextSize(17);
        t.setTextColor(getColor(R.color.ink));
        t.setText("Body+ Bluetooth Sync writes weight, body fat, lean mass, body water and bone mass from your scale to Health Connect. "
                + "It reads nothing from Health Connect. It has no internet access, so it cannot send your data anywhere. "
                + "Other apps you connect to Health Connect may do so: check their access in Health Connect.");
        setContentView(t);
    }
}
