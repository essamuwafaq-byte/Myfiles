package com.essa.sunseticons;

import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.util.SizeF;
import android.widget.RemoteViews;
import java.util.HashMap;
import java.util.Map;

/** The gold pill: Baghdad now and tomorrow. Tap it to refresh. */
public class WeatherWidget extends AppWidgetProvider {
    static final String REFRESH = "com.essa.sunseticons.REFRESH";
    private static final int JOB = 7;

    static RemoteViews layout(Context c, int layout, Weather w, String note) {
        RemoteViews v = new RemoteViews(c.getPackageName(), layout);
        v.setTextViewText(R.id.now_temp, w.ready ? w.now + "°" : "--°");
        v.setTextViewText(R.id.now_label, note != null ? note : w.label);
        v.setImageViewResource(R.id.now_icon, w.nowIcon);
        v.setTextViewText(R.id.tom_temp, w.hasTomorrow ? w.tomorrow + "°" : "--°");
        v.setTextViewText(R.id.tom_label, "Tomorrow");
        v.setImageViewResource(R.id.tom_icon, w.tomorrowIcon);
        Intent i = new Intent(c, WeatherWidget.class).setAction(REFRESH);
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getBroadcast(c, 2, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        return v;
    }

    static void draw(Context c, String note) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        Weather w = Weather.saved(c);
        for (int id : m.getAppWidgetIds(new ComponentName(c, WeatherWidget.class))) {
            RemoteViews v;
            if (Build.VERSION.SDK_INT >= 31) {
                Map<SizeF, RemoteViews> sizes = new HashMap<>();
                sizes.put(new SizeF(120, 40), layout(c, R.layout.widget_weather_small, w, note));
                sizes.put(new SizeF(290, 112), layout(c, R.layout.widget_weather, w, note));
                v = new RemoteViews(sizes);
            } else {
                Bundle o = m.getAppWidgetOptions(id);
                boolean big = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT) >= 112 && o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) >= 290;
                v = layout(c, big ? R.layout.widget_weather : R.layout.widget_weather_small, w, note);
            }
            m.updateAppWidget(id, v);
        }
    }

    static void schedule(Context c) {
        JobScheduler s = c.getSystemService(JobScheduler.class);
        if (s.getPendingJob(JOB) != null) return;
        s.schedule(new JobInfo.Builder(JOB, new ComponentName(c, WeatherJob.class))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(30 * 60 * 1000L).setPersisted(true).build());
    }

    private void load(Context c) {
        PendingResult r = goAsync();
        new Thread(() -> {
            try { Weather.fetch(c); } catch (Exception e) { Log.w("OutlineWeather", "fetch failed", e); }
            try { draw(c, null); } finally { r.finish(); }
        }).start();
    }

    @Override public void onReceive(Context c, Intent i) {
        if (REFRESH.equals(i.getAction())) { draw(c, "Updating"); load(c.getApplicationContext()); }
        else super.onReceive(c, i);
    }
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        draw(c, null);
        schedule(c);
        if (Weather.age(c) > 20 * 60 * 1000L) load(c.getApplicationContext());
    }
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { draw(c, null); }
    @Override public void onDisabled(Context c) { c.getSystemService(JobScheduler.class).cancel(JOB); }
}
