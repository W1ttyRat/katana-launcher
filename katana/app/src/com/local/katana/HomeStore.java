// Home grid layout: one flattened component name (or null) per cell, persisted as a JSON array in home.json.
package com.local.katana;
import android.content.Context;
import android.util.AtomicFile;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONObject;
class HomeStore {
    static final int COLS = 5, ROWS = 6;
    final String[] cells = new String[COLS * ROWS];
    private final AtomicFile file;
    HomeStore(Context c) {
        file = new AtomicFile(new File(c.getFilesDir(), "home.json"));
        try {
            JSONArray a = new JSONArray(new String(file.readFully(), StandardCharsets.UTF_8));
            for (int i = 0; i < cells.length && i < a.length(); i++) cells[i] = a.isNull(i) ? null : a.getString(i);
        } catch (Exception ignored) {} // first start or unreadable: empty grid
    }
    void save() {
        JSONArray a = new JSONArray();
        for (String s : cells) a.put(s == null ? JSONObject.NULL : s);
        FileOutputStream o = null;
        try {
            o = file.startWrite();
            o.write(a.toString().getBytes(StandardCharsets.UTF_8));
            file.finishWrite(o);
        } catch (Exception e) { if (o != null) file.failWrite(o); }
    }
}
