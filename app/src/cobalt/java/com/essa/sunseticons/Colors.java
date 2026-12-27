package com.essa.sunseticons;

/** Gives a logo its own colors back, light enough to read on the blue wallpaper. Plain Java, no Android. */
final class Colors {
    private static final float GROUND = .0763f;

    private static final int WHITE = 0xFFFFFF, G = 9;

    /** full: the whole icon. shape: the logo to color, lying where it lies in the icon. */
    static int[] paint(int[] full, int[] shape, int n, boolean plain) {
        if (!plain && patchwork(full, shape)) shape = Logo.alpha(full);
        double[][] plate = plate(full, shape, n);
        int[] c = inner(full, shape, n), o = new int[full.length];
        // Which points have a color of their own, and are no blend of the plate with white or black?
        boolean[] own = new boolean[full.length];
        int on = 0, owns = 0;
        for (int i = 0; i < full.length; i++) if (shape[i] > 40) {
            on++;
            if (chroma(c[i]) > (plate == null ? 24 : 48) && (plate == null || apart(c[i], at(plate, i, n)) > (plain ? 90 : 42))) { own[i] = true; owns++; }
        }
        boolean mixed = !plain && owns > on * .25;
        for (int i = 0; i < full.length; i++) if (shape[i] > 0) {
            int v = c[i], lo = Math.min(v >> 16 & 255, Math.min(v >> 8 & 255, v & 255));
            int k = own[i] ? v : mixed && lo > 150 ? v : plate == null ? WHITE : at(plate, i, n);
            o[i] = shape[i] << 24 | lift(k);
        }
        return o;
    }

    /** One flat color for a plain symbol: the main color of the icon that it stands for. */
    static int[] flat(int[] full, int[] shape, int tint) {
        int[] o = new int[full.length];
        int c = lift(tint != 0 ? tint : main(full));
        for (int i = 0; i < o.length; i++) if (shape[i] > 0) o[i] = shape[i] << 24 | c;
        return o;
    }

    private static int main(int[] full) {
        double[][] s = new double[12][4];
        int all = 0, best = 0;
        for (int v : full) if (v >>> 24 > 200) {
            all++;
            int w = chroma(v);
            if (w < 60) continue;
            double[] k = s[(int) (hue(v) * 2) % 12];
            k[0] += w; k[1] += w * (v >> 16 & 255); k[2] += w * (v >> 8 & 255); k[3] += w * (v & 255);
        }
        for (int k = 1; k < 12; k++) if (s[k][0] > s[best][0]) best = k;
        double[] k = s[best];
        return k[0] < all * 5 ? WHITE : (int) (k[1] / k[0]) << 16 | (int) (k[2] / k[0]) << 8 | (int) (k[3] / k[0]);
    }

    /** The plate's color, place by place, or null when it is white, grey or nearly black. */
    private static double[][] plate(int[] full, int[] shape, int n) {
        double[][] t = new double[G * G][4];
        double[] sum = new double[4];
        int all = 0;
        for (int i = 0; i < full.length; i++) if (full[i] >>> 24 > 200 && shape[i] < 20) {
            all++;
            if (chroma(full[i]) < 42) continue;
            double[] c = t[(i / n) * G / n * G + (i % n) * G / n];
            for (double[] k : new double[][] {c, sum}) { k[0]++; k[1] += full[i] >> 16 & 255; k[2] += full[i] >> 8 & 255; k[3] += full[i] & 255; }
        }
        if (sum[0] < all * .2 || sum[0] < full.length * .03) return null;
        double hi = Math.max(sum[1], Math.max(sum[2], sum[3])) / sum[0], lo = Math.min(sum[1], Math.min(sum[2], sum[3])) / sum[0];
        if (hi < 100 && hi - lo < 75 || hi < 135 && hi - lo < 62) return null;
        for (int turn = 0; turn < G * 2; turn++) {
            double[][] u = new double[G * G][];
            for (int k = 0; k < t.length; k++) if (t[k][0] < 12) {
                double[] c = new double[4];
                for (int m = 0; m < t.length; m++) if (t[m][0] >= 12 && Math.abs(m % G - k % G) <= 1 && Math.abs(m / G - k / G) <= 1) { c[0]++; for (int j = 1; j < 4; j++) c[j] += t[m][j] / t[m][0]; }
                if (c[0] > 0) { for (int j = 1; j < 4; j++) c[j] = c[j] / c[0] * 12; c[0] = 12; u[k] = c; }
            }
            for (int k = 0; k < t.length; k++) if (u[k] != null) t[k] = u[k];
        }
        for (double[] k : t) if (k[0] == 0) return null;
        return t;
    }

    private static int at(double[][] t, int i, int n) {
        float x = Math.max(0, Math.min(G - 1.001f, (i % n) * G / (float) n - .5f)), y = Math.max(0, Math.min(G - 1.001f, (i / n) * G / (float) n - .5f)), fx = x - (int) x, fy = y - (int) y;
        int k = (int) y * G + (int) x, c = 0;
        for (int j = 1; j < 4; j++) c = c << 8 | (int) Math.round((t[k][j] / t[k][0] * (1 - fx) + t[k + 1][j] / t[k + 1][0] * fx) * (1 - fy) + (t[k + G][j] / t[k + G][0] * (1 - fx) + t[k + G + 1][j] / t[k + G + 1][0] * fx) * fy);
        return c;
    }

    /** How far c is from every blend of p with white, and of p with black. */
    private static double apart(int c, int p) { return Math.min(line(c, p, 255), line(c, p, 0)); }
    private static double line(int c, int p, int end) {
        double len = 0, dot = 0, d = 0;
        for (int s = 0; s < 24; s += 8) { double a = p >> s & 255, v = end - a; len += v * v; dot += ((c >> s & 255) - a) * v; }
        double t = Math.max(0, Math.min(1, dot / Math.max(1, len)));
        for (int s = 0; s < 24; s += 8) { double a = p >> s & 255, v = (c >> s & 255) - a - (end - a) * t; d += v * v; }
        return Math.sqrt(d);
    }

    /** A plain logo on a colored plate: the app's own one-color drawing lies on white or black, with color right around it. */
    static boolean plain(int[] full, int[] mono, int[] found, int n) {
        int on = 0, grey = 0, near = 0, vivid = 0, all = 0, strong = 0, d = n / 40;
        for (int i = 0; i < full.length; i++) if (full[i] >>> 24 > 200) {
            int x = i % n, y = i / n;
            if (found[i] > 200) { all++; if (chroma(full[i]) > 60) strong++; }
            if (mono[i] > 200) { on++; if (chroma(full[i]) < 40) grey++; }
            else if (mono[i] < 20 && x >= d && y >= d && x < n - d && y < n - d && (mono[i - d] > 200 || mono[i + d] > 200 || mono[i - d * n] > 200 || mono[i + d * n] > 200)) { near++; if (chroma(full[i]) > 48) vivid++; }
        }
        return on > 0 && grey > on * .6 && (vivid > near * .62 || strong < all * .12);
    }

    /** True when what was taken for the plate has clearly different colors with nothing between them: then it is part of the logo. A gradient has all the colors between. */
    private static boolean patchwork(int[] full, int[] found) {
        int[] h = new int[12];
        int all = 0;
        for (int i = 0; i < full.length; i++) if (full[i] >>> 24 > 200 && found[i] < 20) {
            all++;
            if (chroma(full[i]) > 70) h[(int) (hue(full[i]) * 2) % 12]++;
        }
        for (int x = 0; x < 12; x++) for (int y = x + 2; y < 12; y++) if (h[x] > all * .1 && h[y] > all * .1) {
            boolean up = false, down = false;
            for (int k = x + 1; k < y; k++) up |= h[k] < all * .02;
            for (int k = y + 1; k < x + 12; k++) down |= h[k % 12] < all * .02;
            if (up && down) return true;
        }
        return false;
    }
    /** 0 to 6 around the color wheel. */
    private static float hue(int c) {
        float r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255, hi = Math.max(r, Math.max(g, b)), d = Math.max(1, hi - Math.min(r, Math.min(g, b)));
        float h = hi == r ? (g - b) / d : hi == g ? 2 + (b - r) / d : 4 + (r - g) / d;
        return h < 0 ? h + 6 : h;
    }

    /** The logo's own pixels. Its outer edge is blended with the plate, so the edge borrows from further in. */
    private static int[] inner(int[] full, int[] mask, int n) {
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
        for (int i = 0; i < c.length; i++) if (!done[i]) c[i] = full[i] & 0xFFFFFF;
        return c;
    }

    /** Makes the color lighter, and nearly as strong as it was, until it stands out from the wallpaper. */
    static int lift(int c) {
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
        // Blue and grey sink into the blue wallpaper. Red, green and yellow stand out by themselves.
        float bluish = Math.max(0, Math.min(1, (b - Math.max(r * .8f, g * .9f)) / 40f)), grey = Math.max(0, Math.min(1, (70 - chroma(c)) / 30f));
        float want = (1.75f + 1.25f * Math.max(bluish, grey)) * (GROUND + .05f) - .05f;
        if (lum(r, g, b) >= want) return c;
        float lo = 0, hi = 1;
        for (int i = 0; i < 9; i++) {
            float f = (lo + hi) / 2;
            int v = lighter(r, g, b, f);
            if (lum(v >> 16 & 255, v >> 8 & 255, v & 255) >= want) hi = f; else lo = f;
        }
        return lighter(r, g, b, hi);
    }

    private static int lighter(int r, int g, int b, float f) {
        if (f == 0) return r << 16 | g << 8 | b;
        float hi = Math.max(r, Math.max(g, b)) / 255f, lo = Math.min(r, Math.min(g, b)) / 255f, l = (hi + lo) / 2, d = hi - lo;
        if (d < .02f) { int v = Math.round(255 * (l + (1 - l) * f)); return v << 16 | v << 8 | v; }
        float sat = d / (1 - Math.abs(2 * l - 1)) * (1 - .45f * f), to = l + (1 - l) * f, e = sat * (1 - Math.abs(2 * to - 1)), low = to - e / 2;
        int x = Math.round(255 * (low + (r / 255f - lo) / d * e)), y = Math.round(255 * (low + (g / 255f - lo) / d * e)), z = Math.round(255 * (low + (b / 255f - lo) / d * e));
        return Math.max(0, Math.min(255, x)) << 16 | Math.max(0, Math.min(255, y)) << 8 | Math.max(0, Math.min(255, z));
    }

    private static final float[] LINE = new float[256];
    static { for (int i = 0; i < 256; i++) { double v = i / 255d; LINE[i] = (float) (v <= .04045 ? v / 12.92 : Math.pow((v + .055) / 1.055, 2.4)); } }
    private static float lum(int r, int g, int b) { return .2126f * LINE[r] + .7152f * LINE[g] + .0722f * LINE[b]; }
    private static int chroma(int c) {
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
        return Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
    }
}
