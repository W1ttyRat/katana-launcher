// Unit tests for the weather and time of day glows in Reactive; assembleDebug runs it before packaging.
package com.local.katana;
import static org.junit.Assert.assertEquals;
import org.junit.Test;
public class ReactiveCheck {
    @Test public void weather() {
        int[][] t = { { -1, 0 }, { 0, 0 }, { 3, 0 }, { 45, Reactive.FOG }, { 51, Reactive.RAIN }, { 67, Reactive.RAIN }, { 71, Reactive.SNOW }, { 77, Reactive.SNOW },
            { 80, Reactive.RAIN }, { 82, Reactive.RAIN }, { 85, Reactive.SNOW }, { 86, Reactive.SNOW }, { 95, Reactive.STORM }, { 99, Reactive.STORM } };
        for (int[] x : t) assertEquals("code " + x[0], x[1], Reactive.weather(x[0]));
    }
    @Test public void time() {
        int[][] t = { { 0, Reactive.NIGHT }, { 5, Reactive.NIGHT }, { 6, Reactive.DAWN }, { 8, Reactive.DAWN }, { 9, 0 }, { 17, 0 }, { 18, Reactive.DUSK }, { 21, Reactive.DUSK }, { 22, Reactive.NIGHT } };
        for (int[] x : t) assertEquals("hour " + x[0], x[1], Reactive.time(x[0]));
    }
}
