// Unit test for HudWidget.condition, the weather label shown by the HUD weather widget.
package com.local.katana;
import static org.junit.Assert.assertEquals;
import org.junit.Test;
public class HudWidgetCheck {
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
