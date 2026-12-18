// Notification listener behind the icon dots: keeps only the package names that have a clearable notification with badges allowed.
package com.local.katana;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
public class Dots extends NotificationListenerService {
    static Set<String> packages = Collections.emptySet(); // main thread only, like the callbacks below
    static Runnable onChange; // set by the launcher while it exists
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean posted;

    @Override public void onListenerConnected() { later(); }
    @Override public void onListenerDisconnected() { set(Collections.emptySet()); } // access turned off
    @Override public void onNotificationPosted(StatusBarNotification n) { later(); }
    @Override public void onNotificationRemoved(StatusBarNotification n) { later(); }
    @Override public void onNotificationRankingUpdate(RankingMap m) { later(); }

    /** Progress notifications repost many times a second, so changes are read in batches. */
    private void later() {
        if (posted) return;
        posted = true;
        main.postDelayed(() -> { posted = false; read(); }, 300);
    }
    private void read() {
        Set<String> s = new HashSet<>();
        try {
            RankingMap rm = getCurrentRanking(); Ranking r = new Ranking();
            for (StatusBarNotification n : getActiveNotifications())
                if (n.isClearable() && n.getUser().equals(Process.myUserHandle()) && rm.getRanking(n.getKey(), r) && r.canShowBadge()) s.add(n.getPackageName());
        } catch (RuntimeException e) { return; } // disconnected meanwhile; onListenerDisconnected clears the dots
        set(s);
    }
    private static void set(Set<String> s) {
        if (s.equals(packages)) return;
        packages = s;
        if (onChange != null) onChange.run();
    }
}
