// Home layout: grid size and pages, one flattened component name, folder key or null per grid cell (page after page) then per dock slot, placed widgets and swipe actions of apps (home.json), and folders (folders.json).
package com.local.katana;
import android.content.Context;
import android.util.AtomicFile;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
class HomeStore {
    static final int DOCK = 4, MAX_PAGES = 9, MAX_NAME = 50; // MAX_NAME: letters in a folder name
    private static int latest; // goes up when a backup or loadout replaces the saved layout
    private int version = latest;
    int cols = 5, rows = 6, pages = 1, grid = cols * rows; // rows are per page, grid counts the cells of all pages; saved in home.json; change with resize, addPage and removePage
    String[] cells; // indices grid.. are the dock
    List<int[]> widgets = new ArrayList<>(); // {appWidgetId, cell, width in cells, height in cells}
    String loadout = "main"; // id of the loadout this layout belongs to, see Loadouts
    final Map<String, Folder> folders = new HashMap<>(); // a cell holding a key from here shows that folder
    final Map<String, String> swipes = new HashMap<>(); // app key to what a swipe down on its home icon does, an action like in Slash.CUTS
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
            else { JSONObject o = new JSONObject(s); a = o.getJSONArray("cells"); wa = o.getJSONArray("widgets"); cols = o.getInt("cols"); rows = o.getInt("rows"); pages = o.optInt("pages", 1); loadout = o.optString("loadout", loadout); grid = cols * rows * pages; readSwipes(o); }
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
            readFolders(new JSONArray(read(folderFile)));
        } catch (Exception ignored) {} // no folders yet
    }

    int pageCells() { return cols * rows; }

    /** True once a backup or loadout replaced the layout this copy was read from; save then does nothing. */
    boolean stale() { return version != latest; }

    /** Adds an empty page after the last one. */
    void addPage() {
        String[] n = new String[cells.length + pageCells()];
        System.arraycopy(cells, 0, n, 0, grid);
        System.arraycopy(cells, grid, n, grid + pageCells(), DOCK);
        cells = n; pages++; grid += pageCells();
    }

    /** Removes a page with whatever its cells still hold; the caller checks it has no widgets. */
    void removePage(int page) {
        int size = pageCells(), from = page * size;
        String[] n = new String[cells.length - size];
        System.arraycopy(cells, 0, n, 0, from);
        System.arraycopy(cells, from + size, n, from, cells.length - from - size);
        for (int[] w : widgets) if (w[1] >= from + size) w[1] -= size;
        cells = n; pages--; grid -= size;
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
     * Moves everything onto nc x nr pages: widgets first, at their old page, row and column (shifted in, or moved, if needed; never shrunk),
     * then apps and folders at their old cell, else the first free one from their page on. Changes nothing and returns false if it can't all fit.
     * Cells of apps not in installed look empty, so they never block the change; they are kept only where room is left.
     */
    boolean resize(int nc, int nr, Set<String> installed) {
        int size = nc * nr, ng = size * pages;
        boolean[] used = new boolean[ng];
        List<int[]> nw = new ArrayList<>();
        for (int[] w : widgets) {
            // a widget's size is its provider's call (it may not be resizable), so one that no longer fits blocks the change
            int at = w[2] > nc || w[3] > nr ? -1 : spot(used, nc, nr, w[1] / pageCells(), w[1] / cols % rows, w[1] % cols, w[2], w[3]);
            if (at < 0) return false;
            nw.add(new int[] { w[0], at, w[2], w[3] });
        }
        String[] nCells = new String[ng + DOCK];
        System.arraycopy(cells, grid, nCells, ng, DOCK);
        List<Integer> moved = new ArrayList<>(), gone = new ArrayList<>();
        for (int i = 0; i < grid; i++) {
            if (cells[i] == null) continue;
            if (!installed.contains(cells[i]) && !folders.containsKey(cells[i])) { gone.add(i); continue; }
            int r = i / cols % rows, c = i % cols, j = i / pageCells() * size + r * nc + c;
            if (r < nr && c < nc && !used[j]) { nCells[j] = cells[i]; used[j] = true; }
            else moved.add(i);
        }
        for (int i : moved) {
            int at = spot(used, nc, nr, i / pageCells(), 0, 0, 1, 1);
            if (at < 0) return false;
            nCells[at] = cells[i];
        }
        for (int i : gone) {
            int at = spot(used, nc, nr, i / pageCells(), i / cols % rows, i % cols, 1, 1);
            if (at >= 0) nCells[at] = cells[i];
        }
        cols = nc; rows = nr; grid = ng; cells = nCells; widgets = nw;
        return true;
    }

    /** Top-left cell for a w x h block: on page at row, col (pulled inside the grid) if free, else the first free spot from that page on; marks it used. -1 if none. */
    private static int spot(boolean[] used, int nc, int nr, int page, int row, int col, int w, int h) {
        int start = page * nc * nr, first = start + Math.min(row, nr - h) * nc + Math.min(col, nc - w);
        for (int k = -1; k < used.length; k++) {
            int at = k < 0 ? first : (start + k) % used.length, r0 = at / nc, c0 = at % nc;
            if (r0 % nr + h > nr || c0 + w > nc) continue;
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

    /** False if the grid is out of range, the cells don't match it, a widget leaves its page, overlaps another or covers an app, or a widget or folder is there twice. */
    boolean valid() {
        if (cols < 3 || cols > 8 || rows < 3 || rows > 8 || pages < 1 || pages > MAX_PAGES || cells.length != pageCells() * pages + DOCK) return false;
        boolean[] used = new boolean[grid];
        Set<Object> seen = new HashSet<>(); // widget ids and folder keys
        for (String s : cells) if (folders.containsKey(s) && !seen.add(s)) return false;
        for (int[] w : widgets) {
            if (!seen.add(w[0])) return false;
            if (w[1] < 0 || w[1] >= grid || w[2] < 1 || w[3] < 1 || w[2] > cols || w[3] > rows || w[1] % cols + w[2] > cols || w[1] / cols % rows + w[3] > rows) return false;
            for (int r = 0; r < w[3]; r++) for (int c = 0; c < w[2]; c++) {
                int i = w[1] + r * cols + c;
                if (used[i] || cells[i] != null) return false;
                used[i] = true;
            }
        }
        return true;
    }

    /** Takes over a layout from a backup or loadout, unsaved. Throws if it is malformed; this copy is then unusable. */
    void replace(JSONObject o, JSONArray fs) throws JSONException {
        cols = o.getInt("cols"); rows = o.getInt("rows"); pages = o.getInt("pages"); loadout = o.optString("loadout", loadout); // not in older backups
        JSONArray a = o.getJSONArray("cells"), ws = o.getJSONArray("widgets");
        cells = new String[a.length()]; widgets.clear(); folders.clear();
        for (int i = 0; i < cells.length; i++) cells[i] = a.isNull(i) ? null : a.getString(i);
        for (int i = 0; i < ws.length(); i++) {
            JSONArray w = ws.getJSONArray(i);
            widgets.add(new int[] { w.getInt(0), w.getInt(1), w.getInt(2), w.getInt(3) });
        }
        readFolders(fs); readSwipes(o);
        grid = cols * rows * pages;
        if (!valid()) throw new JSONException("bad layout");
    }

    /** Saves a layout taken over with replace and makes every older copy stale. */
    boolean saveReplaced() {
        if (!save()) return false; // the old layout stays in use, so its copies must still be able to save
        version = ++latest;
        return true;
    }

    private void readSwipes(JSONObject o) throws JSONException {
        swipes.clear();
        JSONObject s = o.optJSONObject("swipes"); // not in older files
        if (s != null) for (java.util.Iterator<String> i = s.keys(); i.hasNext();) { String k = i.next(); swipes.put(k, s.getString(k)); }
    }

    private void readFolders(JSONArray a) throws JSONException {
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i); JSONArray apps = o.getJSONArray("apps");
            Folder f = new Folder(); f.name = o.getString("name");
            if (f.name.length() > MAX_NAME) f.name = f.name.substring(0, MAX_NAME); // drawing a huge name freezes the launcher
            Set<String> once = new LinkedHashSet<>(); // a repeated app would be drawn every time
            for (int j = 0; j < apps.length(); j++) once.add(apps.getString(j));
            f.apps.addAll(once);
            folders.put(o.getString("key"), f);
        }
    }

    JSONArray foldersJson() throws JSONException {
        JSONArray f = new JSONArray();
        for (Map.Entry<String, Folder> e : folders.entrySet())
            f.put(new JSONObject().put("key", e.getKey()).put("name", e.getValue().name).put("apps", new JSONArray(e.getValue().apps)));
        return f;
    }

    JSONObject toJson() throws JSONException {
        JSONArray a = new JSONArray(), w = new JSONArray();
        for (String s : cells) a.put(s == null ? JSONObject.NULL : s);
        for (int[] x : widgets) w.put(new JSONArray().put(x[0]).put(x[1]).put(x[2]).put(x[3]));
        // one object, so a grid change never leaves cells and widget positions on different grids
        return new JSONObject().put("cols", cols).put("rows", rows).put("pages", pages).put("loadout", loadout).put("cells", a).put("widgets", w).put("swipes", new JSONObject(swipes));
    }

    boolean save() {
        if (stale()) return false; // never write an old layout over a restored one
        swipes.keySet().removeIf(k -> !has(k)); // an app taken off home loses its action
        FileOutputStream f = null, h = null;
        try { // write both before replacing either, so a full disk leaves the old pair intact
            f = folderFile.startWrite(); f.write(foldersJson().toString().getBytes(StandardCharsets.UTF_8));
            h = file.startWrite(); h.write(toJson().toString().getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) { folderFile.failWrite(f); file.failWrite(h); return false; }
        // folders first: a crash before home.json is replaced leaves an unused folder, not a cell pointing at a missing one
        folderFile.finishWrite(f); file.finishWrite(h);
        widgetFile.delete(); // pre grid-size widget list, now in home.json; kept until home.json holds the widgets
        return true;
    }

    private static String read(AtomicFile f) throws Exception {
        return new String(f.readFully(), StandardCharsets.UTF_8).trim();
    }
}
