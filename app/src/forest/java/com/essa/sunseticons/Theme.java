package com.essa.sunseticons;

import android.Manifest;
import android.content.Context;
import android.widget.RemoteViews;

/** What the green theme puts in the shared setup page. */
final class Theme {
    static final Class<?>[] WIDGETS = {TilesWidget.class, PillsWidget.class};
    static final String[] ADD = {"Add the clock", "Add weather, steps and battery"};
    static final int[] HEIGHTS = {150, 132};
    static RemoteViews preview(Context c, int i) {
        return i == 0 ? TilesWidget.views(c) : PillsWidget.views(c, c.getResources().getConfiguration().screenWidthDp - 38);
    }
    static void draw(Context c) { PillsWidget.draw(c); }
    static void restart(Context c) { TilesWidget.draw(c); PillsWidget.restart(c); }
    static String permission(Context c, Class<?> widget) {
        return widget == PillsWidget.class && !Steps.allowed(c) ? Manifest.permission.ACTIVITY_RECOGNITION : null;
    }
    static void permitted(MainActivity a) {
        Steps.read(a, () -> { a.showWidgets(); draw(a); });
    }
}
