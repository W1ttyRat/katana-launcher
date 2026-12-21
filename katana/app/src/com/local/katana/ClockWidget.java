// Provider for the 4x2 neon clock widget; shows the cached temperature and taps open the alarms, calendar or weather app.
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
            t.panel(v, t.cardColors(), 28, 0x8C);
            v.setTextColor(R.id.temp, t.glow); v.setTextColor(R.id.clock_date, t.glow);
            v.setInt(R.id.glow1, "setColorFilter", t.accent); v.setInt(R.id.glow2, "setColorFilter", t.glow);
            v.setTextViewText(R.id.temp, temp);
            v.setOnClickPendingIntent(R.id.panel, HudWidget.tap(c, HudWidget.ALARM)); // behind the texts, so it gets every other tap
            v.setContentDescription(R.id.panel, "Alarms");
            v.setOnClickPendingIntent(R.id.clock_date, HudWidget.tap(c, HudWidget.DATE));
            v.setOnClickPendingIntent(R.id.temp, HudWidget.tap(c, HudWidget.FORECAST));
            Bundle o = m.getAppWidgetOptions(id);
            int w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
            // dp left after padding and glow bar, over what the full-size texts need: "00:00" 140 plus 16 per temperature letter, both lines 84
            float fs = c.getResources().getConfiguration().fontScale;
            float k = w <= 0 || h <= 0 ? 1 : Math.max(0.2f, Math.min(1, Math.min((w - 40f) / (140 + 16 * temp.length()), (h - 56) / 84f) / fs));
            v.setTextViewTextSize(R.id.clock_time, TypedValue.COMPLEX_UNIT_SP, 54 * k);
            v.setTextViewTextSize(R.id.temp, TypedValue.COMPLEX_UNIT_SP, 28 * k);
            v.setTextViewTextSize(R.id.clock_date, TypedValue.COMPLEX_UNIT_SP, 14 * k);
            m.updateAppWidget(id, v);
        }
    }
}