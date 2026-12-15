// Provider for the 2x2 neon analog clock widget; all animation is declared in the layout.
package com.local.katana;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.widget.RemoteViews;
public class AnalogWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) m.updateAppWidget(id, new RemoteViews(c.getPackageName(), R.layout.widget_analog));
    }
}