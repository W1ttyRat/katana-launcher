// Glow along the screen edges that reacts to the phone: low battery, charging (pulses), weather and time of day. Sits behind the home screen; each reaction is a toggle in Settings.
package com.local.katana;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.os.BatteryManager;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.View;
import java.time.LocalTime;
final class Reactive extends View {
    static final String LOW = "reactLow", CHARGE = "reactCharge", WEATHER = "reactWeather", TIME = "reactTime"; // prefs in "home", all off by default
    static final int RAIN = 0xFF3D8BFF, SNOW = 0xFFCFE8FF, STORM = 0xFFB04DFF, FOG = 0xFF9AA3B5, DAWN = 0xFFFFB066, DUSK = 0xFFFF6A3D, NIGHT = 0xFF3F4BD8;
    private static final long FRESH = 3 * 60 * 60 * 1000L; // older weather is not shown; the job refreshes it every 30 minutes

    private final Paint p = new Paint();
    private boolean pulsing;
    private final Runnable beat = new Runnable() { // not an Animator, which the system animation scale would cut to nothing; about 30 frames a second is enough for a slow pulse
        @Override public void run() {
            setAlpha(0.65f + 0.35f * (float) Math.cos(SystemClock.uptimeMillis() % 3200 / 3200.0 * 2 * Math.PI));
            postOnAnimationDelayed(this, 33);
        }
    };
    int color; // 0 for none

    Reactive(Context c) { super(c); setVisibility(GONE); }

    /** Reads the state of the phone and shows its glow. */
    void update() {
        Context c = getContext();
        SharedPreferences hp = c.getSharedPreferences("home", 0), w = c.getSharedPreferences("w", 0);
        Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)); // sticky: the state right now
        boolean low = hp.getBoolean(LOW, false) && b != null && b.getBooleanExtra(BatteryManager.EXTRA_BATTERY_LOW, false) && b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) == 0;
        boolean charging = hp.getBoolean(CHARGE, false) && b != null && b.getIntExtra(BatteryManager.EXTRA_STATUS, 0) == BatteryManager.BATTERY_STATUS_CHARGING;
        boolean fresh = Math.abs(System.currentTimeMillis() - w.getLong(WeatherJob.AT, 0)) < FRESH;
        int now = low ? IconRenderer.RED : charging ? Theme.now(c).glow : hp.getBoolean(WEATHER, false) && fresh ? weather(w.getInt("c", -1)) : 0;
        if (now == 0 && hp.getBoolean(TIME, false)) now = time(LocalTime.now().getHour());
        if (now != color) { color = now; invalidate(); }
        setVisibility(color == 0 ? GONE : VISIBLE);
        if (!low && charging && !c.getSystemService(PowerManager.class).isPowerSaveMode()) {
            if (!pulsing) { pulsing = true; postOnAnimation(beat); }
        } else still();
    }

    /** Stops the pulse, so nothing is drawn while the home screen is hidden. */
    void still() {
        pulsing = false; removeCallbacks(beat);
        setAlpha(1);
    }
    @Override public boolean hasOverlappingRendering() { return false; } // fades without a full-screen layer

    /** Glow for an Open-Meteo WMO weather code, 0 for clear or cloudy. */
    static int weather(int code) {
        if (code == 45 || code == 48) return FOG;
        if (code >= 51 && code <= 67 || code >= 80 && code <= 82) return RAIN;
        if (code >= 71 && code <= 77 || code == 85 || code == 86) return SNOW;
        if (code >= 95 && code <= 99) return STORM;
        return 0;
    }
    /** Glow for an hour, 0 by day. shortcut: fixed hours, use sunrise and sunset from Open-Meteo if they feel wrong in summer or winter. */
    static int time(int hour) { return hour < 6 || hour >= 22 ? NIGHT : hour < 9 ? DAWN : hour >= 18 ? DUSK : 0; }

    @Override protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight(), s = 40 * getResources().getDisplayMetrics().density;
        edge(cv, 0, 0, s, 0, 0, 0, s, h); edge(cv, w, 0, w - s, 0, w - s, 0, w, h);
        edge(cv, 0, 0, 0, s, 0, 0, w, s); edge(cv, 0, h, 0, h - s, 0, h - s, w, h);
    }
    /** Fades from the edge at (x, y) to nothing at (x2, y2), inside the rectangle l, t, r, b. */
    private void edge(Canvas cv, float x, float y, float x2, float y2, float l, float t, float r, float b) {
        p.setShader(new LinearGradient(x, y, x2, y2, Theme.alpha(color, 0xB3), Theme.alpha(color, 0), Shader.TileMode.CLAMP));
        cv.drawRect(l, t, r, b, p);
    }
}
