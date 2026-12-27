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

    /** The icon as it is, plate and all, for apps the person wants left alone. */
    static Bitmap original(Drawable icon) { int[] p = whole(icon); return crop(Logo.alpha(p), p); }

    /** The logo twice: in white, and in its own colors. Either can be null. */
    static Bitmap[] both(Context c, String pkg, Drawable icon) {
        int[] full = whole(icon), found = Logo.find(full, N), shape = null;
        // The phone's own apps have shaded icons that do not survive in one color. They get a plain symbol.
        Integer id = SYMBOLS.get(pkg);
        if (id != null) shape = Logo.alpha(pixels(c.getDrawable(id)));
        else if (Build.VERSION.SDK_INT >= 33 && icon instanceof AdaptiveIconDrawable && ((AdaptiveIconDrawable) icon).getMonochrome() != null) {
            shape = Logo.alpha(pixels(((AdaptiveIconDrawable) icon).getMonochrome()));
            if (Logo.filled(shape, N) || crop(shape, null) == null) shape = null;
        }
        boolean plain = id == null && shape != null && Colors.plain(full, shape);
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
