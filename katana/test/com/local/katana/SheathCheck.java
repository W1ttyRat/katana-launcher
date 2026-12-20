// Unit tests for Sheath: which strokes cut through the icon, and adding up today's use; assembleDebug runs it before packaging.
package com.local.katana;
import static org.junit.Assert.*;
import org.junit.Test;
public class SheathCheck {
    @Test public void across() { // icon of radius 10 around (50, 50)
        assertTrue(Sheath.across(30, 50, 70, 50, 50, 50, 10));
        assertTrue(Sheath.across(65, 35, 35, 65, 50, 50, 10)); // any direction
        assertTrue(Sheath.across(42, 50, 58, 50, 50, 50, 10)); // edge to edge on the icon
        assertFalse(Sheath.across(50, 50, 50, 50, 50, 50, 10)); // a tap
        assertFalse(Sheath.across(45, 50, 55, 50, 50, 50, 10)); // too short
        assertFalse(Sheath.across(30, 58, 70, 58, 50, 50, 10)); // only grazes it
        assertFalse(Sheath.across(0, 50, 40, 50, 50, 50, 10)); // stops before it
    }
    @Test public void meter() {
        Sheath.Meter m = new Sheath.Meter(100);
        m.on(10); m.off(50); assertEquals(0, m.sum);    // all before midnight
        m.on(80); m.off(130); assertEquals(30, m.sum);  // over midnight: only the part after
        m.off(140); assertEquals(30, m.sum);            // screen off while closed
        m.on(200); m.on(210); m.off(220); assertEquals(50, m.sum); // a second activity on top
        m.on(300); assertEquals(50, m.sum);             // never closed
    }
}
