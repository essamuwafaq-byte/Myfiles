package com.essa.sunseticons;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import java.util.HashMap;
import java.util.Map;

/** Reads the shape of an installed app's own icon, so it can be drawn in one color. */
final class RealIcon {
    private static final int N = 216;

    /** A white picture of the logo, cropped to its edges. The app's own one-color icon when it has one. */
    static Bitmap shape(Drawable icon) {
        if (icon instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable a = (AdaptiveIconDrawable) icon;
            if (Build.VERSION.SDK_INT >= 33 && a.getMonochrome() != null) {
                int[] p = pixels(a.getMonochrome());
                Bitmap b = crop(alpha(p));
                if (b != null) return b;
            }
            int[] p = new int[N * N];
            Bitmap both = Bitmap.createBitmap(N, N, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(both);
            for (Drawable d : new Drawable[] {a.getBackground(), a.getForeground()}) if (d != null) { d.setBounds(0, 0, N, N); d.draw(c); }
            both.getPixels(p, 0, N, 0, 0, N, N);
            // Launchers show the middle 72 of 108 parts. Clear what they cut away.
            float r = N / 3f;
            for (int i = 0; i < p.length; i++) if (Math.hypot(i % N - N / 2f, i / N - N / 2f) > r) p[i] = 0;
            return cut(p);
        }
        return cut(pixels(icon));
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

    private static int[] alpha(int[] p) {
        int[] a = new int[p.length];
        for (int i = 0; i < p.length; i++) a[i] = p[i] >>> 24;
        return a;
    }

    /** Takes the plate's color, found just inside the edge, away and keeps what differs from it. */
    private static Bitmap cut(int[] p) {
        boolean[] in = new boolean[p.length];
        int e = 10, solid = 0;
        Map<Integer, int[]> seen = new HashMap<>();
        for (int y = e; y < N - e; y++) for (int x = e; x < N - e; x++) {
            int i = y * N + x;
            if (p[i] >>> 24 < 200) continue;
            solid++;
            in[i] = p[i - e] >>> 24 > 200 && p[i + e] >>> 24 > 200 && p[i - e * N] >>> 24 > 200 && p[i + e * N] >>> 24 > 200;
            int f = 4;
            boolean edge = in[i] && (p[Math.max(0, i - e - f)] >>> 24 < 200 || p[Math.min(p.length - 1, i + e + f)] >>> 24 < 200
                || p[Math.max(0, i - (e + f) * N)] >>> 24 < 200 || p[Math.min(p.length - 1, i + (e + f) * N)] >>> 24 < 200);
            if (!edge) continue;
            int k = (p[i] >> 5 & 0x70707);
            int[] s = seen.computeIfAbsent(k, q -> new int[4]);
            s[0]++; s[1] += Color.red(p[i]); s[2] += Color.green(p[i]); s[3] += Color.blue(p[i]);
        }
        int[] best = null;
        int total = 0;
        for (int[] s : seen.values()) { total += s[0]; if (best == null || s[0] > best[0]) best = s; }
        if (best != null && best[0] * 4 > total && solid > N * N / 6) {
            float r = best[1] / (float) best[0], g = best[2] / (float) best[0], b = best[3] / (float) best[0], max = 0;
            float[] d = new float[p.length];
            for (int i = 0; i < p.length; i++) if (in[i]) {
                d[i] = (float) Math.sqrt(sq(Color.red(p[i]) - r) + sq(Color.green(p[i]) - g) + sq(Color.blue(p[i]) - b));
                max = Math.max(max, d[i]);
            }
            if (max > 60) {
                int[] a = new int[p.length];
                for (int i = 0; i < a.length; i++) a[i] = Math.round(255 * Math.max(0, Math.min(1, (d[i] / max - .14f) / .36f)));
                Bitmap m = crop(a);
                if (m != null) return m;
            }
        }
        return crop(alpha(p));
    }

    private static float sq(float v) { return v * v; }

    private static Bitmap crop(int[] a) {
        int l = N, t = N, r = -1, b = -1;
        for (int i = 0; i < a.length; i++) if (a[i] > 90) { int x = i % N, y = i / N; l = Math.min(l, x); r = Math.max(r, x); t = Math.min(t, y); b = Math.max(b, y); }
        if (r - l < 12 && b - t < 12) return null;
        int[] w = new int[a.length];
        for (int i = 0; i < a.length; i++) w[i] = a[i] << 24 | 0xFFFFFF;
        return Bitmap.createBitmap(Bitmap.createBitmap(w, N, N, Bitmap.Config.ARGB_8888), l, t, r - l + 1, b - t + 1);
    }
}
