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
    private FrameLayout weather;
    private LinearLayout root;

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        GradientDrawable ground = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {0xFFB4405A, 0xFF78233C});
        getWindow().setStatusBarColor(0xFFB4405A);
        getWindow().setNavigationBarColor(0xFF78233C);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackground(ground);
        scroll.setFillViewport(true);
        scroll.setFitsSystemWindows(true);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(19), dp(24), dp(19), dp(24));
        scroll.addView(root);

        FrameLayout clock = new FrameLayout(this);
        clock.addView(ClockWidget.views(this).apply(this, clock));
        root.addView(clock, new LinearLayout.LayoutParams(-1, dp(168)));
        weather = new FrameLayout(this);
        root.addView(weather, new LinearLayout.LayoutParams(-1, dp(124)));
        showWeather();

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
        button("2. Add the clock", true, () -> pin(ClockWidget.class));
        button("3. Add the weather", true, () -> pin(WeatherWidget.class));
        text("4. For the icons, long-press your home screen, then Wallpapers & style > Icons > Outline Icons.");
        button("Copy my app list", false, this::copyApps);
        text("If an app has no matching icon, tap this and paste the list to Claude.\nWeather data by Open-Meteo.com");
        setContentView(scroll);

        if (Weather.age(this) > 20 * 60 * 1000L) new Thread(() -> {
            try { Weather.fetch(this); } catch (Exception ignored) { }
            runOnUiThread(() -> { showWeather(); WeatherWidget.draw(this, null); });
        }).start();
    }

    private void showWeather() {
        weather.removeAllViews();
        weather.addView(WeatherWidget.layout(this, R.layout.widget_weather, Weather.saved(this), null).apply(this, weather));
    }

    private void pin(Class<?> widget) {
        AppWidgetManager m = getSystemService(AppWidgetManager.class);
        if (!m.isRequestPinAppWidgetSupported() || !m.requestPinAppWidget(new ComponentName(this, widget), null, null))
            Toast.makeText(this, "Long-press your home screen > Widgets > Outline Icons", Toast.LENGTH_LONG).show();
    }

    private void text(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(15);
        t.setTextColor(getColor(R.color.cream));
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(8), dp(14), dp(8), 0);
        root.addView(t);
    }

    private void button(String s, boolean gold, Runnable tap) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(17);
        b.setStateListAnimator(null);
        b.setTextColor(getColor(gold ? R.color.wine : R.color.cream));
        GradientDrawable g = new GradientDrawable();
        if (gold) g.setColor(getColor(R.color.gold)); else { g.setColor(0); g.setStroke(dp(2), getColor(R.color.cream)); }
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
        StringBuilder sb = new StringBuilder("Outline Icons app list:\n");
        for (String l : lines) sb.append(l).append('\n');
        ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("apps", sb.toString()));
        Toast.makeText(this, lines.size() + " apps copied. Paste them to Claude.", Toast.LENGTH_LONG).show();
    }
}
