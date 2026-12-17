// Provider for the 4x2 neon clock widget; shows the cached temperature and opens SettingsActivity on tap.
package com.local.katana;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
public class ClockWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { update(c); WeatherJob.schedule(c); }
    static void update(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, ClockWidget.class));
        if (ids.length == 0) return;
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_clock);
        v.setTextViewText(R.id.temp, c.getSharedPreferences("w", 0).getString("t", "--") + "°");
        v.setOnClickPendingIntent(R.id.temp, PendingIntent.getActivity(c, 0, new Intent(c, SettingsActivity.class), PendingIntent.FLAG_IMMUTABLE));
        m.updateAppWidget(ids, v);
    }
}