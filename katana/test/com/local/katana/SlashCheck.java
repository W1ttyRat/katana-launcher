// Unit tests for Slash.keep, the polygon clipping behind the slash's opening, and Slash.direction, which tells cuts from swipes, and the sound; assembleDebug runs it before packaging.
package com.local.katana;
import java.util.Arrays;
import org.junit.Test;
public class SlashCheck {
    @Test public void keep() {
        float[] sq = { 0, 0, 1, 0, 1, 1, 0, 1 };
        same(Slash.keep(sq, 1, 0, 0.5f), 0, 0, 0.5f, 0, 0.5f, 1, 0, 1); // cut in half at x = 0.5
        same(Slash.keep(sq, 1, 0, 2), sq); // line outside the square: all of it stays
        same(Slash.keep(sq, 1, 0, -1)); // line before the square: nothing stays
        same(Slash.keep(sq, 1, 1, 1), 0, 0, 1, 0, 0, 1); // line through two corners: the lower triangle, no doubled points
    }
    @Test public void direction() {
        int[][] t = { // dx, dy, expected index in CUTS
            { -100, -100, 0 }, { 100, -100, 1 }, { -100, 100, 2 }, { 100, 100, 3 },
            { 50, 50, Slash.SHORT }, { 0, 0, Slash.SHORT },            // too short to tell
            { 200, 60, -1 }, { -200, -100, -1 },                       // page swipes
            { 0, -200, -1 }, { 100, -200, -1 }, { 100, 200, 3 },       // steep: the app list going up, still a cut going down
            { 0, 200, -1 },
            { 100, 66, 3 }, { 100, 64, -1 }, { -100, -66, 0 }, { -100, -64, -1 }, // flattest cut, about 33 degrees
            { 100, -149, 1 }, { 100, -151, -1 },                       // steepest going up, about 56
            { -100, 249, 2 }, { -100, 251, -1 },                       // steepest going down, about 68
        };
        for (int[] x : t) if (Slash.direction(x[0], x[1], 96) != x[2]) throw new AssertionError(Arrays.toString(x) + " gave " + Slash.direction(x[0], x[1], 96));
    }
    @Test public void swish() {
        short[] s = Slash.swish();
        int peak = 0;
        for (short x : s) peak = Math.max(peak, Math.abs(x));
        if (peak < 3000 || Math.abs(s[0]) > 300 || Math.abs(s[s.length - 1]) > 300) throw new AssertionError("peak " + peak + ", ends " + s[0] + " " + s[s.length - 1]); // heard, and no click at either end
    }
    static void same(float[] got, float... want) {
        if (!Arrays.equals(got, want)) throw new AssertionError(Arrays.toString(got) + " != " + Arrays.toString(want));
    }
}
