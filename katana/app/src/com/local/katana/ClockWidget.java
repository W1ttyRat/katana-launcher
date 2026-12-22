// Provider for the 4x2 neon clock widget; shows the cached temperature and a tap opens the calendar, or the weather app on the temperature.
package com.local.katana;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.os.Bundle;
import android.util.TypedValue;
import android.widget.RemoteViews;
public class ClockWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { update(c); WeatherJob.schedule(c); }
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { update(c); } // text is fitted to the size
    static void update(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, ClockWidget.class));
        String temp = HudWidget.temperature(c.getSharedPreferences("w", 0));
        Theme t = Theme.now(c);
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), t.layout(R.layout.widget_clock, R.layout.widget_clock_plain));
            HudWidget.panel(v, t);
            v.setTextColor(R.id.clock_date, t.accent);
            v.setInt(R.id.glow1, "setColorFilter", t.accent); v.setInt(R.id.glow2, "setColorFilter", t.glow);
            v.setTextViewText(R.id.temp, temp);
            v.setOnClickPendingIntent(R.id.panel, HudWidget.tap(c, HudWidget.DATE)); // behind the texts, so it gets every other tap
            v.setContentDescription(R.id.panel, "Calendar");
            v.setOnClickPendingIntent(R.id.temp, HudWidget.tap(c, HudWidget.FORECAST));
            Bundle o = m.getAppWidgetOptions(id);
            int w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
            // dp left after padding and glow bar, over what the full-size texts need: "00:00" 176, the temperature 24 plus 19 per letter, both lines 90
            float fs = c.getResources().getConfiguration().fontScale;
            float k = w <= 0 || h <= 0 ? 1 : Math.max(0.2f, Math.min(1, Math.min((w - 24f) / (200 + 19 * temp.length()), (h - 24) / 90f) / fs));
            v.setTextViewTextSize(R.id.clock_time, TypedValue.COMPLEX_UNIT_SP, 54 * k);
            v.setTextViewTextSize(R.id.temp, TypedValue.COMPLEX_UNIT_SP, 28 * k);
            // a larger tap area: up to the widget's edge, and the height of the time next to it
            float d = c.getResources().getDisplayMetrics().density, s = d * k * fs;
            v.setViewPadding(R.id.temp, Math.round(24 * s), Math.round(24 * s), Math.round(12 * d), Math.round(8 * s));
            v.setTextViewTextSize(R.id.clock_date, TypedValue.COMPLEX_UNIT_SP, 14 * k);
            m.updateAppWidget(id, v);
        }
    }
}