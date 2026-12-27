package com.essa.cobaltpack;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/** Launchers find the pack by this activity. Opening it leads to Cobalt Icons. */
public class PackActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Intent i = getPackageManager().getLaunchIntentForPackage("com.essa.cobalticons");
        if (i != null) startActivity(i);
        finish();
    }
}
