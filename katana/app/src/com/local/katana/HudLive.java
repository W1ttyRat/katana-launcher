// Live values for the custom HUD widget: memory, steps today and network speed. Redraws those widgets every 3 seconds, only while the home screen is visible.
package com.local.katana;
import android.Manifest;
import android.app.ActivityManager;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.TrafficStats;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.time.LocalDate;
import java.util.Locale;
final class HudLive implements SensorEventListener {
    private static final int EVERY = 3000; // ms
    private static final String DAY = "stepDay", BASE = "stepBase", LAST = "stepLast"; // prefs in "hud"
    private static String speed = "--"; // last measured
    private final Context c;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::tick;
    private long rx, tx, at; // traffic counters at the last tick; at 0 means none yet
    private boolean counting; // the step sensor is on

    HudLive(Context c) { this.c = c; }

    void start() { stop(); tick(); }
    void stop() {
        handler.removeCallbacks(tick);
        at = 0;
        if (counting) c.getSystemService(SensorManager.class).unregisterListener(this);
        counting = false;
    }

    private void tick() {
        handler.postDelayed(tick, EVERY);
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, HudWidget.Custom.class));
        boolean steps = false, net = false;
        for (int id : ids) { String o = HudWidget.order(c, id); steps |= has(o, HudWidget.STEPS); net |= has(o, HudWidget.NET); }
        if (net) measure(); else at = 0;
        steps &= allowed(c);
        if (steps != counting) {
            SensorManager sm = c.getSystemService(SensorManager.class);
            if (steps) counting = sm.registerListener(this, sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER), SensorManager.SENSOR_DELAY_NORMAL);
            else { sm.unregisterListener(this); counting = false; }
        }
        SharedPreferences p = HudWidget.prefs(c);
        if (!steps && p.contains(DAY)) p.edit().remove(DAY).remove(BASE).remove(LAST).apply(); // else steps walked meanwhile would count as today's once the field is back
        for (int id : ids) {
            String o = HudWidget.order(c, id);
            if (has(o, HudWidget.RAM) || has(o, HudWidget.STEPS) || has(o, HudWidget.NET)) HudWidget.update(c, m, id);
        }
    }
    private static boolean has(String order, int field) { return order.indexOf('0' + field) >= 0; }

    private void measure() {
        long r = TrafficStats.getTotalRxBytes(), t = TrafficStats.getTotalTxBytes(), now = SystemClock.elapsedRealtime();
        if (r < 0 || t < 0) { speed = "N/A"; return; } // TrafficStats.UNSUPPORTED
        if (at > 0 && now > at) speed = "↓" + rate((r - rx) * 1000 / (now - at)) + " ↑" + rate((t - tx) * 1000 / (now - at));
        rx = r; tx = t; at = now;
    }
    static String speed() { return speed; }
    /** Bytes per second in at most 4 characters up to 999 MB/s. */
    static String rate(long bytes) {
        long k = Math.max(0, bytes) / 1024; // the counters can drop when a network goes away
        return k < 1000 ? k + "K" : k < 10 * 1024 ? String.format(Locale.ROOT, "%.1fM", Math.min(9.9f, k / 1024f)) : k / 1024 + "M";
    }

    static int ramPercent(Context c) {
        ActivityManager.MemoryInfo i = new ActivityManager.MemoryInfo();
        c.getSystemService(ActivityManager.class).getMemoryInfo(i);
        return Math.round(100f * (i.totalMem - i.availMem) / i.totalMem);
    }

    static boolean allowed(Context c) { return c.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED; }
    static String stepsText(Context c) {
        if (c.getSystemService(SensorManager.class).getDefaultSensor(Sensor.TYPE_STEP_COUNTER) == null) return "NO SENSOR";
        if (!allowed(c)) return "NO ACCESS";
        SharedPreferences p = HudWidget.prefs(c);
        if (!p.contains(DAY)) return "--"; // the sensor has not reported yet
        return String.valueOf(p.getLong(DAY, 0) == LocalDate.now().toEpochDay() ? p.getLong(LAST, 0) - p.getLong(BASE, 0) : 0);
    }
    @Override public void onSensorChanged(SensorEvent e) {
        SharedPreferences p = HudWidget.prefs(c);
        long[] s = count(p.contains(DAY) ? new long[] { p.getLong(DAY, 0), p.getLong(BASE, 0), p.getLong(LAST, 0) } : null, LocalDate.now().toEpochDay(), (long) e.values[0]);
        p.edit().putLong(DAY, s[0]).putLong(BASE, s[1]).putLong(LAST, s[2]).apply();
    }
    @Override public void onAccuracyChanged(Sensor s, int a) { }

    /**
     * New {day, base, last} after the sensor, which counts since boot, reports total; steps today are last - base. Old is null the first time.
     * After a whole day without a reading today's share is unknown, so the count starts over.
     * shortcut: steps walked between the last reading of one day and the first of the next count for the next day, add a midnight alarm if that matters
     */
    static long[] count(long[] old, long day, long total) {
        if (old == null || day - old[0] > 1) return new long[] { day, total, total };
        long base = old[1], last = old[2];
        if (total < last) { base -= last; last = 0; } // restarted: the counter began again at 0
        return new long[] { day, day == old[0] ? base : last, total };
    }
}
