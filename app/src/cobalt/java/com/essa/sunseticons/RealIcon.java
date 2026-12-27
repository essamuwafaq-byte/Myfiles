package com.essa.sunseticons;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import java.util.HashMap;
import java.util.Map;

/** Reads the shape of an installed app's own icon, so it can be drawn in one color. */
final class RealIcon {
    private static final int N = 432;

    private static final Map<String, Integer> SYMBOLS = new HashMap<>();
    static {
        SYMBOLS.put("com.oneplus.calculator", R.drawable.s_calculator);
        SYMBOLS.put("com.oplus.camera", R.drawable.s_camera);
        SYMBOLS.put("com.oneplus.deskclock", R.drawable.s_clock);
        SYMBOLS.put("com.oneplus.backuprestore", R.drawable.s_arrows_left_right);
        SYMBOLS.put("net.oneplus.forums", R.drawable.s_chats);
        SYMBOLS.put("com.coloros.compass2", R.drawable.s_compass);
        SYMBOLS.put("andes.oplus.documentsreader", R.drawable.s_files);
        SYMBOLS.put("com.oplus.games", R.drawable.s_game_controller);
        SYMBOLS.put("com.heytap.browser", R.drawable.s_globe);
        SYMBOLS.put("com.oplus.consumerIRApp", R.drawable.s_device_mobile_speaker);
        SYMBOLS.put("com.oneplus.filemanager", R.drawable.s_folder);
        SYMBOLS.put("com.oneplus.note", R.drawable.s_note_pencil);
        SYMBOLS.put("com.coloros.ocrscanner", R.drawable.s_scan);
        SYMBOLS.put("com.oneplus.gallery", R.drawable.s_image);
        SYMBOLS.put("com.oneplus.soundrecorder", R.drawable.s_microphone);
        SYMBOLS.put("com.oplus.themestore", R.drawable.s_paint_brush);
        SYMBOLS.put("com.coloros.translate", R.drawable.s_translate);
        SYMBOLS.put("com.coloros.video", R.drawable.s_film_strip);
        SYMBOLS.put("net.oneplus.weather", R.drawable.s_cloud_sun);
        SYMBOLS.put("com.oneplus.brickmode", R.drawable.s_moon_stars);
        SYMBOLS.put("com.android.settings", R.drawable.s_gear_six);
    }

    static final int AUTO = 0, OWN_SHAPE = 5, WHOLE = 6, NORMAL = 9;
    /** What the check page offers, in this order. 1 to 4 are the single ways of finding the logo. */
    static final int[] CHOICES = {AUTO, 1, 2, 3, 4, OWN_SHAPE, WHOLE, NORMAL};

    static int mode(Context c, String pkg) {
        // This one is too crowded to come out in any version.
        return c.getSharedPreferences("icons", Context.MODE_PRIVATE).getInt(pkg, pkg.equals("com.asiacell.asiacellodp") ? NORMAL : AUTO);
    }
    static void setMode(Context c, String pkg, int mode) {
        c.getSharedPreferences("icons", Context.MODE_PRIVATE).edit().putInt(pkg, mode).apply();
        AppsWidget.forget(c, pkg);
    }

    /** The logo twice, in white and in its own colors, the way the person chose for this app. */
    static Bitmap[] both(Context c, String pkg, Drawable icon) {
        Bitmap[] b = both(c, pkg, icon, mode(c, pkg));
        return b != null ? b : both(c, pkg, icon, AUTO);
    }

    /** Null when this version does not exist for the icon. Either of the two pictures can be null as well. */
    static Bitmap[] both(Context c, String pkg, Drawable icon, int mode) {
        int[] full = whole(icon), shape = null;
        if (mode == NORMAL) { Bitmap b = crop(Logo.alpha(full), full); return new Bitmap[] {b, b}; }
        if (mode == WHOLE) {
            int[] a = Logo.alpha(full);
            if (Logo.filled(a, N)) return null;
            return new Bitmap[] {crop(a, null), crop(a, Colors.paint(full, a, a, N, false, false))};
        }
        int[] found = Logo.find(full, N, mode >= 1 && mode <= 4 ? mode - 1 : -1);
        if (found == null) return null;
        // The phone's own apps have shaded icons that do not survive in one color. They get a plain symbol.
        Integer id = mode == AUTO ? SYMBOLS.get(pkg) : null;
        if (id != null) shape = Logo.alpha(pixels(c.getDrawable(id)));
        else if ((mode == AUTO || mode == OWN_SHAPE) && Build.VERSION.SDK_INT >= 33 && icon instanceof AdaptiveIconDrawable && ((AdaptiveIconDrawable) icon).getMonochrome() != null) {
            shape = Logo.alpha(pixels(((AdaptiveIconDrawable) icon).getMonochrome()));
            if (Logo.filled(shape, N) || crop(shape, null) == null) shape = null;
        }
        if (mode == OWN_SHAPE && shape == null) return null;
        boolean plain = mode == OWN_SHAPE || id == null && shape != null && Colors.plain(full, shape);
        if (shape == null) shape = found;
        int[] color = Colors.paint(full, found, shape, N, id != null, plain);
        return new Bitmap[] {crop(shape, null), crop(Logo.alpha(color), color)};
    }

    /** The icon as a launcher shows it: the middle 72 of 108 parts, with round corners. */
    private static int[] whole(Drawable icon) {
        if (!(icon instanceof AdaptiveIconDrawable)) return pixels(icon);
        AdaptiveIconDrawable a = (AdaptiveIconDrawable) icon;
        int[] p = new int[N * N];
        Bitmap both = Bitmap.createBitmap(N, N, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(both);
        for (Drawable d : new Drawable[] {a.getBackground(), a.getForeground()}) if (d != null) { d.setBounds(0, 0, N, N); d.draw(c); }
        both.getPixels(p, 0, N, 0, 0, N, N);
        float r = N / 3f;
        for (int i = 0; i < p.length; i++) {
            double x = Math.abs(i % N - N / 2f) / r, y = Math.abs(i / N - N / 2f) / r;
            if (x * x * x * x + y * y * y * y > 1) p[i] = 0;
        }
        return p;
    }

    private static int[] pixels(Drawable d) {
        Bitmap b = Bitmap.createBitmap(N, N, Bitmap.Config.ARGB_8888);
        d = d.getConstantState() == null ? d : d.getConstantState().newDrawable().mutate();
        d.setBounds(0, 0, N, N);
        d.draw(new Canvas(b));
        int[] p = new int[N * N];
        b.getPixels(p, 0, N, 0, 0, N, N);
        return p;
    }

    private static Bitmap crop(int[] a, int[] color) {
        int l = N, t = N, r = -1, b = -1;
        for (int i = 0; i < a.length; i++) if (a[i] > 90) { int x = i % N, y = i / N; l = Math.min(l, x); r = Math.max(r, x); t = Math.min(t, y); b = Math.max(b, y); }
        if (r - l < N / 18 && b - t < N / 18) return null;
        int[] w = new int[a.length];
        for (int i = 0; i < a.length; i++) w[i] = color == null ? a[i] << 24 | 0xFFFFFF : color[i];
        Bitmap m = Bitmap.createBitmap(Bitmap.createBitmap(w, N, N, Bitmap.Config.ARGB_8888), l, t, r - l + 1, b - t + 1);
        // Kept no larger than it is ever drawn.
        while (Math.max(m.getWidth(), m.getHeight()) > 340) m = Bitmap.createScaledBitmap(m, Math.max(1, m.getWidth() / 2), Math.max(1, m.getHeight() / 2), true);
        m.setHasMipMap(true);
        return m;
    }
}
