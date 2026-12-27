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

    /** Plain symbols, with a color or 0 for the icon's own, for shaded icons and pictures that do not survive as a logo. */
    private static final Map<String, int[]> SYMBOLS = new HashMap<>();
    /** The best version of icons that need another one than the automatic: {white, colored}. Picked by looking at each. */
    private static final Map<String, int[]> BEST = new HashMap<>();
    private static final Map<String, Integer> TINTS = new HashMap<>();
    static {
        SYMBOLS.put("com.oneplus.calculator", new int[] {R.drawable.s_calculator, 0xFF9A3C});
        SYMBOLS.put("com.oplus.camera", new int[] {R.drawable.s_camera, 0x0});
        SYMBOLS.put("com.oneplus.deskclock", new int[] {R.drawable.s_clock, 0x0});
        SYMBOLS.put("com.oneplus.backuprestore", new int[] {R.drawable.s_arrows_left_right, 0x0});
        SYMBOLS.put("net.oneplus.forums", new int[] {R.drawable.s_chats, 0x0});
        SYMBOLS.put("com.coloros.compass2", new int[] {R.drawable.s_compass, 0xFF8A4A});
        SYMBOLS.put("andes.oplus.documentsreader", new int[] {R.drawable.s_files, 0x0});
        SYMBOLS.put("com.oplus.games", new int[] {R.drawable.s_game_controller, 0x0});
        SYMBOLS.put("com.heytap.browser", new int[] {R.drawable.s_planet, 0x0});
        SYMBOLS.put("com.oplus.consumerIRApp", new int[] {R.drawable.s_device_mobile_speaker, 0x0});
        SYMBOLS.put("com.oneplus.filemanager", new int[] {R.drawable.s_folder, 0x0});
        SYMBOLS.put("com.oneplus.note", new int[] {R.drawable.s_note_pencil, 0x0});
        SYMBOLS.put("com.coloros.ocrscanner", new int[] {R.drawable.s_scan, 0x0});
        SYMBOLS.put("com.oneplus.gallery", new int[] {R.drawable.s_image, 0x0});
        SYMBOLS.put("com.oneplus.soundrecorder", new int[] {R.drawable.s_microphone, 0x0});
        SYMBOLS.put("com.oplus.themestore", new int[] {R.drawable.s_paint_brush, 0xFF9A5C});
        SYMBOLS.put("com.coloros.translate", new int[] {R.drawable.s_translate, 0x0});
        SYMBOLS.put("com.coloros.video", new int[] {R.drawable.s_play, 0xFF6F66});
        SYMBOLS.put("net.oneplus.weather", new int[] {R.drawable.s_cloud_sun, 0x0});
        SYMBOLS.put("com.oneplus.brickmode", new int[] {R.drawable.s_moon_stars, 0x0});
        SYMBOLS.put("com.android.settings", new int[] {R.drawable.s_gear_six, 0x0});
        SYMBOLS.put("com.essa.foresticons", new int[] {R.drawable.s_tree, 0x7CC576});
        SYMBOLS.put("com.netease.yysls", new int[] {R.drawable.s_sword, 0xE0AE55});
        SYMBOLS.put("me.aap.fermatamod.dear.google.why.bingo2.rec", new int[] {R.drawable.s_steering_wheel, 0x74C4EE});
        SYMBOLS.put("com.rarlab.rar", new int[] {R.drawable.s_books, 0x0});
        // Thin logos whose own color is too dark or too red to read on the blue wallpaper.
        TINTS.put("com.tosot.iot", 0xFF8080);
        TINTS.put("net.miswag.miswagstore", 0xFF6A60);
        TINTS.put("com.pdfmergetool.mergepdf", 0xFF857A);
        TINTS.put("iq.gov.gudea", 0x45CC86);
        TINTS.put("com.midea.ai.overseas", 0x35D6D2);
        TINTS.put("com.elryan.app", 0x9DBEF8);
        BEST.put("iq.earthlink.ftth", new int[] {8, 8});
        BEST.put("com.amazon.mShop.android.shopping", new int[] {2, 2});
        BEST.put("com.asiacell.asiacellodp", new int[] {107, 107});
        BEST.put("com.vennapps.android.af2c119e13", new int[] {1, 1});
        BEST.put("shadeed.trexpro", new int[] {1, 1});
        BEST.put("com.brave.browser", new int[] {0, 1});
        BEST.put("com.flutter.orderii_mobile_app", new int[] {1, 0});
        BEST.put("dev.rushi.apkdownloadhelper", new int[] {101, 101});
        BEST.put("com.iraqicinema.booking", new int[] {101, 101});
        BEST.put("com.pharmpress.bnf", new int[] {1, 1});
        BEST.put("eu.sisik.hackendebug", new int[] {8, 8});
        BEST.put("com.sec.android.app.popupcalculator", new int[] {1, 1});
        BEST.put("org.fdroid.fdroid", new int[] {0, 5});
        BEST.put("com.oplus.games", new int[] {1, 1});
        BEST.put("com.oneplus.soundrecorder", new int[] {1, 1});
        BEST.put("com.coloros.translate", new int[] {1, 1});
        BEST.put("com.oneplus.brickmode", new int[] {1, 1});
        BEST.put("com.valvesoftware.android.steam.community", new int[] {7, 7});
        BEST.put("org.chromium.webapk.a6d7829eccfbbaf90_v2", new int[] {101, 101});
        BEST.put("net.miswag.miswagstore", new int[] {7, 7});
        BEST.put("com.wasilbuy", new int[] {7, 7});
        BEST.put("com.ottnavigator.iptvnavigator", new int[] {1, 1});
        BEST.put("ace.software.pocketsense", new int[] {107, 107});
        BEST.put("com.m.qr", new int[] {1, 1});
        BEST.put("com.reddit.frontpage", new int[] {7, 7});
        BEST.put("com.yablio.sendfilestotv", new int[] {0, 8});
        BEST.put("org.telegram.messenger", new int[] {1, 1});
        BEST.put("com.toters.customer", new int[] {4, 1});
        BEST.put("com.google.android.apps.translate", new int[] {0, 4});
        BEST.put("com.truecaller", new int[] {5, 5});
        BEST.put("com.coloros.ocrscanner", new int[] {7, 7});
        BEST.put("com.oplus.consumerIRApp", new int[] {7, 7});
        BEST.put("net.oneplus.weather", new int[] {0, 1});
        BEST.put("com.heytap.browser", new int[] {0, 1});
        BEST.put("andes.oplus.documentsreader", new int[] {0, 1});
        BEST.put("com.rarlab.rar", new int[] {0, 1});
    }

    static final int AUTO = Maker.AUTO, NORMAL = Maker.NORMAL;
    /** What the check page offers, in this order. */
    static final int[] CHOICES = {AUTO, 1, 2, 3, 4, Maker.OWN_SHAPE, Maker.WHOLE, Maker.LIGHT, Maker.LIGHT + Maker.BIG, Maker.STRONG, NORMAL};

    static int mode(Context c, String pkg) { return c.getSharedPreferences("icons", Context.MODE_PRIVATE).getInt(pkg, AUTO); }
    static void setMode(Context c, String pkg, int mode) {
        c.getSharedPreferences("icons", Context.MODE_PRIVATE).edit().putInt(pkg, mode).apply();
        AppsWidget.forget(c, pkg);
    }

    /** The logo twice, in white and in its own colors, the way the person chose for this app. */
    static Bitmap[] both(Context c, String pkg, Drawable icon) {
        Bitmap[] b = both(c, pkg, icon, mode(c, pkg));
        return b != null ? b : both(c, pkg, icon, AUTO);
    }

    /** Null when this version does not exist for the icon. Either of the two pictures can be null as well. */
    static Bitmap[] both(Context c, String pkg, Drawable icon, int mode) {
        int[] full = whole(icon), mono = null, symbol = null, sign = SYMBOLS.get(pkg);
        if (Build.VERSION.SDK_INT >= 33 && icon instanceof AdaptiveIconDrawable && ((AdaptiveIconDrawable) icon).getMonochrome() != null)
            mono = Logo.alpha(pixels(((AdaptiveIconDrawable) icon).getMonochrome()));
        if (sign != null) symbol = Logo.alpha(pixels(c.getDrawable(sign[0])));
        int tint = sign == null ? 0 : sign[1];
        int[] best = mode == AUTO ? BEST.get(pkg) : null;
        int[][] r;
        if (best == null) r = Maker.make(full, mono, symbol, tint, N, mode);
        else {
            int[][] w = Maker.make(full, mono, symbol, tint, N, best[0]), k = best[1] == best[0] ? w : Maker.make(full, mono, symbol, tint, N, best[1]), plain = w == null || k == null ? Maker.make(full, mono, symbol, tint, N, AUTO) : null;
            r = new int[][] {(w == null ? plain : w)[0], (k == null ? plain : k)[1]};
        }
        if (mode == AUTO) {
            // These two go by their names.
            String name = label(c, pkg), key = name.equals("KWGT") || name.equals("Trend") ? name : pkg;
            int[][] f = Fix.make(key, full, mono, N);
            if (f != null) r = new int[][] {f[0] != null ? f[0] : r == null ? full : r[0], f[1] != null ? f[1] : r == null ? full : r[1]};
            Integer hue = TINTS.get(pkg);
            if (hue != null && r != null) { r[1] = r[1].clone(); for (int i = 0; i < r[1].length; i++) r[1][i] = r[1][i] & 0xFF000000 | hue; }
        }
        return r == null ? null : new Bitmap[] {crop(Logo.alpha(r[0]), r[0]), crop(Logo.alpha(r[1]), r[1])};
    }

    private static String label(Context c, String pkg) {
        try { return c.getPackageManager().getApplicationLabel(c.getPackageManager().getApplicationInfo(pkg, 0)).toString().trim(); }
        catch (android.content.pm.PackageManager.NameNotFoundException e) { return ""; }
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
