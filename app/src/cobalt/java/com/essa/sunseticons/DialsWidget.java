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
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.AlarmClock;
import android.util.Log;
import android.widget.RemoteViews;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/** Hour and minutes in two capsules, and four dials: weather now, weather tomorrow, steps, battery. */
public class DialsWidget extends AppWidgetProvider {
    static final String REFRESH = "com.essa.cobalticons.REFRESH", TICK = "com.essa.cobalticons.TICK";
    private static final int JOB = 9, GOAL = 8000;

    private static PendingIntent send(Context c, String action, int code) {
        return PendingIntent.getBroadcast(c, code, new Intent(c, DialsWidget.class).setAction(action), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static RemoteViews views(Context c) {
        Weather w = Weather.saved(c);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_dials);
        int light = c.getColor(R.color.light), accent = c.getColor(R.color.accent), steps = Steps.today(c), level = level(c);
        v.setImageViewBitmap(R.id.now, dial(c, w.nowIcon, accent, w.ready ? w.now + "°" : "--°", -1, 0));
        v.setTextViewText(R.id.now_label, w.ready && w.old ? w.label.substring(3) : "Now");
        v.setImageViewBitmap(R.id.tom, dial(c, w.tomorrowIcon, accent, w.hasTomorrow ? w.tomorrow + "°" : "--°", -1, 0));
        v.setImageViewBitmap(R.id.steps, dial(c, R.drawable.w_steps, light, steps >= 0 ? String.format(Locale.US, "%,d", steps) : Steps.allowed(c) ? "--" : "Allow", Math.max(0, steps) / (float) GOAL, light));
        v.setImageViewBitmap(R.id.battery, dial(c, R.drawable.w_bolt, accent, level + "%", level / 100f, accent));
        v.setContentDescription(R.id.battery, "Battery " + level + "%");
        v.setContentDescription(R.id.steps, steps >= 0 ? steps + " steps" : "Steps");
        PendingIntent tap = send(c, REFRESH, 3);
        for (int id : new int[] {R.id.now, R.id.tom, R.id.battery}) v.setOnClickPendingIntent(id, tap);
        v.setOnClickPendingIntent(R.id.steps, Steps.allowed(c) ? tap
            : PendingIntent.getActivity(c, 4, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        v.setOnClickPendingIntent(R.id.clock, PendingIntent.getActivity(c, 1, new Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        return v;
    }

    /** One dial, 84dp. part below 0 draws no ring. */
    private static Bitmap dial(Context c, int icon, int tint, String text, float part, int ring) {
        float d = c.getResources().getDisplayMetrics().density;
        Bitmap b = Bitmap.createBitmap(Math.round(84 * d), Math.round(84 * d), Bitmap.Config.ARGB_8888);
        b.setDensity(c.getResources().getDisplayMetrics().densityDpi);
        Canvas g = new Canvas(b);
        g.scale(d, d);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(c.getColor(R.color.dark));
        g.drawCircle(42, 42, 42, p);
        if (part >= 0) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(5); p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(0xFF2B3C86);
            g.drawCircle(42, 42, 38, p);
            p.setColor(ring);
            if (part > .005f) g.drawArc(new RectF(4, 4, 80, 80), -90, 360 * Math.min(1, part), false, p);
            p.setStyle(Paint.Style.FILL);
        }
        Drawable i = c.getDrawable(icon).mutate();
        i.setTint(tint);
        g.save();
        g.translate(31, 17);
        g.scale(.11f, .11f);
        i.setBounds(0, 0, 200, 200);
        i.draw(g);
        g.restore();
        p.setColor(c.getColor(R.color.light));
        p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        p.setTextAlign(Paint.Align.CENTER);
        float size = part < 0 ? 19 : 16;
        p.setTextSize(size);
        while (p.measureText(text) > (part < 0 ? 70 : 60) && size > 9) p.setTextSize(size -= .5f);
        g.drawText(text, 42 + (text.endsWith("°") ? 2 : 0), 62, p);
        return b;
    }

    /** The same number as in the status bar. */
    private static int level(Context c) {
        Intent i = c.getApplicationContext() == null ? null : c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int now = i == null ? -1 : i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1), full = i == null ? 0 : i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        if (now < 0 || full <= 0) now = c.getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        else now = Math.round(now * 100f / full);
        return Math.max(0, Math.min(100, now));
    }

    static void draw(Context c) { AppWidgetManager.getInstance(c).updateAppWidget(new ComponentName(c, DialsWidget.class), views(c)); }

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
        if (AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c, DialsWidget.class)).length == 0) return;
        draw(c);
        tick(c);
        Steps.read(c, () -> draw(c));
    }

    private void refresh(Context c, boolean weather) {
        PendingResult r = goAsync();
        AtomicInteger left = new AtomicInteger(weather ? 2 : 1);
        Runnable done = () -> { try { draw(c); } finally { if (left.decrementAndGet() == 0) r.finish(); } };
        Steps.read(c, done);
        if (weather) new Thread(() -> {
            try { Weather.fetch(c); } catch (Exception e) { Log.w("CobaltWeather", "fetch failed", e); }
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
        c.getSystemService(JobScheduler.class).cancel(JOB);
        c.getSystemService(AlarmManager.class).cancel(send(c, TICK, 5));
    }
}
