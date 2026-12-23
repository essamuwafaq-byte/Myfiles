package com.essa.sunseticons;

import android.app.job.JobParameters;
import android.app.job.JobService;
import android.util.Log;

/** Refreshes the weather about every 30 minutes, when the phone is online. */
public class WeatherJob extends JobService {
    @Override public boolean onStartJob(JobParameters p) {
        new Thread(() -> {
            try { Weather.fetch(this); } catch (Exception e) { Log.w("OutlineWeather", "fetch failed", e); }
            WeatherWidget.draw(this, null);
            jobFinished(p, false);
        }).start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters p) { return false; }
}
