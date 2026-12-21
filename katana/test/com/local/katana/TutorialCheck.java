// Unit test for Tutorial: only an install that was never updated gets it, until it is finished or skipped.
package com.local.katana;
import static org.junit.Assert.*;
import org.junit.Test;
public class TutorialCheck {
    @Test public void onlyNewInstalls() {
        assertTrue(Tutorial.due(Tutorial.APPS, 1000, 1000));
        assertTrue(Tutorial.due(Tutorial.CUT, 1000, 1000)); // left halfway
        assertFalse(Tutorial.due(Tutorial.DONE, 1000, 1000));
        assertFalse(Tutorial.due(Tutorial.APPS, 1000, 2000)); // updated from a version without it
    }
}
