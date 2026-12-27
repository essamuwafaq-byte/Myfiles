package com.essa.sunseticons;

/** Gives a logo its own colors back, light enough to read on the blue wallpaper. Plain Java, no Android. */
final class Colors {
    private static final float GROUND = lum(0x24, 0x47, 0xB8);

    /** full: the whole icon. found: the logo in it. shape: the outline to color, which may be another drawing of the same logo. */
    static int[] paint(int[] full, int[] found, int[] shape, int n, boolean other, boolean plain) {
        int on = 0, vivid = 0, mid = 0;
        for (int i = 0; i < full.length; i++) if (found[i] > 40) { on++; if (chroma(full[i]) > 55) vivid++; if (found[i] < 200) mid++; }
        if (!other && !plain && patchwork(full, found)) return own(full, Logo.alpha(full), n);
        if (!other && !plain && on > 0 && vivid > on * .25) return own(full, mid > on * .3 ? Logo.alpha(full) : found, n);
        // A white or black logo: it takes the color of the plate around it, place by place.
        int[] skip = other ? new int[full.length] : shape;
        final int g = 9;
        double[][] t = new double[g * g][4];
        int plate = 0, vivids = 0;
        for (int i = 0; i < full.length; i++) if (full[i] >>> 24 > 200 && found[i] < 20 && skip[i] < 20 || other && full[i] >>> 24 > 200) {
            plate++;
            if (chroma(full[i]) < 45) continue;
            vivids++;
            double[] c = t[(i / n) * g / n * g + (i % n) * g / n];
            c[0]++; c[1] += full[i] >> 16 & 255; c[2] += full[i] >> 8 & 255; c[3] += full[i] & 255;
        }
        boolean colored = vivids > plate * (other ? .12 : .3);
        for (int turn = 0; colored && turn < g * 2; turn++) {
            double[][] u = new double[g * g][];
            for (int k = 0; k < t.length; k++) if (t[k][0] == 0) {
                double[] c = new double[4];
                for (int m = 0; m < t.length; m++) if (t[m][0] > 0 && Math.abs(m % g - k % g) <= 1 && Math.abs(m / g - k / g) <= 1) { c[0]++; for (int j = 1; j < 4; j++) c[j] += t[m][j] / t[m][0]; }
                if (c[0] > 0) u[k] = c;
            }
            for (int k = 0; k < t.length; k++) if (u[k] != null) t[k] = u[k];
        }
        int[] o = new int[full.length];
        for (int i = 0; i < o.length; i++) if (shape[i] > 0) {
            int c = 0xFFFFFF;
            if (colored) {
                float x = Math.max(0, Math.min(g - 1.001f, (i % n) * g / (float) n - .5f)), y = Math.max(0, Math.min(g - 1.001f, (i / n) * g / (float) n - .5f));
                int k = (int) y * g + (int) x;
                float fx = x - (int) x, fy = y - (int) y;
                int[] v = new int[4];
                for (int j = 1; j < 4; j++) v[j] = (int) Math.round((t[k][j] / t[k][0] * (1 - fx) + t[k + 1][j] / t[k + 1][0] * fx) * (1 - fy) + (t[k + g][j] / t[k + g][0] * (1 - fx) + t[k + g + 1][j] / t[k + g + 1][0] * fx) * fy);
                c = lift(v[1] << 16 | v[2] << 8 | v[3]);
            }
            o[i] = shape[i] << 24 | c;
        }
        return o;
    }

    /** The app's own one-color drawing lies mostly on white or grey: a plain logo on a colored plate. */
    static boolean plain(int[] full, int[] mono) {
        int on = 0, grey = 0;
        for (int i = 0; i < full.length; i++) if (mono[i] > 200 && full[i] >>> 24 > 200) { on++; if (chroma(full[i]) < 40) grey++; }
        return on > 0 && grey > on * .6;
    }

    /** True when what was taken for the plate is a few flat, different colors: then it is part of the logo. */
    private static boolean patchwork(int[] full, int[] found) {
        int[] h = new int[512];
        int all = 0;
        for (int i = 0; i < full.length; i++) if (full[i] >>> 24 > 200 && found[i] < 20) {
            int c = full[i];
            h[(c >> 21 & 7) << 6 | (c >> 13 & 7) << 3 | c >> 5 & 7]++;
            all++;
        }
        int[] top = new int[3], at = new int[3];
        for (int k = 0; k < 512; k++) for (int j = 0; j < 3; j++) if (h[k] > top[j]) {
            for (int m = 2; m > j; m--) { top[m] = top[m - 1]; at[m] = at[m - 1]; }
            top[j] = h[k]; at[j] = k;
            break;
        }
        if (all == 0 || top[0] + top[1] + top[2] < all * .6 || top[1] < all * .14) return false;
        int x = at[0], y = at[1];
        int far = Math.abs((x >> 6) - (y >> 6)) + Math.abs((x >> 3 & 7) - (y >> 3 & 7)) + Math.abs((x & 7) - (y & 7));
        float turn = Math.abs(hue(x) - hue(y));
        return far >= 5 && spread(x) >= 3 && spread(y) >= 3 && Math.min(turn, 6 - turn) > .8f;
    }
    /** 0 to 6 around the color wheel. */
    private static float hue(int k) {
        float r = k >> 6, g = k >> 3 & 7, b = k & 7, hi = Math.max(r, Math.max(g, b)), d = Math.max(1, hi - Math.min(r, Math.min(g, b)));
        float h = hi == r ? (g - b) / d : hi == g ? 2 + (b - r) / d : 4 + (r - g) / d;
        return h < 0 ? h + 6 : h;
    }
    private static int spread(int k) { int a = k >> 6, b = k >> 3 & 7, c = k & 7; return Math.max(a, Math.max(b, c)) - Math.min(a, Math.min(b, c)); }

    /** The logo's own pixels. Its outer edge is blended with the plate, so the edge borrows from further in. */
    private static int[] own(int[] full, int[] mask, int n) {
        int[] c = new int[full.length], q = new int[full.length];
        boolean[] done = new boolean[full.length];
        int to = 0, r = Math.max(2, n / 110);
        for (int i = 0; i < full.length; i++) {
            int x = i % n, y = i / n;
            if (mask[i] < 200 || x < r || y < r || x >= n - r || y >= n - r) continue;
            if (mask[i - r] < 200 || mask[i + r] < 200 || mask[i - r * n] < 200 || mask[i + r * n] < 200) continue;
            c[i] = full[i] & 0xFFFFFF; done[i] = true; q[to++] = i;
        }
        for (int from = 0; from < to; from++) {
            int i = q[from], x = i % n;
            int[] by = {x > 0 ? i - 1 : -1, x < n - 1 ? i + 1 : -1, i - n, i + n};
            for (int j : by) if (j >= 0 && j < c.length && !done[j] && mask[j] > 0) { done[j] = true; c[j] = c[i]; q[to++] = j; }
        }
        int[] o = new int[full.length];
        for (int i = 0; i < o.length; i++) if (mask[i] > 0) o[i] = mask[i] << 24 | lift(done[i] ? c[i] : full[i] & 0xFFFFFF);
        return o;
    }

    private static final byte[] STEPS = new byte[32768];

    /** Makes the color lighter, but as strong as it was, until it stands out from the wallpaper. */
    static int lift(int c) {
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255, k = r >> 3 << 10 | g >> 3 << 5 | b >> 3;
        int s = STEPS[k];
        if (s == 0) {
            // Blue and grey sink into the blue wallpaper. Red, green and yellow stand out by themselves.
            float want = chroma(c) < 55 || b >= g && b - r > 40 ? 3f : b > g && b > r ? 2.6f : 1.8f;
            for (s = 1; s < 40; s++) {
                int v = lighter(r, g, b, (s - 1) / 40f);
                if ((lum(v >> 16 & 255, v >> 8 & 255, v & 255) + .05f) / (GROUND + .05f) >= want) break;
            }
            STEPS[k] = (byte) s;
        }
        return lighter(r, g, b, (s - 1) / 40f);
    }

    private static int lighter(int r, int g, int b, float f) {
        if (f == 0) return r << 16 | g << 8 | b;
        float hi = Math.max(r, Math.max(g, b)) / 255f, lo = Math.min(r, Math.min(g, b)) / 255f, l = (hi + lo) / 2, d = hi - lo;
        if (d < .02f) { int v = Math.round(255 * (l + (1 - l) * f)); return v << 16 | v << 8 | v; }
        float sat = d / (1 - Math.abs(2 * l - 1)), to = l + (1 - l) * f, e = sat * (1 - Math.abs(2 * to - 1)), low = to - e / 2;
        int x = Math.round(255 * (low + (r / 255f - lo) / d * e)), y = Math.round(255 * (low + (g / 255f - lo) / d * e)), z = Math.round(255 * (low + (b / 255f - lo) / d * e));
        return Math.max(0, Math.min(255, x)) << 16 | Math.max(0, Math.min(255, y)) << 8 | Math.max(0, Math.min(255, z));
    }

    private static float lum(float r, float g, float b) { return (float) (.2126 * line(r) + .7152 * line(g) + .0722 * line(b)); }
    private static double line(float v) { v /= 255; return v <= .04045 ? v / 12.92 : Math.pow((v + .055) / 1.055, 2.4); }
    private static int chroma(int c) {
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
        return Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
    }
}
