package com.essa.sunseticons;

import java.util.HashSet;
import java.util.Set;

/** Icons that the general way in Logo gets wrong. Each has its own rule for what belongs to the logo. Plain Java, no Android. */
final class Fix {
    private static final int W = 0xFFFFFF, OWN = -1;
    private static final Set<String> APPS = new HashSet<>(java.util.Arrays.asList(
        "com.amazon.mShop.android.shopping", "com.apkmirror.helper.prod", "eu.sisik.hackendebug", "com.oneplus.backuprestore", "org.fdroid.fdroid",
        "com.google.android.apps.bard", "com.oplus.consumerIRApp", "com.iraqicinema.booking", "com.vennapps.android.af2c119e13", "KWGT",
        "com.google.android.apps.tachyon", "dev.rushi.apkdownloadhelper", "org.chromium.webapk.a6d7829eccfbbaf90_v2", "com.openlauncher.app", "com.oplus.phonemanager",
        "com.rarlab.rar", "com.yablio.sendfilestotv", "com.google.android.apps.docs.editors.sheets", "com.oplus.themestore", "com.google.android.apps.translate",
        "Trend", "shadeed.trexpro", "com.truecaller", "net.oneplus.weather", "com.microsoft.office.word", "com.microsoft.office.excel",
        "com.microsoft.office.powerpoint", "com.oneplus.brickmode"));

    static boolean has(String pkg) { return APPS.contains(pkg); }

    /** Returns {white, colored}. Either can be null: then the general way was fine for it. The whole is null when the icon has changed too much. */
    static int[][] make(String pkg, int[] full, int[] mono, int n) {
        if (!has(pkg)) return null;
        int l = n, t = n, r = -1, b = -1;
        for (int i = 0; i < full.length; i++) if (full[i] >>> 24 > 200) { int x = i % n, y = i / n; l = Math.min(l, x); r = Math.max(r, x); t = Math.min(t, y); b = Math.max(b, y); }
        if (r - l < n / 4 || b - t < n / 4) return null;
        // one: the white logo. two: the colored one. hue: its color there, or OWN for the icon's.
        int[] one = new int[full.length], two = new int[full.length], hue = new int[full.length];
        java.util.Arrays.fill(hue, OWN);
        boolean fill = false, noWhite = false, noColor = false;
        float w = r - l + 1, h = b - t + 1;
        int[] plate = {spot(full, n, l + w * .07f, t + h * .5f), spot(full, n, l + w * .5f, t + h * .07f)};
        for (int i = 0; i < full.length; i++) {
            float u = (i % n - l + .5f) / w, v = (i / n - t + .5f) / h;
            if (u < 0 || v < 0 || u > 1 || v > 1) continue;
            int p = full[i], R = p >> 16 & 255, G = p >> 8 & 255, B = p & 255, hi = Math.max(R, Math.max(G, B)), lo = Math.min(R, Math.min(G, B)), lum = (R * 77 + G * 150 + B * 29) >> 8;
            boolean on = p >>> 24 > 128, a = false, c = false;
            float mid = (float) Math.hypot(u - .5, v - .5);
            switch (pkg) {
                case "com.amazon.mShop.android.shopping": {
                    boolean tape = v < .33f && u > .3f && u < .7f && far(p, plate[0]) > 48, gold = tape && u > .49f && v > .115f && R > G && R - B > 45 && R > 120;
                    a = on && (v > .38f ? lum < 95 : tape);
                    c = a;
                    if (v > .38f) hue[i] = plate[0] & W;
                    else if (gold) hue[i] = 0xFFD257;
                    else if (R > G) hue[i] = 0x1FA365;
                    else if (lum < 70) hue[i] = 0x0C6B45;
                    break;
                }
                case "com.apkmirror.helper.prod": a = on && lo > 150; fill = true; c = a; hue[i] = plate[0] & W; break;
                case "eu.sisik.hackendebug": a = c = mid < .468f && (!on || B > 150 && G > 100); hue[i] = 0x25B4F5; break;
                case "com.oneplus.backuprestore": {
                    boolean red = R - G > 85, dark = lum < 95 && hi - lo < 60;
                    a = c = on && mid < .45f && (red || dark);
                    hue[i] = red ? 0xFF5A50 : W;
                    if (dark && !red && u > .435f) a = false;
                    break;
                }
                case "org.fdroid.fdroid": {
                    c = on && hi > 100 && !(v > .46f && far(p, 0x0D47A1) < far(p, 0x1976D2));
                    noWhite = true;
                    hue[i] = lo > 170 ? W : v > .45f ? 0x5FA8EE : 0xB4F000;
                    break;
                }
                case "com.google.android.apps.bard": c = on && lo < 205; fill = true; noWhite = true; break;
                case "com.oplus.consumerIRApp": {
                    boolean red = R - B > 95 && u < .5f && v > .5f;
                    c = on && lum > 105;
                    c |= red;
                    a = c && !red;
                    hue[i] = red ? 0xFF5A3C : W;
                    break;
                }
                case "com.iraqicinema.booking": a = c = on && lo < 190 && !(v > .53f && u > .33f); hue[i] = R - G > 60 ? 0xFF4A4A : W; break;
                case "com.vennapps.android.af2c119e13": a = c = on && far(p, plate[0]) > 85; hue[i] = R - B > 90 ? 0xFFD54A : W; break;
                case "KWGT": a = c = on && lo > 190; hue[i] = 0x8CC0F0; break;
                case "com.google.android.apps.tachyon": c = on && lo < 222; noWhite = true; break;
                case "dev.rushi.apkdownloadhelper": a = c = on && v < .72f && (hi > 62 || G - R > 26); break;
                case "org.chromium.webapk.a6d7829eccfbbaf90_v2": c = on && far(p, plate[0]) > 48 && hi > 105; noWhite = true; hue[i] = lo > 200 ? W : hi - lo > 25 && G > 150 && G > B + 3 ? 0x6FDCC4 : R < 110 ? 0x7FAEDD : W; break;
                case "com.openlauncher.app": a = c = on && lum > 90; break;
                case "com.oplus.phonemanager": c = on && mid < .45f && (hi - lo > 45 || mid < .2f); noWhite = true; hue[i] = hi - lo < 100 && mid < .2f ? W : OWN; break;
                case "com.rarlab.rar": c = on && lo < 190; fill = true; noWhite = true; hue[i] = lo > 175 ? W : OWN; break;
                case "com.yablio.sendfilestotv": if (mono == null) return null; c = mono[i] > 118; noWhite = true; hue[i] = 0x1FE0E6; break;
                case "com.google.android.apps.docs.editors.sheets": a = on && lo < 200; noColor = true; break;
                case "com.oplus.themestore": {
                    // The star, and below its right the handle, which melts into the yellow behind it.
                    double k = Math.max(0, Math.min(1, ((u - .65) * .12 + (v - .635) * .13) / (.12 * .12 + .13 * .13)));
                    boolean handle = Math.hypot(u - .65 - k * .12, v - .635 - k * .13) < .052;
                    a = c = on && (u > .57f && v > .57f ? handle : lo > 118 && mid < .42f);
                    if (handle) hue[i] = 0xFFF09A;
                    break;
                }
                case "com.google.android.apps.translate": {
                    float edge = .466f + (v - .2f) * .31f;
                    boolean back = u > edge, ink = back && lum < 172;
                    c = on && lo < 222 && !ink;
                    a = c && !(back && u < edge + .022f);
                    if (back) hue[i] = 0xBFE0FF;
                    break;
                }
                case "Trend": a = c = on && hi - lo < 45 && lum < 125; hue[i] = 0xF2D23C; break;
                case "shadeed.trexpro": a = c = on && hi > 105 && u > .035f && u < .965f && v > .2f && v < .8f; break;
                case "com.truecaller": a = c = on && lo > 236; hue[i] = 0x5CB4FF; break;
                case "net.oneplus.weather": {
                    boolean sun = R - B > 60 && R > 200;
                    c = on && (lo > 172 || sun);
                    noWhite = true;
                    hue[i] = sun && lo < 140 ? 0xFFC02E : W;
                    break;
                }
                case "com.microsoft.office.word": case "com.microsoft.office.excel": case "com.microsoft.office.powerpoint": c = on && lo < 205; fill = true; noWhite = true; hue[i] = lo > 205 && hi - lo < 40 && u < .4f && v > .4f ? W : OWN; break;
                case "com.oneplus.brickmode": a = c = on && mid < .34f && lo > 135; hue[i] = 0x6CC4FF; break;
                default: return null;
            }
            one[i] = a ? 255 : 0;
            two[i] = c ? 255 : 0;
        }
        // A thin line between the gift tape and its folded corner.
        if (pkg.equals("com.amazon.mShop.android.shopping")) {
            int g = Math.round(w * .016f);
            for (int i = 0; i < one.length; i++) if (two[i] > 0 && hue[i] == 0xFFD257)
                for (int y = -g; y <= g; y++) for (int x = -g; x <= g; x++) { int j = i + y * n + x; if (j >= 0 && j < one.length && x * x + y * y <= g * g && hue[j] != 0xFFD257) one[j] = 0; }
        }
        if (fill) { holes(one, n); holes(two, n); }
        float crumb = pkg.equals("com.iraqicinema.booking") || pkg.equals("shadeed.trexpro") ? .0002f : pkg.equals("com.truecaller") ? .2f : .004f;
        one = Logo.crisp(one, null, n, crumb);
        two = Logo.crisp(two, null, n, crumb);
        int need = (int) (w * h * .02f);
        int[] white = noWhite || count(one) < need ? null : new int[one.length], color = noColor || count(two) < need ? null : new int[two.length];
        if (white == null && !noWhite || color == null && !noColor) return null;
        if (white != null) for (int i = 0; i < white.length; i++) white[i] = one[i] << 24 | W;
        if (color != null) {
            int[] in = Colors.inner(full, two, n);
            for (int i = 0; i < color.length; i++) if (two[i] > 0) color[i] = two[i] << 24 | Colors.lift(hue[i] == OWN ? in[i] : hue[i]);
        }
        return new int[][] {white, color};
    }

    private static int count(int[] a) { int c = 0; for (int v : a) if (v > 118) c++; return c; }

    /** The mean color of a small spot. */
    private static int spot(int[] p, int n, float x, float y) {
        int r = 0, g = 0, b = 0, c = 0;
        for (int j = -3; j <= 3; j++) for (int k = -3; k <= 3; k++) {
            int i = Math.min(n - 1, Math.max(0, Math.round(y) + j)) * n + Math.min(n - 1, Math.max(0, Math.round(x) + k));
            if (p[i] >>> 24 < 200) continue;
            r += p[i] >> 16 & 255; g += p[i] >> 8 & 255; b += p[i] & 255; c++;
        }
        return c == 0 ? W : r / c << 16 | g / c << 8 | b / c;
    }

    private static double far(int c, int d) {
        double x = (c >> 16 & 255) - (d >> 16 & 255), y = (c >> 8 & 255) - (d >> 8 & 255), z = (c & 255) - (d & 255);
        return Math.sqrt(x * x + y * y + z * z);
    }

    /** Fills everything that the outside cannot reach. */
    private static void holes(int[] a, int n) {
        boolean[] out = new boolean[a.length];
        int[] q = new int[a.length];
        int to = 0;
        for (int i = 0; i < a.length; i++) if ((i % n == 0 || i % n == n - 1 || i < n || i >= a.length - n) && a[i] == 0) { out[i] = true; q[to++] = i; }
        for (int from = 0; from < to; from++) {
            int i = q[from], x = i % n;
            int[] by = {x > 0 ? i - 1 : -1, x < n - 1 ? i + 1 : -1, i - n, i + n};
            for (int j : by) if (j >= 0 && j < a.length && a[j] == 0 && !out[j]) { out[j] = true; q[to++] = j; }
        }
        for (int i = 0; i < a.length; i++) if (!out[i]) a[i] = 255;
    }
}
