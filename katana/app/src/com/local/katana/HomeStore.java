// Home layout: grid size, one flattened component name, folder key or null per grid cell then per dock slot, and placed widgets (home.json), and folders (folders.json).
package com.local.katana;
import android.content.Context;
import android.util.AtomicFile;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;
class HomeStore {
    static final int DOCK = 4;
    int cols = 5, rows = 6, grid = cols * rows; // saved in home.json; change with resize
    String[] cells; // indices grid.. are the dock
    List<int[]> widgets = new ArrayList<>(); // {appWidgetId, cell, width in cells, height in cells}
    final Map<String, Folder> folders = new HashMap<>(); // a cell holding a key from here shows that folder
    static class Folder { String name = "Folder"; final List<String> apps = new ArrayList<>(); }
    private final AtomicFile file, widgetFile, folderFile;
    HomeStore() { file = widgetFile = folderFile = null; cells = new String[grid + DOCK]; } // empty 5x6, unsaved; for tests
    HomeStore(Context c) {
        file = new AtomicFile(new File(c.getFilesDir(), "home.json"));
        widgetFile = new AtomicFile(new File(c.getFilesDir(), "widgets.json"));
        folderFile = new AtomicFile(new File(c.getFilesDir(), "folders.json"));
        JSONArray a = null, wa = null;
        try {
            String s = read(file);
            if (s.startsWith("[")) a = new JSONArray(s); // older files: bare 5x6 cell list, widgets in widgets.json
            else { JSONObject o = new JSONObject(s); a = o.getJSONArray("cells"); wa = o.getJSONArray("widgets"); cols = o.getInt("cols"); rows = o.getInt("rows"); grid = cols * rows; }
        } catch (Exception ignored) {} // first start or unreadable: empty grid
        cells = new String[grid + DOCK];
        try {
            for (int i = 0; i < cells.length && i < a.length(); i++) cells[i] = a.isNull(i) ? null : a.getString(i);
        } catch (Exception ignored) {}
        try {
            a = wa != null ? wa : new JSONArray(read(widgetFile));
            for (int i = 0; i < a.length(); i++) {
                JSONArray w = a.getJSONArray(i);
                widgets.add(new int[] { w.getInt(0), w.getInt(1), w.getInt(2), w.getInt(3) });
            }
        } catch (Exception ignored) {} // no widgets yet
        try {
            a = new JSONArray(read(folderFile));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i); JSONArray apps = o.getJSONArray("apps");
                Folder f = new Folder(); f.name = o.getString("name");
                for (int j = 0; j < apps.length(); j++) f.apps.add(apps.getString(j));
                folders.put(o.getString("key"), f);
            }
        } catch (Exception ignored) {} // no folders yet
    }

    /** Turns the app in cell into a folder holding it, and returns the folder. */
    Folder makeFolder(int cell) {
        String key = "folder:" + System.nanoTime();
        Folder f = new Folder(); f.apps.add(cells[cell]);
        folders.put(key, f); cells[cell] = key;
        return f;
    }

    /** Takes app out of a folder; a folder left with one app becomes that app, an empty one goes away. */
    void takeOut(String key, String app) {
        Folder f = folders.get(key);
        if (f == null) return;
        f.apps.remove(app);
        if (f.apps.size() > 1) return;
        folders.remove(key);
        for (int i = 0; i < cells.length; i++) if (key.equals(cells[i])) cells[i] = f.apps.isEmpty() ? null : f.apps.get(0);
    }

    /** Clears a cell, dropping its folder with it. */
    void clear(int cell) { folders.remove(cells[cell]); cells[cell] = null; }

    /** Grid cell covered by a widget, or null. */
    int[] widgetAt(int cell) {
        for (int[] w : widgets) {
            int r = cell / cols - w[1] / cols, c = cell % cols - w[1] % cols;
            if (cell < grid && r >= 0 && r < w[3] && c >= 0 && c < w[2]) return w;
        }
        return null;
    }

    /**
     * Moves everything onto an nc x nr grid: widgets first, at their old row and column (shifted in, or moved, if needed; never shrunk),
     * then apps and folders at their old cell, else the first free one. Changes nothing and returns false if it can't all fit.
     */
    boolean resize(int nc, int nr) {
        int ng = nc * nr;
        boolean[] used = new boolean[ng];
        List<int[]> nw = new ArrayList<>();
        for (int[] w : widgets) {
            // a widget's size is its provider's call (it may not be resizable), so one that no longer fits blocks the change
            int at = w[2] > nc || w[3] > nr ? -1 : spot(used, nc, nr, w[1] / cols, w[1] % cols, w[2], w[3]);
            if (at < 0) return false;
            nw.add(new int[] { w[0], at, w[2], w[3] });
        }
        String[] nCells = new String[ng + DOCK];
        System.arraycopy(cells, grid, nCells, ng, DOCK);
        List<String> moved = new ArrayList<>();
        for (int i = 0; i < grid; i++) {
            if (cells[i] == null) continue;
            int r = i / cols, c = i % cols, j = r * nc + c;
            if (r < nr && c < nc && !used[j]) { nCells[j] = cells[i]; used[j] = true; }
            else moved.add(cells[i]);
        }
        for (int j = 0; j < ng && !moved.isEmpty(); j++) if (!used[j]) { nCells[j] = moved.remove(0); used[j] = true; }
        if (!moved.isEmpty()) return false;
        cols = nc; rows = nr; grid = ng; cells = nCells; widgets = nw;
        return true;
    }

    /** Top-left cell for a w x h block: at row, col (pulled inside the grid) if free, else the first free spot; marks it used. -1 if none. */
    private static int spot(boolean[] used, int nc, int nr, int row, int col, int w, int h) {
        int first = Math.min(row, nr - h) * nc + Math.min(col, nc - w);
        for (int k = -1; k < used.length; k++) {
            int at = k < 0 ? first : k, r0 = at / nc, c0 = at % nc;
            if (r0 + h > nr || c0 + w > nc) continue;
            boolean free = true;
            for (int r = r0; r < r0 + h; r++) for (int c = c0; c < c0 + w; c++) free &= !used[r * nc + c];
            if (!free) continue;
            for (int r = r0; r < r0 + h; r++) for (int c = c0; c < c0 + w; c++) used[r * nc + c] = true;
            return at;
        }
        return -1;
    }

    /** True if app is in a cell or in a folder. */
    boolean has(String app) {
        for (String s : cells) if (app.equals(s)) return true;
        for (Folder f : folders.values()) if (f.apps.contains(app)) return true;
        return false;
    }

    void save() {
        // folders first: a crash before home.json is written leaves an unused folder, not a cell pointing at a missing one
        JSONArray f = new JSONArray();
        try {
            for (Map.Entry<String, Folder> e : folders.entrySet())
                f.put(new JSONObject().put("key", e.getKey()).put("name", e.getValue().name).put("apps", new JSONArray(e.getValue().apps)));
        } catch (Exception ignored) {} // put only throws on non-finite numbers
        write(folderFile, f);
        JSONArray a = new JSONArray();
        for (String s : cells) a.put(s == null ? JSONObject.NULL : s);
        JSONArray w = new JSONArray();
        for (int[] x : widgets) w.put(new JSONArray().put(x[0]).put(x[1]).put(x[2]).put(x[3]));
        // one file, so a grid change never leaves cells and widget positions on different grids
        try {
            // pre grid-size widget list, now in home.json; kept until home.json holds the widgets
            if (write(file, new JSONObject().put("cols", cols).put("rows", rows).put("cells", a).put("widgets", w))) widgetFile.delete();
        } catch (Exception ignored) {} // put only throws on non-finite numbers
    }

    private static String read(AtomicFile f) throws Exception {
        return new String(f.readFully(), StandardCharsets.UTF_8).trim();
    }
    private static boolean write(AtomicFile f, Object a) {
        FileOutputStream o = null;
        try {
            o = f.startWrite();
            o.write(a.toString().getBytes(StandardCharsets.UTF_8));
            f.finishWrite(o);
            return true;
        } catch (Exception e) { if (o != null) f.failWrite(o); return false; }
    }
}
