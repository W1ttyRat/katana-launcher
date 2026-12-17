// Home layout: one flattened component name, folder key or null per grid cell then per dock slot (home.json), placed widgets (widgets.json) and folders (folders.json).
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
    static final int COLS = 5, ROWS = 6, GRID = COLS * ROWS, DOCK = 4;
    final String[] cells = new String[GRID + DOCK]; // indices GRID.. are the dock
    final List<int[]> widgets = new ArrayList<>(); // {appWidgetId, cell, width in cells, height in cells}
    final Map<String, Folder> folders = new HashMap<>(); // a cell holding a key from here shows that folder
    static class Folder { String name = "Folder"; final List<String> apps = new ArrayList<>(); }
    private final AtomicFile file, widgetFile, folderFile;
    HomeStore(Context c) {
        file = new AtomicFile(new File(c.getFilesDir(), "home.json"));
        widgetFile = new AtomicFile(new File(c.getFilesDir(), "widgets.json"));
        folderFile = new AtomicFile(new File(c.getFilesDir(), "folders.json"));
        try {
            JSONArray a = read(file);
            for (int i = 0; i < cells.length && i < a.length(); i++) cells[i] = a.isNull(i) ? null : a.getString(i);
        } catch (Exception ignored) {} // first start or unreadable: empty grid
        try {
            JSONArray a = read(widgetFile);
            for (int i = 0; i < a.length(); i++) {
                JSONArray w = a.getJSONArray(i);
                widgets.add(new int[] { w.getInt(0), w.getInt(1), w.getInt(2), w.getInt(3) });
            }
        } catch (Exception ignored) {} // no widgets yet
        try {
            JSONArray a = read(folderFile);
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
            int r = cell / COLS - w[1] / COLS, c = cell % COLS - w[1] % COLS;
            if (cell < GRID && r >= 0 && r < w[3] && c >= 0 && c < w[2]) return w;
        }
        return null;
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
        write(file, a);
        JSONArray w = new JSONArray();
        for (int[] x : widgets) w.put(new JSONArray().put(x[0]).put(x[1]).put(x[2]).put(x[3]));
        write(widgetFile, w);
    }

    private static JSONArray read(AtomicFile f) throws Exception {
        return new JSONArray(new String(f.readFully(), StandardCharsets.UTF_8));
    }
    private static void write(AtomicFile f, JSONArray a) {
        FileOutputStream o = null;
        try {
            o = f.startWrite();
            o.write(a.toString().getBytes(StandardCharsets.UTF_8));
            f.finishWrite(o);
        } catch (Exception e) { if (o != null) f.failWrite(o); }
    }
}
