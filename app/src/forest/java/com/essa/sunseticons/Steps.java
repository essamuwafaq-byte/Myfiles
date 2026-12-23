package com.essa.sunseticons;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;
import com.google.android.gms.common.ConnectionResult;
import com.google.android.gms.common.GoogleApiAvailability;
import com.google.android.gms.fitness.FitnessLocal;
import com.google.android.gms.fitness.LocalRecordingClient;
import com.google.android.gms.fitness.data.LocalBucket;
import com.google.android.gms.fitness.data.LocalDataPoint;
import com.google.android.gms.fitness.data.LocalDataSet;
import com.google.android.gms.fitness.data.LocalDataType;
import com.google.android.gms.fitness.data.LocalField;
import com.google.android.gms.fitness.request.LocalDataReadRequest;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.concurrent.TimeUnit;

/** Today's steps, counted on the phone by Google Play services. No Google account or upload. */
final class Steps {
    private static final String TAG = "ForestSteps";
    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("steps", Context.MODE_PRIVATE); }

    static boolean allowed(Context c) {
        return Build.VERSION.SDK_INT < 29 || c.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED;
    }

    /** The last count read today, or -1 when there is none yet. */
    static int today(Context c) {
        if (!allowed(c)) return -1;
        String day = prefs(c).getString("day", null);
        if (day == null) return -1;
        return day.equals(LocalDate.now().toString()) ? prefs(c).getInt("count", 0) : 0;
    }

    /** Subscribes (harmless when already subscribed), reads today's total and then runs done, always once. */
    static void read(Context c, Runnable done) {
        if (Build.VERSION.SDK_INT < 29 || !allowed(c) || GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(c,
                LocalRecordingClient.LOCAL_RECORDING_CLIENT_STEPS_MIN_VERSION_CODE) != ConnectionResult.SUCCESS) {
            Log.w(TAG, "not available, allowed=" + allowed(c));
            done.run();
            return;
        }
        LocalRecordingClient client = FitnessLocal.getLocalRecordingClient(c);
        LocalDate day = LocalDate.now();
        long from = day.atStartOfDay(ZoneId.systemDefault()).toEpochSecond(), to = Math.max(from + 1, System.currentTimeMillis() / 1000);
        client.subscribe(LocalDataType.TYPE_STEP_COUNT_DELTA).continueWithTask(t -> {
            if (!t.isSuccessful()) Log.w(TAG, "subscribe failed", t.getException());
            return client.readData(new LocalDataReadRequest.Builder().aggregate(LocalDataType.TYPE_STEP_COUNT_DELTA)
                .bucketByTime(1, TimeUnit.DAYS).setTimeRange(from, to, TimeUnit.SECONDS).build());
        }).addOnCompleteListener(t -> {
            if (t.isSuccessful()) {
                int n = 0;
                for (LocalBucket b : t.getResult().getBuckets()) for (LocalDataSet s : b.getDataSets()) for (LocalDataPoint p : s.getDataPoints())
                    n += p.getValue(LocalField.FIELD_STEPS).asInt();
                prefs(c).edit().putString("day", day.toString()).putInt("count", n).apply();
                Log.i(TAG, "steps today: " + n);
            } else Log.w(TAG, "read failed", t.getException());
            done.run();
        });
    }
}
