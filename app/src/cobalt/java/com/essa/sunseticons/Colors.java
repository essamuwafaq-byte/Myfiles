package com.essa.sunseticons;

/** Gives a logo its own colors back, light enough to read on the blue wallpaper. Plain Java, no Android. */
final class Colors {
    private static final float GROUND = lum(0x24, 0x47, 0xB8);

    /** full: the whole icon. found: the logo in it. shape: the outline to color, which may be another drawing of the same logo. */
    static int[] paint(int[] full, int[] found, int[] shape, int n, boolean other) {
        int on = 0, vivid = 0, mid = 0;
        for (int i = 0; i < full.length; i++) if (found[i] > 40) { on++; if (chroma(full[i]) > 55) vivid++; if (found[i] < 200) mid++; }
        if (!other && on > 0 && vivid > on * .25) return own(full, mid > on * .3 ? Logo.alpha(full) : found, n);
        // A white or black logo: it takes the color of its plate, corner to corner.
        double[] a = new double[4], b = new double[4];
        int plate = 0;
        for (int i = 0; i < full.length; i++) if (full[i] >>> 24 > 200 && (other || found[i] < 20)) {
            plate++;
            if (chroma(full[i]) < 45) continue;
            double[] t = i % n + i / n < n ? a : b;
            t[0]++; t[1] += full[i] >> 16 & 255; t[2] += full[i] >> 8 & 255; t[3] += full[i] & 255;
        }
        boolean colored = a[0] + b[0] > plate * (other ? .12 : .3) && a[0] > 0 && b[0] > 0;
        int[] o = new int[full.length];
        int[] ramp = new int[65];
        for (int k = 0; k < 65; k++) {
            double f = k / 64d;
            ramp[k] = colored ? lift(mix(a, b, 1, f) << 16 | mix(a, b, 2, f) << 8 | mix(a, b, 3, f)) : 0xFFFFFF;
        }
        for (int i = 0; i < o.length; i++) if (shape[i] > 0) o[i] = shape[i] << 24 | ramp[Math.max(0, Math.min(64, (i % n + i / n - n * 2 / 3) * 64 / (n * 2 / 3)))];
        return o;
    }

    private static int mix(double[] a, double[] b, int c, double f) { return (int) Math.round(a[c] / a[0] * (1 - f) + b[c] / b[0] * f); }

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

    /** Mixes white in until the color stands out from the wallpaper. */
    static int lift(int c) {
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255, k = r >> 3 << 10 | g >> 3 << 5 | b >> 3;
        int s = STEPS[k];
        if (s == 0) {
            for (s = 1; s < 40; s++) {
                float f = (s - 1) / 40f;
                if ((lum(r + (255 - r) * f, g + (255 - g) * f, b + (255 - b) * f) + .05f) / (GROUND + .05f) >= 2.4f) break;
            }
            STEPS[k] = (byte) s;
        }
        float f = (s - 1) / 40f;
        return Math.round(r + (255 - r) * f) << 16 | Math.round(g + (255 - g) * f) << 8 | Math.round(b + (255 - b) * f);
    }

    private static float lum(float r, float g, float b) { return (float) (.2126 * line(r) + .7152 * line(g) + .0722 * line(b)); }
    private static double line(float v) { v /= 255; return v <= .04045 ? v / 12.92 : Math.pow((v + .055) / 1.055, 2.4); }
    private static int chroma(int c) {
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
        return Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
    }
}
