// Launcher settings: location and unit for the temperature, default home app, battery exemption, notification dots, hidden apps, layout backup, icon border and size, home grid size, scanlines, and blade slash toggles and speed. Opened from the home long-press menu.
package com.local.katana;
import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.app.role.RoleManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.TreeMap;
public class SettingsActivity extends Activity {
    private LinearLayout list;

    static final String ICON = "icon", COLS = "cols", ROWS = "rows"; // icon size in dp; requested grid, applied and cleared by the launcher
    static final int[] SIZES = { 48, 56, 64, 72 };
    private static final String[] SIZE_NAMES = { "Small", "Medium", "Large", "Extra large" };
    private static final int REQ_EXPORT = 1, REQ_IMPORT = 2, MAX_BACKUP = 1 << 20; // bytes; a real one is a few KB
    private static final String[] COUNTS = { "3", "4", "5", "6", "7", "8" }; // grid columns or rows

    private static final int BG =0xFF0D0E14, CARD = 0xFF181922, TEXT = 0xFFECEBF5, SUB = 0xFFA7A5C4, VIOLET = 0xFF8F86FF, PINK = 0xFFFF2D8A;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setNavigationBarColor(BG);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        sv.addView(list);
        // target SDK 35 draws edge to edge, so keep content clear of the status and navigation bars
        sv.setOnApplyWindowInsetsListener((v, in) -> {
            android.graphics.Insets s = in.getInsets(WindowInsets.Type.systemBars());
            list.setPadding(dp(16) + s.left, s.top + dp(48), dp(16) + s.right, s.bottom + dp(32));
            return in;
        });
        setContentView(sv);
        if (granted(Manifest.permission.ACCESS_COARSE_LOCATION)) onCoarse();
    }

    @Override protected void onResume() { super.onResume(); render(); } // statuses change in system screens

    private void render() {
        list.removeAllViews();
        TextView h = text("Settings", 34, TEXT);
        h.setPadding(dp(8), 0, 0, dp(32));
        list.addView(h);

        boolean coarse = granted(Manifest.permission.ACCESS_COARSE_LOCATION), bg = granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION);
        RoleManager rm = getSystemService(RoleManager.class);
        boolean home = rm.isRoleHeld(RoleManager.ROLE_HOME);
        boolean exempt = getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
        ComponentName dots = new ComponentName(this, Dots.class);
        boolean dotsOn = getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(dots);
        section("System",
                row(R.drawable.ic_location, "Location", !coarse ? "Off, the temperature can't update" : bg ? "Allowed all the time" : "Only while using, allow all the time", coarse && bg, chevron(), this::location),
                row(R.drawable.ic_home, "Default home app", home ? "Katana" : "Katana is not the home app", home, chevron(), () -> {
                    if (!home && rm.isRoleAvailable(RoleManager.ROLE_HOME)) startActivity(rm.createRequestRoleIntent(RoleManager.ROLE_HOME));
                    else startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
                }),
                row(R.drawable.ic_battery, "Battery optimization", exempt ? "Unrestricted" : "Optimized, updates may be delayed", exempt, chevron(), () -> {
                    if (exempt) startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
                    else startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
                }),
                row(R.drawable.ic_settings, "Notification dots", dotsOn ? "On" : "Off, allow notification access to show them", true, chevron(), () ->
                        startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, dots.flattenToString()))));

        SharedPreferences hp = getSharedPreferences("home", 0), wp = getSharedPreferences("w", 0);
        int unit = wp.getInt(HudWidget.UNIT, 0);
        int rim = hp.getInt("rim", 0);
        View swatch = new View(this);
        int c = IconRenderer.SWATCH[rim];
        GradientDrawable sw = new GradientDrawable(GradientDrawable.Orientation.TL_BR, c == IconRenderer.APP ? new int[] { PINK, 0xFFFFC23D, 0xFF3DDC97, VIOLET, PINK } : new int[] { c, c }); // multicolor: varies per app
        if (c == IconRenderer.APP) sw.setGradientType(GradientDrawable.SWEEP_GRADIENT);
        sw.setShape(GradientDrawable.OVAL); sw.setStroke(dp(1), 0x33FFFFFF);
        swatch.setBackground(sw);
        swatch.setLayoutParams(new LinearLayout.LayoutParams(dp(22), dp(22)));
        section("Appearance",
                row(R.drawable.ic_palette, "Icon border", IconRenderer.STYLES[rim], true, swatch, () -> Hud.show(Hud.dialog(this)
                        .setTitle("Icon border")
                        .setSingleChoiceItems(IconRenderer.STYLES, rim, (d, w) -> { hp.edit().putInt("rim", w).apply(); d.dismiss(); render(); }) // launcher applies it on resume
                        )),
                row(R.drawable.ic_palette, "Icon size", sizeName(hp.getInt(ICON, 56)), true, chevron(), () -> {
                    int at = 1;
                    for (int i = 0; i < SIZES.length; i++) if (SIZES[i] == hp.getInt(ICON, 56)) at = i;
                    Hud.show(Hud.dialog(this).setTitle("Icon size")
                            .setSingleChoiceItems(SIZE_NAMES, at, (d, w) -> { hp.edit().putInt(ICON, SIZES[w]).apply(); d.dismiss(); render(); }));
                }),
                gridRow(hp, true), gridRow(hp, false),
                row(R.drawable.ic_palette, "Temperature unit", HudWidget.UNITS[unit], true, chevron(), () -> Hud.show(Hud.dialog(this)
                        .setTitle("Temperature unit")
                        .setSingleChoiceItems(HudWidget.UNITS, unit, (d, w) -> {
                            wp.edit().putInt(HudWidget.UNIT, w).apply();
                            ClockWidget.update(this); HudWidget.update(this, HudWidget.WEATHER);
                            d.dismiss(); render();
                        }))),
                toggle(hp, Hud.SCANLINES, hp.getBoolean(Hud.SCANLINES, false), "Scanlines", "Faint lines over the home screen"));

        Map<String, String> hidden = hiddenApps();
        section("App list",
                row(R.drawable.ic_settings, "Hidden apps", hidden.isEmpty() ? "None" : String.join(", ", hidden.values()), true, chevron(), () -> {
                    if (hidden.isEmpty()) { toast("Long-press an app in the app list to hide it"); return; }
                    String[] keys = hidden.keySet().toArray(new String[0]);
                    Hud.show(Hud.dialog(this).setTitle("Tap an app to show it again")
                            .setItems(hidden.values().toArray(new String[0]), (d, w) -> { AppRepo.hide(this, keys[w], false); render(); }));
                }));
        section("Backup",
                row(R.drawable.ic_home, "Export layout", "Home screen, folders and settings to a file", true, chevron(), () ->
                        pickFile(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").putExtra(Intent.EXTRA_TITLE, "katana-backup.json"), REQ_EXPORT)),
                row(R.drawable.ic_home, "Import layout", "Replace them with an exported file", true, chevron(), () -> Hud.show(Hud.dialog(this)
                        .setTitle("Import layout")
                        .setMessage("This replaces the current home screen, folders and settings. Widgets that are not on the home screen now have to be added again.")
                        .setNegativeButton("Cancel", null)
                        // any type: some file apps don't label .json files as JSON, and the content is checked anyway
                        .setPositiveButton("Choose file", (d, w) -> pickFile(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"), REQ_IMPORT)))));

        int speed = 0;
        for (int i = 0; i < Slash.MS.length; i++) if (Slash.MS[i] == Slash.ms(this)) speed = i;
        int sel = speed;
        section("Blade slash",
                toggle(hp, Slash.LIST, Slash.enabled(hp, Slash.LIST), "Opening the app list", "Cut wipes the list in"),
                toggle(hp, Slash.LAUNCH, Slash.enabled(hp, Slash.LAUNCH), "Launching an app", "Adds about 150 ms before the app opens"),
                toggle(hp, Slash.HOME, Slash.enabled(hp, Slash.HOME), "Returning home", "Home wipes in after unlock or leaving an app"),
                toggle(hp, Slash.MENU, Slash.enabled(hp, Slash.MENU), "Dialogs and menus", "Long-press and widget menus"),
                row(R.drawable.ic_palette, "Speed", Slash.SPEEDS[sel], true, chevron(), () -> Hud.show(Hud.dialog(this)
                        .setTitle("Slash speed")
                        .setSingleChoiceItems(Slash.SPEEDS, sel, (d, w) -> { hp.edit().putInt(Slash.SPEED, Slash.MS[w]).apply(); d.dismiss(); render(); })
                        )));
        if (getSystemService(PowerManager.class).isPowerSaveMode()) {
            TextView off = text("Slashes are paused while power saving is on.", 13, PINK);
            off.setPadding(dp(8), 0, dp(8), dp(16));
            list.addView(off);
        }

        TextView note = text("To use Katana icons in Nova, open Nova Settings > Look & feel > Icon style > Icon theme and pick Katana Theme.", 13, SUB);
        note.setPadding(dp(8), dp(24), dp(8), 0); note.setAlpha(0.7f);
        list.addView(note);
    }

    /** Hidden apps that are installed, key to label. */
    private Map<String, String> hiddenApps() {
        Map<String, String> m = new TreeMap<>();
        for (String k : AppRepo.hidden(this)) {
            ComponentName cn = ComponentName.unflattenFromString(k);
            try { if (cn != null) m.put(k, getPackageManager().getActivityInfo(cn, 0).loadLabel(getPackageManager()).toString()); }
            catch (PackageManager.NameNotFoundException e) {} // uninstalled: stays hidden if it comes back
        }
        return m;
    }

    private void pickFile(Intent i, int req) {
        try { startActivityForResult(i.addCategory(Intent.CATEGORY_OPENABLE), req); }
        catch (ActivityNotFoundException e) { toast("No file app found"); }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        if (req == REQ_EXPORT) {
            try (OutputStream o = getContentResolver().openOutputStream(data.getData(), "wt")) {
                o.write(Backup.write(this).getBytes(StandardCharsets.UTF_8));
                toast("Layout exported");
            } catch (Exception e) { toast("Export failed"); }
        } else if (req == REQ_IMPORT) {
            try (InputStream in = getContentResolver().openInputStream(data.getData())) {
                byte[] b = new byte[MAX_BACKUP + 1];
                int n = 0;
                for (int r; n < b.length && (r = in.read(b, n, b.length - n)) > 0; ) n += r; // readNBytes needs Android 13
                if (n > MAX_BACKUP) throw new IOException("too big");
                int lost = Backup.restore(this, new String(b, 0, n, StandardCharsets.UTF_8));
                ClockWidget.update(this); HudWidget.update(this, HudWidget.WEATHER); // the temperature unit may have changed
                toast(lost == 0 ? "Layout imported" : "Layout imported, widgets to add again: " + lost);
            } catch (Exception | StackOverflowError e) { toast("Import failed, nothing was changed"); } // unreadable, nested too deeply, or not a Katana backup
        }
    }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    /** Header plus rows in one group: outer corners round, inner corners tight, small gaps between rows. */
    private void section(String header, View... rows) {
        TextView h = text(header, 14, VIOLET);
        h.setPadding(dp(8), dp(8), 0, dp(10));
        list.addView(h);
        float big = dp(24), small = dp(6);
        for (int i = 0; i < rows.length; i++) {
            float top = i == 0 ? big : small, bot = i == rows.length - 1 ? big : small;
            GradientDrawable g = new GradientDrawable();
            g.setColor(CARD); g.setCornerRadii(new float[] { top, top, top, top, bot, bot, bot, bot });
            rows[i].setBackground(new RippleDrawable(ColorStateList.valueOf(0x298F86FF), g, null));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = i == rows.length - 1 ? dp(24) : dp(2);
            list.addView(rows[i], lp);
        }
    }

    /** Icon in a tinted circle, title and summary, trailing view. A summary that needs action shows in pink. */
    private View row(int icon, String title, String summary, boolean ok, View trailing, Runnable tap) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(16), dp(16), dp(20), dp(16));
        r.setMinimumHeight(dp(72));
        ImageView iv = new ImageView(this);
        iv.setImageResource(icon); iv.setColorFilter(VIOLET); iv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        iv.setPadding(dp(8), dp(8), dp(8), dp(8));
        GradientDrawable c = new GradientDrawable(); c.setShape(GradientDrawable.OVAL); c.setColor(0x268F86FF);
        iv.setBackground(c);
        r.addView(iv, new LinearLayout.LayoutParams(dp(40), dp(40)));
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dp(16), 0, dp(12), 0);
        t.addView(text(title, 17, TEXT));
        TextView s = text(summary, 14, ok ? SUB : PINK);
        s.setPadding(0, dp(2), 0, 0);
        t.addView(s);
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        r.addView(trailing);
        r.setOnClickListener(v -> tap.run());
        return r;
    }

    private static String sizeName(int dp) {
        for (int i = 0; i < SIZES.length; i++) if (SIZES[i] == dp) return SIZE_NAMES[i];
        return dp + " dp";
    }

    /** Home grid columns or rows. Checks the saved layout fits, then asks the launcher to move it, so its own copy of home stays the only writer. */
    private View gridRow(SharedPreferences hp, boolean cols) {
        HomeStore h = new HomeStore(this);
        int nc = hp.getInt(COLS, h.cols), nr = hp.getInt(ROWS, h.rows), now = cols ? nc : nr;
        String title = cols ? "Grid columns" : "Grid rows";
        return row(R.drawable.ic_palette, title, String.valueOf(now), true, chevron(), () -> Hud.show(Hud.dialog(this).setTitle(title)
                .setSingleChoiceItems(COUNTS, now - 3, (d, w) -> {
                    d.dismiss();
                    int n = w + 3;
                    if (n == now) return;
                    int c = cols ? n : nc, r = cols ? nr : n;
                    if (!h.resize(c, r, AppRepo.installed(this))) { Hud.show(Hud.dialog(this).setMessage("Not enough room on the home screen for that grid.")); return; } // dry run, never saved
                    hp.edit().putInt(COLS, c).putInt(ROWS, r).apply();
                    render();
                })));
    }

    /** Row with a switch for a boolean pref that is now on or off. */
    private View toggle(SharedPreferences hp, String key, boolean on, String title, String summary) {
        android.widget.Switch s = new android.widget.Switch(this);
        s.setChecked(on); s.setClickable(false); s.setFocusable(false); // the whole row toggles
        View r = row(R.drawable.ic_palette, title, summary, true, s, () -> { hp.edit().putBoolean(key, !on).apply(); render(); });
        r.setContentDescription(title + ", " + (on ? "on" : "off"));
        return r;
    }

    private ImageView chevron() {
        ImageView v = new ImageView(this);
        v.setImageResource(R.drawable.ic_chevron); v.setColorFilter(0x80A7A5C4);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(24), dp(24)));
        return v;
    }

    private TextView text(String s, float sp, int color) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        return t;
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private void location() {
        if (!granted(Manifest.permission.ACCESS_COARSE_LOCATION)) requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
        // background location is a separate second request that opens the system page
        else if (!granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION)) requestPermissions(new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION}, 2);
        else startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
    }

    @Override public void onRequestPermissionsResult(int r, String[] p, int[] g) {
        if (r == 1 && g.length > 0 && g[0] == PackageManager.PERMISSION_GRANTED) onCoarse();
        // denied without a prompt ("don't ask again" or second denial): only the app details page can grant it now
        else if (g.length > 0 && g[0] != PackageManager.PERMISSION_GRANTED && !shouldShowRequestPermissionRationale(p[0])) startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
        render();
    }
    private boolean granted(String p) { return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED; }
    private void onCoarse() {
        WeatherJob.schedule(this); // job picks up a location later even if there is no fix yet
        locate();
        // Ask for background location once on its own, so a "while using" choice is respected; the row can ask again.
        SharedPreferences sp = getSharedPreferences("w", 0);
        if (!granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION) && !sp.getBoolean("askedBg", false)) {
            sp.edit().putBoolean("askedBg", true).apply();
            requestPermissions(new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION}, 2);
        }
    }
    private void locate() {
        Location best = WeatherJob.lastKnown(this);
        if (best != null) save(best);
        else getSystemService(LocationManager.class).getCurrentLocation(LocationManager.NETWORK_PROVIDER, null, getMainExecutor(), l -> { if (l != null) save(l); });
    }
    private void save(Location l) {
        WeatherJob.saveCoords(this, l);
        WeatherJob.schedule(this);
    }
}
