package com.essa.sunseticons;

import android.app.AlertDialog;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.Log;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** One or two rows of apps, drawn from the icons installed on this phone, in white or in their own colors. */
public class AppsWidget extends AppWidgetProvider {
    private static final String FIRST = "com.instagram.android,com.facebook.katana,com.openai.chatgpt,com.google.android.apps.photos";
    private static final int[] CELL = {R.id.a0, R.id.a1, R.id.a2, R.id.a3, R.id.a4, R.id.a5, R.id.a6, R.id.a7, R.id.a8, R.id.a9}, IMAGE = {R.id.i0, R.id.i1, R.id.i2, R.id.i3, R.id.i4, R.id.i5, R.id.i6, R.id.i7, R.id.i8, R.id.i9}, NAME = {R.id.n0, R.id.n1, R.id.n2, R.id.n3, R.id.n4, R.id.n5, R.id.n6, R.id.n7, R.id.n8, R.id.n9};
    private static final Object LOCK = new Object();

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("apps", Context.MODE_PRIVATE); }
    static boolean colored(Context c) { return prefs(c).getBoolean("colored", false); }
    static void setColored(Context c, boolean on) { prefs(c).edit().putBoolean("colored", on).apply(); draw(c); }

    /** The chosen apps that are still on the phone, in order. */
    private static List<String> apps(Context c) {
        List<String> l = new ArrayList<>();
        for (String p : prefs(c).getString("list", FIRST).split(",")) if (!p.isEmpty() && c.getPackageManager().getLaunchIntentForPackage(p) != null) l.add(p);
        return l;
    }

    private static File file(Context c, String pkg, boolean colored) { return new File(c.getFilesDir(), pkg + (colored ? ".color.png" : ".white.png")); }

    static RemoteViews views(Context c) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_apps);
        List<String> l = apps(c);
        PackageManager pm = c.getPackageManager();
        boolean colored = colored(c);
        // Up to five make one row. More are split over two.
        int top = l.size() <= 5 ? l.size() : (l.size() + 1) / 2;
        v.setViewVisibility(R.id.row2, l.size() > 5 ? View.VISIBLE : View.GONE);
        for (int s = 0; s < 10; s++) {
            int i = s < 5 ? (s < top ? s : -1) : (s - 5 + top < l.size() ? s - 5 + top : -1);
            v.setViewVisibility(CELL[s], i < 0 ? View.GONE : View.VISIBLE);
            if (i < 0) continue;
            String p = l.get(i);
            Bitmap b = BitmapFactory.decodeFile(file(c, p, colored).getPath());
            if (b != null) { b.setDensity(c.getResources().getDisplayMetrics().densityDpi); v.setImageViewBitmap(IMAGE[s], b); }
            String name = p;
            try { name = pm.getApplicationLabel(pm.getApplicationInfo(p, 0)).toString(); } catch (PackageManager.NameNotFoundException ignored) { }
            v.setTextViewText(NAME[s], name);
            v.setOnClickPendingIntent(CELL[s], PendingIntent.getActivity(c, 100 + s, pm.getLaunchIntentForPackage(p), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        }
        return v;
    }

    static void draw(Context c) { AppWidgetManager.getInstance(c).updateAppWidget(new ComponentName(c, AppsWidget.class), views(c)); }

    /** Draws both versions of every chosen icon, off the main thread, and then the widget. */
    static void make(Context context, Runnable done) {
        Context c = context.getApplicationContext();
        new Thread(() -> {
            synchronized (LOCK) {
                boolean fresh = false;
                for (String p : apps(c)) try {
                    long changed = c.getPackageManager().getPackageInfo(p, 0).lastUpdateTime;
                    if (file(c, p, true).lastModified() > Math.max(changed, c.getPackageManager().getPackageInfo(c.getPackageName(), 0).lastUpdateTime) && file(c, p, false).exists()) continue;
                    Bitmap[] b = RealIcon.both(c, p, c.getPackageManager().getApplicationIcon(p));
                    save(c, b[0] != null ? b[0] : b[1], file(c, p, false));
                    save(c, b[1] != null ? b[1] : b[0], file(c, p, true));
                    fresh = true;
                } catch (Exception e) { Log.w("CobaltApps", "no icon: " + p, e); }
                draw(c);
                if (fresh && done != null) done.run();
            }
        }).start();
    }

    /** 46dp square, the logo as large as fits in 42. */
    private static void save(Context c, Bitmap m, File f) throws java.io.IOException {
        if (m == null) return;
        float d = c.getResources().getDisplayMetrics().density, k = Math.min(42 * d / m.getWidth(), 42 * d / m.getHeight()), w = m.getWidth() * k / 2, h = m.getHeight() * k / 2;
        int n = Math.round(46 * d);
        Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        new Canvas(b).drawBitmap(m, null, new RectF(n / 2f - w, n / 2f - h, n / 2f + w, n / 2f + h), new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG));
        try (FileOutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }

    /** Apps whose icon the packs leave as it is. */
    static Set<String> kept(Context c) { return new HashSet<>(prefs(c).getStringSet("kept", Collections.emptySet())); }

    static void keep(MainActivity a) {
        PackageManager pm = a.getPackageManager();
        List<String[]> all = new ArrayList<>();
        Set<String> seen = new HashSet<>(), on = kept(a);
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0))
            if (seen.add(r.activityInfo.packageName)) all.add(new String[] {r.loadLabel(pm).toString(), r.activityInfo.packageName});
        all.sort((x, y) -> on.contains(x[1]) != on.contains(y[1]) ? (on.contains(x[1]) ? -1 : 1) : x[0].compareToIgnoreCase(y[0]));
        String[] names = new String[all.size()];
        boolean[] ticks = new boolean[all.size()];
        for (int i = 0; i < names.length; i++) { names[i] = all.get(i)[0]; ticks[i] = on.contains(all.get(i)[1]); }
        new AlertDialog.Builder(a).setTitle("Tick apps that should keep their normal icon")
            .setMultiChoiceItems(names, ticks, (d, i, tick) -> { if (tick) on.add(all.get(i)[1]); else on.remove(all.get(i)[1]); })
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save", (d, i) -> {
                prefs(a).edit().putStringSet("kept", on).apply();
                Toast.makeText(a, "Saved. Now make the icons again", Toast.LENGTH_LONG).show();
            }).show();
    }

    /** A list to tick. The apps stand in the widget in the order they were ticked. */
    static void choose(MainActivity a) {
        PackageManager pm = a.getPackageManager();
        List<String[]> all = new ArrayList<>();
        Set<String> seen = new HashSet<>(Collections.singleton(a.getPackageName()));
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0))
            if (seen.add(r.activityInfo.packageName)) all.add(new String[] {r.loadLabel(pm).toString(), r.activityInfo.packageName});
        List<String> on = apps(a);
        // The chosen ones first, then by name.
        all.sort((x, y) -> {
            int i = on.indexOf(x[1]), j = on.indexOf(y[1]);
            return i >= 0 || j >= 0 ? Integer.compare(i < 0 ? 99 : i, j < 0 ? 99 : j) : x[0].compareToIgnoreCase(y[0]);
        });
        String[] names = new String[all.size()];
        boolean[] ticks = new boolean[all.size()];
        for (int i = 0; i < names.length; i++) { names[i] = all.get(i)[0]; ticks[i] = on.contains(all.get(i)[1]); }
        new AlertDialog.Builder(a).setTitle("Up to 10 apps, in the order you tick them")
            .setMultiChoiceItems(names, ticks, (d, i, tick) -> {
                on.remove(all.get(i)[1]);
                if (tick && on.size() >= 10) {
                    ticks[i] = false;
                    ((AlertDialog) d).getListView().setItemChecked(i, false);
                    Toast.makeText(a, "10 is the most", Toast.LENGTH_SHORT).show();
                } else if (tick) on.add(all.get(i)[1]);
            })
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save", (d, i) -> {
                prefs(a).edit().putString("list", String.join(",", on)).apply();
                a.showWidgets();
                make(a, () -> a.runOnUiThread(a::showWidgets));
            }).show();
    }

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        PendingResult r = goAsync();
        Context x = c.getApplicationContext();
        draw(x);
        new Thread(() -> { try { make(x, null); Thread.sleep(4000); } catch (InterruptedException ignored) { } finally { r.finish(); } }).start();
    }
}
