package com.essa.sunseticons;

import android.app.Activity;
import android.app.WallpaperManager;
import android.appwidget.AppWidgetManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Shows the real widgets and sets everything up: wallpaper, widgets, icons. */
public class MainActivity extends Activity {
    private LinearLayout previews;
    private Class<?> waiting;
    LinearLayout root;

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        GradientDrawable ground = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {getColor(R.color.top), getColor(R.color.bottom)});
        getWindow().setStatusBarColor(getColor(R.color.top));
        getWindow().setNavigationBarColor(getColor(R.color.bottom));
        ScrollView scroll = new ScrollView(this);
        scroll.setBackground(ground);
        scroll.setFillViewport(true);
        scroll.setFitsSystemWindows(true);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(19), dp(24), dp(19), dp(24));
        scroll.addView(root);

        previews = new LinearLayout(this);
        previews.setOrientation(LinearLayout.VERTICAL);
        root.addView(previews);
        showWidgets();

        button("1. Set the wallpaper", true, () -> {
            Toast.makeText(this, "Setting the wallpaper", Toast.LENGTH_SHORT).show();
            new Thread(() -> {
                String done = "Wallpaper set";
                try { WallpaperManager.getInstance(this).setResource(R.drawable.wallpaper, WallpaperManager.FLAG_SYSTEM); }
                catch (Exception e) { done = "Could not set it: " + e.getMessage(); }
                String msg = done;
                runOnUiThread(() -> Toast.makeText(this, msg, Toast.LENGTH_LONG).show());
            }).start();
        });
        for (int i = 0; i < Theme.WIDGETS.length; i++) {
            Class<?> widget = Theme.WIDGETS[i];
            button((i + 2) + ". " + Theme.ADD[i], true, () -> {
                String need = Theme.permission(this, widget);
                if (need == null) pin(widget);
                else { waiting = widget; requestPermissions(new String[] {need}, 1); }
            });
        }
        Theme.extra(this);
        text((Theme.WIDGETS.length + 2) + ". For the icons, long-press your home screen, then Wallpapers & style > Icons > " + getString(R.string.app_name) + ".");
        button("Copy my app list", false, this::copyApps);
        text("If an app has no matching icon, tap this and paste the list to Claude.\nWeather data by Open-Meteo.com");
        setContentView(scroll);

        if (Weather.age(this) > 20 * 60 * 1000L) new Thread(() -> {
            try { Weather.fetch(this); } catch (Exception ignored) { }
            runOnUiThread(() -> { showWidgets(); Theme.draw(this); });
        }).start();
    }

    @Override protected void onResume() {
        super.onResume();
        Theme.restart(this);
    }

    @Override public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        super.onRequestPermissionsResult(code, names, results);
        Theme.permitted(this);
        if (waiting != null) pin(waiting);
        waiting = null;
    }

    /** The real widgets, as the home screen draws them. */
    void showWidgets() {
        previews.removeAllViews();
        for (int i = 0; i < Theme.WIDGETS.length; i++) {
            FrameLayout f = new FrameLayout(this);
            f.addView(Theme.preview(this, i).apply(this, f));
            previews.addView(f, new LinearLayout.LayoutParams(-1, dp(Theme.HEIGHTS[i])));
        }
    }

    private void pin(Class<?> widget) {
        AppWidgetManager m = getSystemService(AppWidgetManager.class);
        if (!m.isRequestPinAppWidgetSupported() || !m.requestPinAppWidget(new ComponentName(this, widget), null, null))
            Toast.makeText(this, "Long-press your home screen > Widgets > " + getString(R.string.app_name), Toast.LENGTH_LONG).show();
    }

    private void text(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(15);
        t.setTextColor(getColor(R.color.light));
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(8), dp(14), dp(8), 0);
        root.addView(t);
    }

    void button(String s, boolean gold, Runnable tap) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(17);
        b.setStateListAnimator(null);
        b.setTextColor(getColor(gold ? R.color.dark : R.color.light));
        GradientDrawable g = new GradientDrawable();
        if (gold) g.setColor(getColor(R.color.accent)); else { g.setColor(0); g.setStroke(dp(2), getColor(R.color.light)); }
        g.setCornerRadius(dp(17));
        b.setBackground(g);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(54));
        p.topMargin = dp(12);
        b.setOnClickListener(v -> tap.run());
        root.addView(b, p);
    }

    private void copyApps() {
        PackageManager pm = getPackageManager();
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> list = pm.queryIntentActivities(i, 0);
        List<String> lines = new ArrayList<>();
        for (ResolveInfo r : list) lines.add(r.loadLabel(pm) + " = " + r.activityInfo.packageName + "/" + r.activityInfo.name);
        Collections.sort(lines, String.CASE_INSENSITIVE_ORDER);
        StringBuilder sb = new StringBuilder(getString(R.string.app_name) + " app list:\n");
        for (String l : lines) sb.append(l).append('\n');
        ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("apps", sb.toString()));
        Toast.makeText(this, lines.size() + " apps copied. Paste them to Claude.", Toast.LENGTH_LONG).show();
    }
}
