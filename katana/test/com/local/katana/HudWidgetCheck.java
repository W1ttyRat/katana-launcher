// Unit tests for HudWidget.condition and temperature, the weather texts shown by the HUD weather widget, and for the custom widget's layout, field order, step count and speed.
package com.local.katana;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.Test;
public class HudWidgetCheck {
    @Test public void temperature() {
        assertEquals("20°", HudWidget.temperature("20", 0)); // whole number cached by older versions
        assertEquals("21°C", HudWidget.temperature("20.6", 1));
        assertEquals("69°F", HudWidget.temperature("20.6", 2)); // rounded after converting, not before
        assertEquals("-40°F", HudWidget.temperature("-40.0", 2));
        assertEquals("--°C", HudWidget.temperature(null, 1)); // not fetched yet
    }
    @Test public void fit() {
        assertEquals(34, HudWidget.fit(34, 4, 0, 1), 0); // width not known yet
        assertEquals(34, HudWidget.fit(34, 4, 150, 1), 0); // wide enough
        assertTrue(HudWidget.fit(34, 4, 80, 1) * 4 * 0.636f <= 80 - 24);
        assertTrue(HudWidget.fit(34, 4, 80, 2) * 4 * 0.636f * 2 <= 80 - 24);
    }
    @Test public void gridFitsEverySize() {
        for (int n = 1; n <= HudWidget.CUSTOM_FIELDS.length; n++) for (int w = 60; w <= 400; w += 20) for (int h = 40; h <= 700; h += 20) for (float scale : new float[] { 1, 2 }) {
            float[] g = HudWidget.grid(52, n, 15, w, h, scale);
            int cols = (int) g[0], rows = (n + cols - 1) / cols;
            assertTrue(g[1] > 0 && g[1] <= 52);
            assertTrue(cols * 15 * 0.636f * g[1] * scale <= w - 24);
            assertTrue(rows * 1.481f * g[1] * scale <= h - 12);
        }
        assertEquals(1, HudWidget.grid(22, 2, 5, 300, 300, 1)[0], 0); // one column when the text is as large as asked anyway
    }
    @Test public void order() {
        assertEquals("0324", HudWidget.swap("0234", 1));
        assertEquals("0243", HudWidget.swap("0234", 2));
        assertEquals("024", HudWidget.remove("0234", 2));
        assertEquals("", HudWidget.remove("5", 0));
    }
    @Test public void steps() {
        long[] s = HudLive.count(null, 10, 5000);
        assertArrayEquals(new long[] { 10, 5000, 5000 }, s); // steps before the first reading are unknown
        s = HudLive.count(s, 10, 5300);
        assertEquals(300, s[2] - s[1]);
        s = HudLive.count(s, 10, 40); // restarted the same day
        assertEquals(340, s[2] - s[1]);
        s = HudLive.count(s, 11, 100); // next day
        assertEquals(60, s[2] - s[1]);
        s = HudLive.count(s, 12, 20); // restarted and next day
        assertEquals(20, s[2] - s[1]);
        s = HudLive.count(s, 19, 9000); // days without a reading
        assertEquals(0, s[2] - s[1]);
    }
    @Test public void rate() {
        assertEquals("0K", HudLive.rate(-5));
        assertEquals("999K", HudLive.rate(999 * 1024));
        assertEquals("1.5M", HudLive.rate(1536 * 1024));
        assertEquals("9.9M", HudLive.rate(10239 * 1024));
        assertEquals("12M", HudLive.rate(12 * 1024 * 1024));
    }
    @Test public void fitHeight() {
        assertEquals(34, HudWidget.fitHeight(34, 90, 0.9f), 0); // normal sizes stay as they are
        assertEquals(34, HudWidget.fitHeight(34, 0, 2), 0);     // size not known yet
        assertEquals(17, HudWidget.fitHeight(34, 90, 2), 0.01); // one row: looks like it does at 1.0
        assertEquals(34, HudWidget.fitHeight(34, 190, 2), 0);   // two rows have room to grow
        for (int h = 90; h < 300; h += 10) assertTrue(2.1f * 2 * HudWidget.fitHeight(34, h, 2) + 22 <= Math.max(h, 94)); // both lines and the bar fit
    }
    @Test public void condition() {
        assertEquals("CLEAR", HudWidget.condition(0));
        assertEquals("PARTLY CLOUDY", HudWidget.condition(2));
        assertEquals("OVERCAST", HudWidget.condition(3));
        assertEquals("FOG", HudWidget.condition(48));
        assertEquals("RAIN", HudWidget.condition(63));
        assertEquals("SNOW", HudWidget.condition(75));
        assertEquals("STORM", HudWidget.condition(95));
        assertEquals("--", HudWidget.condition(-1)); // not fetched yet
    }
}
