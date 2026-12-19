// Layout backup: home grid, folders and launcher settings as one JSON text, and a checked restore of it.
package com.local.katana;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.SharedPreferences;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
final class Backup {
    private static final String[] TOGGLES = { Hud.SCANLINES, Theme.WALLPAPER, Slash.LIST, Slash.LAUNCH, Slash.HOME, Slash.MENU };

    static String write(Context c) throws JSONException {
        HomeStore h = new HomeStore(c);
        Map<String, ?> hp = c.getSharedPreferences("home", 0).getAll();
        // a grid picked in Settings waits for the launcher to apply it; if it can't fit, resize changes nothing, like there
        if (hp.containsKey(SettingsActivity.COLS) && hp.containsKey(SettingsActivity.ROWS)) h.resize((Integer) hp.get(SettingsActivity.COLS), (Integer) hp.get(SettingsActivity.ROWS), AppRepo.installed(c));
        JSONObject home = h.toJson();
        JSONArray ws = home.getJSONArray("widgets");
        for (int i = 0; i < ws.length(); i++) { // the provider tells on restore whether an id still means the same widget
            AppWidgetProviderInfo p = AppWidgetManager.getInstance(c).getAppWidgetInfo(ws.getJSONArray(i).getInt(0));
            ws.getJSONArray(i).put(p == null ? "" : p.provider.flattenToString());
        }
        // location and recent apps are left out on purpose: they are private and not part of the layout
        JSONObject s = new JSONObject();
        for (String k : new String[] { "rim", SettingsActivity.ICON, Slash.SPEED, Theme.ACCENT, Theme.GLOW, Theme.GLASS, Theme.CORNERS }) s.putOpt(k, hp.get(k));
        for (String k : TOGGLES) s.putOpt(k, hp.get(k));
        for (String k : Slash.CUTS) s.putOpt(k, hp.get(k));
        s.put(AppRepo.HIDDEN, new JSONArray(AppRepo.hidden(c)));
        s.put(HudWidget.UNIT, c.getSharedPreferences("w", 0).getInt(HudWidget.UNIT, 0));
        return new JSONObject().put("katana", 1).put("home", home).put("folders", h.foldersJson()).put("settings", s).toString(1);
    }

    /** Replaces layout and settings; returns how many widgets have to be added again. Throws, changing nothing, if the text is not a valid backup. */
    static int restore(Context c, String text) throws JSONException {
        JSONObject o = new JSONObject(text), s = o.getJSONObject("settings");
        if (o.getInt("katana") != 1) throw new JSONException("unknown version");
        HomeStore h = new HomeStore(c);
        Set<Integer> onHome = new HashSet<>();
        for (int[] w : h.widgets) onHome.add(w[0]);
        h.replace(o.getJSONObject("home"), o.getJSONArray("folders"));
        Map<Integer, String> providers = new HashMap<>();
        JSONArray ws = o.getJSONObject("home").getJSONArray("widgets");
        for (int i = 0; i < ws.length(); i++) providers.put(ws.getJSONArray(i).getInt(0), ws.getJSONArray(i).getString(4));
        int all = h.widgets.size();
        h.widgets.removeIf(w -> {
            AppWidgetProviderInfo p = onHome.contains(w[0]) ? AppWidgetManager.getInstance(c).getAppWidgetInfo(w[0]) : null;
            return p == null || !p.provider.flattenToString().equals(providers.get(w[0]));
        });

        SharedPreferences.Editor e = c.getSharedPreferences("home", 0).edit();
        e.remove(SettingsActivity.COLS).remove(SettingsActivity.ROWS); // a grid change not applied yet belongs to the old layout
        choice(e, s, "rim", indexes(IconRenderer.STYLES)); choice(e, s, Theme.GLASS, indexes(Theme.GLASSES)); choice(e, s, Theme.CORNERS, indexes(Theme.SHAPES));
        for (String k : new String[] { Theme.ACCENT, Theme.GLOW }) if (s.has(k)) e.putInt(k, s.getInt(k)); else e.remove(k); // any color is fine, Theme keeps it readable
        choice(e, s, SettingsActivity.ICON, SettingsActivity.SIZES); choice(e, s, Slash.SPEED, Slash.MS);
        for (String k : TOGGLES) if (s.has(k)) e.putBoolean(k, s.getBoolean(k)); else e.remove(k);
        for (String k : Slash.CUTS) if (s.has(k)) e.putString(k, s.getString(k)); else e.remove(k); // one that leads nowhere only shows a message
        Set<String> hidden = new HashSet<>();
        for (int i = 0; i < s.getJSONArray(AppRepo.HIDDEN).length(); i++) hidden.add(s.getJSONArray(AppRepo.HIDDEN).getString(i));
        e.putStringSet(AppRepo.HIDDEN, hidden);
        SharedPreferences.Editor w = c.getSharedPreferences("w", 0).edit();
        choice(w, s, HudWidget.UNIT, indexes(HudWidget.UNITS));

        // everything is checked by now
        if (!h.saveReplaced()) throw new JSONException("could not save");
        e.apply(); w.apply();
        return all - h.widgets.size();
    }

    private static int[] indexes(String[] names) { return java.util.stream.IntStream.range(0, names.length).toArray(); }

    /** A value that was never changed is not in the backup, and goes back to its default. */
    private static void choice(SharedPreferences.Editor e, JSONObject s, String key, int[] allowed) throws JSONException {
        if (!s.has(key)) { e.remove(key); return; }
        int v = s.getInt(key);
        for (int a : allowed) if (a == v) { e.putInt(key, v); return; }
        throw new JSONException("bad " + key);
    }
}
