// Launcher settings: location and unit for the temperature, default home app, battery exemption, notification dots, hidden apps, loadouts, layout backup, theme colors, glass and corners, icon border and size, home grid size, scanlines, reactive glow toggles, blade slash toggles and speed, and what a cut across the home screen does. Opened from the home long-press menu.
package com.local.katana;
import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.app.TimePickerDialog;
import android.app.role.RoleManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ShortcutInfo;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import org.json.JSONObject;
public class SettingsActivity extends Activity {
    private LinearLayout list;
    private AppRepo repo;

    static final String ICON = "icon", COLS = "cols", ROWS = "rows"; // icon size in dp; requested grid, applied and cleared by the launcher
    static final int[] SIZES = { 48, 56, 64, 72 };
    private static final String[] SIZE_NAMES = { "Small", "Medium", "Large", "Extra large" };
    private static final int REQ_EXPORT = 1, REQ_IMPORT = 2, MAX_BACKUP = 1 << 20; // bytes; a real one is a few KB
    private static final String[] COUNTS = { "3", "4", "5", "6", "7", "8" }; // grid columns or rows

    private static final int BG =0xFF0D0E14, CARD = 0xFF181922, TEXT = 0xFFECEBF5, SUB = 0xFFA7A5C4;
    private static final String[] COLOR_NAMES = { "Violet", "Pink", "Cyan", "Blue", "Green", "Amber", "Red", "White" };
    private static final int[] COLORS = { Theme.VIOLET, Theme.PINK, 0xFF00E5FF, 0xFF5AA2FF, 0xFF3DDC97, 0xFFFFC400, 0xFFFF6B6B, 0xFFFFFFFF };
    private Theme theme; // as of the last render

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setNavigationBarColor(BG);
        repo = new AppRepo(this, this::render);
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

    @Override protected void onDestroy() { repo.close(); super.onDestroy(); }
    @Override protected void onResume() { super.onResume(); render(); } // statuses change in system screens

    private void render() {
        theme = Theme.load(this);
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
        boolean wall = hp.getBoolean(Theme.WALLPAPER, false);
        section("Appearance",
                colorRow(hp, Theme.ACCENT, "Accent color", Theme.VIOLET, theme.accent, wall),
                colorRow(hp, Theme.GLOW, "Glow color", Theme.PINK, theme.glow, wall),
                toggle(hp, Theme.WALLPAPER, wall, "Colors from wallpaper", "Take accent and glow from the wallpaper"),
                choiceRow(hp, Theme.GLASS, "Glass opacity", Theme.GLASSES),
                choiceRow(hp, Theme.CORNERS, "Corner shape", Theme.SHAPES),
                row(R.drawable.ic_palette, "Reset theme", "Default colors, glass and corners", true, chevron(), () -> Hud.show(Hud.dialog(this)
                        .setMessage("Go back to the default colors, glass and corners?")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Reset", (d, w) -> {
                            hp.edit().remove(Theme.ACCENT).remove(Theme.GLOW).remove(Theme.WALLPAPER).remove(Theme.GLASS).remove(Theme.CORNERS).apply();
                            render();
                        }))),
                row(R.drawable.ic_palette, "Icon border", IconRenderer.STYLES[rim], true, swatch(IconRenderer.swatch(rim, theme)), () -> Hud.show(Hud.dialog(this)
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
        HomeStore store = new HomeStore(this);
        List<View> loadouts = new ArrayList<>();
        for (JSONObject l : Loadouts.list(this, store.loadout)) loadouts.add(loadoutRow(store.loadout, l));
        loadouts.add(row(R.drawable.ic_home, "New loadout", "Copy the current home screen, colors and icon border", true, chevron(), () ->
                askName("New loadout", "", n -> done(Loadouts.create(this, n)))));
        section("Loadouts", loadouts.toArray(new View[0]));
        section("Backup",
                row(R.drawable.ic_home, "Export layout", "Home screen, folders, settings and loadouts to a file", true, chevron(), () ->
                        pickFile(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").putExtra(Intent.EXTRA_TITLE, "katana-backup.json"), REQ_EXPORT)),
                row(R.drawable.ic_home, "Import layout", "Replace them with an exported file", true, chevron(), () -> Hud.show(Hud.dialog(this)
                        .setTitle("Import layout")
                        .setMessage("This replaces the current home screen, folders, settings and loadouts. Widgets that are not placed now have to be added again.")
                        .setNegativeButton("Cancel", null)
                        // any type: some file apps don't label .json files as JSON, and the content is checked anyway
                        .setPositiveButton("Choose file", (d, w) -> pickFile(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"), REQ_IMPORT)))));

        section("Reactive glow",
                toggle(hp, Reactive.LOW, hp.getBoolean(Reactive.LOW, false), "Low battery", "Red edges until you charge"),
                toggle(hp, Reactive.CHARGE, hp.getBoolean(Reactive.CHARGE, false), "Charging", "Edges pulse in the glow color, still in power saving"),
                toggle(hp, Reactive.WEATHER, hp.getBoolean(Reactive.WEATHER, false), "Weather", "Rain, snow, fog and storms; needs the location"),
                toggle(hp, Reactive.TIME, hp.getBoolean(Reactive.TIME, false), "Time of day", "Morning, evening and night"));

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
            TextView off = text("Slashes are paused while power saving is on.", 13, theme.glow);
            off.setPadding(dp(8), 0, dp(8), dp(16));
            list.addView(off);
        }

        View[] cuts = new View[Slash.CUTS.length];
        for (int i = 0; i < cuts.length; i++) cuts[i] = cutRow(hp, store, i);
        section("Cut gestures", cuts);
        TextView hint = text("Draw a quick diagonal cut across the home screen to run its action.", 13, SUB);
        hint.setPadding(dp(8), 0, dp(8), 0);
        list.addView(hint);

        TextView note = text("To use Katana icons in Nova, open Nova Settings > Look & feel > Icon style > Icon theme and pick Katana Theme.", 13, SUB);
        note.setPadding(dp(8), dp(24), dp(8), 0); note.setAlpha(0.7f);
        list.addView(note);
    }

    /** A loadout; tapping it switches, renames, deletes, or sets when the launcher switches to it by itself. */
    private View loadoutRow(String active, JSONObject l) {
        String id = l.optString("id"), name = l.optString("name");
        boolean on = id.equals(active), timed = l.has(Loadouts.START), plug = l.optBoolean(Loadouts.PLUG), unplug = l.optBoolean(Loadouts.UNPLUG);
        String time = String.format(Locale.ROOT, "%02d:%02d", l.optInt(Loadouts.START) / 60, l.optInt(Loadouts.START) % 60);
        List<String> info = new ArrayList<>();
        if (on) info.add("In use");
        if (timed) info.add("Daily at " + time);
        if (plug) info.add("When charging starts");
        if (unplug) info.add("When charging stops");
        return row(R.drawable.ic_home, name, info.isEmpty() ? "Switch by hand or with a cut gesture" : String.join(", ", info), true, chevron(), () -> {
            List<String> items = new ArrayList<>(Arrays.asList("Rename", timed ? "Stop switching at " + time : "Switch daily at a time",
                    plug ? "Stop switching when charging starts" : "Switch when charging starts", unplug ? "Stop switching when charging stops" : "Switch when charging stops"));
            if (!on) { items.add("Switch now"); items.add("Delete"); }
            Hud.show(Hud.dialog(this).setTitle(name).setItems(items.toArray(new String[0]), (d, w) -> {
                if (w == 0) askName("Rename loadout", name, n -> done(Loadouts.set(this, active, id, "name", n)));
                else if (w == 1 && !timed) new TimePickerDialog(this, (p, h, m) -> done(Loadouts.set(this, active, id, Loadouts.START, h * 60 + m)), 8, 0, android.text.format.DateFormat.is24HourFormat(this)).show();
                else if (w == 1) done(Loadouts.set(this, active, id, Loadouts.START, null));
                else if (w == 2) done(Loadouts.set(this, active, id, Loadouts.PLUG, plug ? null : true));
                else if (w == 3) done(Loadouts.set(this, active, id, Loadouts.UNPLUG, unplug ? null : true));
                else if (w == 4) done(Loadouts.switchTo(this, id));
                else Hud.show(Hud.dialog(this).setMessage("Delete " + name + " with its home screen and folders?")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Delete", (d2, w2) -> done(Loadouts.delete(this, active, id))));
            }));
        });
    }
    private void done(boolean ok) { if (!ok) toast("Could not save, nothing was changed"); render(); }
    private void askName(String title, String old, Consumer<String> then) {
        EditText t = ask(title, null, old, "Name", s -> { if (s.isEmpty()) toast("Enter a name"); else then.accept(s); });
        t.setFilters(new android.text.InputFilter[] { new android.text.InputFilter.LengthFilter(HomeStore.MAX_NAME) });
    }

    /** What a cut in direction i does: nothing, or an app, one of its shortcuts, a folder, or a loadout. */
    private View cutRow(SharedPreferences hp, HomeStore store, int i) {
        String key = Slash.CUTS[i], now = hp.getString(key, null), label = now == null ? "Not set" : cutLabel(store, now);
        return row(R.drawable.ic_palette, Slash.CUT_NAMES[i], label == null ? "Unavailable, tap to set again" : label, label != null, chevron(), () -> {
            List<String> names = new ArrayList<>(), keys = new ArrayList<>();
            names.add("Nothing"); keys.add(null);
            for (Map.Entry<String, HomeStore.Folder> f : store.folders.entrySet()) { names.add("Folder: " + f.getValue().name); keys.add(f.getKey()); }
            List<JSONObject> loadouts = Loadouts.list(this, store.loadout);
            if (loadouts.size() > 1) for (JSONObject l : loadouts) { names.add("Loadout: " + l.optString("name")); keys.add(Loadouts.CUT + l.optString("id")); }
            int first = keys.size();
            for (AppRepo.App a : repo.apps) { names.add(a.label); keys.add(a.key); }
            Hud.show(Hud.dialog(this).setTitle("Cut " + Slash.CUT_NAMES[i].toLowerCase(Locale.ROOT)).setItems(names.toArray(new String[0]), (d, w) -> {
                AppRepo.App a = w < first ? null : repo.byKey.get(keys.get(w)); // null too if uninstalled meanwhile
                List<ShortcutInfo> sc = a == null ? Collections.emptyList() : repo.shortcuts(a);
                if (sc.isEmpty()) { setCut(hp, key, keys.get(w)); return; }
                String[] items = new String[sc.size() + 1];
                items[0] = "Open " + a.label;
                for (int k = 0; k < sc.size(); k++) items[k + 1] = sc.get(k).getShortLabel().toString();
                Hud.show(Hud.dialog(this).setTitle(a.label).setItems(items, (d2, k) ->
                        setCut(hp, key, k == 0 ? a.key : Slash.SHORTCUT + sc.get(k - 1).getPackage() + "/" + sc.get(k - 1).getId())));
            }));
        });
    }
    private void setCut(SharedPreferences hp, String key, String action) { hp.edit().putString(key, action).apply(); render(); } // null clears it
    /** Name of a cut's app, shortcut, folder or loadout, or null if it is gone. */
    private String cutLabel(HomeStore store, String action) {
        if (action.startsWith(Slash.SHORTCUT)) return repo.shortcutLabel(action.substring(Slash.SHORTCUT.length()));
        if (action.startsWith(Loadouts.CUT)) {
            JSONObject l = Loadouts.find(Loadouts.list(this, store.loadout), action.substring(Loadouts.CUT.length()));
            return l == null ? null : "Loadout: " + l.optString("name");
        }
        HomeStore.Folder f = store.folders.get(action);
        AppRepo.App a = repo.byKey.get(action);
        return f != null ? "Folder: " + f.name : a != null ? a.label : null;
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
                Theme.load(this); ClockWidget.update(this); AnalogWidget.update(this); HudWidget.updateAll(this); // the theme or temperature unit may have changed; load alone skips the redraw in a fresh process
                toast(lost == 0 ? "Layout imported" : "Layout imported, widgets to add again: " + lost);
            } catch (Exception | StackOverflowError e) { toast("Import failed, nothing was changed"); } // unreadable, nested too deeply, or not a Katana backup
        }
    }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    /** Header plus rows in one group: outer corners round, inner corners tight, small gaps between rows. */
    private void section(String header, View... rows) {
        TextView h = text(header, 14, theme.accent);
        h.setPadding(dp(8), dp(8), 0, dp(10));
        list.addView(h);
        float big = dp(24), small = dp(6);
        for (int i = 0; i < rows.length; i++) {
            float top = i == 0 ? big : small, bot = i == rows.length - 1 ? big : small;
            GradientDrawable g = new GradientDrawable();
            g.setColor(CARD); g.setCornerRadii(new float[] { top, top, top, top, bot, bot, bot, bot });
            rows[i].setBackground(new RippleDrawable(ColorStateList.valueOf(Theme.alpha(theme.accent, 0x29)), g, null));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = i == rows.length - 1 ? dp(24) : dp(2);
            list.addView(rows[i], lp);
        }
    }

    /** Icon in a tinted circle, title and summary, trailing view. A summary that needs action shows in the glow color. */
    private View row(int icon, String title, String summary, boolean ok, View trailing, Runnable tap) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(16), dp(16), dp(20), dp(16));
        r.setMinimumHeight(dp(72));
        ImageView iv = new ImageView(this);
        iv.setImageResource(icon); iv.setColorFilter(theme.accent); iv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        iv.setPadding(dp(8), dp(8), dp(8), dp(8));
        GradientDrawable c = new GradientDrawable(); c.setShape(GradientDrawable.OVAL); c.setColor(Theme.alpha(theme.accent, 0x26));
        iv.setBackground(c);
        r.addView(iv, new LinearLayout.LayoutParams(dp(40), dp(40)));
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dp(16), 0, dp(12), 0);
        t.addView(text(title, 17, TEXT));
        TextView s = text(summary, 14, ok ? SUB : theme.glow);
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

    private View swatch(int c) {
        View v = new View(this);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, c == IconRenderer.APP ? new int[] { theme.glow, 0xFFFFC23D, 0xFF3DDC97, theme.accent, theme.glow } : new int[] { c, c }); // multicolor: varies per app
        if (c == IconRenderer.APP) g.setGradientType(GradientDrawable.SWEEP_GRADIENT);
        g.setShape(GradientDrawable.OVAL); g.setStroke(dp(1), 0x33FFFFFF);
        v.setBackground(g);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(22), dp(22)));
        return v;
    }

    /** Row that picks one of names, saved as its index. */
    private View choiceRow(SharedPreferences hp, String key, String title, String[] names) {
        int at = hp.getInt(key, 0);
        return row(R.drawable.ic_palette, title, names[at], true, chevron(), () -> Hud.show(Hud.dialog(this).setTitle(title)
                .setSingleChoiceItems(names, at, (d, w) -> { hp.edit().putInt(key, w).apply(); d.dismiss(); render(); })));
    }

    /** Theme color row: a preset or any hex color. Picking one turns wallpaper colors off. */
    private View colorRow(SharedPreferences hp, String key, String title, int def, int shown, boolean wall) {
        int c = hp.getInt(key, def), n = COLORS.length, found = n;
        CharSequence[] items = new CharSequence[n + 1];
        for (int i = 0; i < n; i++) {
            if (COLORS[i] == c) found = i;
            SpannableString s = new SpannableString("\u25CF  " + COLOR_NAMES[i]);
            s.setSpan(new ForegroundColorSpan(COLORS[i]), 0, 1, 0);
            items[i] = s;
        }
        items[n] = "Custom";
        int at = found;
        String hex = String.format("#%06X", c & 0xFFFFFF);
        return row(R.drawable.ic_palette, title, wall ? "From the wallpaper" : at < n ? COLOR_NAMES[at] : hex, true, swatch(shown), () -> Hud.show(Hud.dialog(this).setTitle(title)
                .setSingleChoiceItems(items, wall ? -1 : at, (d, w) -> {
                    d.dismiss();
                    if (w < n) pick(hp, key, COLORS[w]); else customColor(hp, key, title, hex);
                })));
    }
    private void customColor(SharedPreferences hp, String key, String title, String hex) {
        ask(title, "Hex color, like #8F86FF. Dark colors are lightened to stay readable.", hex, "Hex color", v -> {
            String s = v.replace("#", "");
            if (s.matches("[0-9a-fA-F]{6}")) pick(hp, key, 0xFF000000 | Integer.parseInt(s, 16));
            else toast("Not a color, use 6 hex digits");
        });
    }
    /** Dialog with one text field; then gets the trimmed text on OK. */
    private EditText ask(String title, String message, String text, String description, Consumer<String> then) {
        EditText t = new EditText(this);
        t.setText(text); t.setSingleLine(); t.setSelectAllOnFocus(true); t.setContentDescription(description);
        FrameLayout box = new FrameLayout(this);
        box.setPadding(dp(24), dp(8), dp(24), 0); box.addView(t);
        Hud.show(Hud.dialog(this).setTitle(title).setMessage(message).setView(box)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("OK", (d, w) -> then.accept(t.getText().toString().trim())));
        return t;
    }
    private void pick(SharedPreferences hp, String key, int color) { hp.edit().putInt(key, color).remove(Theme.WALLPAPER).apply(); render(); }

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
