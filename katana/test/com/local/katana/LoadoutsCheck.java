// Unit test for Loadouts: a start time counts from today once it has passed, and from yesterday before that.
package com.local.katana;
import static org.junit.Assert.*;
import java.time.LocalDateTime;
import org.junit.Test;
public class LoadoutsCheck {
    @Test public void lastStartIsNeverInTheFuture() {
        LocalDateTime now = LocalDateTime.of(2026, 3, 1, 8, 30);
        assertEquals(LocalDateTime.of(2026, 3, 1, 8, 30), Loadouts.lastStart(now, 8 * 60 + 30)); // due at that very minute
        assertEquals(LocalDateTime.of(2026, 3, 1, 0, 0), Loadouts.lastStart(now, 0));
        assertEquals(LocalDateTime.of(2026, 2, 28, 22, 0), Loadouts.lastStart(now, 22 * 60)); // last night, across the month
        assertEquals(LocalDateTime.of(2026, 2, 28, 23, 59), Loadouts.lastStart(now, 24 * 60 - 1));
    }
}
