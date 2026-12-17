package com.essa.sunseticons;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MainActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.parseColor("#FFF1E4"));
        root.setPadding(64, 64, 64, 64);
        TextView t = new TextView(this);
        t.setText("Sunset Icons\n\nTo apply: long-press your home screen \u2192 Wallpapers & style \u2192 Icons \u2192 Sunset Icons.\n\nSome apps missing their sunset icon? Tap the button, then paste the list to Claude.");
        t.setTextSize(18);
        t.setTextColor(Color.parseColor("#3A2200"));
        t.setGravity(Gravity.CENTER);
        root.addView(t);
        Button copy = new Button(this);
        copy.setText("Copy my app list");
        copy.setTextColor(Color.WHITE);
        copy.setAllCaps(false);
        copy.setTextSize(17);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#C2255C"));
        bg.setCornerRadius(60);
        copy.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 150);
        lp.topMargin = 64;
        copy.setLayoutParams(lp);
        copy.setOnClickListener(v -> {
            PackageManager pm = getPackageManager();
            Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> list = pm.queryIntentActivities(i, 0);
            List<String> lines = new ArrayList<>();
            for (ResolveInfo r : list) {
                lines.add(r.loadLabel(pm) + " = " + r.activityInfo.packageName + "/" + r.activityInfo.name);
            }
            Collections.sort(lines, String.CASE_INSENSITIVE_ORDER);
            StringBuilder sb = new StringBuilder("Sunset Icons app list:\n");
            for (String l : lines) sb.append(l).append('\n');
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("apps", sb.toString()));
            Toast.makeText(this, lines.size() + " apps copied. Paste them to Claude.", Toast.LENGTH_LONG).show();
        });
        root.addView(copy);
        setContentView(root);
    }
}
