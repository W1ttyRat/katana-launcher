// Loads launchable activities via LauncherApps sorted by label, reports package changes, and launches apps in a fresh task.
package com.local.katana;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.UserHandle;
import android.view.View;
import java.text.Collator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
class AppRepo {
    static class App {
        final LauncherActivityInfo info; final String label, key;
        App(LauncherActivityInfo i) { info = i; label = i.getLabel().toString(); key = i.getComponentName().flattenToString(); }
    }
    final List<App> apps = new ArrayList<>();
    final Map<String, App> byKey = new HashMap<>();
    private final LauncherApps la;
    private final LauncherApps.Callback cb;
    AppRepo(Context c, Runnable onChange) {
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
    private void load() {
        apps.clear(); byKey.clear();
        for (LauncherActivityInfo i : la.getActivityList(null, Process.myUserHandle())) {
            App a = new App(i); apps.add(a); byKey.put(a.key, a);
        }
        Collator col = Collator.getInstance();
        apps.sort((x, y) -> col.compare(x.label, y.label));
    }
    void launch(App a, View from) {
        int[] xy = new int[2]; from.getLocationOnScreen(xy);
        la.startMainActivity(ComponentName.unflattenFromString(a.key), a.info.getUser(),
                new android.graphics.Rect(xy[0], xy[1], xy[0] + from.getWidth(), xy[1] + from.getHeight()), null);
    }
    void close() { la.unregisterCallback(cb); }
}
