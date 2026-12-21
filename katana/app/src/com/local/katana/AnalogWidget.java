// Provider for the 2x2 neon analog clock widget; colors come from the theme, all animation is declared in the layout. A tap opens the alarms.
package com.local.katana;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.widget.RemoteViews;
public class AnalogWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        update(c);
    }
    static void update(Context c) {
        Theme t = Theme.now(c);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_analog);
        GradientDrawable bg = new GradientDrawable(); // glass that is clear in the middle by default
        bg.setShape(GradientDrawable.OVAL); bg.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        bg.setGradientRadius(205); bg.setColors(new int[] { t.glass(0), t.glass(0x38) }); // same proportions as bg_round.xml
        v.setImageViewBitmap(R.id.panel, Theme.bitmap(bg, 256));
        v.setColorStateList(R.id.analog, "setMinuteHandTintList", ColorStateList.valueOf(t.accent));
        v.setColorStateList(R.id.analog, "setSecondHandTintList", ColorStateList.valueOf(t.glow));
        v.setInt(R.id.ring1, "setColorFilter", t.accent); v.setInt(R.id.ring2, "setColorFilter", t.glow);
        v.setOnClickPendingIntent(R.id.analog, HudWidget.tap(c, HudWidget.ALARM));
        AppWidgetManager.getInstance(c).updateAppWidget(new ComponentName(c, AnalogWidget.class), v);
    }
}