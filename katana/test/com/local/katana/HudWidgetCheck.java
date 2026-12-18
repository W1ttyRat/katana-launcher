// Unit tests for HudWidget.condition and temperature, the weather texts shown by the HUD weather widget.
package com.local.katana;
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
        assertTrue(HudWidget.fit(34, 4, 80, 1) * 4 * 0.612f <= 80 - 24);
        assertTrue(HudWidget.fit(34, 4, 80, 2) * 4 * 0.612f * 2 <= 80 - 24);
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
