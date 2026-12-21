// Unit test for Theme: the default colors stay as designed, and any other color keeps text readable.
package com.local.katana;
import android.content.SharedPreferences;
import java.util.HashMap;
import java.util.Map;
import org.junit.Assert;
import org.junit.Test;
public class ThemeCheck {
    static final int[] COLORS = { 0xFF000000, 0xFFFFFFFF, 0xFF0000FF, 0xFFFF0000, 0xFF00FF00, 0xFFFFFF00, 0xFF0D0E14, 0xFF808080, 0x00123456 };

    @Test public void defaultsUnchanged() {
        Theme t = new Theme(Theme.VIOLET, Theme.PINK, 0, 0);
        Assert.assertEquals(Theme.VIOLET, t.accent);
        Assert.assertEquals(Theme.PINK, t.glow);
        Assert.assertArrayEquals(new int[] { 0x2E0D0E14, 0x4D8F86FF }, t.cardColors()); // same as bg_card.xml
        Assert.assertEquals(0x660D0E14, t.glass(0x66));
    }
    @Test public void anyColorReadable() {
        for (int c : COLORS) for (int glass = 0; glass < Theme.GLASSES.length; glass++) {
            Theme t = new Theme(c, c, glass, 0);
            Assert.assertTrue(Integer.toHexString(c), contrast(t.accent, 0xFF181922) >= 4.5); // text on a Settings row
            int end = t.cardColors()[1];
            int over = Theme.mix(Theme.DARK, end, (end >>> 24) / 255.0); // card over a dark wallpaper
            Assert.assertTrue(Integer.toHexString(c), contrast(0xFFFFFFFF, over) >= 7);
        }
    }
    @Test public void glassOrder() {
        int[] a = new int[4];
        for (int i = 0; i < 4; i++) a[i] = new Theme(0, 0, i, 0).glass(0x66) >>> 24;
        Assert.assertTrue(a[1] < a[0] && a[0] < a[2] && a[2] < a[3] && a[3] <= 255);
    }
    @Test public void wallpaperPerColor() {
        Map<String, Boolean> m = new HashMap<>();
        SharedPreferences p = (SharedPreferences) java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] { SharedPreferences.class },
                (o, f, a) -> m.getOrDefault((String) a[0], (Boolean) a[1])); // only getBoolean is called
        Assert.assertFalse(Theme.fromWallpaper(p, Theme.ACCENT));
        m.put(Theme.WALLPAPER, true); // saved before each color had its own setting
        Assert.assertTrue(Theme.fromWallpaper(p, Theme.ACCENT) && Theme.fromWallpaper(p, Theme.GLOW));
        m.put(Theme.ACCENT + Theme.WALLPAPER, false); // an accent picked since: the glow stays
        Assert.assertFalse(Theme.fromWallpaper(p, Theme.ACCENT));
        Assert.assertTrue(Theme.fromWallpaper(p, Theme.GLOW));
    }
    static double contrast(int a, int b) {
        double x = Theme.luminance(a) + 0.05, y = Theme.luminance(b) + 0.05;
        return Math.max(x, y) / Math.min(x, y);
    }
}
