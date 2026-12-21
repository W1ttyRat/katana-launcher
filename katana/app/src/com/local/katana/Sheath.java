// Sheathed apps, which need a slash to open, and daily limits, which any app can have; today's use of an app from the usage log, and the check that a stroke crosses the icon.
package com.local.katana;
import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.os.Process;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import org.json.JSONException;
import org.json.JSONObject;
final class Sheath {
    // pref in "home": JSON of app key to daily limit in minutes, 0 for none; below 0 the app has only that limit and is not sheathed
    static final String APPS = "sheathed", EXPLAINED = "sheathExplained"; // EXPLAINED: true once the first Sheathe has told what it does

    static JSONObject apps(Context c) {
        try { return new JSONObject(c.getSharedPreferences("home", 0).getString(APPS, "{}")); }
        catch (JSONException e) { return new JSONObject(); } // only set and Backup write it, both valid
    }
    /** What APPS holds for the app, or null. */
    static Integer get(Context c, String key) { JSONObject o = apps(c); return o.has(key) ? (Integer) o.optInt(key) : null; }
    static boolean sheathed(Integer saved) { return saved != null && saved >= 0; }
    /** Daily limit in minutes, 0 for none. */
    static int limit(Integer saved) { return saved == null ? 0 : Math.abs(saved); }
    /** What to save for an app, null for neither. */
    static Integer value(boolean sheathed, int limit) { return sheathed ? (Integer) limit : limit > 0 ? (Integer) (-limit) : null; }
    static boolean valid(int saved) { return Math.abs((long) saved) <= 24 * 60; }

    static void set(Context c, String key, boolean sheathed, int limit) {
        JSONObject o = apps(c);
        try { o.put(key, value(sheathed, limit)); } catch (JSONException e) { throw new IllegalStateException(e); } // put with null removes
        c.getSharedPreferences("home", 0).edit().putString(APPS, o.toString()).apply();
    }
    /** o as the text to save; throws if it holds a bad limit. */
    static String checked(JSONObject o) throws JSONException {
        for (Iterator<String> i = o.keys(); i.hasNext(); ) if (!valid(o.getInt(i.next()))) throw new JSONException("bad limit");
        return o.toString();
    }
    /** Key of a sheathed, else a limited app in the package of a shortcut saved as "package/id", or null; a restored backup may hold one without the slash. */
    static String in(Context c, String shortcut) {
        JSONObject o = apps(c);
        Map<String, Integer> saved = new LinkedHashMap<>();
        for (Iterator<String> i = o.keys(); i.hasNext(); ) { String k = i.next(); saved.put(k, o.optInt(k)); }
        return in(saved, shortcut);
    }
    static String in(Map<String, Integer> saved, String shortcut) {
        String pkg = shortcut.substring(0, shortcut.indexOf('/') + 1), limited = null;
        if (pkg.isEmpty()) return null;
        for (Map.Entry<String, Integer> e : saved.entrySet()) if (e.getKey().startsWith(pkg)) {
            if (sheathed(e.getValue())) return e.getKey();
            limited = e.getKey();
        }
        return limited;
    }

    static boolean access(Context c) {
        return c.getSystemService(AppOpsManager.class).unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName()) == AppOpsManager.MODE_ALLOWED;
    }
    /** Minutes the package was on screen since midnight; needs access(). Counted from events, since the system's daily totals do not start at midnight. */
    static int usedToday(Context c, String pkg) {
        long day = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        Meter m = new Meter(day);
        // shortcut: an app opened more than 6 hours before midnight and never left is not counted, look further back if that matters
        UsageEvents es = c.getSystemService(UsageStatsManager.class).queryEvents(day - 6 * 3600_000, System.currentTimeMillis());
        UsageEvents.Event e = new UsageEvents.Event();
        while (es != null && es.getNextEvent(e)) { // null while the user is locked
            int t = e.getEventType();
            boolean own = pkg.equals(e.getPackageName());
            if (own && t == UsageEvents.Event.ACTIVITY_RESUMED) m.on(e.getTimeStamp());
            else if (own && t == UsageEvents.Event.ACTIVITY_PAUSED || t == UsageEvents.Event.SCREEN_NON_INTERACTIVE || t == UsageEvents.Event.DEVICE_SHUTDOWN
                    || t == UsageEvents.Event.ACTIVITY_RESUMED && c.getPackageName().equals(e.getPackageName())) m.off(e.getTimeStamp()); // back home: a crashed app may never report a pause
        }
        return (int) (m.sum / 60_000);
    }
    /** Adds up on-screen time after from. */
    static class Meter {
        final long from; long sum; private long start = -1;
        Meter(long from) { this.from = from; }
        void on(long t) { if (start < 0) start = Math.max(t, from); }
        void off(long t) { if (start >= 0) sum += Math.max(0, t - start); start = -1; }
    }

    /** Whether the stroke from (x0, y0) to (x1, y1) cuts through the icon of radius r around (cx, cy): long enough and near its middle. */
    static boolean across(float x0, float y0, float x1, float y1, float cx, float cy, float r) {
        float dx = x1 - x0, dy = y1 - y0, len = (float) Math.hypot(dx, dy);
        if (len < 1.5f * r) return false;
        float k = Math.max(0, Math.min(1, ((cx - x0) * dx + (cy - y0) * dy) / (len * len))); // nearest point of the stroke to the middle
        return Math.hypot(x0 + k * dx - cx, y0 + k * dy - cy) <= r / 2;
    }
}
