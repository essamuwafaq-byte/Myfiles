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

    /** The phone's own apps have shaded icons that do not survive in one color. They get a plain symbol. */
    static Bitmap symbol(Context c, String pkg) {
        Integer id = SYMBOLS.get(pkg);
        return id == null ? null : crop(Logo.alpha(pixels(c.getDrawable(id))));
    }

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

    /** A white picture of the logo, cropped to its edges. The app's own one-color icon when it has one. */
    static Bitmap shape(Drawable icon) {
        if (icon instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable a = (AdaptiveIconDrawable) icon;
            if (Build.VERSION.SDK_INT >= 33 && a.getMonochrome() != null) {
                int[] p = pixels(a.getMonochrome());
                int[] m = Logo.alpha(p);
                Bitmap b = Logo.filled(m, N) ? null : crop(m);
                if (b != null) return b;
            }
            int[] p = new int[N * N];
            Bitmap both = Bitmap.createBitmap(N, N, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(both);
            for (Drawable d : new Drawable[] {a.getBackground(), a.getForeground()}) if (d != null) { d.setBounds(0, 0, N, N); d.draw(c); }
            both.getPixels(p, 0, N, 0, 0, N, N);
            // Launchers show the middle 72 of 108 parts, with round corners. Clear what they cut away.
            float r = N / 3f;
            for (int i = 0; i < p.length; i++) {
                double x = Math.abs(i % N - N / 2f) / r, y = Math.abs(i / N - N / 2f) / r;
                if (x * x * x * x + y * y * y * y > 1) p[i] = 0;
            }
            return crop(Logo.find(p, N));
        }
        return crop(Logo.find(pixels(icon), N));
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

    private static Bitmap crop(int[] a) {
        int l = N, t = N, r = -1, b = -1;
        for (int i = 0; i < a.length; i++) if (a[i] > 90) { int x = i % N, y = i / N; l = Math.min(l, x); r = Math.max(r, x); t = Math.min(t, y); b = Math.max(b, y); }
        if (r - l < N / 18 && b - t < N / 18) return null;
        int[] w = new int[a.length];
        for (int i = 0; i < a.length; i++) w[i] = a[i] << 24 | 0xFFFFFF;
        Bitmap m = Bitmap.createBitmap(Bitmap.createBitmap(w, N, N, Bitmap.Config.ARGB_8888), l, t, r - l + 1, b - t + 1);
        m.setHasMipMap(true);
        return m;
    }
}
