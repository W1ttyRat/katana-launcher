// Layout backup: home grid, folders, launcher settings, per-app looks and loadouts as one JSON text, and a checked restore of it.
package com.local.katana;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
final class Backup {
    private static final String[] TOGGLES = { Hud.SCANLINES, Slash.LIST, Slash.LAUNCH, Slash.HOME, Slash.MENU, Slash.HAPTICS, Slash.SOUND, Reactive.LOW, Reactive.CHARGE, Reactive.WEATHER, Reactive.TIME };

    static final String[] LOOK = { "rim", Theme.ACCENT, Theme.GLOW, Theme.WALLPAPER, Theme.ACCENT + Theme.WALLPAPER, Theme.GLOW + Theme.WALLPAPER }; // settings every loadout has its own of

    /** The saved layout with a grid change picked in Settings applied. */
    static HomeStore live(Context c) {
        HomeStore h = new HomeStore(c);
        Map<String, ?> hp = c.getSharedPreferences("home", 0).getAll();
        // a grid picked in Settings waits for the launcher to apply it; if it can't fit, resize changes nothing, like there
        if (hp.containsKey(SettingsActivity.COLS) && hp.containsKey(SettingsActivity.ROWS)) h.resize((Integer) hp.get(SettingsActivity.COLS), (Integer) hp.get(SettingsActivity.ROWS), AppRepo.installed(c));
        return h;
    }

    static String write(Context c) throws JSONException {
        HomeStore h = live(c);
        Map<String, ?> hp = c.getSharedPreferences("home", 0).getAll();
        JSONArray loadouts = new JSONArray();
        for (JSONObject l : Loadouts.list(c, h.loadout)) {
            if (h.loadout.equals(l.getString("id"))) strip(l); else addProviders(c, l.getJSONObject("home"));
            loadouts.put(l);
        }
        // location and recent apps are left out on purpose: they are private and not part of the layout
        JSONObject s = new JSONObject();
        for (String k : LOOK) s.putOpt(k, hp.get(k));
        for (String k : new String[] { SettingsActivity.ICON, Slash.SPEED, Slash.COLOR, Slash.ANGLE, Slash.SPARKS, Theme.GLASS, Theme.CORNERS, Fonts.FONT }) s.putOpt(k, hp.get(k));
        for (String k : TOGGLES) s.putOpt(k, hp.get(k));
        for (String k : Slash.CUTS) s.putOpt(k, hp.get(k));
        s.put(AppRepo.HIDDEN, new JSONArray(AppRepo.hidden(c)));
        s.put(Sheath.APPS, Sheath.apps(c));
        s.put(Custom.APPS, Custom.export(c));
        s.put(HudWidget.UNIT, c.getSharedPreferences("w", 0).getInt(HudWidget.UNIT, 0));
        return new JSONObject().put("katana", 1).put("home", addProviders(c, h.toJson())).put("folders", h.foldersJson()).put("settings", s).put("loadouts", loadouts).toString(1);
    }

    /** The active loadout's layout is the home screen itself; what its entry holds is old. */
    private static void strip(JSONObject l) { l.remove("home"); l.remove("folders"); l.remove("look"); }

    /** Adds each widget's provider, which tells on restore whether an id still means the same widget. */
    private static JSONObject addProviders(Context c, JSONObject home) throws JSONException {
        JSONArray ws = home.getJSONArray("widgets");
        for (int i = 0; i < ws.length(); i++) {
            AppWidgetProviderInfo p = AppWidgetManager.getInstance(c).getAppWidgetInfo(ws.getJSONArray(i).getInt(0));
            ws.getJSONArray(i).put(p == null ? "" : p.provider.flattenToString());
        }
        return home;
    }

    /** Drops the widgets of h, read from home, that are not placed anywhere now; returns how many. */
    private static int dropLost(Context c, HomeStore h, JSONObject home, Set<Integer> placed) throws JSONException {
        Map<Integer, String> providers = new HashMap<>();
        JSONArray ws = home.getJSONArray("widgets");
        for (int i = 0; i < ws.length(); i++) providers.put(ws.getJSONArray(i).getInt(0), ws.getJSONArray(i).getString(4));
        int all = h.widgets.size();
        h.widgets.removeIf(w -> {
            AppWidgetProviderInfo p = placed.contains(w[0]) ? AppWidgetManager.getInstance(c).getAppWidgetInfo(w[0]) : null;
            return p == null || !p.provider.flattenToString().equals(providers.get(w[0]));
        });
        return all - h.widgets.size();
    }

    /** Replaces layout, settings and loadouts (a backup from before loadouts leaves those alone); returns how many widgets have to be added again. Throws, changing nothing, if the text is not a valid backup. */
    static int restore(Context c, String text) throws JSONException, java.io.IOException {
        JSONObject o = new JSONObject(text), s = o.getJSONObject("settings");
        if (o.getInt("katana") != 1) throw new JSONException("unknown version");
        HomeStore h = new HomeStore(c);
        Set<Integer> placed = Loadouts.widgetIds(c, h.loadout);
        for (int[] w : h.widgets) placed.add(w[0]);
        List<JSONObject> old = Loadouts.list(c, h.loadout), loadouts = old;
        h.replace(o.getJSONObject("home"), o.getJSONArray("folders"));
        int lost = dropLost(c, h, o.getJSONObject("home"), placed);
        if (o.has("loadouts")) {
            loadouts = new ArrayList<>();
            for (int i = 0; i < o.getJSONArray("loadouts").length(); i++) {
                JSONObject l = o.getJSONArray("loadouts").getJSONObject(i);
                String name = l.getString("name");
                if (Loadouts.find(loadouts, l.getString("id")) != null) throw new JSONException("loadout twice");
                if (name.length() > HomeStore.MAX_NAME) l.put("name", name.substring(0, HomeStore.MAX_NAME));
                if (l.has(Loadouts.START) && (l.getInt(Loadouts.START) < 0 || l.getInt(Loadouts.START) >= 24 * 60)) throw new JSONException("bad start");
                if (h.loadout.equals(l.getString("id"))) strip(l);
                else {
                    HomeStore x = new HomeStore();
                    x.replace(l.getJSONObject("home"), l.getJSONArray("folders"));
                    lost += dropLost(c, x, l.getJSONObject("home"), placed);
                    l.put("home", x.toJson()).put("folders", x.foldersJson());
                    look(c.getSharedPreferences("home", 0).edit(), l.getJSONObject("look")); // only checks it, never applied
                }
                loadouts.add(l);
            }
        }

        SharedPreferences.Editor e = c.getSharedPreferences("home", 0).edit();
        e.remove(SettingsActivity.COLS).remove(SettingsActivity.ROWS); // a grid change not applied yet belongs to the old layout
        look(e, s);
        choice(e, s, Theme.GLASS, indexes(Theme.GLASSES)); choice(e, s, Theme.CORNERS, indexes(Theme.SHAPES));
        choice(e, s, Fonts.FONT, indexes(Fonts.NAMES)); // an imported font file is not in the backup; without it Fonts falls back to the default
        choice(e, s, SettingsActivity.ICON, SettingsActivity.SIZES); choice(e, s, Slash.SPEED, Slash.MS);
        choice(e, s, Slash.ANGLE, indexes(Slash.ANGLES)); choice(e, s, Slash.SPARKS, indexes(Slash.AMOUNTS));
        if (s.has(Slash.COLOR)) e.putInt(Slash.COLOR, s.getInt(Slash.COLOR) | 0xFF000000); else e.remove(Slash.COLOR);
        for (String k : TOGGLES) if (s.has(k)) e.putBoolean(k, s.getBoolean(k)); else e.remove(k);
        for (String k : Slash.CUTS) if (s.has(k)) e.putString(k, s.getString(k)); else e.remove(k); // one that leads nowhere only shows a message
        Set<String> hidden = new HashSet<>();
        for (int i = 0; i < s.getJSONArray(AppRepo.HIDDEN).length(); i++) hidden.add(s.getJSONArray(AppRepo.HIDDEN).getString(i));
        e.putStringSet(AppRepo.HIDDEN, hidden);
        if (s.has(Sheath.APPS)) e.putString(Sheath.APPS, Sheath.checked(s.getJSONObject(Sheath.APPS))); // a backup from before sheathing leaves it alone
        SharedPreferences.Editor w = c.getSharedPreferences("w", 0).edit();
        choice(w, s, HudWidget.UNIT, indexes(HudWidget.UNITS));
        if (s.has(Custom.APPS)) e.putString(Custom.APPS, Custom.checked(c, s.getJSONObject(Custom.APPS))); // last, it saves files; an older backup leaves the looks alone

        // everything is checked by now
        if (!Loadouts.save(c, loadouts)) throw new JSONException("could not save");
        if (!h.saveReplaced()) { Loadouts.save(c, old); throw new JSONException("could not save"); }
        w.apply();
        if (e.commit()) Custom.sweep(c); // old images go only once nothing on disk names them
        Loadouts.stamp(c, loadouts);
        return lost;
    }

    /** Sets the LOOK settings from s. */
    static void look(SharedPreferences.Editor e, JSONObject s) throws JSONException {
        choice(e, s, "rim", indexes(IconRenderer.STYLES));
        for (String k : new String[] { Theme.ACCENT, Theme.GLOW }) if (s.has(k)) e.putInt(k, s.getInt(k)); else e.remove(k); // any color is fine, Theme keeps it readable
        for (String k : new String[] { Theme.WALLPAPER, Theme.ACCENT + Theme.WALLPAPER, Theme.GLOW + Theme.WALLPAPER }) if (s.has(k)) e.putBoolean(k, s.getBoolean(k)); else e.remove(k);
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
