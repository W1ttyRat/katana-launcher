// Loads launchable activities via LauncherApps sorted by label, with custom names applied, reports package changes, launches apps, their shortcuts and app info, and remembers recent and hidden apps.
package com.local.katana;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.UserHandle;
import android.view.View;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONObject;
class AppRepo {
    static class App {
        final LauncherActivityInfo info; final String label, key;
        final JSONObject custom; // fields from Custom, empty if none
        App(LauncherActivityInfo i, JSONObject all) {
            info = i; key = i.getComponentName().flattenToString();
            JSONObject o = all.optJSONObject(key);
            custom = o == null ? new JSONObject() : o;
            label = custom.optString(Custom.NAME, i.getLabel().toString());
        }
    }
    static final String HIDDEN = "hidden", RECENT = "recent"; // prefs in "home": keys left out of the app list; last launched keys, newest first, one per line
    private static final int RECENTS = 24; // more than the row shows, so hidden or removed apps leave no gaps
    final List<App> apps = new ArrayList<>();
    final Map<String, App> byKey = new HashMap<>();
    private final Context c;
    private final SharedPreferences prefs;
    private final LauncherApps la;
    private final LauncherApps.Callback cb;
    AppRepo(Context c, Runnable onChange) {
        this.c = c; prefs = c.getSharedPreferences("home", 0);
        la = c.getSystemService(LauncherApps.class);
        load();
        // shortcut: main profile only, work profile apps are not listed
        cb = new LauncherApps.Callback() {
            void changed() { load(); onChange.run(); }
            @Override public void onPackageRemoved(String p, UserHandle u) { changed(); }
            @Override public void onPackageAdded(String p, UserHandle u) { changed(); }
            @Override public void onPackageChanged(String p, UserHandle u) { changed(); }
            @Override public void onPackagesAvailable(String[] p, UserHandle u, boolean r) { changed(); }
            @Override public void onPackagesUnavailable(String[] p, UserHandle u, boolean r) { changed(); }
        };
        la.registerCallback(cb, new Handler(Looper.getMainLooper()));
    }
    /** Reads the apps and their custom looks again. */
    void load() {
        apps.clear(); byKey.clear();
        JSONObject custom = Custom.apps(c);
        for (LauncherActivityInfo i : la.getActivityList(null, Process.myUserHandle())) {
            App a = new App(i, custom); apps.add(a); byKey.put(a.key, a);
        }
        Collator col = Collator.getInstance();
        apps.sort((x, y) -> col.compare(x.label, y.label));
    }
    /** Keys of all launchable apps, for callers without an AppRepo. */
    static Set<String> installed(Context c) {
        Set<String> s = new HashSet<>();
        for (LauncherActivityInfo i : c.getSystemService(LauncherApps.class).getActivityList(null, Process.myUserHandle())) s.add(i.getComponentName().flattenToString());
        return s;
    }
    void launch(App a, View from) {
        try { la.startMainActivity(a.info.getComponentName(), a.info.getUser(), bounds(from), null); }
        catch (RuntimeException e) { // uninstalled or disabled a moment ago
            android.widget.Toast.makeText(from.getContext(), "App unavailable", android.widget.Toast.LENGTH_SHORT).show(); return;
        }
        List<String> l = recent();
        l.remove(a.key); l.add(0, a.key);
        prefs.edit().putString(RECENT, String.join("\n", l.subList(0, Math.min(RECENTS, l.size())))).apply();
    }
    /** Keys of apps launched from Katana, newest first. */
    List<String> recent() { return new ArrayList<>(Arrays.asList(prefs.getString(RECENT, "").split("\n"))); }

    static Set<String> hidden(Context c) { return c.getSharedPreferences("home", 0).getStringSet(HIDDEN, Collections.emptySet()); }
    static void hide(Context c, String key, boolean hide) {
        Set<String> s = new HashSet<>(hidden(c)); // the set from prefs must not be changed
        if (hide) s.add(key); else s.remove(key);
        c.getSharedPreferences("home", 0).edit().putStringSet(HIDDEN, s).apply();
    }
    void appInfo(App a, View from) { la.startAppDetailsActivity(a.info.getComponentName(), a.info.getUser(), bounds(from), null); }

    /** Enabled manifest and dynamic shortcuts, manifest ones first; empty unless Katana is the default home app. */
    List<ShortcutInfo> shortcuts(App a) {
        if (!la.hasShortcutHostPermission()) return Collections.emptyList();
        ComponentName cn = a.info.getComponentName();
        LauncherApps.ShortcutQuery q = new LauncherApps.ShortcutQuery().setPackage(cn.getPackageName()).setActivity(cn)
                .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST | LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC);
        try {
            List<ShortcutInfo> l = new ArrayList<>(la.getShortcuts(q, a.info.getUser()));
            l.removeIf(s -> !s.isEnabled());
            l.sort(Comparator.<ShortcutInfo, Boolean>comparing(s -> !s.isDeclaredInManifest()).thenComparingInt(ShortcutInfo::getRank));
            return l;
        } catch (RuntimeException e) { return Collections.emptyList(); } // user locked or host permission lost meanwhile
    }
    Drawable shortcutIcon(ShortcutInfo s, int dpi) {
        try { return la.getShortcutIconDrawable(s, dpi); } catch (RuntimeException e) { return null; }
    }
    void startShortcut(ShortcutInfo s, View from) {
        try { la.startShortcut(s, bounds(from), null); }
        catch (RuntimeException e) { android.widget.Toast.makeText(from.getContext(), "Shortcut unavailable", android.widget.Toast.LENGTH_SHORT).show(); }
    }
    /** Starts a shortcut saved as "package/id". */
    void startShortcut(String saved, View from) {
        int at = saved.indexOf('/'); // an id may hold more slashes
        try { la.startShortcut(saved.substring(0, at), saved.substring(at + 1), bounds(from), null, Process.myUserHandle()); }
        catch (RuntimeException e) { android.widget.Toast.makeText(from.getContext(), "Shortcut unavailable", android.widget.Toast.LENGTH_SHORT).show(); } // app or shortcut gone, or not the home app
    }
    /** Label of a shortcut saved as "package/id", or null if it is gone or Katana is not the home app. */
    String shortcutLabel(String saved) {
        int at = saved.indexOf('/');
        try {
            List<ShortcutInfo> l = la.getShortcuts(new LauncherApps.ShortcutQuery().setPackage(saved.substring(0, at)).setShortcutIds(Collections.singletonList(saved.substring(at + 1)))
                    .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST | LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC), Process.myUserHandle());
            return l == null || l.isEmpty() || !l.get(0).isEnabled() ? null : l.get(0).getShortLabel().toString();
        } catch (RuntimeException e) { return null; }
    }
    private static Rect bounds(View v) {
        int[] xy = new int[2]; v.getLocationOnScreen(xy);
        return new Rect(xy[0], xy[1], xy[0] + v.getWidth(), xy[1] + v.getHeight());
    }
    void close() { la.unregisterCallback(cb); }
}
