// Self-check for Slash.keep, the polygon clipping behind the slash's opening; build.ps1 runs it on the JVM before packaging.
package com.local.katana;
import java.util.Arrays;
class SlashCheck {
    public static void main(String[] a) {
        float[] sq = { 0, 0, 1, 0, 1, 1, 0, 1 };
        same(Slash.keep(sq, 1, 0, 0.5f), 0, 0, 0.5f, 0, 0.5f, 1, 0, 1); // cut in half at x = 0.5
        same(Slash.keep(sq, 1, 0, 2), sq); // line outside the square: all of it stays
        same(Slash.keep(sq, 1, 0, -1)); // line before the square: nothing stays
        same(Slash.keep(sq, 1, 1, 1), 0, 0, 1, 0, 0, 1); // line through two corners: the lower triangle, no doubled points
        System.out.println("SlashCheck ok");
    }
    static void same(float[] got, float... want) {
        if (!Arrays.equals(got, want)) throw new AssertionError(Arrays.toString(got) + " != " + Arrays.toString(want));
    }
}
