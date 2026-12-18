// Provider for the 4x2 neon clock widget; shows the cached temperature and opens SettingsActivity on tap.
package com.local.katana;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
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
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_clock);
            v.setTextViewText(R.id.temp, temp);
            v.setOnClickPendingIntent(R.id.temp, PendingIntent.getActivity(c, 0, new Intent(c, SettingsActivity.class), PendingIntent.FLAG_IMMUTABLE));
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