package com.essa.sunseticons;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Every app with the icon it gets. Tap one to pick another version of it. */
public class CheckActivity extends Activity {
    private static final class App { String pkg, name; Drawable icon; Bitmap white, colored; }
    private final List<App> apps = new ArrayList<>();
    private boolean colored = true;
    private TextView title;
    private Button look;
    private final BaseAdapter grid = new BaseAdapter() {
        @Override public int getCount() { return apps.size(); }
        @Override public Object getItem(int i) { return apps.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int i, View old, ViewGroup parent) {
            App a = apps.get(i);
            LinearLayout v = old != null ? (LinearLayout) old : cell(46);
            ((ImageView) v.getChildAt(0)).setImageBitmap(colored ? a.colored : a.white);
            ((TextView) v.getChildAt(1)).setText(a.name);
            return v;
        }
    };

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private LinearLayout cell(int size) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setGravity(Gravity.CENTER_HORIZONTAL);
        v.setPadding(dp(2), dp(11), dp(2), dp(9));
        v.addView(new ImageView(this), new LinearLayout.LayoutParams(dp(size), dp(size)));
        TextView t = new TextView(this);
        t.setTextSize(12);
        t.setTextColor(getColor(R.color.light));
        t.setGravity(Gravity.CENTER);
        t.setSingleLine();
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPadding(0, dp(7), 0, 0);
        v.addView(t, new LinearLayout.LayoutParams(-1, -2));
        return v;
    }

    private Button button(LinearLayout row, String s, boolean strong, Runnable tap) {
        Button b = new Button(this);
        b.setText(s); b.setAllCaps(false); b.setTextSize(14); b.setStateListAnimator(null); b.setMinWidth(0); b.setPadding(dp(4), 0, dp(4), 0);
        b.setTextColor(getColor(strong ? R.color.dark : R.color.light));
        GradientDrawable g = new GradientDrawable();
        if (strong) g.setColor(getColor(R.color.accent)); else { g.setColor(0); g.setStroke(dp(2), getColor(R.color.light)); }
        g.setCornerRadius(dp(16));
        b.setBackground(g);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(48), 1);
        p.setMargins(dp(4), 0, dp(4), 0);
        b.setOnClickListener(v -> tap.run());
        row.addView(b, p);
        return b;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(getColor(R.color.top));
        getWindow().setNavigationBarColor(getColor(R.color.bottom));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF2447B8);
        root.setFitsSystemWindows(true);
        title = new TextView(this);
        title.setText("Drawing your icons...");
        title.setTextSize(17);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setTextColor(getColor(R.color.light));
        title.setGravity(Gravity.CENTER);
        title.setPadding(dp(12), dp(14), dp(12), dp(10));
        root.addView(title);
        GridView v = new GridView(this);
        v.setNumColumns(5);
        v.setAdapter(grid);
        v.setOnItemClickListener((p, x, i, id) -> pick(apps.get(i)));
        root.addView(v, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout row = new LinearLayout(this);
        row.setPadding(dp(8), dp(10), dp(8), dp(10));
        look = button(row, "Show white", false, () -> { colored = !colored; look.setText(colored ? "Show white" : "Show colored"); grid.notifyDataSetChanged(); });
        button(row, "Send pictures", false, this::share);
        button(row, "Make the pack", true, () -> { if (!apps.isEmpty()) PackMaker.start(this, colored); });
        root.addView(row);
        setContentView(root);
        new Thread(this::load).start();
    }

    private void load() {
        PackageManager pm = getPackageManager();
        List<App> all = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) if (seen.add(r.activityInfo.packageName)) {
            App a = new App();
            a.pkg = r.activityInfo.packageName; a.name = r.loadLabel(pm).toString(); a.icon = r.activityInfo.loadIcon(pm);
            all.add(a);
        }
        all.sort((x, y) -> x.name.compareToIgnoreCase(y.name));
        all.parallelStream().forEach(this::draw);
        runOnUiThread(() -> { apps.addAll(all); title.setText("Tap an icon to change it"); grid.notifyDataSetChanged(); });
    }

    private void draw(App a) {
        try {
            Bitmap[] b = RealIcon.both(this, a.pkg, a.icon);
            a.white = fit(b[0] != null ? b[0] : b[1], 46);
            a.colored = fit(b[1] != null ? b[1] : b[0], 46);
        } catch (RuntimeException e) { Log.w("CobaltCheck", "no icon: " + a.pkg, e); }
    }

    /** Fitted into a square, so that a long flat logo is not stretched. */
    private Bitmap fit(Bitmap m, int size) {
        if (m == null) return null;
        int n = dp(size);
        float k = Math.min(n / (float) m.getWidth(), n / (float) m.getHeight()), w = m.getWidth() * k / 2, h = m.getHeight() * k / 2;
        Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        new Canvas(b).drawBitmap(m, null, new RectF(n / 2f - w, n / 2f - h, n / 2f + w, n / 2f + h), new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG));
        return b;
    }

    /** Shows every version that exists of one icon. The last one is always the normal icon. */
    private void pick(App a) {
        title.setText("Drawing the versions of " + a.name + "...");
        new Thread(() -> {
            List<Bitmap> pictures = new ArrayList<>();
            List<Integer> modes = new ArrayList<>();
            for (int m : RealIcon.CHOICES) try {
                Bitmap[] b = RealIcon.both(this, a.pkg, a.icon, m);
                if (b == null) continue;
                Bitmap p = fit(colored ? (b[1] != null ? b[1] : b[0]) : (b[0] != null ? b[0] : b[1]), 72);
                boolean twin = p == null;
                for (Bitmap q : pictures) twin |= q.sameAs(p);
                if (!twin) { pictures.add(p); modes.add(m); }
            } catch (RuntimeException e) { Log.w("CobaltCheck", "version " + m, e); }
            runOnUiThread(() -> {
                title.setText("Tap an icon to change it");
                if (isDestroyed()) return;
                GridView v = new GridView(this);
                v.setNumColumns(3);
                v.setBackgroundColor(0xFF2447B8);
                v.setPadding(dp(8), dp(8), dp(8), dp(8));
                v.setAdapter(new BaseAdapter() {
                    @Override public int getCount() { return pictures.size(); }
                    @Override public Object getItem(int i) { return pictures.get(i); }
                    @Override public long getItemId(int i) { return i; }
                    @Override public View getView(int i, View old, ViewGroup parent) {
                        LinearLayout c = old != null ? (LinearLayout) old : cell(72);
                        ((ImageView) c.getChildAt(0)).setImageBitmap(pictures.get(i));
                        ((TextView) c.getChildAt(1)).setText(modes.get(i) == RealIcon.AUTO ? "Automatic" : modes.get(i) == RealIcon.NORMAL ? "Normal icon" : "Version " + (i + 1));
                        return c;
                    }
                });
                AlertDialog d = new AlertDialog.Builder(this).setTitle(a.name + ": pick the best one").setView(v).setNegativeButton("Cancel", null).show();
                v.setOnItemClickListener((p, x, i, id) -> {
                    d.dismiss();
                    RealIcon.setMode(getApplicationContext(), a.pkg, modes.get(i));
                    new Thread(() -> { draw(a); runOnUiThread(() -> { title.setText("Saved. Make the pack when you are done"); grid.notifyDataSetChanged(); }); }).start();
                });
            });
        }).start();
    }

    /** Pictures of all icons, normal, white and colored next to each other, to send to anyone. */
    private void share() {
        if (apps.isEmpty()) return;
        title.setText("Making the pictures...");
        List<App> all = new ArrayList<>(apps);
        new Thread(() -> {
            try {
                File dir = new File(getCacheDir(), "share");
                dir.mkdirs();
                ArrayList<Uri> uris = new ArrayList<>();
                int per = 56, cw = 350, ch = 136;
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
                for (int s = 0; s * per < all.size(); s++) {
                    int n = Math.min(per, all.size() - s * per);
                    Bitmap m = Bitmap.createBitmap(cw * 4, ch * ((n + 3) / 4), Bitmap.Config.ARGB_8888);
                    Canvas c = new Canvas(m);
                    c.drawColor(0xFF2447B8);
                    for (int i = 0; i < n; i++) {
                        App a = all.get(s * per + i);
                        float x = i % 4 * cw + 14, y = i / 4 * ch + 8;
                        Bitmap[] three = {RealIcon.both(this, a.pkg, a.icon, RealIcon.NORMAL)[0], a.white, a.colored};
                        for (int j = 0; j < 3; j++) if (three[j] != null) c.drawBitmap(three[j], null, new RectF(x + j * 108, y, x + j * 108 + 92, y + 92), p);
                        p.setColor(0xFFFFFFFF); p.setTextSize(21);
                        String t = (s * per + i + 1) + ". " + a.name;
                        c.drawText(t.substring(0, p.breakText(t, true, cw - 24, null)), x, y + 117, p);
                    }
                    File f = new File(dir, "icons-" + (s + 1) + ".png");
                    try (FileOutputStream o = new FileOutputStream(f)) { m.compress(Bitmap.CompressFormat.PNG, 100, o); }
                    uris.add(FileProvider.getUriForFile(this, "com.essa.cobalticons.files", f));
                }
                Intent i = new Intent(Intent.ACTION_SEND_MULTIPLE).setType("image/png").putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                runOnUiThread(() -> { title.setText("Tap an icon to change it"); startActivity(Intent.createChooser(i, "Send the pictures")); });
            } catch (Exception e) {
                Log.w("CobaltCheck", "share failed", e);
                runOnUiThread(() -> { title.setText("Tap an icon to change it"); Toast.makeText(this, "Could not make the pictures: " + e.getMessage(), Toast.LENGTH_LONG).show(); });
            }
        }).start();
    }
}
