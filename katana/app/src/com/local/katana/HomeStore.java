// Home layout: one flattened component name (or null) per grid cell then per dock slot (home.json), and placed widgets (widgets.json).
package com.local.katana;
import android.content.Context;
import android.util.AtomicFile;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;
class HomeStore {
    static final int COLS = 5, ROWS = 6, GRID = COLS * ROWS, DOCK = 4;
    final String[] cells = new String[GRID + DOCK]; // indices GRID.. are the dock
    final List<int[]> widgets = new ArrayList<>(); // {appWidgetId, cell, width in cells, height in cells}
    private final AtomicFile file, widgetFile;
    HomeStore(Context c) {
        file = new AtomicFile(new File(c.getFilesDir(), "home.json"));
        widgetFile = new AtomicFile(new File(c.getFilesDir(), "widgets.json"));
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
    }

    /** Grid cell covered by a widget, or null. */
    int[] widgetAt(int cell) {
        for (int[] w : widgets) {
            int r = cell / COLS - w[1] / COLS, c = cell % COLS - w[1] % COLS;
            if (cell < GRID && r >= 0 && r < w[3] && c >= 0 && c < w[2]) return w;
        }
        return null;
    }

    void save() {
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
