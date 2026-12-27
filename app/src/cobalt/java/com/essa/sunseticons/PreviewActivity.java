package com.essa.sunseticons;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Shows design 137 with the real icons of the apps on this phone. Changes nothing. */
public class PreviewActivity extends Activity {
    private static final int CREAM = 0xFFFFF3E2, CORAL = 0xFFFF6B4A, NAVY = 0xFF101F5C, BLUE = 0xFF2447B8;
    private static final String[] HOME = {"com.instagram.android", "com.facebook.katana", "com.openai.chatgpt", "com.google.android.apps.photos",
        "com.truecaller", "com.whatsapp", "com.brave.browser", "app.morphe.android.youtube"};
    private static final String[] STYLES = {"One color", "Ringed", "Original"};

    private static final class App { String pkg, name; Drawable icon; Bitmap shape; }
    private final List<App> home = new ArrayList<>(), rest = new ArrayList<>();
    private int style;
    private Screen screen;
    private final TextView[] tabs = new TextView[3];

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(BLUE));
        if (android.os.Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        getWindow().setNavigationBarColor(0);
        if (android.os.Build.VERSION.SDK_INT >= 29) getWindow().setNavigationBarContrastEnforced(false);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(BLUE);
        ScrollView scroll = new ScrollView(this);
        screen = new Screen(this);
        scroll.addView(screen);
        root.addView(scroll);
        View top = new View(this);
        top.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {0xFF1C3A9E, 0xE61C3A9E, 0x001C3A9E}));
        root.addView(top, new FrameLayout.LayoutParams(-1, dp(58), Gravity.TOP));
        LinearLayout bar = new LinearLayout(this);
        GradientDrawable g = new GradientDrawable();
        g.setColor(NAVY); g.setCornerRadius(dp(26)); g.setStroke(dp(1), 0x55FFF3E2);
        bar.setBackground(g);
        bar.setPadding(dp(4), dp(4), dp(4), dp(4));
        for (int i = 0; i < 3; i++) {
            int n = i;
            TextView t = tabs[i] = new TextView(this);
            t.setText(STYLES[i]); t.setTextSize(15); t.setGravity(Gravity.CENTER);
            t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            t.setOnClickListener(v -> { style = n; tabs(); screen.invalidate(); });
            bar.addView(t, new LinearLayout.LayoutParams(0, -1, 1));
        }
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, dp(52), Gravity.BOTTOM);
        p.setMargins(dp(20), 0, dp(20), dp(40));
        root.addView(bar, p);
        setContentView(root);
        tabs();
        new Thread(this::load).start();
    }

    private void tabs() {
        for (int i = 0; i < 3; i++) {
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(22)); g.setColor(i == style ? CORAL : 0);
            tabs[i].setBackground(g);
            tabs[i].setTextColor(i == style ? NAVY : CREAM);
            tabs[i].setSelected(i == style);
        }
    }

    private void load() {
        PackageManager pm = getPackageManager();
        List<App> all = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            String pkg = r.activityInfo.packageName;
            if (pkg.equals(getPackageName()) || !seen.add(pkg)) continue;
            try {
                App a = new App();
                a.pkg = pkg;
                a.name = r.loadLabel(pm).toString();
                a.icon = r.activityInfo.loadIcon(pm);
                all.add(a);
            } catch (RuntimeException e) { Log.w("Cobalt", "no icon: " + pkg, e); }
        }
        all.parallelStream().forEach(a -> {
            try {
                a.shape = RealIcon.symbol(this, a.pkg);
                if (a.shape == null) a.shape = RealIcon.shape(a.icon);
            } catch (RuntimeException e) { Log.w("Cobalt", "no shape: " + a.pkg, e); }
        });
        Collections.sort(all, (x, y) -> x.name.compareToIgnoreCase(y.name));
        List<App> first = new ArrayList<>();
        for (String h : HOME) {
            App hit = null;
            for (App a : all) if (a.pkg.equals(h)) hit = a;
            first.add(hit);
        }
        all.removeAll(first);
        for (int i = 0; i < 8; i++) if (first.get(i) == null && !all.isEmpty()) first.set(i, all.remove(0));
        first.removeIf(a -> a == null);
        runOnUiThread(() -> { home.addAll(first); rest.addAll(all); screen.requestLayout(); screen.invalidate(); });
    }

    /** Everything is placed on a 412 wide sheet, as in the design. */
    private final class Screen extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Typeface bold = Typeface.create(Typeface.DEFAULT, Typeface.BOLD), mid = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        private Canvas c;

        Screen(Context x) { super(x); }

        @Override protected void onMeasure(int w, int h) {
            int width = MeasureSpec.getSize(w);
            setMeasuredDimension(width, Math.round(width / 412f * (960 + (rest.size() + 4) / 5 * 94 + 110)));
        }

        private void fill(int color) { p.setStyle(Paint.Style.FILL); p.setColor(color); }
        private void round(float x, float y, float w, float h, float r, int color) { fill(color); c.drawRoundRect(x, y, x + w, y + h, r, r, p); }
        private void circle(float x, float y, float r, int color) { fill(color); c.drawCircle(x, y, r, p); }
        private void text(String s, float x, float y, float size, int color, Typeface f, Paint.Align a) {
            fill(color); p.setTypeface(f); p.setTextSize(size); p.setTextAlign(a); c.drawText(s, x, y, p);
        }
        private void arc(float x, float y, float part, int color) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(5); p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(0xFF2B3C86); c.drawCircle(x, y, 38, p);
            p.setColor(color); c.drawArc(new RectF(x - 38, y - 38, x + 38, y + 38), -90, 360 * part, false, p);
        }

        private void icon(App a, float x, float y, float label, boolean dock) {
            int color = dock ? CORAL : CREAM;
            if (style == 0 && a.shape != null) {
                float k = Math.min(42f / a.shape.getWidth(), 42f / a.shape.getHeight()), w = a.shape.getWidth() * k, h = a.shape.getHeight() * k;
                p.setColor(0xFF000000);
                p.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
                c.drawBitmap(a.shape, null, new RectF(x - w / 2, y - h / 2, x + w / 2, y + h / 2), p);
                p.setColorFilter(null);
            } else {
                float r = style == 1 ? 23.5f : 27;
                if (style == 1) circle(x, y, 28.5f, color);
                c.save();
                Path cut = new Path();
                cut.addCircle(x, y, r, Path.Direction.CW);
                c.clipPath(cut);
                if (a.icon instanceof AdaptiveIconDrawable) {
                    AdaptiveIconDrawable d = (AdaptiveIconDrawable) a.icon;
                    float s = r * 1.5f;
                    for (Drawable l : new Drawable[] {d.getBackground(), d.getForeground()}) layer(l, x, y, s);
                } else { fill(CREAM); c.drawCircle(x, y, r, p); layer(a.icon, x, y, r * .78f); }
                c.restore();
            }
            if (label > 0) {
                String n = a.name;
                p.setTypeface(mid); p.setTextSize(12);
                int fit = p.breakText(n, true, 74, null);
                text(fit < n.length() ? n.substring(0, Math.max(1, fit - 1)).trim() + "…" : n, x, y + label, 12, CREAM, mid, Paint.Align.CENTER);
            }
        }
        private void layer(Drawable d, float x, float y, float s) {
            if (d == null) return;
            c.save();
            c.translate(x - s, y - s);
            c.scale(s / 100, s / 100);
            d.setBounds(0, 0, 200, 200);
            d.draw(c);
            c.restore();
        }

        @Override protected void onDraw(Canvas canvas) {
            c = canvas;
            float k = getWidth() / 412f, end = getHeight() / k;
            c.save();
            c.scale(k, k);
            fill(BLUE); c.drawRect(0, 0, 412, end, p);
            circle(412, 0, 330, 0xFF2F56D0);
            circle(0, 906, 346, 0xFF1C3A9E);
            Date now = new Date();
            round(18, 92, 182, 150, 75, CREAM);
            round(212, 92, 182, 150, 75, CORAL);
            text(new SimpleDateFormat("hh", Locale.US).format(now), 109, 197, 84, NAVY, bold, Paint.Align.CENTER);
            text(new SimpleDateFormat("mm", Locale.US).format(now), 303, 197, 84, NAVY, bold, Paint.Align.CENTER);
            text(new SimpleDateFormat("EEEE d MMMM", Locale.US).format(now), 206, 276, 17, CREAM, mid, Paint.Align.CENTER);
            float[] at = {66, 159, 253, 346};
            String[] v = {"12°", "18°", "3,812", "62%"}, l = {"Now", "Tomorrow", "Steps", "Battery"};
            int[] g = {R.drawable.w_moon, R.drawable.w_sun, 0, R.drawable.w_bolt};
            for (int i = 0; i < 4; i++) {
                circle(at[i], 358, 42, NAVY);
                if (i > 1) arc(at[i], 358, i == 2 ? .48f : .62f, i == 2 ? CREAM : CORAL);
                Drawable d = getDrawable(i == 2 ? R.drawable.w_steps : g[i]).mutate();
                d.setTint(i == 2 ? CREAM : CORAL);
                layer(d, at[i], 345, 11);
                text(v[i], at[i], 379, i < 2 ? 18 : 14.5f, CREAM, bold, Paint.Align.CENTER);
                text(l[i], at[i], 424, 13, CREAM, mid, Paint.Align.CENTER);
            }
            round(18, 522, 376, 54, 27, NAVY);
            text("Search", 48, 555.5f, 16, CREAM, mid, Paint.Align.LEFT);
            round(147, 733, 118, 32, 16, NAVY);
            text("Find & Ask", 206, 754, 13.5f, CREAM, mid, Paint.Align.CENTER);
            float[] row = {50, 128, 284, 362, 89, 167, 245, 323};
            for (int i = 0; i < home.size(); i++) icon(home.get(i), row[i], i < 4 ? 650 : 828, i < 4 ? 48 : 0, i > 3);
            if (!rest.isEmpty()) text("All your apps", 20, 936, 19, CREAM, bold, Paint.Align.LEFT);
            for (int i = 0; i < rest.size(); i++) icon(rest.get(i), 50 + i % 5 * 78, 988 + i / 5 * 94, 44, false);
            c.restore();
        }
    }
}
