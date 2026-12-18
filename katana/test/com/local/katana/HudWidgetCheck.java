// Unit tests for HudWidget.condition and temperature, the weather texts shown by the HUD weather widget.
package com.local.katana;
import static org.junit.Assert.assertEquals;
import org.junit.Test;
public class HudWidgetCheck {
    @Test public void temperature() {
        assertEquals("20°", HudWidget.temperature("20", 0)); // whole number cached by older versions
        assertEquals("21°C", HudWidget.temperature("20.6", 1));
        assertEquals("69°F", HudWidget.temperature("20.6", 2)); // rounded after converting, not before
        assertEquals("-40°F", HudWidget.temperature("-40.0", 2));
        assertEquals("--°C", HudWidget.temperature(null, 1)); // not fetched yet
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
