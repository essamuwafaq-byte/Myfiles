package com.essa.sunseticons;

import android.content.Context;
import android.widget.RemoteViews;

/** Clock and pills in one widget, since launchers leave a wide gap between two. Updates come from PillsWidget. */
public class HomeWidget extends PillsWidget {
    static RemoteViews views(Context c, int widthDp) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_home);
        TilesWidget.fill(c, v);
        PillsWidget.fill(c, v, widthDp);
        return v;
    }
}
