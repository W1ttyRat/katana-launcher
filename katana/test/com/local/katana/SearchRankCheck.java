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
    @Test public void foldIgnoresThePhoneLanguage() {
        java.util.Locale old = java.util.Locale.getDefault();
        java.util.Locale.setDefault(new java.util.Locale("tr"));
        try { assertEquals("instagram", LauncherActivity.fold("Instagram")); } finally { java.util.Locale.setDefault(old); }
        assertEquals("ecran", LauncherActivity.fold("\u00c9cran"));
        assertEquals(LauncherActivity.fold("I\u015f\u0131k"), LauncherActivity.fold("\u0131\u015f\u0131k")); // dotless i, typed in lowercase
    }
}
