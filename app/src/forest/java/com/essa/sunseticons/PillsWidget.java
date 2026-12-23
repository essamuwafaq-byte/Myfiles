package com.essa.sunseticons;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;
import android.widget.RemoteViews;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/** Four pills: weather now and tomorrow, today's steps, and a battery that fills up. */
public class PillsWidget extends AppWidgetProvider {
    static final String REFRESH = "com.essa.foresticons.REFRESH", TICK = "com.essa.foresticons.TICK";
    private static final int JOB = 8;

    private static PendingIntent send(Context c, String action, int code) {
        return PendingIntent.getBroadcast(c, code, new Intent(c, PillsWidget.class).setAction(action), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static RemoteViews views(Context c, int widthDp) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_pills);
        fill(c, v, widthDp);
        return v;
    }

    static void fill(Context c, RemoteViews v, int widthDp) {
        Weather w = Weather.saved(c);
        v.setImageViewResource(R.id.now_icon, w.nowIcon);
        v.setTextViewText(R.id.now_temp, w.ready ? w.now + "°" : "--°");
        v.setTextViewText(R.id.now_label, w.ready && w.old ? w.label.substring(3) : "Now");
        v.setImageViewResource(R.id.tom_icon, w.tomorrowIcon);
        v.setTextViewText(R.id.tom_temp, w.hasTomorrow ? w.tomorrow + "°" : "--°");
        int steps = Steps.today(c);
        v.setTextViewText(R.id.steps, steps >= 0 ? String.format(Locale.US, "%,d", steps) : Steps.allowed(c) ? "--" : "Allow");
        int level = level(c);
        v.setImageViewBitmap(R.id.battery, battery(c, level, Math.max(110, (widthDp - 12) / 2)));
        v.setContentDescription(R.id.battery, "Battery " + level + "%");
        PendingIntent tap = send(c, REFRESH, 3);
        for (int id : new int[] {R.id.now, R.id.tom, R.id.battery}) v.setOnClickPendingIntent(id, tap);
        v.setOnClickPendingIntent(R.id.steps_pill, Steps.allowed(c) ? tap
            : PendingIntent.getActivity(c, 4, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
    }

    /** The same number as in the status bar. */
    private static int level(Context c) {
        Intent i = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int now = i == null ? -1 : i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1), full = i == null ? 0 : i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        if (now < 0 || full <= 0) now = c.getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        else now = Math.round(now * 100f / full);
        return Math.max(0, Math.min(100, now));
    }

    /** Drawn as a picture, so the bolt and the number change color exactly where the fill crosses them. */
    private static Bitmap battery(Context c, int level, int widthDp) {
        float d = c.getResources().getDisplayMetrics().density, w = widthDp * d, h = 52 * d, x = w * level / 100f;
        Bitmap b = Bitmap.createBitmap(Math.round(w), Math.round(h), Bitmap.Config.ARGB_8888);
        Canvas g = new Canvas(b);
        Path pill = new Path();
        pill.addRoundRect(0, 0, w, h, h / 2, h / 2, Path.Direction.CW);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        p.setTextSize(20 * d);
        Path bolt = new Path();
        float[] at = {2, -10, -7, 2, -1, 2, -3, 10, 7, -3, 1, -3};
        for (int i = 0; i < at.length; i += 2) {
            float px = 28 * d + at[i] * d * .9f, py = h / 2 + at[i + 1] * d * .9f;
            if (i == 0) bolt.moveTo(px, py); else bolt.lineTo(px, py);
        }
        bolt.close();
        float base = h / 2 - (p.ascent() + p.descent()) / 2;
        for (int side = 0; side < 2; side++) {
            g.save();
            if (side == 0) g.clipRect(x, 0, w, h); else g.clipRect(0, 0, x, h);
            p.setColor(c.getColor(side == 0 ? R.color.dark : R.color.accent));
            g.drawPath(pill, p);
            p.setColor(c.getColor(side == 0 ? R.color.accent : R.color.dark));
            g.drawPath(bolt, p);
            p.setColor(c.getColor(side == 0 ? R.color.light : R.color.dark));
            g.drawText(level + "%", 46 * d, base, p);
            g.restore();
        }
        return b;
    }

    static void draw(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (Class<?> k : new Class<?>[] {PillsWidget.class, HomeWidget.class}) for (int id : m.getAppWidgetIds(new ComponentName(c, k))) {
            int w = m.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
            if (w <= 0) w = 360;
            m.updateAppWidget(id, k == HomeWidget.class ? HomeWidget.views(c, w) : views(c, w));
        }
    }

    private static boolean placed(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        return m.getAppWidgetIds(new ComponentName(c, PillsWidget.class)).length + m.getAppWidgetIds(new ComponentName(c, HomeWidget.class)).length > 0;
    }

    /** Weather about every 30 minutes. Steps and battery every 5, and never by waking the phone up. */
    private static void schedule(Context c) {
        JobScheduler s = c.getSystemService(JobScheduler.class);
        if (s.getPendingJob(JOB) == null) s.schedule(new JobInfo.Builder(JOB, new ComponentName(c, WeatherJob.class))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(30 * 60 * 1000L).setPersisted(true).build());
        tick(c);
    }

    private static void tick(Context c) {
        long five = 5 * 60 * 1000L;
        c.getSystemService(AlarmManager.class).setInexactRepeating(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + five, five, send(c, TICK, 5));
    }

    /** Draws again and brings the 5-minute updates back, which are lost when the phone stops the app. */
    static void restart(Context context) {
        Context c = context.getApplicationContext();
        if (!placed(c)) return;
        draw(c);
        tick(c);
        Steps.read(c, () -> draw(c));
    }

    private void refresh(Context c, boolean weather) {
        PendingResult r = goAsync();
        AtomicInteger left = new AtomicInteger(weather ? 2 : 1);
        Runnable done = () -> {
            try { draw(c); } finally { if (left.decrementAndGet() == 0) r.finish(); }
        };
        Steps.read(c, done);
        if (weather) new Thread(() -> {
            try { Weather.fetch(c); } catch (Exception e) { Log.w("ForestWeather", "fetch failed", e); }
            done.run();
        }).start();
    }

    @Override public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (REFRESH.equals(a) || TICK.equals(a)) { draw(c); refresh(c.getApplicationContext(), REFRESH.equals(a)); }
        else super.onReceive(c, i);
    }
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        draw(c);
        schedule(c);
        refresh(c.getApplicationContext(), Weather.age(c) > 20 * 60 * 1000L);
    }
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { draw(c); }
    @Override public void onDisabled(Context c) {
        if (placed(c)) return;
        c.getSystemService(JobScheduler.class).cancel(JOB);
        c.getSystemService(AlarmManager.class).cancel(send(c, TICK, 5));
    }
}
