// Unit test for HomeStore.resize, the home grid migration: nothing may be lost or overlap when the grid changes.
package com.local.katana;
import static org.junit.Assert.*;
import org.junit.Test;
public class HomeStoreCheck {
    @Test public void shrinkKeepsEverything() {
        HomeStore h = new HomeStore();
        h.cells[0] = "a"; h.cells[29] = "b"; h.cells[h.grid] = "dock"; // b sits in the last row and column
        h.widgets.add(new int[] { 7, 2, 3, 2 }); // 3x2 widget at row 0, column 2
        assertTrue(h.resize(4, 4));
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
        assertTrue(h.resize(6, 7));
        assertEquals("a", h.cells[7]);
        assertArrayEquals(new int[] { 7, 12, 5, 2 }, h.widgets.get(0));
    }
    @Test public void neverShrinksWidgets() {
        HomeStore h = new HomeStore();
        h.widgets.add(new int[] { 7, 0, 4, 2 });
        assertFalse(h.resize(3, 6));
        assertEquals(5, h.cols);
        assertArrayEquals(new int[] { 7, 0, 4, 2 }, h.widgets.get(0));
    }
    @Test public void refusesWhenFull() {
        HomeStore h = new HomeStore();
        for (int i = 0; i < h.grid; i++) h.cells[i] = "app" + i;
        assertFalse(h.resize(3, 3));
        assertEquals(30, h.grid); // unchanged
        assertEquals("app29", h.cells[29]);
    }
}
