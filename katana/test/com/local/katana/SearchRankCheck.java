// Unit test for the app list search order: label starts, then word starts, then matches inside a word.
package com.local.katana;
import static org.junit.Assert.*;
import org.junit.Test;
public class SearchRankCheck {
    @Test public void ranks() {
        assertEquals(0, LauncherActivity.rank("maps", "ma"));
        assertEquals(1, LauncherActivity.rank("google maps", "ma"));
        assertEquals(1, LauncherActivity.rank("gmail manager", "ma")); // the later word counts, not the first hit
        assertEquals(2, LauncherActivity.rank("gmail", "ma"));
        assertEquals(3, LauncherActivity.rank("clock", "ma"));
        assertEquals(0, LauncherActivity.rank("clock", "")); // no search: everything, A-Z
    }
}
