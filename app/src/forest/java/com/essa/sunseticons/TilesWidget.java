package com.essa.sunseticons;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.provider.AlarmClock;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.widget.RemoteViews;

/** A tile for each digit. Hours and minutes are TextClocks spaced so each digit lands on its own tile. */
public class TilesWidget extends AppWidgetProvider {
    static RemoteViews views(Context c) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_tiles);
        fill(c, v);
        return v;
    }
    static void fill(Context c, RemoteViews v) {
        float size = digits(c);
        v.setTextViewTextSize(R.id.hours, TypedValue.COMPLEX_UNIT_PX, size);
        v.setTextViewTextSize(R.id.minutes, TypedValue.COMPLEX_UNIT_PX, size);
        Intent i = new Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 1, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
    }
    /** The text size at which two digits of the phone's own font stand 56dp apart, like the tiles. */
    private static float digits(Context c) {
        float d = c.getResources().getDisplayMetrics().density;
        Paint p = new Paint();
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        p.setFontFeatureSettings("tnum");
        p.setLetterSpacing(.45f);
        p.setTextSize(100);
        float apart = p.measureText("0000000000") / 10;
        return Math.max(40 * d, Math.min(58 * d, 56 * d * 100 / apart));
    }
    static void draw(Context c) {
        AppWidgetManager.getInstance(c).updateAppWidget(new ComponentName(c, TilesWidget.class), views(c));
    }
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) m.updateAppWidget(id, views(c));
    }
}
