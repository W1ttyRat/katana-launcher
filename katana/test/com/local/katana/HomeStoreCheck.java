// Unit test for HomeStore: nothing may be lost or overlap when the grid or pages change, and broken layouts are refused.
package com.local.katana;
import static org.junit.Assert.*;
import org.junit.Test;
public class HomeStoreCheck {
    private static java.util.Set<String> installed(HomeStore h) { return new java.util.HashSet<>(java.util.Arrays.asList(h.cells)); }
    @Test public void shrinkKeepsEverything() {
        HomeStore h = new HomeStore();
        h.cells[0] = "a"; h.cells[29] = "b"; h.cells[h.grid] = "dock"; // b sits in the last row and column
        h.widgets.add(new int[] { 7, 2, 3, 2 }); // 3x2 widget at row 0, column 2
        assertTrue(h.resize(4, 4, installed(h)));
        assertEquals(16, h.grid);
        assertEquals("a", h.cells[0]); // kept in place
        assertEquals("dock", h.cells[16]);
        int[] w = h.widgets.get(0);
        assertArrayEquals(new int[] { 7, 1, 3, 2 }, w); // shifted left to fit
        int b = java.util.Arrays.asList(h.cells).indexOf("b");
        assertTrue(b >= 0 && b < 16 && h.widgetAt(b) == null); // moved into a free cell
    }
    @Test public void growKeepsPositions() {
        HomeStore h = new HomeStore();
        h.cells[6] = "a"; // row 1, column 1
        h.widgets.add(new int[] { 7, 10, 5, 2 });
        assertTrue(h.resize(6, 7, installed(h)));
        assertEquals("a", h.cells[7]);
        assertArrayEquals(new int[] { 7, 12, 5, 2 }, h.widgets.get(0));
    }
    @Test public void neverShrinksWidgets() {
        HomeStore h = new HomeStore();
        h.widgets.add(new int[] { 7, 0, 4, 2 });
        assertFalse(h.resize(3, 6, installed(h)));
        assertEquals(5, h.cols);
        assertArrayEquals(new int[] { 7, 0, 4, 2 }, h.widgets.get(0));
    }
    @Test public void refusesWhenFull() {
        HomeStore h = new HomeStore();
        for (int i = 0; i < h.grid; i++) h.cells[i] = "app" + i;
        assertFalse(h.resize(3, 3, installed(h)));
        assertEquals(30, h.grid); // unchanged
        assertEquals("app29", h.cells[29]);
    }
    @Test public void pagesComeAndGo() {
        HomeStore h = new HomeStore();
        h.cells[0] = "a"; h.cells[h.grid] = "dock";
        h.addPage(); h.addPage();
        assertEquals(90, h.grid);
        assertEquals("dock", h.cells[90]);
        h.cells[60] = "c";
        h.widgets.add(new int[] { 7, 65, 2, 2 }); // third page
        h.removePage(1);
        assertEquals("a", h.cells[0]); assertEquals("c", h.cells[30]); assertEquals("dock", h.cells[60]);
        assertArrayEquals(new int[] { 7, 35, 2, 2 }, h.widgets.get(0));
        assertTrue(h.valid());
    }
    @Test public void resizeKeepsThingsOnTheirPage() {
        HomeStore h = new HomeStore();
        h.addPage();
        h.cells[30] = "a"; h.cells[59] = "b"; h.cells[60] = "dock"; // second page, first and last cell
        h.widgets.add(new int[] { 7, 47, 3, 2 }); // second page, row 3, column 2
        assertTrue(h.resize(4, 4, installed(h)));
        assertEquals("a", h.cells[16]); assertEquals("dock", h.cells[32]);
        assertArrayEquals(new int[] { 7, 16 + 2 * 4 + 1, 3, 2 }, h.widgets.get(0)); // pulled up and left, not across the page end
        assertTrue(java.util.Arrays.asList(h.cells).indexOf("b") > 16);
        assertTrue(h.valid());
    }
    @Test public void refusesBrokenLayouts() {
        HomeStore h = new HomeStore();
        h.addPage();
        h.widgets.add(new int[] { 7, 25, 2, 2 }); // last row of page one, would hang into page two
        assertFalse(h.valid());
        h.widgets.get(0)[1] = 0;
        assertTrue(h.valid());
        h.widgets.add(new int[] { 8, 6, 1, 1 }); // on top of the first widget
        assertFalse(h.valid());
        h.widgets.get(1)[1] = 2; h.widgets.get(1)[2] = Integer.MAX_VALUE;
        assertFalse(h.valid());
        h.widgets.clear(); h.cells = new String[5];
        assertFalse(h.valid());
    }
    @Test public void missingAppsNeverBlockShrinking() {
        HomeStore h = new HomeStore();
        for (int i = 0; i < h.grid; i++) h.cells[i] = "gone" + i;
        h.cells[29] = "a";
        assertTrue(h.resize(3, 3, java.util.Collections.singleton("a")));
        assertTrue(java.util.Arrays.asList(h.cells).indexOf("a") >= 0);
        assertTrue(java.util.Arrays.asList(h.cells).indexOf("gone0") >= 0); // kept where there is room, in case the app comes back
    }
    @Test public void refusesHiddenAndDoubledThings() {
        HomeStore h = new HomeStore();
        h.widgets.add(new int[] { 7, 0, 2, 2 });
        h.cells[6] = "a"; // under the widget
        assertFalse(h.valid());
        h.cells[6] = null; h.cells[10] = h.cells[11] = "a"; // the same app twice is fine
        assertTrue(h.valid());
        h.makeFolder(10);
        assertTrue(h.valid());
        h.cells[h.grid] = h.cells[10]; // one folder in two cells
        assertFalse(h.valid());
        h.cells[h.grid] = null;
        h.widgets.add(new int[] { 7, 20, 1, 1 }); // one widget in two places
        assertFalse(h.valid());
    }
}
