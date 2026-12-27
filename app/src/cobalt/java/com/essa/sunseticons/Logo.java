package com.essa.sunseticons;

import java.util.Arrays;

/** Finds the logo in a square icon picture: what stands out from the plate behind it. Plain Java, no Android. */
final class Logo {
    /** p: n x n ARGB pixels. Returns how strongly each pixel belongs to the logo, 0 to 255, or null. */
    static int[] find(int[] p, int n) { return find(p, n, -1); }

    /** only: one way of telling plate from logo, or -1 for the best. A single way that finds nothing gives null. */
    static int[] find(int[] p, int n, int only) {
        int e = Math.max(2, n / 54);
        boolean[] in = new boolean[p.length], rim = new boolean[p.length];
        int solid = 0, rims = 0;
        for (int i = 0; i < p.length; i++) if (deep(p, n, i, e)) {
            in[i] = true;
            solid++;
            if (!deep(p, n, i, e * 3)) { rim[i] = true; rims++; }
        }
        // Little plate to speak of: the picture is the logo itself.
        if (solid < n * n / 6 || rims == 0 || !plate(p, n)) return crisp(alpha(p), rim, n);
        // Several ways to tell plate from logo. The best leaves the least of the plate along the rim.
        int[] a = null;
        float least = 2;
        int size = 0;
        for (int way = 0; way < 4; way++) {
            if (only >= 0 && way != only) continue;
            int[] t = way == 0 ? byPlate(p, in, rim, rims) : way == 1 ? byGradient(p, n, in, rim) : way == 2 ? byFlood(p, n, in, rim) : byLight(p, in, rim, solid);
            if (!good(t, in, solid)) continue;
            int edge = 0, on = 0;
            for (int i = 0; i < t.length; i++) if (t[i] >= 118) { on++; if (rim[i]) edge++; }
            float left = edge / (float) rims;
            // Much less than before means that a logo at the rim was taken for plate, and only its outline is left.
            if (left < least - .02f && on > size * .42f) { least = left; a = t; size = on; }
            if (least < .01f) break;
        }
        if (a != null) return crisp(a, rim, n);
        return null;
    }

    /** No half tones: every point is logo or not. Drops crumbs and rounds the pixel steps off. */
    static int[] crisp(int[] a, boolean[] rim, int n) { return crisp(a, rim, n, .0012f); }

    /** crumb: pieces smaller than this part of the logo are dropped. */
    static int[] crisp(int[] a, boolean[] rim, int n, float crumb) {
        if (rim == null) rim = new boolean[a.length];
        boolean[] on = new boolean[a.length];
        int total = 0;
        for (int i = 0; i < a.length; i++) if (on[i] = a[i] >= 118) total++;
        boolean[] seen = new boolean[a.length];
        int[] q = new int[a.length];
        for (int s = 0; s < a.length; s++) if (on[s] && !seen[s]) {
            int from = 0, to = 0;
            boolean side = false;
            q[to++] = s; seen[s] = true;
            while (from < to) {
                int i = q[from++], x = i % n;
                side |= rim[i];
                int[] by = {x > 0 ? i - 1 : -1, x < n - 1 ? i + 1 : -1, i - n, i + n};
                for (int j : by) if (j >= 0 && j < a.length && on[j] && !seen[j]) { seen[j] = true; q[to++] = j; }
            }
            if (to < total * (side ? .03 : crumb)) for (int i = 0; i < to; i++) on[q[i]] = false;
        }
        float[] v = new float[a.length], w = new float[a.length];
        for (int i = 0; i < v.length; i++) v[i] = on[i] ? 1 : 0;
        int r = Math.max(1, n / 200);
        for (int turn = 0; turn < 2; turn++) { smooth(v, w, n, r, 1); smooth(w, v, n, r, n); }
        int[] o = new int[a.length];
        for (int i = 0; i < o.length; i++) o[i] = Math.round(255 * Math.max(0, Math.min(1, (v[i] - .25f) / .5f)));
        return o;
    }

    private static void smooth(float[] from, float[] to, int n, int r, int step) {
        for (int i = 0; i < from.length; i++) {
            int at = step == 1 ? i % n : i / n;
            float s = 0;
            for (int d = -r; d <= r; d++) if (at + d >= 0 && at + d < n) s += from[i + d * step];
            to[i] = s / (2 * r + 1);
        }
    }

    /** Plates are squares, discs and what lies between: nearly full, and the same left and right. */
    private static boolean plate(int[] p, int n) {
        int l = n, t = n, r = -1, b = -1, on = 0, odd = 0;
        for (int i = 0; i < p.length; i++) if (p[i] >>> 24 > 200) { on++; int x = i % n, y = i / n; l = Math.min(l, x); r = Math.max(r, x); t = Math.min(t, y); b = Math.max(b, y); }
        if (Math.abs(r - l - b + t) > .15 * (r - l)) return false;
        if (on < .7 * (r - l + 1) * (b - t + 1)) return false;
        for (int y = t; y <= b; y++) for (int x = l; x <= r; x++) if (p[y * n + x] >>> 24 > 200 != p[y * n + l + r - x] >>> 24 > 200) odd++;
        return odd < on * .05;
    }

    /** Only the parts that are nearly white, or only the parts with a strong color. */
    static int[] parts(int[] p, int n, boolean white) {
        int[] a = new int[p.length];
        int on = 0, all = 0;
        for (int i = 0; i < p.length; i++) if (deep(p, n, i, Math.max(2, n / 54))) {
            int r = p[i] >> 16 & 255, g = p[i] >> 8 & 255, b = p[i] & 255, hi = Math.max(r, Math.max(g, b)), lo = Math.min(r, Math.min(g, b));
            all++;
            if (white ? lo > 165 : hi - lo > 95 && hi > 120) { a[i] = 255; on++; }
        }
        return on < all * .015 || on > all * .8 ? null : crisp(a, null, n);
    }

    static int[] alpha(int[] p) {
        int[] a = new int[p.length];
        for (int i = 0; i < p.length; i++) a[i] = p[i] >>> 24;
        return a;
    }

    /** True when the shape is just a full block or disc, which tells nobody what app it is. */
    static boolean filled(int[] a, int n) {
        int l = n, t = n, r = -1, b = -1, on = 0;
        for (int i = 0; i < a.length; i++) if (a[i] > 90) { on++; int x = i % n, y = i / n; l = Math.min(l, x); r = Math.max(r, x); t = Math.min(t, y); b = Math.max(b, y); }
        return on == 0 || on > .74 * (r - l + 1) * (b - t + 1) && r - l > n * .5 && b - t > n * .5;
    }

    /** Opaque, and still opaque d pixels away on every side. Outside the picture counts as clear. */
    private static boolean deep(int[] p, int n, int i, int d) {
        int x = i % n, y = i / n;
        return p[i] >>> 24 > 200 && x >= d && y >= d && x < n - d && y < n - d
            && p[i - d] >>> 24 > 200 && p[i + d] >>> 24 > 200 && p[i - d * n] >>> 24 > 200 && p[i + d * n] >>> 24 > 200;
    }

    private static boolean good(int[] a, boolean[] in, int solid) {
        if (a == null) return false;
        int on = 0;
        for (int v : a) if (v > 90) on++;
        return on > solid * .015 && on < solid * .8;
    }

    /** The plate has one main color along its rim. The logo is everything far enough from it. */
    private static int[] byPlate(int[] p, boolean[] in, boolean[] rim, int rims) {
        int[][] s = new int[512][4];
        int best = 0;
        for (int i = 0; i < p.length; i++) if (rim[i]) {
            int r = p[i] >> 16 & 255, g = p[i] >> 8 & 255, b = p[i] & 255, k = r >> 5 << 6 | g >> 5 << 3 | b >> 5;
            s[k][0]++; s[k][1] += r; s[k][2] += g; s[k][3] += b;
            if (s[k][0] > s[best][0]) best = k;
        }
        if (s[best][0] < rims * .3) return null;
        float r = s[best][1] / (float) s[best][0], g = s[best][2] / (float) s[best][0], b = s[best][3] / (float) s[best][0];
        float[] d = new float[p.length];
        for (int i = 0; i < p.length; i++) if (in[i]) d[i] = far(p[i], r, g, b);
        return strong(d, in, rim, rims * .35f);
    }

    private static float far(int c, double r, double g, double b) {
        double x = (c >> 16 & 255) - r, y = (c >> 8 & 255) - g, z = (c & 255) - b;
        return (float) Math.sqrt(x * x + y * y + z * z);
    }

    private static int[] strong(float[] d, boolean[] in, boolean[] rim, float allowed) {
        float[] all = new float[d.length];
        int m = 0;
        for (int i = 0; i < d.length; i++) if (in[i]) all[m++] = d[i];
        Arrays.sort(all, 0, m);
        float max = all[(int) (m * .985f)];
        if (max < 45) max = all[m - 1];
        if (max < 45) return null;
        int[] a = new int[d.length];
        int edge = 0;
        for (int i = 0; i < a.length; i++) {
            a[i] = Math.round(255 * Math.max(0, Math.min(1, (d[i] / max - .2f) / .22f)));
            if (rim[i] && a[i] > 90) edge++;
        }
        // Much of the rim differs too, so this is not what the plate looks like.
        return edge > allowed ? null : a;
    }

    /** The plate runs evenly from one color to another. Learns that from the rim and takes it away. */
    private static int[] byGradient(int[] p, int n, boolean[] in, boolean[] rim) {
        double[][] k = null;
        boolean[] use = rim.clone();
        int rims = 0;
        for (boolean v : rim) if (v) rims++;
        for (int turn = 0; turn < 4; turn++) {
            double[][] m = new double[3][6];
            for (int i = 0; i < p.length; i++) if (use[i]) {
                double[] q = {1, i % n / (double) n, i / n / (double) n, p[i] >> 16 & 255, p[i] >> 8 & 255, p[i] & 255};
                for (int r = 0; r < 3; r++) for (int c = 0; c < 6; c++) m[r][c] += q[r] * q[c];
            }
            for (int c = 0; c < 3; c++) {
                if (Math.abs(m[c][c]) < 1e-6) return null;
                for (int r = 0; r < 3; r++) if (r != c) { double z = m[r][c] / m[c][c]; for (int q = c; q < 6; q++) m[r][q] -= z * m[c][q]; }
            }
            k = new double[3][3];
            for (int c = 0; c < 3; c++) for (int r = 0; r < 3; r++) k[c][r] = m[r][3 + c] / m[r][r];
            double mean = 0;
            for (int i = 0; i < p.length; i++) if (rim[i]) mean += gap(p[i], k, i, n) / rims;
            for (int i = 0; i < p.length; i++) use[i] = rim[i] && gap(p[i], k, i, n) <= Math.max(12, mean * 1.6);
        }
        float[] d = new float[p.length];
        for (int i = 0; i < p.length; i++) if (in[i]) d[i] = gap(p[i], k, i, n);
        return strong(d, in, rim, rims * .12f);
    }

    private static float gap(int c, double[][] k, int i, int n) {
        double x = i % n / (double) n, y = i / n / (double) n;
        return far(c, k[0][0] + k[0][1] * x + k[0][2] * y, k[1][0] + k[1][1] * x + k[1][2] * y, k[2][0] + k[2][1] * x + k[2][2] * y);
    }

    /** Follows the plate inwards from the rim as long as the color changes only softly, whatever the gradient. */
    private static int[] byFlood(int[] p, int n, boolean[] in, boolean[] rim) {
        boolean[] plate = new boolean[p.length];
        int[] q = new int[p.length];
        int to = 0;
        for (int i = 0; i < p.length; i++) if (rim[i]) { plate[i] = true; q[to++] = i; }
        for (int from = 0; from < to; from++) {
            int i = q[from], x = i % n;
            int[] by = {x > 0 ? i - 1 : -1, x < n - 1 ? i + 1 : -1, i - n, i + n};
            for (int j : by) if (j >= 0 && j < p.length && in[j] && !plate[j] && far(p[j], p[i] >> 16 & 255, p[i] >> 8 & 255, p[i] & 255) < 9) { plate[j] = true; q[to++] = j; }
        }
        int[] a = new int[p.length];
        for (int i = 0; i < a.length; i++) a[i] = in[i] && !plate[i] ? 255 : 0;
        // The soft edge of the logo belongs half to the plate: take one point off all around.
        int[] o = a.clone();
        for (int i = n; i < a.length - n; i++) if (a[i] > 0 && (a[i - 1] == 0 || a[i + 1] == 0 || a[i - n] == 0 || a[i + n] == 0)) o[i] = 0;
        return o;
    }

    /** For two-part plates: splits light from dark and takes the side that is rare along the rim. */
    private static int[] byLight(int[] p, boolean[] in, boolean[] rim, int solid) {
        int[] h = new int[256];
        long sum = 0;
        for (int i = 0; i < p.length; i++) if (in[i]) { int l = light(p[i]); h[l]++; sum += l; }
        long low = 0, lowSum = 0;
        double top = -1;
        int cut = 128;
        for (int t = 0; t < 255; t++) {
            low += h[t]; lowSum += (long) t * h[t];
            if (low == 0 || low == solid) continue;
            double q = lowSum / (double) low - (sum - lowSum) / (double) (solid - low), v = q * q * low * (solid - low);
            if (v > top) { top = v; cut = t; }
        }
        int light = 0, dark = 0;
        for (int i = 0; i < p.length; i++) if (rim[i]) { if (light(p[i]) > cut) light++; else dark++; }
        int sign = light > dark ? -1 : 1;
        int[] a = new int[p.length];
        for (int i = 0; i < a.length; i++) if (in[i]) a[i] = Math.max(0, Math.min(255, 128 + sign * (light(p[i]) - cut) * 6));
        return a;
    }

    private static int light(int c) { return ((c >> 16 & 255) * 77 + (c >> 8 & 255) * 150 + (c & 255) * 29) >> 8; }
}
