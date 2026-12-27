package com.essa.sunseticons;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;

/** Reads the shape of an installed app's own icon, so it can be drawn in one color. */
final class RealIcon {
    private static final int N = 216;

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
        if (r - l < 12 && b - t < 12) return null;
        int[] w = new int[a.length];
        for (int i = 0; i < a.length; i++) w[i] = a[i] << 24 | 0xFFFFFF;
        return Bitmap.createBitmap(Bitmap.createBitmap(w, N, N, Bitmap.Config.ARGB_8888), l, t, r - l + 1, b - t + 1);
    }
}
