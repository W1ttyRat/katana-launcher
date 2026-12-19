// Cyber HUD readout widgets for the home grid (time and date, battery, weather, next alarm or event); each keeps its own text size, alignment, fields and accent.
package com.local.katana;
import android.Manifest;
import android.app.AlarmManager;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.ContentUris;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Bundle;
import android.provider.CalendarContract.Instances;
import android.text.format.DateUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.RemoteViews;
public class HudWidget extends AppWidgetProvider {
    public static class Time extends HudWidget {}
    public static class Battery extends HudWidget {}
    public static class Weather extends HudWidget {}
    public static class Next extends HudWidget {}
    static final Class<?>[] KINDS = { Time.class, Battery.class, Weather.class, Next.class };
    static final int TIME = 0, BATTERY = 1, WEATHER = 2, NEXT = 3;
    static final String[][] FIELDS = { { "Time", "Date" }, { "Segment bar", "Percent", "Status" }, { "Temperature", "Condition" }, { "Alarm", "Calendar event" } };
    static final String[] SIZES = { "Small", "Medium", "Large" }, ALIGNS = { "Left", "Center", "Right" }, ACCENTS = { "Theme accent", "Theme glow", "Cyan", "Amber", "White" };
    static final int[] SP = { 22, 34, 52 }, GRAVITY = { Gravity.START, Gravity.CENTER_HORIZONTAL, Gravity.END };
    static final int[] COLORS = { 0, 0, 0xFF00E5FF, 0xFFFFC400, 0xFFFFFFFF }; // the first two come from the theme
    private static final String[] KEYS = { "size", "align", "fields", "accent" };

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) update(c, m, id);
        if (this instanceof Weather) WeatherJob.schedule(c);
    }
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { update(c, m, id); } // text is fitted to the width
    @Override public void onDeleted(Context c, int[] ids) {
        SharedPreferences.Editor e = prefs(c).edit();
        for (int id : ids) for (String k : KEYS) e.remove(id + k);
        e.apply();
    }

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("hud", 0); }

    /** Index into KINDS of a bound widget, or -1 for one from another app. */
    static int kind(Context c, int id) {
        AppWidgetProviderInfo i = AppWidgetManager.getInstance(c).getAppWidgetInfo(id);
        if (i != null) for (int k = 0; k < KINDS.length; k++) if (i.provider.equals(new ComponentName(c, KINDS[k]))) return k;
        return -1;
    }

    static void updateAll(Context c) { for (int k = 0; k < KINDS.length; k++) update(c, k); }
    static void update(Context c, int kind) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (int id : m.getAppWidgetIds(new ComponentName(c, KINDS[kind]))) update(c, m, id);
    }

    static void update(Context c, AppWidgetManager m, int id) {
        int k = kind(c, id);
        if (k < 0) return;
        SharedPreferences p = prefs(c);
        Theme th = Theme.now(c);
        int size = SP[p.getInt(id + "size", 1)], f = p.getInt(id + "fields", ~0), pick = p.getInt(id + "accent", 0), accent = pick == 0 ? th.accent : pick == 1 ? th.glow : COLORS[pick];
        boolean f0 = (f & 1) != 0, f1 = (f & 2) != 0, f2 = (f & 4) != 0;
        RemoteViews v = new RemoteViews(c.getPackageName(), th.layout(R.layout.widget_hud, R.layout.widget_hud_plain));
        th.panel(v, new int[] { th.glass(0x66), th.glass(0x66) }, th.corners == Theme.ROUNDED ? 28 : 4, 0x73);
        v.setInt(R.id.hud_root, "setGravity", GRAVITY[p.getInt(id + "align", 0)] | Gravity.CENTER_VERTICAL);
        String main = null, sub = null;
        if (k == TIME) {
            show(v, R.id.hud_time, f0); show(v, R.id.hud_date, f1);
        } else if (k == BATTERY) {
            BatteryManager bm = c.getSystemService(BatteryManager.class);
            int level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            boolean charging = bm.isCharging();
            show(v, R.id.hud_bar, f0);
            if (f0) { // the flipper alternates the two frames; equal frames while not charging look still
                v.setImageViewBitmap(R.id.hud_bar_a, bar(c, level, accent, 255));
                v.setImageViewBitmap(R.id.hud_bar_b, charging ? bar(c, level, accent, 90) : bar(c, level, accent, 255));
            }
            if (f1) main = level + "%";
            if (f2) sub = charging ? "CHARGING" : "BATTERY";
        } else if (k == WEATHER) {
            SharedPreferences w = c.getSharedPreferences("w", 0);
            if (f0) main = temperature(w);
            if (f1) sub = condition(w.getInt("c", -1));
        } else {
            String[] n = next(c, f0, f1);
            main = n[0]; sub = n[1];
        }
        float sp = fit(size, k == TIME ? 5 : main == null ? 0 : main.length(), // "00:00"
                m.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), c.getResources().getConfiguration().fontScale);
        for (int t : new int[] { R.id.hud_time, R.id.hud_main }) v.setTextViewTextSize(t, TypedValue.COMPLEX_UNIT_SP, sp);
        for (int t : new int[] { R.id.hud_date, R.id.hud_sub }) { v.setTextViewTextSize(t, TypedValue.COMPLEX_UNIT_SP, sp * 0.4f); v.setTextColor(t, accent); }
        // the font leaves blank space above and below capitals; at Large that pushed the second line out of a one-row widget
        float tight = size == SP[2] && main != null && sub != null ? -0.3f * sp : 0;
        for (int t : new int[] { R.id.hud_main, R.id.hud_sub }) v.setViewLayoutMargin(t, RemoteViews.MARGIN_TOP, tight, TypedValue.COMPLEX_UNIT_SP);
        text(v, R.id.hud_main, main); text(v, R.id.hud_sub, sub);
        m.updateAppWidget(id, v);
    }

    /** Text size, at most sp, at which a line of this many letters fits a widget this wide; a cut-off "100%" would read as 10. Width 0 is not known yet. */
    static float fit(float sp, int letters, int widthDp, float fontScale) {
        if (widthDp <= 0 || letters == 0) return sp;
        return Math.min(sp, Math.max(6, (widthDp - 24) / (0.62f * letters * fontScale))); // 24dp side padding; Space Mono letters are 0.612 em wide
    }

    private static void show(RemoteViews v, int id, boolean on) { v.setViewVisibility(id, on ? View.VISIBLE : View.GONE); }
    private static void text(RemoteViews v, int id, String s) { show(v, id, s != null); if (s != null) v.setTextViewText(id, s); }

    /** Ten segments, lit up to the battery level; alpha dims the lit ones for the charging pulse. */
    private static Bitmap bar(Context c, int level, int accent, int alpha) {
        float d = c.getResources().getDisplayMetrics().density;
        int n = 10, seg = Math.round(12 * d), gap = Math.round(3 * d), h = Math.round(8 * d);
        Bitmap b = Bitmap.createBitmap(n * seg + (n - 1) * gap, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int lit = (level + 9) / 10; // any charge left lights the first segment
        for (int i = 0; i < n; i++) {
            p.setColor(accent); p.setAlpha(i < lit ? alpha : 50);
            cv.drawRect(i * (seg + gap), 0, i * (seg + gap) + seg, h, p);
        }
        return b;
    }

    static final String UNIT = "unit"; // pref in "w", index into UNITS
    static final String[] UNITS = { "Celsius, no letter (°)", "Celsius (°C)", "Fahrenheit (°F)" };

    static String temperature(SharedPreferences w) { return temperature(w.getString("t", null), w.getInt(UNIT, 0)); }
    /** Cached Celsius value, or null before the first fetch, rounded in the chosen unit. */
    static String temperature(String celsius, int unit) {
        String suffix = unit == 2 ? "°F" : unit == 1 ? "°C" : "°";
        if (celsius == null) return "--" + suffix;
        double t = Double.parseDouble(celsius);
        return Math.round(unit == 2 ? t * 9 / 5 + 32 : t) + suffix;
    }

    /** Short label for an Open-Meteo WMO weather code. */
    static String condition(int code) {
        if (code == 0) return "CLEAR";
        if (code == 1 || code == 2) return "PARTLY CLOUDY";
        if (code == 3) return "OVERCAST";
        if (code == 45 || code == 48) return "FOG";
        if (code >= 51 && code <= 57) return "DRIZZLE";
        if (code >= 61 && code <= 67) return "RAIN";
        if (code >= 71 && code <= 77) return "SNOW";
        if (code >= 80 && code <= 82) return "SHOWERS";
        if (code == 85 || code == 86) return "SNOW SHOWERS";
        if (code >= 95 && code <= 99) return "STORM";
        return "--";
    }

    /** {time, label} of the earlier of the next alarm and the next calendar event in the coming week. */
    private static String[] next(Context c, boolean alarm, boolean event) {
        long when = Long.MAX_VALUE;
        String what = null;
        AlarmManager.AlarmClockInfo a = alarm ? c.getSystemService(AlarmManager.class).getNextAlarmClock() : null;
        if (a != null) { when = a.getTriggerTime(); what = "ALARM"; }
        if (event && c.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED) {
            long now = System.currentTimeMillis();
            Uri.Builder u = Instances.CONTENT_URI.buildUpon();
            ContentUris.appendId(u, now); ContentUris.appendId(u, now + 7 * DateUtils.DAY_IN_MILLIS);
            try (Cursor q = c.getContentResolver().query(u.build(), new String[] { Instances.BEGIN, Instances.TITLE },
                    Instances.ALL_DAY + "=0 AND " + Instances.BEGIN + ">=?", /* all-day events start at UTC midnight */ new String[] { String.valueOf(now) }, Instances.BEGIN)) {
                if (q != null && q.moveToFirst() && q.getLong(0) < when) { when = q.getLong(0); what = q.getString(1) == null ? "EVENT" : q.getString(1); }
            } catch (RuntimeException e) { /* calendar provider missing: alarm only */ }
        }
        if (what == null) return new String[] { "--:--", alarm ? "NO ALARM" : "NO EVENTS" };
        String day = DateUtils.isToday(when) ? "" : " " + DateUtils.formatDateTime(c, when, DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_ABBREV_WEEKDAY).toUpperCase();
        return new String[] { DateUtils.formatDateTime(c, when, DateUtils.FORMAT_SHOW_TIME), what + day };
    }

    /** Style menu for a HUD widget, opened from its long-press menu. */
    static void style(LauncherActivity a, int id) {
        int k = kind(a, id);
        if (k < 0) return;
        SharedPreferences p = prefs(a);
        String[] items = { "Text size: " + SIZES[p.getInt(id + "size", 1)], "Align: " + ALIGNS[p.getInt(id + "align", 0)], "Fields", "Accent: " + ACCENTS[p.getInt(id + "accent", 0)] };
        a.show(Hud.dialog(a).setTitle("Style").setItems(items, (d, i) -> {
            if (i == 2) { fields(a, id, k); return; }
            String key = KEYS[i];
            String[] opts = i == 0 ? SIZES : i == 1 ? ALIGNS : ACCENTS;
            a.show(Hud.dialog(a).setTitle(items[i].split(":")[0]).setSingleChoiceItems(opts, p.getInt(id + key, i == 0 ? 1 : 0), (d2, j) -> {
                p.edit().putInt(id + key, j).apply();
                update(a, AppWidgetManager.getInstance(a), id);
                d2.dismiss();
            }));
        }));
    }

    private static void fields(LauncherActivity a, int id, int k) {
        SharedPreferences p = prefs(a);
        String[] names = FIELDS[k];
        boolean[] on = new boolean[names.length];
        int f = p.getInt(id + "fields", ~0);
        for (int i = 0; i < on.length; i++) on[i] = (f & 1 << i) != 0;
        a.show(Hud.dialog(a).setTitle("Fields").setMultiChoiceItems(names, on, (d, i, checked) -> on[i] = checked)
                .setPositiveButton("OK", (d, w) -> {
                    int bits = 0;
                    for (int i = 0; i < on.length; i++) if (on[i]) bits |= 1 << i;
                    p.edit().putInt(id + "fields", bits).apply();
                    update(a, AppWidgetManager.getInstance(a), id);
                    // the launcher refreshes HUD widgets once the user answers
                    if (k == NEXT && on[1] && a.checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED)
                        a.requestPermissions(new String[] { Manifest.permission.READ_CALENDAR }, 3);
                }));
    }
}
