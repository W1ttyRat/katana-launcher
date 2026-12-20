// Named setups, each with its own layout, dock, colors and icon border (loadouts.json), and switching between them by hand, at a time of day or when charging starts or stops. The one in use lives in home.json and the "home" prefs; its entry here is only brought up to date when switching away.
package com.local.katana;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.AtomicFile;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
final class Loadouts {
    static final String CUT = "loadout:"; // a cut's action: this + id
    static final String START = "start", PLUG = "plug", UNPLUG = "unplug"; // when an entry switches on: minute of the day, true, true
    private static final String TIME = "loadoutTime", PLUGGED = "loadoutPlugged"; // prefs in "home": last start time and charger state acted on

    /** All loadouts as {id, name, home, folders, look and maybe START, PLUG, UNPLUG}; the active one is always there, its layout may be old or missing. */
    static List<JSONObject> list(Context c, String active) {
        List<JSONObject> l = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(new String(file(c).readFully(), StandardCharsets.UTF_8));
            for (int i = 0; i < a.length(); i++) l.add(a.getJSONObject(i));
        } catch (Exception ignored) {} // none made yet
        try { if (find(l, active) == null) l.add(0, new JSONObject().put("id", active).put("name", "Main")); }
        catch (JSONException e) { throw new IllegalStateException(e); } // strings always fit
        return l;
    }
    static JSONObject find(List<JSONObject> l, String id) {
        for (JSONObject o : l) if (id.equals(o.optString("id"))) return o;
        return null;
    }

    /** Widgets placed in loadouts other than the active one; their ids must stay allocated. */
    static Set<Integer> widgetIds(Context c, String active) {
        Set<Integer> ids = new HashSet<>();
        for (JSONObject o : list(c, active)) {
            JSONObject h = o.optJSONObject("home");
            if (h == null || active.equals(o.optString("id"))) continue;
            JSONArray w = h.optJSONArray("widgets");
            for (int i = 0; w != null && i < w.length(); i++) ids.add(w.optJSONArray(i).optInt(0));
        }
        return ids;
    }

    /** Copies the current setup under a new name and switches to the copy. */
    static boolean create(Context c, String name) {
        try {
            HomeStore h = Backup.live(c);
            List<JSONObject> l = list(c, h.loadout);
            JSONObject o = new JSONObject().put("id", String.valueOf(System.nanoTime())).put("name", name);
            fill(c, o, h); l.add(o);
            return save(c, l) && switchTo(c, o.getString("id"));
        } catch (JSONException e) { return false; }
    }

    /** Puts the current setup away and takes id's. False, with the current one still in use, if id is gone or can't be read or saved. */
    static boolean switchTo(Context c, String id) {
        try {
            HomeStore h = Backup.live(c);
            if (id.equals(h.loadout)) return true;
            List<JSONObject> l = list(c, h.loadout);
            JSONObject to = find(l, id);
            if (to == null) return false;
            fill(c, find(l, h.loadout), h);
            h.replace(to.getJSONObject("home"), to.getJSONArray("folders")); h.loadout = id;
            SharedPreferences.Editor e = prefs(c).edit().remove(SettingsActivity.COLS).remove(SettingsActivity.ROWS); // live applied them
            Backup.look(e, to.getJSONObject("look"));
            // home.json names the active loadout, so a crash between the two saves still leaves every layout under its own name
            if (!save(c, l) || !h.saveReplaced()) return false;
            e.apply();
            return true;
        } catch (JSONException e) { return false; }
    }

    private static void fill(Context c, JSONObject o, HomeStore h) throws JSONException {
        Map<String, ?> hp = prefs(c).getAll();
        JSONObject look = new JSONObject();
        for (String k : Backup.LOOK) look.putOpt(k, hp.get(k));
        o.put("home", h.toJson()).put("folders", h.foldersJson()).put("look", look);
    }

    static boolean delete(Context c, String active, String id) {
        List<JSONObject> l = list(c, active);
        l.remove(find(l, id)); // the launcher frees its widgets the next time it is created
        return save(c, l) && stamp(c, l);
    }

    /** Sets a field of a loadout, null clears it. Two loadouts never share a start time or a charger event: the last one set gets it. */
    static boolean set(Context c, String active, String id, String key, Object value) {
        try {
            List<JSONObject> l = list(c, active);
            if (!key.equals("name") && value != null) for (JSONObject o : l) if (value.equals(o.opt(key))) o.remove(key);
            JSONObject o = find(l, id);
            if (o == null) return false;
            o.put(key, value);
            return save(c, l) && (!key.equals(START) || stamp(c, l)); // other changes must not mark a start that is due as done
        } catch (JSONException e) { return false; }
    }

    /** Switches if a start time has passed or the charger was plugged in or out since the last call; true if it did. The charger wins over the clock. */
    static boolean auto(Context c, String active, boolean plugged) {
        List<JSONObject> l = list(c, active);
        LocalDateTime now = LocalDateTime.now();
        JSONObject last = latest(l, now), to = null;
        if (last != null && !lastStart(now, last.optInt(START)).toString().equals(prefs(c).getString(TIME, null))) to = last;
        if (prefs(c).getBoolean(PLUGGED, plugged) != plugged) for (JSONObject o : l) if (o.optBoolean(plugged ? PLUG : UNPLUG)) to = o;
        prefs(c).edit().putBoolean(PLUGGED, plugged).apply();
        stamp(c, l);
        return to != null && !active.equals(to.optString("id")) && switchTo(c, to.optString("id"));
    }

    /** Marks the latest start time as done, so a new or changed one first acts when it comes around. */
    static boolean stamp(Context c, List<JSONObject> l) {
        LocalDateTime now = LocalDateTime.now();
        JSONObject o = latest(l, now);
        prefs(c).edit().putString(TIME, o == null ? null : lastStart(now, o.optInt(START)).toString()).apply();
        return true;
    }
    private static JSONObject latest(List<JSONObject> l, LocalDateTime now) {
        JSONObject best = null;
        for (JSONObject o : l) if (o.has(START) && (best == null || lastStart(now, o.optInt(START)).isAfter(lastStart(now, best.optInt(START))))) best = o;
        return best;
    }
    /** The last time the clock showed this minute of the day: today, or yesterday if it is still to come. */
    static LocalDateTime lastStart(LocalDateTime now, int minute) {
        LocalDateTime t = now.toLocalDate().atTime(minute / 60, minute % 60);
        return t.isAfter(now) ? t.minusDays(1) : t;
    }

    static boolean save(Context c, List<JSONObject> l) {
        AtomicFile a = file(c);
        FileOutputStream f = null;
        try { f = a.startWrite(); f.write(new JSONArray(l).toString().getBytes(StandardCharsets.UTF_8)); }
        catch (Exception e) { a.failWrite(f); return false; }
        a.finishWrite(f);
        return true;
    }
    private static AtomicFile file(Context c) { return new AtomicFile(new File(c.getFilesDir(), "loadouts.json")); }
    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("home", 0); }
}
