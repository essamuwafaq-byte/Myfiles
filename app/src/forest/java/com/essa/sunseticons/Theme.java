package com.essa.sunseticons;

import android.Manifest;
import android.content.Context;
import android.widget.RemoteViews;

/** What the green theme puts in the shared setup page. */
final class Theme {
    static final Class<?>[] WIDGETS = {HomeWidget.class};
    static final String[] ADD = {"Add the widget"};
    static final int[] HEIGHTS = {276};
    static RemoteViews preview(Context c, int i) {
        return HomeWidget.views(c, c.getResources().getConfiguration().screenWidthDp - 38);
    }
    static void draw(Context c) { PillsWidget.draw(c); }
    static void restart(Context c) { TilesWidget.draw(c); PillsWidget.restart(c); }
    static String pack(Context c) { return c.getString(R.string.app_name); }
    static void extra(MainActivity a) { }
    static String permission(Context c, Class<?> widget) {
        return !Steps.allowed(c) ? Manifest.permission.ACTIVITY_RECOGNITION : null;
    }
    static void permitted(MainActivity a) {
        Steps.read(a, () -> { a.showWidgets(); draw(a); });
    }
}
