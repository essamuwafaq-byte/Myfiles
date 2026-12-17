package com.essa.sunseticons;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.TextView;

public class MainActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        TextView t = new TextView(this);
        t.setText("Sunset Icons\n\nTo apply:\nLong-press your home screen \u2192 Wallpapers & style \u2192 Icons \u2192 pick \"Sunset Icons\".\n\nApps without their own icon get a sunset-colored tile.");
        t.setTextSize(18);
        t.setTextColor(Color.parseColor("#3A2200"));
        t.setBackgroundColor(Color.parseColor("#FFF1E4"));
        t.setGravity(Gravity.CENTER);
        t.setPadding(64, 64, 64, 64);
        setContentView(t);
    }
}
