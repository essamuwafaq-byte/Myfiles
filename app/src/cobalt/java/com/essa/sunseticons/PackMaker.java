package com.essa.sunseticons;

import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Log;
import android.widget.Toast;
import com.android.apksig.ApkSigner;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** Fills an empty icon pack with the icons of the apps on this phone, signs it here and installs it. Nothing leaves the phone. */
public class PackMaker extends BroadcastReceiver {
    private static final int SLOTS = 260, SIZE = 288;
    private static final String TAG = "CobaltPack", KEY = "pack";

    static void start(MainActivity a, boolean colored) {
        PackageManager pm = a.getPackageManager();
        if (!pm.canRequestPackageInstalls()) {
            Toast.makeText(a, "Allow Cobalt Icons to install apps, then go back and tap again", Toast.LENGTH_LONG).show();
            a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + a.getPackageName())));
            return;
        }
        AlertDialog wait = new AlertDialog.Builder(a).setMessage("Drawing the icons of all your apps. This takes up to a minute.").setCancelable(false).show();
        Context c = a.getApplicationContext();
        new Thread(() -> {
            String error = null;
            try { install(c, build(c, colored), colored); } catch (Throwable e) { Log.w(TAG, "failed", e); error = "Could not make the pack: " + e; }
            String say = error;
            a.runOnUiThread(() -> {
                if (!a.isDestroyed()) wait.dismiss();
                if (say != null) Toast.makeText(c, say, Toast.LENGTH_LONG).show();
            });
        }).start();
    }

    private static File build(Context c, boolean colored) throws Exception {
        PackageManager pm = c.getPackageManager();
        List<ActivityInfo> apps = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0))
            if (apps.size() < SLOTS && seen.add(r.activityInfo.packageName + "/" + r.activityInfo.name)) apps.add(r.activityInfo);
        List<byte[]> icons = IntStream.range(0, apps.size()).parallel().mapToObj(i -> icon(c, apps.get(i), colored)).collect(Collectors.toList());
        BinaryXml filter = new BinaryXml(), list = new BinaryXml();
        StringBuilder filterText = new StringBuilder("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n"), listText = new StringBuilder(filterText);
        list.add("category", "title", "Your apps");
        listText.append("<category title=\"Your apps\" />\n");
        for (int i = 0; i < apps.size(); i++) {
            if (icons.get(i).length == 0) continue;
            String app = "ComponentInfo{" + apps.get(i).packageName + "/" + apps.get(i).name + "}", slot = slot(i);
            filter.add("item", "component", app, "drawable", slot);
            filterText.append("<item component=\"").append(app).append("\" drawable=\"").append(slot).append("\" />\n");
            list.add("item", "drawable", slot);
            listText.append("<item drawable=\"").append(slot).append("\" />\n");
        }
        File raw = new File(c.getCacheDir(), "raw.apk"), out = new File(c.getCacheDir(), "pack.apk");
        Pattern name = Pattern.compile("i(\\d{3})\\.png$");
        try (ZipInputStream in = new ZipInputStream(c.getAssets().open(colored ? "pack_color.apk" : "pack_white.apk")); ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(raw))) {
            for (ZipEntry e; (e = in.getNextEntry()) != null; ) {
                String n = e.getName();
                if (n.startsWith("META-INF/")) continue;
                byte[] b = all(in);
                Matcher m = name.matcher(n);
                if (m.find()) { int i = Integer.parseInt(m.group(1)); if (i < icons.size() && icons.get(i).length > 0) b = icons.get(i); }
                else if (n.equals("res/xml/appfilter.xml")) b = filter.bytes("resources");
                else if (n.equals("res/xml/drawable.xml")) b = list.bytes("resources");
                else if (n.equals("assets/appfilter.xml")) b = (filterText + "</resources>\n").getBytes(StandardCharsets.UTF_8);
                else if (n.equals("assets/drawable.xml")) b = (listText + "</resources>\n").getBytes(StandardCharsets.UTF_8);
                ZipEntry o = new ZipEntry(n);
                // Android wants its resource table unpacked.
                if (n.equals("resources.arsc") || n.endsWith(".png")) {
                    CRC32 crc = new CRC32();
                    crc.update(b);
                    o.setMethod(ZipEntry.STORED); o.setSize(b.length); o.setCompressedSize(b.length); o.setCrc(crc.getValue());
                }
                zip.putNextEntry(o);
                zip.write(b);
                zip.closeEntry();
            }
        }
        KeyStore k = KeyStore.getInstance("AndroidKeyStore");
        k.load(null);
        if (!k.containsAlias(KEY)) {
            KeyPairGenerator g = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, "AndroidKeyStore");
            g.initialize(new KeyGenParameterSpec.Builder(KEY, KeyProperties.PURPOSE_SIGN).setKeySize(2048)
                .setDigests(KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA512).setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1).build());
            g.generateKeyPair();
        }
        ApkSigner.SignerConfig who = new ApkSigner.SignerConfig.Builder("pack", (PrivateKey) k.getKey(KEY, null), Collections.singletonList((X509Certificate) k.getCertificate(KEY))).build();
        new ApkSigner.Builder(Collections.singletonList(who)).setInputApk(raw).setOutputApk(out).setMinSdkVersion(26)
            .setV1SigningEnabled(false).setV2SigningEnabled(true).setV3SigningEnabled(false).setV4SigningEnabled(false).build().sign();
        raw.delete();
        return out;
    }

    private static String slot(int i) { return String.format(java.util.Locale.US, "i%03d", i); }

    private static byte[] all(InputStream in) throws java.io.IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[16384];
        for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
        return o.toByteArray();
    }

    /** The finished PNG, or nothing when the icon cannot be read: that app then keeps its own. */
    private static byte[] icon(Context c, ActivityInfo a, boolean colored) {
        try {
            Drawable d = a.loadIcon(c.getPackageManager());
            boolean as = AppsWidget.kept(c).contains(a.packageName);
            Bitmap[] both = as ? null : RealIcon.both(c, a.packageName, d);
            Bitmap m = as ? RealIcon.original(d) : colored && both[1] != null || both[0] == null ? both[1] : both[0];
            if (m == null) return new byte[0];
            float box = SIZE * .78f, k = Math.min(box / m.getWidth(), box / m.getHeight()), w = m.getWidth() * k / 2, h = m.getHeight() * k / 2, mid = SIZE / 2f;
            Bitmap b = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
            new Canvas(b).drawBitmap(m, null, new RectF(mid - w, mid - h, mid + w, mid + h), new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG));
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            b.compress(Bitmap.CompressFormat.PNG, 100, o);
            return o.toByteArray();
        } catch (RuntimeException e) { Log.w(TAG, "no icon: " + a.packageName, e); return new byte[0]; }
    }

    private static void install(Context c, File apk, boolean colored) throws Exception {
        PackageInstaller i = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        p.setAppPackageName(pack(colored));
        int id = i.createSession(p);
        try (PackageInstaller.Session s = i.openSession(id)) {
            try (OutputStream o = s.openWrite("pack", 0, apk.length()); FileInputStream in = new FileInputStream(apk)) {
                byte[] b = new byte[65536];
                for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
                s.fsync(o);
            }
            s.commit(PendingIntent.getBroadcast(c, colored ? 21 : 20, new Intent(c, PackMaker.class).putExtra("colored", colored),
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0)).getIntentSender());
        }
        apk.delete();
    }

    private static String pack(boolean colored) { return "com.essa.cobaltpack." + (colored ? "color" : "white"); }

    @Override public void onReceive(Context c, Intent i) {
        boolean colored = i.getBooleanExtra("colored", false);
        String name = colored ? "Cobalt Color" : "Cobalt White", say;
        int status = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT);
            if (ask != null) c.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return;
        }
        if (status == PackageInstaller.STATUS_SUCCESS) say = name + " is ready with " + count(c, pack(colored)) + " icons. Pick it in Wallpapers & style > Icons";
        else if (status == PackageInstaller.STATUS_FAILURE_ABORTED) say = "Not installed";
        else if (status == PackageInstaller.STATUS_FAILURE_CONFLICT || status == PackageInstaller.STATUS_FAILURE_INCOMPATIBLE) say = "Uninstall the old " + name + " first, then try again";
        else say = name + " did not install: " + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
        Log.i(TAG, say);
        Toast.makeText(c, say, Toast.LENGTH_LONG).show();
    }

    /** Reads the installed pack back the way a launcher does. */
    private static int count(Context c, String pkg) {
        int n = 0;
        try {
            Resources r = c.getPackageManager().getResourcesForApplication(pkg);
            XmlResourceParser x = r.getXml(r.getIdentifier("appfilter", "xml", pkg));
            for (int e = x.next(); e != XmlResourceParser.END_DOCUMENT; e = x.next()) if (e == XmlResourceParser.START_TAG && "item".equals(x.getName()) && x.getAttributeValue(null, "component") != null) {
                Drawable d = r.getDrawable(r.getIdentifier(x.getAttributeValue(null, "drawable"), "drawable", pkg), null);
                if (d.getIntrinsicWidth() > 9) n++;
            }
        } catch (Exception e) { Log.w(TAG, "cannot read the pack", e); }
        return n;
    }
}
