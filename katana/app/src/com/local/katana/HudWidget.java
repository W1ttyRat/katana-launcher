// Cyber HUD readout widgets for the home grid (time and date, battery, weather, next alarm or event, or a custom list of fields); each keeps its own text size, alignment, fields and accent.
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
import android.os.Environment;
import android.os.StatFs;
import android.provider.CalendarContract.Instances;
import android.text.SpannableString;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.RemoteViews;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.provider.AlarmClock;
import android.provider.Settings;
import java.util.ArrayList;
import java.util.List;
public class HudWidget extends AppWidgetProvider {
    public static class Time extends HudWidget {}
    public static class Battery extends HudWidget {}
    public static class Weather extends HudWidget {}
    public static class Next extends HudWidget {}
    public static class Custom extends HudWidget {}
    static final Class<?>[] KINDS = { Time.class, Battery.class, Weather.class, Next.class, Custom.class };
    static final int TIME = 0, BATTERY = 1, WEATHER = 2, NEXT = 3, CUSTOM = 4;
    static final String[][] FIELDS = { { "Time", "Date" }, { "Segment bar", "Percent", "Status" }, { "Temperature", "Condition" }, { "Alarm", "Calendar event" } };
    // fields of the custom widget; its "order" pref holds their indexes as digits, in the order shown
    static final String[] CUSTOM_FIELDS = { "Time", "Date", "Battery", "RAM", "Storage", "Steps", "Network speed", "Weather", "Next alarm" };
    static final int DATE = 1, RAM = 3, STEPS = 5, NET = 6, FORECAST = 7, ALARM = 8;
    private static final int[] LETTERS = { 5, 10, 8, 8, 9, 11, 15, 0, 0 }; // room kept for the longest usual value, so the text size does not jump with it
    static final String[] SIZES = { "Small", "Medium", "Large" }, ALIGNS = { "Left", "Center", "Right" }, ACCENTS = { "Theme accent", "Theme glow", "Cyan", "Amber", "White" };
    static final int[] SP = { 22, 34, 52 }, GRAVITY = { Gravity.START, Gravity.CENTER_HORIZONTAL, Gravity.END };
    static final int[] COLORS = { 0, 0, 0xFF00E5FF, 0xFFFFC400, 0xFFFFFFFF }; // the first two come from the theme
    private static final String[] KEYS = { "size", "align", "fields", "accent", "order" };

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) update(c, m, id);
        if (this instanceof Weather || this instanceof Custom) WeatherJob.schedule(c);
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

    static void updateAll(Context c) { for (int k = 0; k < KINDS.length; k++) redraw(c, k); }
    /** Redraws the widgets of this kind, and the custom ones, which may show the same value. */
    static void update(Context c, int kind) { redraw(c, kind); redraw(c, CUSTOM); }
    private static void redraw(Context c, int kind) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (int id : m.getAppWidgetIds(new ComponentName(c, KINDS[kind]))) update(c, m, id);
    }

    static void update(Context c, AppWidgetManager m, int id) {
        int k = kind(c, id);
        if (k >= 0) m.updateAppWidget(id, views(c, k, id, m.getAppWidgetOptions(id)));
    }
    /** What a new widget of this size would show, or null if it is not one of these. */
    static RemoteViews preview(Context c, ComponentName widget, int widthDp, int heightDp) {
        Bundle o = new Bundle();
        o.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, widthDp); o.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, heightDp);
        for (int k = 0; k < KINDS.length; k++) if (widget.equals(new ComponentName(c, KINDS[k]))) return views(c, k, AppWidgetManager.INVALID_APPWIDGET_ID, o);
        return null;
    }
    /** The glass all rectangular Katana widgets share. */
    static void panel(RemoteViews v, Theme t) { t.panel(v, new int[] { t.glass(0x66), t.glass(0x66) }, t.corners == Theme.ROUNDED ? 28 : 4, 0x73); }
    private static RemoteViews views(Context c, int k, int id, Bundle o) {
        SharedPreferences p = prefs(c);
        Theme th = Theme.now(c);
        int size = SP[p.getInt(id + "size", 1)], f = p.getInt(id + "fields", ~0), pick = p.getInt(id + "accent", 0), accent = pick == 0 ? th.accent : pick == 1 ? th.glow : COLORS[pick];
        boolean f0 = (f & 1) != 0, f1 = (f & 2) != 0, f2 = (f & 4) != 0;
        RemoteViews v = new RemoteViews(c.getPackageName(), th.layout(R.layout.widget_hud, R.layout.widget_hud_plain));
        panel(v, th);
        v.setInt(R.id.hud_root, "setGravity", GRAVITY[p.getInt(id + "align", 0)] | Gravity.CENTER_VERTICAL);
        String main = null, sub = null;
        PendingIntent open = null;
        if (k == TIME) {
            show(v, R.id.hud_time, f0); show(v, R.id.hud_date, f1);
            open = tap(c, ALARM);
            v.setOnClickPendingIntent(R.id.hud_date, tap(c, DATE));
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
            open = tap(c, 2);
            if (f2) sub = charging ? "CHARGING" : "BATTERY";
        } else if (k == WEATHER) {
            SharedPreferences w = c.getSharedPreferences("w", 0);
            if (f0) main = temperature(w);
            open = tap(c, FORECAST);
            if (f1) sub = condition(w.getInt("c", -1));
        } else if (k == CUSTOM) {
            rows(c, v, order(c, id), size, GRAVITY[p.getInt(id + "align", 0)], accent, o);
        } else {
            String[] n = next(c, f0, f1);
            main = n[0]; sub = n[1];
            open = n[2] == null ? tap(c, ALARM) : tap(c, DATE, new Intent(Intent.ACTION_VIEW, Uri.parse("content://com.android.calendar/time/" + n[2])));
        }
        int letters = k == TIME ? 5 : main == null ? 0 : main.length(); // "00:00"
        if (k == BATTERY && f2) letters = Math.max(letters, 4); // "CHARGING" at 0.4 of the size, with its letter spacing
        float scale = c.getResources().getConfiguration().fontScale;
        float sp = fitHeight(fit(size, letters, o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), scale), o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT), scale);
        for (int t : new int[] { R.id.hud_time, R.id.hud_main }) v.setTextViewTextSize(t, TypedValue.COMPLEX_UNIT_SP, sp);
        for (int t : new int[] { R.id.hud_date, R.id.hud_sub }) { v.setTextViewTextSize(t, TypedValue.COMPLEX_UNIT_SP, sp * 0.4f); v.setTextColor(t, accent); }
        // the font leaves blank space above and below capitals; at Large that pushed the second line out of a one-row widget
        float tight = size == SP[2] && main != null && sub != null ? -0.3f * sp : 0;
        for (int t : new int[] { R.id.hud_main, R.id.hud_sub }) v.setViewLayoutMargin(t, RemoteViews.MARGIN_TOP, tight, TypedValue.COMPLEX_UNIT_SP);
        if (open != null) v.setOnClickPendingIntent(R.id.hud_root, open); // each field of a custom widget has its own
        text(v, R.id.hud_main, main); text(v, R.id.hud_sub, sub);
        return v;
    }

    static final float EM = 0.65f; // room for one letter, in em: Chakra Petch averages up to 0.636 on wide texts, and Fonts squeezes wider fonts to this
    /** Text size, at most sp, at which a line of this many letters fits a widget this wide; a cut-off "100%" would read as 10. Width 0 is not known yet. */
    static float fit(float sp, int letters, int widthDp, float fontScale) {
        if (widthDp <= 0 || letters == 0) return sp;
        return Math.min(sp, Math.max(6, (widthDp - 24) / (EM * letters * fontScale))); // 24dp side padding
    }

    /** Keeps the second line inside the widget at large font sizes: smaller text if there is no room, but never smaller than it looks at the normal font size. Height 0 is not known yet. */
    static float fitHeight(float sp, int heightDp, float fontScale) {
        if (fontScale <= 1 || heightDp <= 0) return sp;
        return Math.min(sp, Math.max(sp / fontScale, (heightDp - 22) / (2.1f * fontScale))); // 12dp padding and the battery bar; lines are at most 1.32 em high in the bundled fonts, the second one 0.4 of that
    }

    static String order(Context c, int id) { return prefs(c).getString(id + "order", "0234"); }

    /** Fills the custom widget with its fields, in as many columns as give the largest text. */
    private static void rows(Context c, RemoteViews v, String order, int size, int gravity, int accent, Bundle o) {
        int n = order.length(), letters = 0;
        String[] texts = new String[Math.max(1, n)];
        if (n == 0) { texts[0] = "FIELDS --"; letters = texts[0].length(); }
        for (int i = 0; i < n; i++) {
            int f = order.charAt(i) - '0';
            texts[i] = f < 2 ? null : value(c, f);
            int len = f == 0 ? 0 : f == 1 ? DateFormat.format("EEE d MMM", System.currentTimeMillis()).length() : texts[i].length();
            letters = Math.max(letters, Math.max(len, LETTERS[f]));
        }
        // before the first layout the size is not known, so the smallest one is assumed
        int w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT);
        float[] g = grid(size, texts.length, letters, w > 0 ? w : 110, h > 0 ? h : 50, c.getResources().getConfiguration().fontScale);
        int cols = (int) g[0];
        show(v, R.id.hud_rows, true);
        v.removeAllViews(R.id.hud_rows); // a redraw reuses the views of the one before
        for (int i = 0; i < texts.length; i += cols) {
            RemoteViews row = new RemoteViews(c.getPackageName(), R.layout.hud_row);
            for (int j = i; j < i + cols; j++) { // cells past the last field stay empty and keep the columns aligned
                RemoteViews cell = new RemoteViews(c.getPackageName(), R.layout.hud_cell);
                cell.setInt(R.id.hud_cell, "setGravity", gravity);
                if (j < texts.length) {
                    if (n > 0) cell.setOnClickPendingIntent(R.id.hud_cell, tap(c, order.charAt(j) - '0'));
                    boolean clock = texts[j] == null;
                    int t = clock ? R.id.hud_cell_clock : R.id.hud_cell_text;
                    show(cell, t, true);
                    cell.setTextViewTextSize(t, TypedValue.COMPLEX_UNIT_SP, g[1]);
                    if (clock) {
                        boolean date = order.charAt(j) == '1';
                        cell.setCharSequence(t, "setFormat24Hour", date ? "EEE d MMM" : "HH:mm");
                        cell.setCharSequence(t, "setFormat12Hour", date ? "EEE d MMM" : "h:mm");
                        if (date) cell.setTextColor(t, accent);
                    } else {
                        SpannableString s = new SpannableString(texts[j]);
                        s.setSpan(new ForegroundColorSpan(accent), 0, texts[j].indexOf(' '), 0); // the label
                        cell.setTextViewText(t, s);
                    }
                }
                row.addView(R.id.hud_row, cell);
            }
            v.addView(R.id.hud_rows, row);
        }
    }

    /** {columns, text size in sp} that shows n fields of this many letters largest, at most max, in a widget of this size. */
    static float[] grid(float max, int n, int letters, int widthDp, int heightDp, float fontScale) {
        float[] best = { 1, 0 };
        for (int cols = 1; cols <= n; cols++) {
            int rows = (n + cols - 1) / cols;
            float wide = (widthDp - 24) / (EM * cols * (letters + (cols > 1 ? 1 : 0)) * fontScale); // like fit, plus a space between columns
            float high = (heightDp - 12) / (1.5f * rows * fontScale); // 12dp padding; lines are at most 1.32 em high in the bundled fonts
            float sp = Math.min(max, Math.min(wide, high));
            if (sp > best[1]) best = new float[] { cols, sp };
        }
        return best;
    }

    /** Label, a space and the value of a custom widget field other than time and date. */
    private static String value(Context c, int field) {
        switch (field) {
            case 2:
                BatteryManager bm = c.getSystemService(BatteryManager.class);
                return (bm.isCharging() ? "CHG " : "BAT ") + bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) + "%";
            case RAM: return "RAM " + HudLive.ramPercent(c) + "%";
            case 4:
                StatFs s = new StatFs(Environment.getDataDirectory().getPath());
                return "DISK " + Math.round(100 - 100f * s.getAvailableBytes() / s.getTotalBytes()) + "%";
            case STEPS: return "STEPS " + HudLive.stepsText(c);
            case NET: return "NET " + HudLive.speed();
            case 7:
                SharedPreferences w = c.getSharedPreferences("w", 0);
                return w.contains("t") ? temperature(w) + " " + condition(w.getInt("c", -1)) : "WEATHER --";
            default:
                String[] a = next(c, true, false);
                return a[1].equals("NO ALARM") ? "ALARM --" : a[1] + " " + a[0];
        }
    }

    /** Opens the app or system page for a custom widget field; the other widgets use the same ones. */
    static PendingIntent tap(Context c, int field) {
        Intent i;
        switch (field) {
            case DATE: i = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR); break;
            case 2: i = new Intent(Intent.ACTION_POWER_USAGE_SUMMARY); break;
            case RAM: i = new Intent(Settings.ACTION_APPLICATION_SETTINGS); break;
            case 4: i = new Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS); break;
            case STEPS: i = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_FITNESS); break;
            case NET: i = new Intent(Settings.ACTION_WIRELESS_SETTINGS); break;
            case FORECAST:
                i = c.getSharedPreferences("w", 0).contains("t") ? weatherApp(c) : null;
                if (i == null) i = new Intent(c, SettingsActivity.class); // no temperature: location is allowed there
                break;
            default: i = new Intent(AlarmClock.ACTION_SHOW_ALARMS);
        }
        return tap(c, field, i);
    }
    private static PendingIntent tap(Context c, int code, Intent i) {
        return PendingIntent.getActivity(c, code, i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static Intent weather; // kept, as a custom widget redraws every 3 seconds
    /** Opens the default weather app, else one with "weather" in its package name, as many don't declare the category; null if there is none. */
    private static Intent weatherApp(Context c) {
        PackageManager pm = c.getPackageManager();
        if (weather != null && pm.resolveActivity(weather, 0) != null) return new Intent(weather);
        weather = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_WEATHER);
        if (pm.resolveActivity(weather, PackageManager.MATCH_DEFAULT_ONLY) != null) return new Intent(weather); // starting it needs the default category too
        weather = null;
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0))
            if (r.activityInfo.packageName.contains("weather")) {
                weather = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(r.activityInfo.packageName, r.activityInfo.name);
                return new Intent(weather);
            }
        return null;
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

    /** {time, label, start in ms or null for an alarm} of the earlier of the next alarm and the next calendar event in the coming week. */
    private static String[] next(Context c, boolean alarm, boolean event) {
        long when = Long.MAX_VALUE;
        String what = null;
        boolean cal = false;
        AlarmManager.AlarmClockInfo a = alarm ? c.getSystemService(AlarmManager.class).getNextAlarmClock() : null;
        if (a != null) { when = a.getTriggerTime(); what = "ALARM"; }
        if (event && c.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED) {
            long now = System.currentTimeMillis();
            Uri.Builder u = Instances.CONTENT_URI.buildUpon();
            ContentUris.appendId(u, now); ContentUris.appendId(u, now + 7 * DateUtils.DAY_IN_MILLIS);
            try (Cursor q = c.getContentResolver().query(u.build(), new String[] { Instances.BEGIN, Instances.TITLE },
                    Instances.ALL_DAY + "=0 AND " + Instances.BEGIN + ">=?", /* all-day events start at UTC midnight */ new String[] { String.valueOf(now) }, Instances.BEGIN)) {
                if (q != null && q.moveToFirst() && q.getLong(0) < when) { cal = true; when = q.getLong(0); what = q.getString(1) == null ? "EVENT" : q.getString(1); }
            } catch (RuntimeException e) { /* calendar provider missing: alarm only */ }
        }
        if (what == null) return new String[] { "--:--", alarm ? "NO ALARM" : "NO EVENTS", alarm ? null : String.valueOf(System.currentTimeMillis()) };
        String day = DateUtils.isToday(when) ? "" : " " + DateUtils.formatDateTime(c, when, DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_ABBREV_WEEKDAY).toUpperCase();
        return new String[] { DateUtils.formatDateTime(c, when, DateUtils.FORMAT_SHOW_TIME), what + day, cal ? String.valueOf(when) : null };
    }

    /** Style menu for a HUD widget, opened from its long-press menu. */
    static void style(LauncherActivity a, int id) {
        int k = kind(a, id);
        if (k < 0) return;
        SharedPreferences p = prefs(a);
        String[] items = { "Text size: " + SIZES[p.getInt(id + "size", 1)], "Align: " + ALIGNS[p.getInt(id + "align", 0)], "Fields", "Accent: " + ACCENTS[p.getInt(id + "accent", 0)] };
        a.show(Hud.dialog(a).setTitle("Style").setItems(items, (d, i) -> {
            if (i == 2) { if (k == CUSTOM) build(a, id); else fields(a, id, k); return; }
            String key = KEYS[i];
            String[] opts = i == 0 ? SIZES : i == 1 ? ALIGNS : ACCENTS;
            a.show(Hud.dialog(a).setTitle(items[i].split(":")[0]).setSingleChoiceItems(opts, p.getInt(id + key, i == 0 ? 1 : 0), (d2, j) -> {
                p.edit().putInt(id + key, j).apply();
                update(a, AppWidgetManager.getInstance(a), id);
                d2.dismiss();
            }));
        }));
    }

    /** Lists the custom widget's fields in order; tapping one moves or removes it. */
    private static void build(LauncherActivity a, int id) {
        String order = order(a, id);
        int n = order.length();
        List<String> names = new ArrayList<>(), rest = new ArrayList<>();
        StringBuilder free = new StringBuilder();
        for (int i = 0; i < n; i++) names.add((i + 1) + ". " + CUSTOM_FIELDS[order.charAt(i) - '0']);
        for (int f = 0; f < CUSTOM_FIELDS.length; f++) if (order.indexOf('0' + f) < 0) { free.append(f); rest.add(CUSTOM_FIELDS[f]); }
        if (free.length() > 0) names.add("Add field");
        a.show(Hud.dialog(a).setTitle("Fields").setPositiveButton("Done", null).setItems(names.toArray(new String[0]), (d, i) -> {
            if (i == n) {
                a.show(Hud.dialog(a).setTitle("Add field").setItems(rest.toArray(new String[0]), (d2, j) -> {
                    int f = free.charAt(j) - '0';
                    reorder(a, id, order + f);
                    // the launcher refreshes HUD widgets once the user answers
                    if (f == STEPS && !HudLive.allowed(a)) a.requestPermissions(new String[] { Manifest.permission.ACTIVITY_RECOGNITION }, 4);
                }));
                return;
            }
            List<String> acts = new ArrayList<>();
            if (i > 0) acts.add("Move up");
            if (i < n - 1) acts.add("Move down");
            acts.add("Remove");
            a.show(Hud.dialog(a).setTitle(CUSTOM_FIELDS[order.charAt(i) - '0']).setItems(acts.toArray(new String[0]), (d2, j) -> {
                String act = acts.get(j);
                reorder(a, id, act.equals("Remove") ? remove(order, i) : swap(order, act.equals("Move up") ? i - 1 : i));
            }));
        }));
    }
    private static void reorder(LauncherActivity a, int id, String order) {
        prefs(a).edit().putString(id + "order", order).apply();
        update(a, AppWidgetManager.getInstance(a), id);
        build(a, id);
    }
    static String remove(String order, int i) { return order.substring(0, i) + order.substring(i + 1); }
    /** Swaps field i with the one after it. */
    static String swap(String order, int i) { return order.substring(0, i) + order.charAt(i + 1) + order.charAt(i) + order.substring(i + 2); }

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
