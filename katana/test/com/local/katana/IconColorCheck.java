// Unit test for IconRenderer.accent, the app color sampled for the "from app color" rim and tinted glass styles.
package com.local.katana;
import java.util.Arrays;
import org.junit.Test;
public class IconColorCheck {
    @Test public void accent() {
        is(IconRenderer.accent(fill(0xFF800000, 10)), 0xFFFF0000); // dark red brightens to full red
        is(IconRenderer.accent(fill(0xFF808080, 10)), 0xFFFFFFFF); // grey icon: white
        is(IconRenderer.accent(new int[4]), 0xFFFFFFFF); // empty icon: white
        is(IconRenderer.accent(fill(0x0000FF00, 10)), 0xFFFFFFFF); // fully transparent pixels are ignored
        int[] mix = fill(0xFFF0F0F0, 100); // mostly white background with a few blue pixels
        Arrays.fill(mix, 0, 5, 0xFF0000C0);
        is(IconRenderer.accent(mix), 0xFF0000FF);
    }
    static int[] fill(int c, int n) { int[] a = new int[n]; Arrays.fill(a, c); return a; }
    static void is(int got, int want) {
        if (got != want) throw new AssertionError(Integer.toHexString(got) + " != " + Integer.toHexString(want));
    }
}
