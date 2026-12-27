package com.essa.sunseticons;

import android.content.Context;
import android.widget.RemoteViews;

/** What the wine theme puts in the shared setup page. */
final class Theme {
    static final Class<?>[] WIDGETS = {ClockWidget.class, WeatherWidget.class};
    static final String[] ADD = {"Add the clock", "Add the weather"};
    static final int[] HEIGHTS = {168, 124};
    static RemoteViews preview(Context c, int i) {
        return i == 0 ? ClockWidget.views(c) : WeatherWidget.layout(c, R.layout.widget_weather, Weather.saved(c), null);
    }
    static void draw(Context c) { WeatherWidget.draw(c, null); }
    static void restart(Context c) { draw(c); }
    static String pack(Context c) { return c.getString(R.string.app_name); }
    static void extra(MainActivity a) { }
    static String permission(Context c, Class<?> widget) { return null; }
    static void permitted(MainActivity a) { }
}
