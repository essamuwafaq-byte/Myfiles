package com.essa.sunseticons;

import android.Manifest;
import android.content.Context;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.RemoteViews;

/** What the cobalt theme puts in the shared setup page. */
final class Theme {
    static final Class<?>[] WIDGETS = {DialsWidget.class, AppsWidget.class};
    static final String[] ADD = {"Add the clock", "Add the app icons"};
    static final int[] HEIGHTS = {306, 78};
    static RemoteViews preview(Context c, int i) { return i == 0 ? DialsWidget.views(c) : AppsWidget.views(c); }
    static void draw(Context c) { DialsWidget.draw(c); }
    static void restart(Context c) {
        DialsWidget.restart(c);
        AppsWidget.make(c, c instanceof MainActivity ? () -> ((MainActivity) c).runOnUiThread(((MainActivity) c)::showWidgets) : null);
    }
    static void extra(MainActivity a) {
        a.button("Choose the apps", false, () -> AppsWidget.choose(a));
        a.button(name(a), false, () -> {
            AppsWidget.setColored(a, !AppsWidget.colored(a));
            for (int i = 0; i < a.root.getChildCount(); i++) if (a.root.getChildAt(i) instanceof Button) {
                Button b = (Button) a.root.getChildAt(i);
                if (b.getText().toString().startsWith("App icons: ")) b.setText(name(a));
            }
            a.showWidgets();
        });
        a.button("Make icons for all my apps: white", true, () -> PackMaker.start(a, false));
        a.button("Make icons for all my apps: colored", true, () -> PackMaker.start(a, true));
        a.button("Check and fix the icons", false, () -> a.startActivity(new android.content.Intent(a, CheckActivity.class)));
    }
    static String pack(Context c) { return "Cobalt White or Cobalt Color"; }
    private static String name(Context c) { return AppsWidget.colored(c) ? "App icons: colored (tap for white)" : "App icons: white (tap for colored)"; }
    static String permission(Context c, Class<?> widget) {
        return widget == DialsWidget.class && !Steps.allowed(c) ? Manifest.permission.ACTIVITY_RECOGNITION : null;
    }
    static void permitted(MainActivity a) { Steps.read(a, () -> { a.showWidgets(); draw(a); }); }
}
