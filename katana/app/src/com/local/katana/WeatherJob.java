// Refreshes coordinates from the last known location, fetches current temperature and weather code from Open-Meteo, then refreshes the widgets.
package com.local.katana;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.location.Location;
import android.location.LocationManager;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONObject;
public class WeatherJob extends JobService {
    static final String AT = "at"; // pref in "w": when the weather was fetched
    static void schedule(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        ComponentName cn = new ComponentName(c, WeatherJob.class);
        if (js.getPendingJob(1) == null) js.schedule(new JobInfo.Builder(1, cn).setPeriodic(30 * 60 * 1000L)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).build());
        js.schedule(new JobInfo.Builder(2, cn).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build()); // refresh now
    }
    static Location lastKnown(Context c) {
        LocationManager lm = c.getSystemService(LocationManager.class);
        Location best = null;
        for (String p : lm.getProviders(true)) { Location l = lm.getLastKnownLocation(p); if (l != null && (best == null || l.getTime() > best.getTime())) best = l; }
        return best;
    }
    static void saveCoords(Context c, Location l) {
        c.getSharedPreferences("w", 0).edit().putString("lat", String.valueOf(l.getLatitude())).putString("lon", String.valueOf(l.getLongitude())).apply();
    }
    @Override public boolean onStartJob(JobParameters p) {
        new Thread(() -> {
            try {
                Theme.load(this); // the wallpaper may have changed, and other launchers never reload the theme
                // Without background location this is denied or null; the last cached coordinates are used instead.
                try { Location l = lastKnown(this); if (l != null) saveCoords(this, l); } catch (SecurityException e) { }
                android.content.SharedPreferences sp = getSharedPreferences("w", 0);
                if (sp.contains("lat")) {
                    String u = "https://api.open-meteo.com/v1/forecast?current=temperature_2m,weather_code&latitude=" + sp.getString("lat", "") + "&longitude=" + sp.getString("lon", "");
                    HttpURLConnection h = (HttpURLConnection) new URL(u).openConnection();
                    h.setConnectTimeout(10000); h.setReadTimeout(10000);
                    try (InputStream in = h.getInputStream()) {
                        JSONObject cur = new JSONObject(new String(in.readAllBytes())).getJSONObject("current");
                        sp.edit().putString("t", String.valueOf(cur.getDouble("temperature_2m"))).putInt("c", cur.optInt("weather_code", -1)).putLong(AT, System.currentTimeMillis()).apply();
                    }
                    ClockWidget.update(this);
                    HudWidget.update(this, HudWidget.WEATHER);
                }
            } catch (Exception e) { /* keep old value, periodic job retries */ }
            jobFinished(p, false);
        }).start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters p) { return true; }
}