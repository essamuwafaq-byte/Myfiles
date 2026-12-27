package com.essa.sunseticons;

/** Turns one icon into a white logo and a logo in its own colors. Plain Java, no Android. */
final class Maker {
    static final int AUTO = 0, OWN_SHAPE = 5, WHOLE = 6, LIGHT = 7, STRONG = 8, NORMAL = 9;
    /** Added to a mode: drops the small pieces, such as tiny writing under a logo. */
    static final int BIG = 100;

    /** mono: the app's own one-color drawing, or null. symbol: a plain symbol to use instead, or null.
     *  Returns {white, colored} as ARGB pixels, or null when this version does not exist for the icon. */
    static int[][] make(int[] full, int[] mono, int[] symbol, int tint, int n, int mode) {
        boolean big = mode >= BIG;
        if (big) mode -= BIG;
        if (mode == NORMAL) return new int[][] {full, full};
        if (symbol != null && mode == AUTO) return new int[][] {white(symbol), Colors.flat(full, symbol, tint)};
        if (mono != null) {
            mono = Logo.crisp(mono, null, n);
            if (Logo.filled(mono, n)) mono = null;
        }
        if (mode == OWN_SHAPE) return mono == null ? null : new int[][] {white(mono), Colors.paint(full, mono, n, true)};
        int[] found;
        if (mode == WHOLE) { found = Logo.alpha(full); if (Logo.filled(found, n)) return null; }
        else found = mode == LIGHT || mode == STRONG ? Logo.parts(full, n, mode == LIGHT) : Logo.find(full, n, mode - 1);
        if (found == null && (mode != AUTO || mono == null)) return mode == AUTO ? new int[][] {full, full} : null;
        if (big && found != null) found = Logo.crisp(found, null, n, .05f);
        boolean own = mode == AUTO && mono != null;
        boolean plain = own && (found == null || Colors.plain(full, mono, found, n));
        return new int[][] {white(own ? mono : found), Colors.paint(full, plain ? mono : found, n, plain)};
    }

    private static int[] white(int[] a) {
        int[] o = new int[a.length];
        for (int i = 0; i < a.length; i++) o[i] = a[i] << 24 | 0xFFFFFF;
        return o;
    }
}
