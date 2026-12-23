package com.essa.sunseticons;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import org.json.JSONArray;
import org.json.JSONObject;

/** Baghdad weather from Open-Meteo (free, no key). The last good answer is kept on the phone. */
final class Weather {
    private static final String URL_ = "https://api.open-meteo.com/v1/forecast?latitude=33.3152&longitude=44.3661"
        + "&current=temperature_2m,weather_code,is_day&daily=weather_code,temperature_2m_max&timezone=Asia%2FBaghdad&forecast_days=4";
    static final long OLD = 3 * 60 * 60 * 1000L;

    boolean ready;
    int now, tomorrow, nowIcon = R.drawable.w_sun, tomorrowIcon = R.drawable.w_sun;
    boolean hasTomorrow, old;
    String label = "Tap to load";
    long at;

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("weather", Context.MODE_PRIVATE); }

    static long age(Context c) { return Math.abs(System.currentTimeMillis() - prefs(c).getLong("at", 0)); }

    static synchronized void fetch(Context c) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(URL_).openConnection();
        h.setConnectTimeout(4000);
        h.setReadTimeout(4000);
        try {
            if (h.getResponseCode() != 200) throw new IOException("HTTP " + h.getResponseCode());
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            try (InputStream in = h.getInputStream()) { for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n); }
            String body = out.toString("UTF-8");
            parse(body, System.currentTimeMillis());
            prefs(c).edit().putString("body", body).putLong("at", System.currentTimeMillis()).apply();
        } finally { h.disconnect(); }
    }

    static Weather saved(Context c) {
        try {
            String body = prefs(c).getString("body", null);
            if (body != null) return parse(body, prefs(c).getLong("at", 0));
        } catch (Exception ignored) { }
        return new Weather();
    }

    private static SimpleDateFormat baghdad(String f) {
        SimpleDateFormat d = new SimpleDateFormat(f, Locale.US);
        d.setTimeZone(TimeZone.getTimeZone("Asia/Baghdad"));
        return d;
    }

    static Weather parse(String body, long at) throws Exception {
        JSONObject o = new JSONObject(body), cur = o.getJSONObject("current"), day = o.getJSONObject("daily");
        Weather w = new Weather();
        w.at = at;
        w.now = (int) Math.round(cur.getDouble("temperature_2m"));
        int code = cur.getInt("weather_code");
        boolean light = cur.getInt("is_day") == 1;
        w.nowIcon = icon(code, light);
        w.label = word(code, light);
        // Look tomorrow up by its date, so a saved answer stays right after midnight.
        String date = baghdad("yyyy-MM-dd").format(new Date(System.currentTimeMillis() + 24 * 60 * 60 * 1000L));
        JSONArray days = day.getJSONArray("time");
        for (int i = 0; i < days.length(); i++) if (days.getString(i).equals(date)) {
            w.tomorrow = (int) Math.round(day.getJSONArray("temperature_2m_max").getDouble(i));
            w.tomorrowIcon = icon(day.getJSONArray("weather_code").getInt(i), true);
            w.hasTomorrow = true;
        }
        w.old = Math.abs(System.currentTimeMillis() - at) > OLD;
        if (w.old) w.label = "At " + baghdad("h:mm a").format(new Date(at));
        w.ready = true;
        return w;
    }

    private static int icon(int c, boolean light) {
        if (c <= 1) return light ? R.drawable.w_sun : R.drawable.w_moon;
        if (c == 2) return light ? R.drawable.w_partly : R.drawable.w_cloud;
        if (c == 3) return R.drawable.w_cloud;
        if (c <= 48) return R.drawable.w_fog;
        if (c >= 95) return R.drawable.w_storm;
        if ((c >= 71 && c <= 77) || c == 85 || c == 86) return R.drawable.w_snow;
        return R.drawable.w_rain;
    }

    private static String word(int c, boolean light) {
        if (c <= 1) return light ? "Sunny now" : "Clear now";
        if (c == 2) return "Some cloud";
        if (c == 3) return "Cloudy now";
        if (c <= 48) return "Foggy now";
        if (c >= 95) return "Storm now";
        if ((c >= 71 && c <= 77) || c == 85 || c == 86) return "Snow now";
        return c <= 57 ? "Drizzle now" : "Rain now";
    }
}
