// Unit tests for per-app looks: a picked image always covers the saved square, and which texts are colors.
package com.local.katana;
import static org.junit.Assert.*;
import org.junit.Test;
public class CustomCheck {
    @Test public void cover() {
        assertArrayEquals(new int[] { 170, 128 }, Custom.cover(4000, 3000));
        assertArrayEquals(new int[] { 128, 227 }, Custom.cover(1080, 1920));
        assertArrayEquals(new int[] { 128, 128 }, Custom.cover(16, 16)); // small ones are scaled up
        assertArrayEquals(new int[] { 128, 128 }, Custom.cover(129, 129));
    }
    @Test public void hex() {
        assertEquals((Integer) 0xFF8F86FF, Hud.hex("#8f86FF"));
        assertEquals((Integer) 0xFF000000, Hud.hex("000000"));
        assertNull(Hud.hex("xyz"));
        assertNull(Hud.hex("#FFF"));
        assertNull(Hud.hex(""));
    }
}
