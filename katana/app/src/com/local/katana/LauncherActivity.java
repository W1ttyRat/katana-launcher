// Home screen: swipeable pages of glass app shortcuts and hosted widgets over the wallpaper, a 4-slot dock, notification dots, swipe-up app list with recent apps, search with quick commands and letter rail; long-press on an app or folder opens its menu (moving drags it), dropping an app on another makes a folder (glass popup), long-press empty space adds widgets and more, a diagonal cut across the home screen runs the action set for its direction, a swipe down opens the notifications, or on an app icon runs the action set for that app. Also switches loadouts, from the menu, a cut, the clock or the charger.
package com.local.katana;
import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.app.AlarmManager;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.BatteryManager;
import android.content.pm.ApplicationInfo;
import android.content.pm.ShortcutInfo;
import android.net.Uri;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Point;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.SizeF;
import android.view.DragEvent;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;
import android.widget.Toast;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.json.JSONObject;
public class LauncherActivity extends Activity {
    private static final int HOST_ID = 1024, REQ_BIND = 1, REQ_CONFIG = 2, REQ_IMAGE = 3;
    private static final String RAIL = "#ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private AppRepo repo;
    private IconRenderer icons;
    private Theme theme; // as of onCreate
    private HomeStore home;
    private int iconDp, icon, labelDp; // icon size from SettingsActivity as of onCreate; icon and label width as drawn, capped to a cell
    private AppWidgetHost host;
    private AppWidgetManager widgets;
    private Pager pager; // one GridLayout per home page
    private View pageDots;
    private int edge; // side of the screen a drag is held at, -1 or 1, else 0
    private final Runnable flip = () -> { this.footprint.setVisibility(View.GONE); pager.go(pager.page() + edge); pager.postDelayed(this.flip, 900); };
    private final java.util.Map<View, List<String>> dotted = new java.util.WeakHashMap<>(); // icons and the app keys whose notifications they show
    private LinearLayout dock;
    private FrameLayout desk, drawer, folder;
    private EditText folderName;
    private GridLayout folderGrid;
    private String folderKey; // open folder, or null
    private final Runnable dotsChanged = () -> { for (View v : new ArrayList<>(dotted.keySet())) dot(v, dotted.get(v)); };
    private GridView list;
    private LinearLayout recent; // recently used apps above the list
    private EditText search;
    private View rail, clear; // letter rail; button that empties the search
    private TextView none; // in place of the list when no app matches
    private TextView remove, bubble;
    private TextView command; // quick command in the search text, above the matching apps
    private final HudLive live = new HudLive(this); // steps, memory and network speed in custom HUD widgets
    private Reactive reactive; // edge glow behind the home screen
    private View scan, footprint; // scanline overlay; drop target outline
    private final List<AppRepo.App> shown = new ArrayList<>(); // app list filtered by the search text
    private boolean drawerOpen, railTouch;
    private PopupWindow menu; // open app or folder menu, its icon, and the drag that moving the finger starts
    private View menuOwner;
    private Runnable menuDrag;
    private float downX, downY;
    private BaseAdapter drawerAdapter;
    private GestureDetector gestures;
    private float cutX, cutY; // where the finger went down
    private String downApp; // app on the home screen icon the finger went down on, or null
    private boolean swiped; // this touch just ran an icon's swipe action
    private boolean mayCut, cutting; // this touch can still become a cut; it is one, and nothing else gets it
    private Slash.Blade blade; // follows the cut; null in power saving
    private int[] pending; // widget being bound/configured: {appWidgetId, cell, w, h}
    private String imageFor; // key of the app an image is being picked for
    private int reading; // picked images still being read
    private AlertDialog dialog; // last one opened, see show
    private Tutorial tutorial; // null but on a new install
    private boolean dragging, started;
    private float dragX, dragY; // where the drag started on desk
    private int dragOffset; // cell grabbed within the dragged widget, as row * cols + col
    // keeps HUD widgets live: battery broadcasts come often (voltage, temperature), so only level, plug or status changes redraw
    private final BroadcastReceiver hudLive = new BroadcastReceiver() {
        int last = -1;
        @Override public void onReceive(Context c, Intent i) {
            if (AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED.equals(i.getAction())) { HudWidget.update(c, HudWidget.NEXT); return; }
            if (Intent.ACTION_TIME_TICK.equals(i.getAction())) { if (started && !autoLoadout()) react(); return; } // else onStart catches up
            if (android.os.PowerManager.ACTION_POWER_SAVE_MODE_CHANGED.equals(i.getAction())) { react(); return; }
            // plugged flags fit in 4 bits (dock is 8), status values below 8
            int now = (i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 16 + i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)) * 8 + i.getIntExtra(BatteryManager.EXTRA_STATUS, 0);
            if (now != last) { last = now; HudWidget.update(c, HudWidget.BATTERY); if (started && !autoLoadout()) react(); }
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        theme = Theme.load(this);
        icons = new IconRenderer(this);
        home = new HomeStore(this);
        iconDp = getSharedPreferences("home", 0).getInt(SettingsActivity.ICON, 56);
        android.content.res.Configuration cf = getResources().getConfiguration();
        // shortcut: estimates the cell from the screen size (padding, dock and bars), measure the grid if icons still clip
        int cellW = (cf.screenWidthDp - 16) / home.cols, cellH = (cf.screenHeightDp - 140) / home.rows;
        icon = Math.max(24, Math.min(iconDp, Math.min(cellW - 8, cellH - 20))); // 20dp leaves room for the label
        labelDp = Math.min(Math.max(72, icon + 8), cellW + 4);
        widgets =AppWidgetManager.getInstance(this);
        host = new AppWidgetHost(this, HOST_ID);
        if (b != null) { pending = b.getIntArray("pending"); imageFor = b.getString("imageFor"); } // recreated while a widget was being bound or configured, or an image picked
        java.util.Set<Integer> others = Loadouts.widgetIds(this, home.loadout);
        for (int id : host.getAppWidgetIds()) { // free ids left by an interrupted add or a deleted loadout
            boolean used = others.contains(id) || pending != null && pending[0] == id;
            for (int[] w : home.widgets) used |= w[0] == id;
            if (!used) host.deleteAppWidgetId(id);
        }
        repo = new AppRepo(this, () -> { icons.clear(); redraw(); });
        Dots.onChange = dotsChanged;
        IntentFilter live = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        live.addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED);
        live.addAction(Intent.ACTION_TIME_TICK); // every minute while the screen is on
        live.addAction(android.os.PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
        registerReceiver(hudLive, live);

        FrameLayout root = new FrameLayout(this);
        desk = new FrameLayout(this) { // home content, kept between the system bars
            @Override public boolean dispatchDragEvent(DragEvent e) {
                int a = e.getAction();
                if (a == DragEvent.ACTION_DRAG_STARTED) { dragging = true; dragX = e.getX(); dragY = e.getY(); }
                else if (a == DragEvent.ACTION_DRAG_LOCATION && !(e.getLocalState() instanceof String)) showRemove(e.getX(), e.getY());
                boolean r = super.dispatchDragEvent(e);
                if (a == DragEvent.ACTION_DRAG_ENDED) {
                    dragging = false; hold(-1);
                    pager.post(() -> { remove.setVisibility(View.GONE); footprint.setVisibility(View.GONE); pager.setScaleY(1); buildGrid(); }); // after the current dispatch
                }
                return r;
            }
        };
        reactive = new Reactive(this);
        root.addView(reactive, new FrameLayout.LayoutParams(-1, -1));
        root.addView(topFade(), new FrameLayout.LayoutParams(-1, -1)); // over the glow, which would brighten the status bar
        root.addView(desk, new FrameLayout.LayoutParams(-1, -1));
        int pad = dp(8);
        pager = new Pager(this, () -> pageDots.invalidate());
        FrameLayout.LayoutParams gp = new FrameLayout.LayoutParams(-1, -1);
        gp.bottomMargin = dp(108); // room for the dock
        desk.addView(pager, gp);
        pageDots = new View(this) { // one dot per page in the gap above the dock, none for a single page
            final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(android.graphics.Canvas c) {
                if (home.pages < 2) return;
                int now = pager.page();
                for (int i = 0; i < home.pages; i++) {
                    p.setColor(i == now ? theme.glow : 0x80FFFFFF);
                    c.drawCircle(getWidth() / 2f + (i - (home.pages - 1) / 2f) * dp(12), getHeight() / 2f, dp(i == now ? 3 : 2), p);
                }
            }
            @Override public CharSequence getContentDescription() { return home.pages < 2 ? null : "Page " + (pager.page() + 1) + " of " + home.pages; }
        };
        FrameLayout.LayoutParams dl = new FrameLayout.LayoutParams(-1, dp(8), Gravity.BOTTOM);
        dl.bottomMargin = dp(100);
        desk.addView(pageDots, dl);
        footprint = new View(this); // drop target outline while dragging, see showFootprint
        footprint.setVisibility(View.GONE);
        desk.addView(footprint, new FrameLayout.LayoutParams(0, 0));

        dock = new LinearLayout(this);
        dock.setBackground(Hud.frame(this, theme.accent, theme.glass(0x66)));
        FrameLayout.LayoutParams kp = new FrameLayout.LayoutParams(-1, dp(88), Gravity.BOTTOM);
        kp.setMargins(dp(16), 0, dp(16), dp(12));
        desk.addView(dock, kp);

        remove = new TextView(this);
        remove.setText("Remove"); remove.setTextColor(Color.WHITE); remove.setTextSize(16); remove.setTypeface(remove.getTypeface(), android.graphics.Typeface.BOLD); // keeps the HUD font
        remove.setGravity(Gravity.CENTER); remove.setBackground(Hud.frame(this, theme.glow, 0xD90D0E14)); remove.setAlpha(0.85f); // glow color, so it stands apart from the dock
        remove.setVisibility(View.GONE);
        remove.setOnDragListener((v, e) -> {
            Object s = e.getLocalState();
            if (e.getAction() == DragEvent.ACTION_DRAG_ENTERED) { v.setAlpha(1); v.setScaleX(1.04f); v.setScaleY(1.04f); }
            else if (e.getAction() == DragEvent.ACTION_DRAG_EXITED || e.getAction() == DragEvent.ACTION_DRAG_ENDED) { v.setAlpha(0.85f); v.setScaleX(1); v.setScaleY(1); }
            if (e.getAction() == DragEvent.ACTION_DROP) {
                if (s instanceof Integer) home.clear((Integer) s); // a folder goes with its contents; the apps stay in the list
                else if (s instanceof String[]) home.takeOut(((String[]) s)[0], ((String[]) s)[1]);
                else if (s instanceof int[]) { home.widgets.remove(s); release(((int[]) s)[0]); }
                home.save();
            }
            return !(s instanceof String);
        });
        FrameLayout.LayoutParams rp = new FrameLayout.LayoutParams(-1, dp(56), Gravity.TOP);
        rp.setMargins(dp(24), dp(16), dp(24), 0);
        desk.addView(remove, rp);

        drawerAdapter = new BaseAdapter() {
            @Override public int getCount() { return shown.size(); }
            @Override public Object getItem(int i) { return shown.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View v, ViewGroup p) {
                return listItem(v == null ? item() : v, shown.get(i));
            }
        };
        list = new GridView(this);
        list.setNumColumns(home.cols);
        list.setVerticalSpacing(dp(12));
        list.setPadding(pad, dp(24), 0, dp(12)); list.setClipToPadding(false);
        list.setAdapter(drawerAdapter);

        LinearLayout rail = new LinearLayout(this); // A-Z jump rail
        this.rail = rail;
        rail.setOrientation(LinearLayout.VERTICAL);
        for (char c : RAIL.toCharArray()) {
            TextView t = new TextView(this);
            t.setText(String.valueOf(c)); t.setTextSize(10); t.setTextColor(0xCCFFFFFF); t.setGravity(Gravity.CENTER);
            rail.addView(t, new LinearLayout.LayoutParams(-1, 0, 1f));
        }
        rail.setOnTouchListener((v, e) -> {
            int k = Math.max(0, Math.min(RAIL.length() - 1, (int) (e.getY() * RAIL.length() / v.getHeight())));
            railTouch = e.getActionMasked() != MotionEvent.ACTION_UP && e.getActionMasked() != MotionEvent.ACTION_CANCEL;
            bubble.setText(String.valueOf(RAIL.charAt(k)));
            bubble.setVisibility(railTouch ? View.VISIBLE : View.GONE);
            if (railTouch) list.setSelection(firstAt(k));
            return true;
        });
        recent = new LinearLayout(this);
        recent.setPadding(pad, dp(24), 0, dp(12));
        android.graphics.drawable.GradientDrawable line = new android.graphics.drawable.GradientDrawable();
        line.setColor(Theme.alpha(theme.accent, 0x59)); line.setSize(0, dp(1));
        LinearLayout apps = new LinearLayout(this);
        apps.setOrientation(LinearLayout.VERTICAL); apps.setDividerDrawable(line); apps.setShowDividers(LinearLayout.SHOW_DIVIDER_MIDDLE);
        command = new TextView(this);
        command.setTextSize(18); command.setTextColor(Color.WHITE); command.setGravity(Gravity.CENTER_VERTICAL);
        command.setMinHeight(dp(52)); command.setPadding(dp(20), dp(8), dp(20), dp(8)); command.setBackground(theme.card(this, 28));
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, -2);
        cl.setMargins(dp(16), dp(24), 0, dp(12));
        apps.addView(command, cl);
        apps.addView(recent, new LinearLayout.LayoutParams(-1, -2));
        apps.addView(list, new LinearLayout.LayoutParams(-1, 0, 1f));
        none = new TextView(this);
        none.setTextSize(16); none.setTextColor(0xCCFFFFFF); none.setGravity(Gravity.CENTER_HORIZONTAL); none.setPadding(dp(16), dp(48), dp(16), 0);
        none.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        apps.addView(none, new LinearLayout.LayoutParams(-1, 0, 1f));
        list.setEmptyView(none);
        LinearLayout body = new LinearLayout(this);
        body.addView(apps, new LinearLayout.LayoutParams(0, -1, 1f));
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(dp(28), -1);
        rl.setMargins(0, dp(24), 0, dp(12));
        body.addView(rail, rl);

        search = Hud.searchBox(this, "Search", EditorInfo.IME_ACTION_GO, () -> { filter(); list.setAdapter(drawerAdapter); }); // back to the top; setSelection loses to the position GridView restores after a data change
        search.setOnEditorActionListener((v, id, e) -> { // enter launches the first match, or runs the command if no app matches
            if (e != null && e.getAction() != KeyEvent.ACTION_DOWN) return true; // hardware enter sends down and up
            if (!shown.isEmpty()) { AppRepo.App a = shown.get(0); guard(a.key, () -> { repo.launch(a, v); showDrawer(false); }); }
            else command.performClick();
            return true;
        });

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, dp(52));
        sl.setMargins(dp(16), dp(4), dp(16), dp(12));
        ImageView gear = new ImageView(this);
        gear.setImageResource(R.drawable.ic_settings); gear.setColorFilter(theme.accent); gear.setScaleType(ImageView.ScaleType.CENTER);
        gear.setBackground(theme.card(this, 28)); gear.setContentDescription("Katana settings");
        gear.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        LinearLayout bar = new LinearLayout(this);
        search.setPaddingRelative(dp(20), 0, dp(52), 0); // room for the clear button
        ImageView wipe = new ImageView(this);
        wipe.setImageResource(R.drawable.ic_clear); wipe.setColorFilter(0xCCFFFFFF); wipe.setScaleType(ImageView.ScaleType.CENTER);
        wipe.setContentDescription("Clear search"); wipe.setOnClickListener(v -> search.setText(""));
        clear = wipe;
        FrameLayout field = new FrameLayout(this);
        field.addView(search, new FrameLayout.LayoutParams(-1, -1)); field.addView(clear, new FrameLayout.LayoutParams(dp(52), -1, Gravity.END));
        bar.addView(field, new LinearLayout.LayoutParams(0, -1, 1f));
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(dp(52), -1);
        gl.setMarginStart(dp(8));
        bar.addView(gear, gl);
        column.addView(bar, sl);

        bubble = new TextView(this); // current rail letter while dragging
        bubble.setTextSize(40); bubble.setTextColor(theme.glow); bubble.setGravity(Gravity.CENTER);
        android.graphics.drawable.GradientDrawable bb = new android.graphics.drawable.GradientDrawable(); // opaque, so the letter reads over icons
        bb.setColor(0xF20D0E14); bb.setCornerRadius(dp(theme.radius(28))); bb.setStroke(dp(1), 0x8CFFFFFF);
        bubble.setBackground(bb); bubble.setVisibility(View.GONE);

        drawer = new FrameLayout(this) {
            @Override public boolean dispatchDragEvent(DragEvent e) { return false; } // the search box accepts text drags, so the closed list would take every drop meant for the home screen
        };
        drawer.setBackgroundColor(0xB30D0E14); // dims the wallpaper, which the window blur softens behind it
        drawer.setVisibility(View.GONE);
        drawer.setOnTouchListener((v, e) -> true); // empty spots keep the touch, or it would reach the home screen behind
        drawer.addView(column, new FrameLayout.LayoutParams(-1, -1));
        drawer.addView(bubble, new FrameLayout.LayoutParams(dp(88), dp(88), Gravity.CENTER));
        root.addView(drawer, new FrameLayout.LayoutParams(-1, -1));

        folderName = new EditText(this); // tap the name to rename; saved when the folder closes
        folderName.setSingleLine(); folderName.setTextColor(Color.WHITE); folderName.setTextSize(18);
        folderName.setFilters(new android.text.InputFilter[] { new android.text.InputFilter.LengthFilter(HomeStore.MAX_NAME) });
        folderName.setGravity(Gravity.CENTER); folderName.setBackground(null); folderName.setImeOptions(EditorInfo.IME_ACTION_DONE);
        folderName.setOnEditorActionListener((v, id, e) -> { hideKeyboard(v); v.clearFocus(); return true; });
        folderGrid = new GridLayout(this);
        folderGrid.setColumnCount(4);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL); panel.setGravity(Gravity.CENTER_HORIZONTAL);
        panel.setBackground(theme.card(this, 28)); panel.setPadding(dp(12), dp(8), dp(12), dp(16));
        panel.setClickable(true); // taps inside the panel do not close it
        panel.addView(folderName, new LinearLayout.LayoutParams(-1, -2));
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(folderGrid, new FrameLayout.LayoutParams(-2, -2));
        panel.addView(scroll, new LinearLayout.LayoutParams(-2, -2));
        folder = new FrameLayout(this);
        folder.setBackgroundColor(0xB30D0E14);
        folder.setVisibility(View.GONE);
        folder.setOnClickListener(x -> closeFolder()); // tap outside the panel
        FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER);
        pp.setMargins(dp(16), 0, dp(16), 0);
        folder.addView(panel, pp);
        root.addView(folder, new FrameLayout.LayoutParams(-1, -1));
        scan = new View(this); // on top of everything; it takes no touches or drags
        scan.setBackground(Hud.scanlines(this));
        root.addView(scan, new FrameLayout.LayoutParams(-1, -1));
        filter();
        WindowManager.LayoutParams wl = getWindow().getAttributes();
        // blur on from the start at 1px (invisible): turning it on when the list first opens left the wallpaper sharp on this device
        wl.flags |= WindowManager.LayoutParams.FLAG_BLUR_BEHIND; wl.setBlurBehindRadius(1); getWindow().setAttributes(wl);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            // without this the status bar swallows drops on Remove and the navigation bar covers the dock
            Insets bars = in.getInsets(WindowInsets.Type.systemBars()), ime = in.getInsets(WindowInsets.Type.ime());
            desk.setPadding(0, bars.top, 0, bars.bottom);
            drawer.setPadding(0, bars.top, 0, Math.max(bars.bottom, ime.bottom)); // search bar rides on top of the keyboard
            folder.setPadding(0, bars.top, 0, Math.max(bars.bottom, ime.bottom));
            return in;
        });
        setContentView(root);
        buildGrid();
        if (Tutorial.due(this)) tutorial = new Tutorial(this, desk);

        gestures = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (railTouch || menu != null || folderKey != null || Math.abs(vy) < Math.abs(vx) || Math.abs(vy) < 1500) return false;
                if (!drawerOpen && vy < 0) { swiped = true; showDrawer(true); }
                else if (!drawerOpen && e2.getY() - cutY > Math.abs(e2.getX() - cutX)) { // down as a whole, not a page swipe that ends downwards
                    if (home.swipes.containsKey(downApp)) { swiped = true; runAction(home.swipes.get(downApp)); }
                    else return !scrolls(pager, (int) cutX, (int) cutY) && (swiped = openNotifications());
                }
                else if (drawerOpen && vy > 0 && !list.canScrollVertically(-1)) showDrawer(false);
                else return false;
                return true;
            }
        });
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (cut(e)) return true;
        swiped = false;
        gestures.onTouchEvent(e);
        if (swiped) e.setAction(MotionEvent.ACTION_CANCEL); // a short swipe ends on the icon or widget it started on, which must not count as a tap too
        return super.dispatchTouchEvent(e);
    }

    /** Whether something under this point of the window scrolls up or down, like a list in a widget. */
    private static boolean scrolls(View v, int x, int y) {
        int[] at = new int[2];
        v.getLocationInWindow(at);
        if (x < at[0] || y < at[1] || x >= at[0] + v.getWidth() || y >= at[1] + v.getHeight()) return false;
        if (v.canScrollVertically(1) || v.canScrollVertically(-1)) return true;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) if (scrolls(((ViewGroup) v).getChildAt(i), x, y)) return true;
        return false;
    }

    /** Pulls down the notifications; false where the phone does not allow it. Android has no public call for this, launchers use this one. */
    @android.annotation.SuppressLint("WrongConstant")
    private boolean openNotifications() {
        try {
            Object bar = getSystemService("statusbar");
            bar.getClass().getMethod("expandNotificationsPanel").invoke(bar);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) { return false; }
    }

    /** Turns a quick diagonal stroke on the home screen into a cut if its direction has an action, which runs when the finger lifts. True while the touch belongs to a cut. */
    private boolean cut(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            mayCut = !drawerOpen && folderKey == null && menu == null; cutting = false;
            cutX = e.getX(); cutY = e.getY(); downApp = null; // the icon sets it when the touch reaches it
            return false;
        }
        if (a == MotionEvent.ACTION_POINTER_DOWN || a == MotionEvent.ACTION_CANCEL) mayCut = false;
        // a finger held that long may have opened a menu or started a drag
        if (!cutting && (menu != null || dragging || e.getEventTime() - e.getDownTime() > ViewConfiguration.getLongPressTimeout())) mayCut = false;
        int dir = mayCut ? Slash.direction(e.getX() - cutX, e.getY() - cutY, dp(96)) : -1;
        String action = dir < 0 ? null : getSharedPreferences("home", 0).getString(Slash.CUTS[dir], tutorial != null && tutorial.step == Tutorial.CUT ? Tutorial.DEMO : null);
        if (!cutting) {
            if (action == null) {
                if (dir != Slash.SHORT) mayCut = false; // long enough to tell: a page or app list swipe that curves later stays one
                return false;
            }
            cutting = true;
            MotionEvent c = MotionEvent.obtain(e); c.setAction(MotionEvent.ACTION_CANCEL); // the page settles back and the icon under the finger is not tapped
            gestures.onTouchEvent(c); super.dispatchTouchEvent(c); c.recycle();
            blade = getSystemService(android.os.PowerManager.class).isPowerSaveMode() ? null : new Slash.Blade(getWindow().getDecorView(), action);
        }
        if (blade != null && mayCut) blade.follow(cutX, cutY, e.getX(), e.getY());
        if (a == MotionEvent.ACTION_UP || !mayCut) {
            if (blade != null) { if (action != null) blade.burst(Slash.ms(this)); else blade.remove(); } // bent or drawn back: no action
            blade = null;
            if (action != null) { did(Tutorial.CUT); runAction(action); }
        }
        return true;
    }

    private void did(int step) { if (tutorial != null) tutorial.did(step); }

    /** Runs what is set for a cut or for a swipe on an icon. */
    private void runAction(String action) {
        if (action.equals(Tutorial.DEMO)) return;
        AppRepo.App a = repo.byKey.get(action);
        if (a != null) guard(a.key, () -> repo.launch(a, desk));
        else if (home.folders.containsKey(action)) openFolder(action);
        else if (action.startsWith(Slash.SHORTCUT)) {
            String s = action.substring(Slash.SHORTCUT.length());
            guard(Sheath.in(this, s), () -> repo.startShortcut(s, desk));
        }
        else if (action.startsWith(Loadouts.CUT) && Loadouts.find(Loadouts.list(this, home.loadout), action.substring(Loadouts.CUT.length())) != null) switchLoadout(action.substring(Loadouts.CUT.length()));
        else Toast.makeText(this, "Not in this loadout, or no longer there", Toast.LENGTH_SHORT).show();
    }
    @Override public void onBackPressed() { closeFolder(); showDrawer(false); } // home screen never finishes on back
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (hasWindowFocus() && !drawerOpen && folderKey == null) pager.go(0); // Home pressed on the home screen; coming back from an app keeps the page
        closeFolder(); showDrawer(false);
        if (menu != null) menu.dismiss();
        if (dialog != null) dialog.dismiss();
    }
    @Override protected void onStart() {
        super.onStart(); host.startListening(); started = true;
        if (home.stale()) { recreate(); return; } // a backup was restored or the loadout switched in SettingsActivity
        SharedPreferences hp = getSharedPreferences("home", 0);
        // SettingsActivity asked for a new grid: move this copy of home (the only writer), then rebuild everything for the new grid or icon size
        int nc = hp.getInt(SettingsActivity.COLS, home.cols), nr = hp.getInt(SettingsActivity.ROWS, home.rows);
        if (nc != home.cols || nr != home.rows) {
            if (home.resize(nc, nr, repo.byKey.keySet())) home.save(); else Toast.makeText(this, "Not enough room on the home screen for that grid", Toast.LENGTH_SHORT).show();
            hp.edit().remove(SettingsActivity.COLS).remove(SettingsActivity.ROWS).apply();
            recreate(); return;
        }
        if (autoLoadout()) return;
        if (hp.getInt(SettingsActivity.ICON, 56) != iconDp || !Theme.load(this).id.equals(theme.id)) { recreate(); return; }
        scan.setVisibility(hp.getBoolean(Hud.SCANLINES, false) ? View.VISIBLE : View.GONE);
        react();
        int rim = hp.getInt("rim", 0); // may have changed in SettingsActivity
        if (rim != icons.style) { icons.setStyle(rim); buildGrid(); drawerAdapter.notifyDataSetChanged(); }
        filter(); // apps may have been unhidden in SettingsActivity
        HudWidget.update(this, HudWidget.NEXT); // calendar events have no broadcast; coming home refreshes them
        live.start();
    }
    @Override public void onRequestPermissionsResult(int req, String[] p, int[] g) { HudWidget.update(this, HudWidget.NEXT); } // calendar or activity access from the HUD style menu
    @Override protected void onRestart() { // back from an app or the lock screen: home wipes in along the slash
        super.onRestart();
        if (!drawerOpen && Slash.on(this, Slash.HOME)) Slash.play(desk, null, Slash.ms(this), true, null);
    }
    @Override protected void onStop() { started = false; live.stop(); reactive.still(); host.stopListening(); super.onStop(); }
    @Override protected void onDestroy() { if (Dots.onChange == dotsChanged) Dots.onChange = null; unregisterReceiver(hudLive); repo.close(); icons.close(); super.onDestroy(); }

    /** Matches the edge glow and the dock frame to the state of the phone; the app list hides the glow. */
    private void react() {
        if (!started) return; // onStart catches up
        if (drawerOpen) { reactive.still(); reactive.setVisibility(View.GONE); return; }
        int old = reactive.color;
        reactive.update();
        if (reactive.color != old) dock.setBackground(Hud.frame(this, reactive.color == 0 ? theme.accent : reactive.color, theme.glass(0x66)));
    }

    /** Dark fade behind the status bar and the top rows, where the clock usually is, so they read on a bright wallpaper. */
    private View topFade() {
        View v = new View(this);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColors(new int[] { Theme.alpha(Theme.DARK, 0xB8), Theme.alpha(Theme.DARK, 0xB3), Theme.alpha(Theme.DARK, 0) }, new float[] { 0, 0.23f, 0.4f });
        v.setBackground(g);
        return v;
    }

    private void showDrawer(boolean show) {
        if (show == drawerOpen) return;
        drawerOpen = show;
        blur(show);
        desk.animate().alpha(show ? 0 : 1).setDuration(200);
        react();
        if (show) {
            did(Tutorial.APPS);
            search.setText(""); // also scrolls to the top
            drawer.setVisibility(View.VISIBLE);
            if (Slash.on(this, Slash.LIST)) {
                drawer.animate().cancel(); drawer.setAlpha(1); drawer.setTranslationY(0); // a cancelled close leaves the list faded and low
                Slash.play(drawer, null, Slash.ms(this), true, null);
            } else {
                drawer.setAlpha(0); drawer.setTranslationY(dp(48));
                drawer.animate().alpha(1).translationY(0).setDuration(200);
            }
        } else {
            hideKeyboard(search);
            search.clearFocus();
            drawer.animate().alpha(0).translationY(dp(48)).setDuration(200).withEndAction(() -> drawer.setVisibility(View.GONE));
        }
    }

    /** Launches the app, after a short slash over its icon when that is on; then runs after (may be null). */
    private void launch(AppRepo.App a, View v, Runnable after) {
        if (Slash.running.containsKey(v)) return; // a second tap mid-slash would launch twice
        Runnable go = () -> { repo.launch(a, v); if (after != null) after.run(); };
        boolean slash = Slash.on(this, Slash.LAUNCH) && !Sheath.sheathed(Sheath.get(this, a.key)); // a sheathed app has a slash of its own
        guard(a.key, slash ? () -> Slash.play(v, a.key, Slash.ms(this) * 3 / 5, false, go) : go); // ~150 ms at the default speed
    }

    /** Runs open, for a sheathed app only after a slash across its icon or the Open button, and for any app not once its daily limit is used up. key may be null. */
    private void guard(String key, Runnable open) {
        AppRepo.App a = key == null ? null : repo.byKey.get(key);
        Integer saved = a == null ? null : Sheath.get(this, key);
        if (saved == null) { open.run(); return; }
        int limit = Sheath.limit(saved);
        String use = "";
        if (limit > 0 && !Sheath.access(this)) use = "\n\nThe daily limit is off until Katana has usage access.";
        else if (limit > 0) {
            int used = Sheath.usedToday(this, a.info.getComponentName().getPackageName());
            use = "\n\n" + used + " of " + limit + " min used today.";
            if (used >= limit) {
                show(Hud.dialog(this).setTitle(a.label).setMessage("Daily limit reached: " + used + " of " + limit + " min. It opens again tomorrow.").setPositiveButton("OK", null));
                return;
            }
        }
        if (!Sheath.sheathed(saved)) { open.run(); return; }
        ImageView icon = new ImageView(this); icons.bind(a, icon);
        FrameLayout box = new FrameLayout(this); // wider than the icon, so a stroke can start and end beside it
        box.addView(icon, new FrameLayout.LayoutParams(dp(96), dp(96), Gravity.CENTER));
        box.setMinimumHeight(dp(176));
        AlertDialog d = show(Hud.dialog(this).setTitle(a.label).setMessage("Sheathed. Slash across the icon to open it." + use).setView(box)
                .setPositiveButton("Open", (x, w) -> open.run()).setNegativeButton("Cancel", null));
        box.setOnTouchListener(new View.OnTouchListener() {
            float x, y; Slash.Blade blade; boolean done;
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (done) return true;
                int act = e.getActionMasked();
                if (act == MotionEvent.ACTION_DOWN) {
                    x = e.getX(); y = e.getY();
                    blade = getSystemService(android.os.PowerManager.class).isPowerSaveMode() ? null : new Slash.Blade(v, key);
                } else if (act == MotionEvent.ACTION_MOVE) { if (blade != null) blade.follow(x, y, e.getX(), e.getY()); }
                else if (act == MotionEvent.ACTION_UP && Sheath.across(x, y, e.getX(), e.getY(), v.getWidth() / 2f, v.getHeight() / 2f, dp(48))) {
                    done = true;
                    int ms = blade == null ? 0 : Slash.ms(LauncherActivity.this);
                    if (blade != null) blade.burst(ms);
                    v.postDelayed(() -> { if (d.isShowing()) { d.dismiss(); open.run(); } }, ms); // Home or Cancel may have closed it
                } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) { if (blade != null) blade.remove(); }
                return true;
            }
        });
    }

    /** Sheathes or unsheathes the app; the first time, says what that does. */
    private void sheathe(AppRepo.App a, boolean on) {
        Sheath.set(this, a.key, on, Sheath.limit(Sheath.get(this, a.key)));
        redraw();
        SharedPreferences hp = getSharedPreferences("home", 0);
        if (!on || hp.getBoolean(Sheath.EXPLAINED, false)) return;
        hp.edit().putBoolean(Sheath.EXPLAINED, true).apply();
        show(Hud.dialog(this).setTitle(a.label + " is sheathed")
                .setMessage("From now on you slash across its icon before it opens. The small pause helps with apps you open out of habit.\n\nTo undo it, long-press the app and tap Unsheathe.")
                .setPositiveButton("OK", null));
    }

    /** Picks an app's daily limit, then asks for usage access if that is missing. */
    private void limitMenu(AppRepo.App a) {
        int[] min = { 0, 15, 30, 60, 120 };
        Integer saved = Sheath.get(this, a.key);
        int now = -1; // stays so for another limit from an edited backup
        for (int i = 0; i < min.length; i++) if (min[i] == Sheath.limit(saved)) now = i;
        show(Hud.dialog(this).setTitle("Daily limit for " + a.label).setSingleChoiceItems(new String[] { "No limit", "15 min", "30 min", "1 hour", "2 hours" }, now, (d, i) -> {
            d.dismiss();
            Sheath.set(this, a.key, Sheath.sheathed(saved), min[i]);
            if (i == 0 || Sheath.access(this)) return;
            Toast.makeText(this, "Allow usage access for Katana to count the time", Toast.LENGTH_LONG).show();
            startActivity(new Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS));
        }));
    }
    private void dim(ImageView icon, String key) { icon.setImageAlpha(Sheath.sheathed(Sheath.get(this, key)) ? 89 : 255); } // the picture only, so the notification dot stays bright

    /** Slash for a menu or dialog: clip wipes in a dialog window; an app menu only gets the blade over its icon. app: see Slash.play. */
    private void slashMenu(View v, String app, boolean clip) { if (Slash.on(this, Slash.MENU)) Slash.play(v, app, Slash.ms(this), clip, null); }

    /** Shows a home screen dialog in place of the one before: two fingers can long-press two spots at once. */
    AlertDialog show(AlertDialog.Builder b) {
        if (dialog != null) dialog.dismiss();
        dialog = Hud.show(b);
        slashMenu(dialog.getWindow().getDecorView(), null, true);
        return dialog;
    }

    private void blur(boolean on) {
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.setBlurBehindRadius(on ? dp(24) : 1); getWindow().setAttributes(lp); // no-op where the device has cross-window blur off
    }
    private void hideKeyboard(View v) { getSystemService(InputMethodManager.class).hideSoftInputFromWindow(v.getWindowToken(), 0); }

    // ---- folders ----

    private void openFolder(String key) {
        HomeStore.Folder f = home.folders.get(key);
        if (f == null) return;
        folderKey = key;
        folderName.setText(f.name); folderName.clearFocus();
        fillFolder();
        ((View) folderGrid.getParent()).scrollTo(0, 0);
        blur(true);
        folder.setVisibility(View.VISIBLE); folder.setAlpha(0);
        folder.animate().alpha(1).setDuration(150);
    }

    /** Shows the installed apps of the open folder. */
    private void fillFolder() {
        String key = folderKey;
        folderGrid.removeAllViews();
        for (String k : home.folders.get(key).apps) {
            AppRepo.App a = repo.byKey.get(k);
            if (a == null) continue; // uninstalled: kept in case it comes back
            View v = item(); bind(v, a); wrapLabel(v);
            v.setOnClickListener(x -> launch(a, x, this::closeFolder));
            // dragging out drops the app on home or Remove; the popup closes so the grid gets the drop
            v.setOnLongClickListener(x -> { appMenu(x, a, () -> home.takeOut(key, k), () -> { drag(x, new String[] { key, k }); closeFolder(); }); return true; });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.setMargins(0, dp(6), 0, dp(6));
            folderGrid.addView(v, lp);
        }
    }

    /** Hides the popup at once (a drag may be starting) and saves a changed name. */
    private void closeFolder() {
        if (folderKey == null) return;
        HomeStore.Folder f = home.folders.get(folderKey);
        String n = folderName.getText().toString().trim();
        folderKey = null;
        hideKeyboard(folderName);
        folder.animate().cancel(); folder.setVisibility(View.GONE);
        blur(false);
        if (f != null && !n.isEmpty() && !n.equals(f.name)) { f.name = n; home.save(); buildGrid(); }
    }

    /** Glass tile with the first four apps, captioned with the folder name. */
    private View folderIcon(HomeStore.Folder f) {
        LinearLayout l = (LinearLayout) item();
        GridLayout g = new GridLayout(this);
        g.setColumnCount(2); g.setPadding(dp(7), dp(7), dp(7), dp(7));
        g.setBackground(theme.card(this, 16)); // square-ish, so corner icons stay inside
        for (String k : f.apps) {
            AppRepo.App a = repo.byKey.get(k);
            if (a == null) continue;
            if (g.getChildCount() == 4) break;
            ImageView i = new ImageView(this); icons.bind(a, i); dim(i, k);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(); lp.width = lp.height = dp(icon - 14) / 2;
            g.addView(i, lp);
        }
        l.removeViewAt(0);
        l.addView(g, 0, new LinearLayout.LayoutParams(dp(icon), dp(icon)));
        ((TextView) l.getChildAt(1)).setText(f.name);
        l.setContentDescription("Folder " + f.name);
        dot(g, f.apps);
        return l;
    }

    /** Shows the apps again everywhere after a change to them. */
    private void redraw() { filter(); buildGrid(); if (folderKey != null) fillFolder(); }

    private void filter() {
        String q = fold(search.getText().toString().trim());
        shown.clear();
        java.util.Set<String> hidden = AppRepo.hidden(this);
        for (AppRepo.App a : repo.apps) if (!hidden.contains(a.key) && rank(fold(a.label), q) < 3) shown.add(a);
        shown.sort(java.util.Comparator.comparingInt(a -> rank(fold(a.label), q))); // stable, so equal ranks stay A-Z
        drawerAdapter.notifyDataSetChanged();

        Command c = Command.of(q);
        none.setText(c == null ? "No apps found" : "");
        rail.setVisibility(shown.isEmpty() ? View.INVISIBLE : View.VISIBLE);
        clear.setVisibility(search.length() == 0 ? View.GONE : View.VISIBLE);
        command.setVisibility(c == null ? View.GONE : View.VISIBLE);
        command.setText(c == null ? "" : c.label);
        command.setOnClickListener(c == null ? null : v -> run(c));

        recent.removeAllViews();
        int n = Math.max(4, home.cols);
        if (q.isEmpty()) for (String k : repo.recent()) {
            AppRepo.App a = repo.byKey.get(k);
            if (a == null || hidden.contains(k)) continue;
            FrameLayout f = new FrameLayout(this);
            f.addView(listItem(item(), a), new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
            recent.addView(f, new LinearLayout.LayoutParams(0, -2, 1f));
            if (recent.getChildCount() == n) break;
        }
        recent.setVisibility(recent.getChildCount() == 0 ? View.GONE : View.VISIBLE);
        if (recent.getChildCount() > 0) recent.setWeightSum(n); // few apps keep their column instead of spreading out
    }

    private void run(Command c) {
        if (c.copy != null) {
            getSystemService(android.content.ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Result", c.copy));
            Toast.makeText(this, "Copied " + c.copy, Toast.LENGTH_SHORT).show(); // Android 13+ should confirm copies itself, but HyperOS does not
            return;
        }
        try { startActivity(c.open); showDrawer(false); }
        catch (android.content.ActivityNotFoundException e) { Toast.makeText(this, "No app on this phone can do that", Toast.LENGTH_SHORT).show(); }
    }

    /** Search order for folded text: 0 the label starts with q, 1 a later word does, 2 q is anywhere else, 3 no match. */
    static int rank(String label, String q) {
        if (label.startsWith(q)) return 0;
        for (int i = label.indexOf(q); i > 0; i = label.indexOf(q, i + 1)) if (!Character.isLetterOrDigit(label.charAt(i - 1))) return 1;
        return label.contains(q) ? 2 : 3;
    }

    /** An app in the app list or its recent row. */
    private View listItem(View v, AppRepo.App a) {
        bind(v, a); wrapLabel(v);
        v.setOnClickListener(x -> launch(a, x, () -> showDrawer(false)));
        v.setOnLongClickListener(x -> { appMenu(x, a, null, () -> { drag(x, a.key); showDrawer(false); }); return true; });
        return v;
    }

    /** Lowercase without accents, so "ecran" finds "Écran" and É files under E on the rail. */
    static String fold(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(java.util.Locale.ROOT).replace('\u0131', 'i'); // the phone's language may not turn I into i, like Turkish, where a typed dotless i must still match I
    }

    /** First shown app under rail letter k, else the first under a later letter. Exact match first: some locales sort Z before T. */
    private int firstAt(int k) {
        int later = -1;
        for (int i = 0; i < shown.size(); i++) {
            String l = fold(shown.get(i).label);
            int r = Math.max(0, RAIL.indexOf(l.isEmpty() ? '#' : Character.toUpperCase(l.charAt(0))));
            if (r == k) return i;
            if (r > k && later < 0) later = i;
        }
        return later >= 0 ? later : Math.max(0, shown.size() - 1);
    }

    private void buildGrid() {
        if (dragging) return; // new cells would miss the drop; the end of the drag rebuilds
        for (int[] w : new ArrayList<>(home.widgets)) // before the cells, which stay inert under a widget
            if (widgets.getAppWidgetInfo(w[0]) == null) { home.widgets.remove(w); release(w[0]); home.save(); } // provider uninstalled
        pager.pages.removeAllViews(); dock.removeAllViews();
        for (int p = 0; p < home.pages; p++) {
            GridLayout g = new GridLayout(this);
            g.setColumnCount(home.cols); g.setRowCount(home.rows);
            g.setPadding(dp(8), dp(8), dp(8), 0);
            g.setOnDragListener((v, e) -> { // the margin around the cells: takes no drops, but holding a drag there turns the page
                if (e.getAction() == DragEvent.ACTION_DRAG_LOCATION) hold(e.getX()); else hold(-1);
                return e.getAction() != DragEvent.ACTION_DROP;
            });
            pager.pages.addView(g, new LinearLayout.LayoutParams(0, -1));
        }
        pageDots.invalidate();
        // every grid cell gets a view so rows and columns keep equal weight; cells under a widget stay inert
        for (int i = 0; i < home.grid; i++) {
            FrameLayout f = new FrameLayout(this);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(GridLayout.spec(i / home.cols % home.rows, 1f), GridLayout.spec(i % home.cols, 1f));
            lp.width = 0; lp.height = 0;
            page(i).addView(f, lp);
            final int cell = i;
            if (home.widgetAt(i) == null) fillCell(f, i, false);
            else f.setOnDragListener((v, e) -> onCellDrag(f, cell, e)); // target for moving that widget by a few cells
        }
        for (int i = home.grid; i < home.cells.length; i++) {
            FrameLayout f = new FrameLayout(this);
            dock.addView(f, new LinearLayout.LayoutParams(0, -1, 1f));
            fillCell(f, i, true);
        }
        for (int[] w : home.widgets) {
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                    GridLayout.spec(w[1] / home.cols % home.rows, w[3], GridLayout.FILL), GridLayout.spec(w[1] % home.cols, w[2], GridLayout.FILL));
            lp.width = 0; lp.height = 0;
            page(w[1]).addView(widgetView(w, widgets.getAppWidgetInfo(w[0])), lp);
        }
    }

    /** The page holding a grid cell. */
    private GridLayout page(int cell) { return (GridLayout) pager.pages.getChildAt(cell / home.pageCells()); }
    private View cellView(int cell) { return page(cell).getChildAt(cell % home.pageCells()); } // cells are a page's first children, in order

    /** Tracks a drag at x across the page: held at a side it turns the page. x below 0 means it is not over a page. */
    private void hold(float x) {
        int e = x < 0 ? 0 : x < dp(24) ? -1 : x > pager.getWidth() - dp(24) ? 1 : 0;
        if (e == edge) return;
        edge = e;
        pager.removeCallbacks(flip);
        if (e != 0) pager.postDelayed(flip, 600);
    }

    private void fillCell(FrameLayout f, int cell, boolean inDock) {
        String key = home.cells[cell];
        HomeStore.Folder fo = key == null ? null : home.folders.get(key);
        AppRepo.App a = key == null ? null : repo.byKey.get(key);
        View v = null;
        if (fo != null) {
            v = folderIcon(fo);
            v.setOnClickListener(x -> openFolder(key));
            v.setOnLongClickListener(x -> { folderMenu(x, key, cell); return true; });
        } else if (a != null) {
            v = item(); bind(v, a); v.setTag(key); // the tag marks an app icon that can have a swipe action
            v.setOnClickListener(x -> launch(a, x, null));
            v.setOnLongClickListener(x -> { appMenu(x, a, () -> home.clear(cell), () -> dragIcon(x, cell)); return true; });
        }
        if (v != null) {
            if (inDock) ((LinearLayout) v).getChildAt(1).setVisibility(View.GONE);
            f.addView(v, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        }
        f.setOnDragListener((x, e) -> onCellDrag(f, cell, e));
        if (!inDock) f.setOnLongClickListener(x -> { homeMenu(cell); return true; }); // long-press empty space
    }

    /**
     * Shows the Remove bar and squeezes the grid below it, so it covers no cell. Waits until the drag has clearly moved, since a widget
     * dropped in place opens its menu, and until it is below the bar, so the bar never appears under the finger.
     */
    private void showRemove(float x, float y) {
        int bar = dp(72);
        if (remove.getVisibility() == View.VISIBLE || Math.hypot(x - dragX, y - dragY) < dp(24) || y < desk.getPaddingTop() + bar) return;
        remove.setVisibility(View.VISIBLE);
        pager.setPivotY(pager.getHeight()); pager.setScaleY(1 - (float) bar / pager.getHeight());
    }

    private boolean onCellDrag(View f, int cell, DragEvent e) {
        Object s = e.getLocalState();
        switch (e.getAction()) {
            case DragEvent.ACTION_DRAG_STARTED: return true;
            case DragEvent.ACTION_DRAG_ENTERED: showFootprint(f, cell, s); return true;
            case DragEvent.ACTION_DRAG_LOCATION: if (cell < home.grid) hold(f.getLeft() + e.getX()); return true;
            case DragEvent.ACTION_DRAG_EXITED: hold(-1); footprint.setVisibility(View.GONE); return true;
            case DragEvent.ACTION_DROP:
                if (s instanceof int[]) return dropWidget((int[]) s, cell);
                if (home.widgetAt(cell) != null) return false; // under a widget
                if (s instanceof String[] && ((String[]) s)[0].equals(home.cells[cell])) return false; // back onto its own folder: keep it as is
                if (s instanceof String && home.has((String) s)) { alreadyOnHome(); return false; } // from the app list
                String in;
                if (s instanceof String[]) { String[] p = (String[]) s; home.takeOut(p[0], p[1]); in = p[1]; } // out of a folder
                else in = s instanceof Integer ? home.cells[(Integer) s] : (String) s;
                String t = home.cells[cell];
                if (!home.folders.containsKey(in) && !free(cell) && !in.equals(t)) { // app onto an app or folder: group them
                    HomeStore.Folder f2 = home.folders.get(t);
                    if (f2 == null) f2 = home.makeFolder(cell);
                    if (!f2.apps.contains(in)) f2.apps.add(in);
                    if (s instanceof Integer) home.cells[(Integer) s] = null;
                } else if (s instanceof Integer) { // folder moved, or dropped in place: swap with the target cell
                    int from = (Integer) s; home.cells[cell] = home.cells[from]; home.cells[from] = t;
                } else if (free(cell)) home.cells[cell] = in;
                else return false; // cell taken, new shortcut is not placed
                home.save(); return true;
        }
        return true;
    }

    /** Outlines where the drag would land: the hovered cell, or the dragged widget's whole area, red and more filled if another widget is in the way. */
    private void showFootprint(View f, int cell, Object s) {
        View a = f, b = f;
        boolean ok = true;
        if (s instanceof int[]) {
            if (cell >= home.grid) return; // widgets never go in the dock
            int[] w = (int[]) s; int to = widgetTarget(w, cell);
            a = cellView(to); b = cellView(to + (w[3] - 1) * home.cols + w[2] - 1);
            for (int r = 0; r < w[3]; r++) for (int c = 0; c < w[2]; c++) { int[] o = home.widgetAt(to + r * home.cols + c); ok &= o == null || o == w; }
        }
        View p = cell < home.grid ? pager : dock; // the page under the finger fills the pager
        footprint.setBackground(ok ? Hud.frame(this, theme.accent, Theme.alpha(theme.accent, 0x33)) : Hud.frame(this, IconRenderer.RED, Theme.alpha(IconRenderer.RED, 0x99)));
        footprint.setX(p.getX() + a.getLeft()); footprint.setY(p.getY() + p.getPivotY() * (1 - p.getScaleY()) + a.getTop() * p.getScaleY()); // the grid is squeezed while the Remove bar shows
        footprint.getLayoutParams().width = b.getRight() - a.getLeft(); footprint.getLayoutParams().height = Math.round((b.getBottom() - a.getTop()) * p.getScaleY());
        footprint.requestLayout(); footprint.setVisibility(View.VISIBLE);
    }

    /** Top-left cell a dragged widget lands on, clamped so a drop near an edge snaps into the grid instead of failing. */
    private int widgetTarget(int[] w, int cell) {
        int row = Math.max(0, Math.min(home.rows - w[3], cell / home.cols % home.rows - dragOffset / home.cols));
        int col = Math.max(0, Math.min(home.cols - w[2], cell % home.cols - dragOffset % home.cols));
        return cell / home.pageCells() * home.pageCells() + row * home.cols + col;
    }

    /** Moves a dragged widget so the cell it was grabbed by lands on the drop cell; dropping it in place opens its menu. */
    private boolean dropWidget(int[] w, int cell) {
        if (cell >= home.grid) return false;
        int to = widgetTarget(w, cell), row = to / home.cols, col = to % home.cols;
        if (to == w[1]) { pager.post(() -> widgetMenu(w, widgets.getAppWidgetInfo(w[0]))); return false; }
        // icons under the new spot move to the nearest free cells; other widgets are never moved
        List<Integer> bumped = new ArrayList<>(), spots = new ArrayList<>();
        for (int i = 0; i < home.grid; i++) {
            int r = i / home.cols - row, c = i % home.cols - col; int[] o = home.widgetAt(i);
            boolean inside = r >= 0 && r < w[3] && c >= 0 && c < w[2];
            if (inside && o != null && o != w) { noRoom(); return false; }
            if (inside && !free(i)) bumped.add(i);
            else if (!inside && (o == null || o == w) && free(i)) spots.add(i);
        }
        if (bumped.size() > spots.size()) { noRoom(); return false; }
        for (int b : bumped) {
            Integer best = null;
            for (Integer sp : spots) if (best == null || dist(sp, b) < dist(best, b)) best = sp;
            home.cells[best] = home.cells[b]; home.cells[b] = null; spots.remove(best);
        }
        w[1] = to; cover(w); home.save(); return true;
    }
    private int dist(int a, int b) {
        int r = a / home.cols - b / home.cols, c = a % home.cols - b % home.cols;
        return r * r + c * c + (a / home.pageCells() == b / home.pageCells() ? 0 : 10000); // any spot on the same page is nearer
    }
    private void alreadyOnHome() { Toast.makeText(this, "Already on home", Toast.LENGTH_SHORT).show(); }
    private void noRoom() { Toast.makeText(this, "No room there", Toast.LENGTH_SHORT).show(); }

    /** A missing app's cell is kept (it may come back) but shown empty, so it can be reused. */
    private boolean free(int cell) {
        String k = home.cells[cell];
        return k == null || !repo.byKey.containsKey(k) && !home.folders.containsKey(k);
    }

    private boolean fits(int cell, int w, int h, int[] ignore) {
        int row = cell / home.cols, col = cell % home.cols;
        if (col + w > home.cols || row % home.rows + h > home.rows) return false;
        for (int r = row; r < row + h; r++)
            for (int c = col; c < col + w; c++) {
                int i = r * home.cols + c; int[] o = home.widgetAt(i);
                if (!free(i) || (o != null && o != ignore)) return false;
            }
        return true;
    }

    private void homeMenu(int cell) {
        did(Tutorial.HOLD);
        java.util.Map<String, Runnable> items = new java.util.LinkedHashMap<>();
        items.put("Add widget", () -> pickWidget(cell));
        items.put("Wallpaper", this::pickWallpaper);
        items.put("Settings", () -> startActivity(new Intent(this, SettingsActivity.class)));
        items.put("Add page", this::addPage);
        if (home.pages > 1) items.put("Remove this page", () -> removePage(cell / home.pageCells()));
        if (Loadouts.list(this, home.loadout).size() > 1) items.put("Switch loadout", this::pickLoadout);
        String[] names = items.keySet().toArray(new String[0]);
        show(Hud.dialog(this).setItems(names, (d, w) -> items.get(names[w]).run()));
    }

    private void pickWallpaper() {
        try { startActivity(Intent.createChooser(new Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper")); }
        catch (android.content.ActivityNotFoundException e) { Toast.makeText(this, "No app to pick a wallpaper with", Toast.LENGTH_SHORT).show(); }
    }

    private void addPage() {
        if (home.pages == HomeStore.MAX_PAGES) { Toast.makeText(this, "No more than " + HomeStore.MAX_PAGES + " pages", Toast.LENGTH_SHORT).show(); return; }
        home.addPage(); home.save(); buildGrid();
        pager.post(() -> pager.go(home.pages - 1)); // after the new page is laid out
    }

    private void removePage(int page) {
        if (home.pages == 1 || page >= home.pages) return; // a fast second tap: the page is gone already
        for (int i = page * home.pageCells(); i < (page + 1) * home.pageCells(); i++)
            if (!free(i) || home.widgetAt(i) != null) { Toast.makeText(this, "Move or remove everything on this page first", Toast.LENGTH_SHORT).show(); return; }
        home.removePage(page); home.save(); buildGrid();
    }

    // ---- loadouts ----

    private void pickLoadout() {
        List<JSONObject> l = Loadouts.list(this, home.loadout);
        String[] names = new String[l.size()];
        for (int i = 0; i < names.length; i++) names[i] = l.get(i).optString("name");
        show(Hud.dialog(this).setTitle("Switch loadout").setSingleChoiceItems(names, l.indexOf(Loadouts.find(l, home.loadout)), (d, i) -> { d.dismiss(); switchLoadout(l.get(i).optString("id")); }));
    }

    private void switchLoadout(String id) {
        if (!Loadouts.switchTo(this, id)) { Toast.makeText(this, "Could not switch, nothing was changed", Toast.LENGTH_SHORT).show(); return; }
        showLoadout(id);
        if (home.stale()) recreate();
    }
    private void showLoadout(String id) { Toast.makeText(this, "Loadout: " + Loadouts.find(Loadouts.list(this, id), id).optString("name"), Toast.LENGTH_SHORT).show(); }

    /** Switches to a loadout whose time or charger event has come, unless the user is in the middle of something; then a later call does. True if the activity is being recreated for it. */
    private boolean autoLoadout() {
        if (dragging || menu != null || drawerOpen || folderKey != null || pending != null || imageFor != null || reading > 0 || dialog != null && dialog.isShowing()) return false;
        Intent b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)); // sticky: the state right now
        if (!Loadouts.auto(this, home.loadout, b != null && b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0)) return false;
        showLoadout(new HomeStore(this).loadout);
        recreate();
        return true;
    }

    // ---- widgets ----

    /** Frees a widget taken off this home screen, unless another loadout still shows it. */
    private void release(int id) { if (!Loadouts.widgetIds(this, home.loadout).contains(id)) host.deleteAppWidgetId(id); }

    private void pickWidget(int cell) {
        android.content.pm.PackageManager pm = getPackageManager();
        java.util.Map<String, String> apps = new java.util.HashMap<>(); // package to app name
        List<AppWidgetProviderInfo> ps = new ArrayList<>(widgets.getInstalledProviders());
        for (AppWidgetProviderInfo p : ps) apps.computeIfAbsent(p.provider.getPackageName(), k -> p.getActivityInfo().applicationInfo.loadLabel(pm).toString());
        // Katana's own widgets first, then the rest by app and name
        ps.sort(java.util.Comparator.<AppWidgetProviderInfo, Boolean>comparing(p -> !getPackageName().equals(p.provider.getPackageName()))
                .thenComparing(p -> apps.get(p.provider.getPackageName()), String.CASE_INSENSITIVE_ORDER).thenComparing(p -> p.provider.getPackageName())
                .thenComparing(p -> p.loadLabel(pm), String.CASE_INSENSITIVE_ORDER));
        String[] names = new String[ps.size()], subs = new String[names.length], same = new String[names.length], classes = new String[names.length];
        for (int i = 0; i < names.length; i++) {
            AppWidgetProviderInfo p = ps.get(i);
            int[] s = cellSize(p);
            CharSequence about = p.loadDescription(this);
            names[i] = p.loadLabel(pm); subs[i] = s[0] + "x" + s[1] + (TextUtils.isEmpty(about) ? "" : ", " + about);
            same[i] = p.provider.getPackageName() + names[i] + subs[i]; classes[i] = p.provider.getShortClassName().replaceAll(".*[.$]", "");
        }
        String[] hints = Picker.hints(same, classes);
        List<Picker.Row> rows = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            AppWidgetProviderInfo p = ps.get(i);
            String pkg = p.provider.getPackageName();
            if (i == 0 || !pkg.equals(ps.get(i - 1).provider.getPackageName())) rows.add(new Picker.Row(apps.get(pkg), () -> p.getActivityInfo().applicationInfo.loadIcon(pm)));
            rows.add(new Picker.Row(names[i], subs[i] + (hints[i] == null ? "" : ", " + hints[i]), apps.get(pkg) + " " + names[i], false, () -> preview(p), () -> addWidget(p, cell)));
        }
        Picker.show(this, null, "Search widgets", "No widgets found", 104, 72, rows, this::show);
    }

    /** Picture of a widget: its app's image, else its preview layout or, for a HUD widget, the widget itself; else the app icon. Off the main thread. */
    private Drawable preview(AppWidgetProviderInfo p) {
        try {
            Drawable d = p.loadPreviewImage(this, 0);
            if (d != null) return d;
            int[] s = cellSize(p);
            int w = pager.getWidth() / home.cols * s[0], h = pager.getHeight() / home.rows * s[1];
            float density = getResources().getDisplayMetrics().density;
            android.widget.RemoteViews r = HudWidget.preview(this, p.provider, Math.round(w / density), Math.round(h / density));
            if (r == null && p.previewLayout != 0) r = new android.widget.RemoteViews(p.provider.getPackageName(), p.previewLayout);
            if (r != null) {
                FrameLayout f = new FrameLayout(this);
                View v = r.apply(getApplicationContext(), f);
                f.addView(v); tick(v);
                f.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
                f.layout(0, 0, w, h);
                android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(w / 2, h / 2, android.graphics.Bitmap.Config.ARGB_8888); // still larger than it is shown
                android.graphics.Canvas c = new android.graphics.Canvas(b);
                c.scale(0.5f, 0.5f); f.draw(c);
                return new android.graphics.drawable.BitmapDrawable(getResources(), b);
            }
        } catch (RuntimeException e) { } // a layout that can't be drawn outside a window
        return p.getActivityInfo().applicationInfo.loadIcon(getPackageManager());
    }

    /** Sets the time on the clocks in v, which they otherwise do only in a window. */
    private static void tick(View v) {
        if (v instanceof android.widget.TextClock) ((android.widget.TextClock) v).refreshTime();
        else if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) tick(((ViewGroup) v).getChildAt(i));
    }

    /** Default size in cells: the provider's target size, else enough cells for its minimum size. */
    private int[] cellSize(AppWidgetProviderInfo p) {
        float cw = Math.max(1, pager.getWidth() - dp(16)) / (float) home.cols; // less the page's padding
        float ch = Math.max(1, pager.getHeight() - dp(8)) / (float) home.rows;
        int w = p.targetCellWidth > 0 ? p.targetCellWidth : (int) Math.ceil(p.minWidth / cw);
        int h = p.targetCellHeight > 0 ? p.targetCellHeight : (int) Math.ceil(p.minHeight / ch);
        return new int[] { Math.max(1, Math.min(w, home.cols)), Math.max(1, Math.min(h, home.rows)) };
    }

    private void addWidget(AppWidgetProviderInfo p, int cell) {
        int[] s = cellSize(p);
        // nearest free spot to the pressed cell, so a wide widget pressed near the right edge still fits
        int want = cell / home.pageCells() * home.pageCells() + Math.min(cell / home.cols % home.rows, home.rows - s[1]) * home.cols + Math.min(cell % home.cols, home.cols - s[0]);
        int at = -1;
        for (int i = 0; i < home.grid; i++) if (fits(i, s[0], s[1], null) && (at < 0 || dist(i, want) < dist(at, want))) at = i;
        if (at < 0 && home.pages < HomeStore.MAX_PAGES) at = home.grid; // start of a new page, which placePending adds
        if (at < 0) { Toast.makeText(this, "No room for a " + s[0] + "x" + s[1] + " widget", Toast.LENGTH_SHORT).show(); return; }
        int id = host.allocateAppWidgetId();
        pending = new int[] { id, at, s[0], s[1] };
        if (widgets.bindAppWidgetIdIfAllowed(id, p.getProfile(), p.provider, null)) configure();
        else startActivityForResult(new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, p.provider)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, p.getProfile()), REQ_BIND);
    }

    private void configure() {
        AppWidgetProviderInfo p = widgets.getAppWidgetInfo(pending[0]);
        if (p != null && p.configure != null && (p.widgetFeatures & AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL) == 0)
            host.startAppWidgetConfigureActivityForResult(this, pending[0], 0, REQ_CONFIG, null);
        else placePending();
    }

    @Override protected void onSaveInstanceState(Bundle o) {
        super.onSaveInstanceState(o);
        if (pending != null) o.putIntArray("pending", pending);
        o.putString("imageFor", imageFor);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_IMAGE) {
            if (res == RESULT_OK && data != null && data.getData() != null && imageFor != null) readImage(imageFor, data.getData());
            imageFor = null; return;
        }
        if (pending == null || (req != REQ_BIND && req != REQ_CONFIG)) return;
        if (res != RESULT_OK) { host.deleteAppWidgetId(pending[0]); pending = null; }
        else if (req == REQ_BIND) configure();
        else placePending();
    }

    private void placePending() {
        int[] w = pending; pending = null;
        if (w[1] >= home.grid) { w[1] = home.grid; home.addPage(); } // only now, so a cancelled widget leaves no empty page
        if (!fits(w[1], w[2], w[3], null)) { host.deleteAppWidgetId(w[0]); return; } // grid changed meanwhile
        cover(w); home.widgets.add(w); home.save(); buildGrid();
        pager.post(() -> pager.go(w[1] / home.pageCells())); // it may have landed on another page
    }

    /** Drops hidden missing-app keys under a widget, so a reinstalled app never ends up stuck beneath it. */
    private void cover(int[] w) {
        for (int r = 0; r < w[3]; r++) for (int c = 0; c < w[2]; c++) home.cells[w[1] + r * home.cols + c] = null;
    }

    private View widgetView(int[] w, AppWidgetProviderInfo info) {
        AppWidgetHostView v = host.createView(this, w[0], info);
        // intercepts a long press anywhere on the widget, even over its clickable children
        FrameLayout wrap = new FrameLayout(this) {
            boolean longPressed; float x, y;
            final Runnable press = () -> { // long press picks the widget up; dropping it in place opens its menu
                longPressed = true; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                int grabbed = Math.min(w[3] - 1, (int) (y * w[3] / getHeight())) * home.cols + Math.min(w[2] - 1, (int) (x * w[2] / getWidth()));
                boolean started = startDragAndDrop(ClipData.newPlainText("widget", String.valueOf(w[0])), new View.DragShadowBuilder(this) {
                    @Override public void onProvideShadowMetrics(Point size, Point touch) { // shadow stays where it was grabbed, matching dragOffset
                        super.onProvideShadowMetrics(size, touch); touch.set((int) x, (int) y);
                    }
                }, w, 0);
                if (started) { dragOffset = grabbed; setVisibility(View.INVISIBLE); } // fails while another finger drags; only the end of a drag shows it again
            };
            @Override public boolean onInterceptTouchEvent(MotionEvent e) { track(e); return longPressed; } // after a long press the widget gets CANCEL, not a click
            @Override public boolean onTouchEvent(MotionEvent e) { track(e); return true; } // keeps the stream when no widget child takes the touch
            void track(MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN: longPressed = false; x = e.getX(); y = e.getY(); postDelayed(press, ViewConfiguration.getLongPressTimeout()); break;
                    case MotionEvent.ACTION_MOVE: if (Math.hypot(e.getX() - x, e.getY() - y) > ViewConfiguration.get(getContext()).getScaledTouchSlop()) removeCallbacks(press); break;
                    case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL: removeCallbacks(press); break;
                }
            }
        };
        wrap.addView(v, new FrameLayout.LayoutParams(-1, -1));
        wrap.addOnLayoutChangeListener((x, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l == or - ol && b - t == ob - ot) return;
            float d = getResources().getDisplayMetrics().density;
            v.updateAppWidgetSize(new Bundle(), Collections.singletonList(new SizeF((r - l) / d, (b - t) / d)));
        });
        return wrap;
    }

    private void widgetMenu(int[] w, AppWidgetProviderInfo info) {
        if (info == null) return; // provider uninstalled during the drag; the rebuild drops the widget
        boolean hz = (info.resizeMode & AppWidgetProviderInfo.RESIZE_HORIZONTAL) != 0, vt = (info.resizeMode & AppWidgetProviderInfo.RESIZE_VERTICAL) != 0;
        List<int[]> sizes = new ArrayList<>();
        for (int h = 1; h <= home.rows; h++)
            for (int c = 1; c <= home.cols; c++)
                if ((hz || c == w[2]) && (vt || h == w[3]) && (c != w[2] || h != w[3]) && fits(w[1], c, h, w)) sizes.add(new int[] { c, h });
        int first = HudWidget.kind(this, w[0]) >= 0 ? 2 : 1; // HUD widgets get Style after Remove
        String[] items = new String[sizes.size() + first];
        items[0] = "Remove";
        if (first == 2) items[1] = "Style";
        for (int i = 0; i < sizes.size(); i++) items[i + first] = "Resize to " + sizes.get(i)[0] + "x" + sizes.get(i)[1];
        show(Hud.dialog(this)
                .setTitle(info.loadLabel(getPackageManager()) + " (" + w[2] + "x" + w[3] + ")")
                .setItems(items, (d, i) -> {
                    if (i == 0) { home.widgets.remove(w); release(w[0]); }
                    else if (i < first) { HudWidget.style(this, w[0]); return; }
                    else { w[2] = sizes.get(i - first)[0]; w[3] = sizes.get(i - first)[1]; cover(w); }
                    home.save(); buildGrid();
                }));
    }

    // ---- app menu ----

    /** Shortcuts, then add/remove, swipe action (home icons only), customize, sheathe, daily limit, app info and uninstall. unpin takes the app off home or out of its folder; null in the app list. Moving the finger closes the menu and runs dragIt. */
    private void appMenu(View v, AppRepo.App a, Runnable unpin, Runnable dragIt) {
        LinearLayout items = menuItems();
        int dpi = getResources().getDisplayMetrics().densityDpi;
        for (ShortcutInfo s : repo.shortcuts(a)) menuItem(items, s.getShortLabel(), repo.shortcutIcon(s, dpi), () -> { guard(a.key, () -> repo.startShortcut(s, v)); closeAll(); });
        if (unpin == null) {
            menuItem(items, "Add to home", null, () -> addToHome(a));
            menuItem(items, "Hide from app list", null, () -> { AppRepo.hide(this, a.key, true); filter(); Toast.makeText(this, "Hidden, undo in Settings > Home screen > Hidden apps", Toast.LENGTH_SHORT).show(); });
        } else menuItem(items, "Remove", null, () -> {
            String k = folderKey;
            unpin.run(); home.save(); buildGrid(); closeAll();
            if (k != null && home.folders.containsKey(k)) openFolder(k); // show what is left
        });
        if (v.getTag() != null) {
            String now = home.swipes.get(a.key), label = now == null ? "Not set" : SettingsActivity.actionLabel(this, repo, home, now);
            menuItem(items, "Swipe down: " + (label == null ? "Unavailable" : label), null, () -> SettingsActivity.pickAction(this, repo, home, "Swipe down on " + a.label, now, this::show, s -> {
                if (s == null) home.swipes.remove(a.key); else home.swipes.put(a.key, s);
                home.save();
            }));
        }
        menuItem(items, "Customize", null, () -> customize(a.key));
        Integer saved = Sheath.get(this, a.key);
        boolean sheathed = Sheath.sheathed(saved);
        int limit = Sheath.limit(saved);
        menuItem(items, sheathed ? "Unsheathe" : "Sheathe", null, () -> sheathe(a, !sheathed));
        menuItem(items, "Daily limit" + (limit == 0 ? "" : ": " + limit + " min" + (Sheath.access(this) ? "" : ", needs usage access")), null, () -> limitMenu(a));
        menuItem(items, "App info", null, () -> { repo.appInfo(a, v); closeAll(); });
        if ((a.info.getApplicationInfo().flags & ApplicationInfo.FLAG_SYSTEM) == 0) menuItem(items, "Uninstall", null, () -> {
            startActivity(new Intent(Intent.ACTION_DELETE, Uri.fromParts("package", a.info.getComponentName().getPackageName(), null)));
            closeAll();
        });
        openMenu(v, a.label, a.key, items, dragIt);
    }

    /** Open, rename and remove. Moving the finger drags the folder, like an app. */
    private void folderMenu(View v, String key, int cell) {
        HomeStore.Folder f = home.folders.get(key);
        LinearLayout items = menuItems();
        menuItem(items, "Open", null, () -> openFolder(key));
        menuItem(items, "Rename", null, () -> show(Hud.ask(this, "Rename folder", null, f.name, "Name", s -> {
            if (s.isEmpty() || home.folders.get(key) != f) return;
            f.name = s; home.save(); buildGrid();
        })));
        menuItem(items, "Remove", null, () -> show(Hud.dialog(this).setMessage("Remove " + f.name + " from the home screen? Its apps stay in the app list.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Remove", (d, w) -> { if (key.equals(home.cells[cell])) { home.clear(cell); home.save(); buildGrid(); } })));
        openMenu(v, f.name, null, items, () -> dragIcon(v, cell));
    }

    private LinearLayout menuItems() {
        LinearLayout items = new LinearLayout(this);
        items.setOrientation(LinearLayout.VERTICAL);
        return items;
    }

    /** Shows the rows made with menuItem in a menu at the icon v, named title for screen readers. app: see Slash.play. */
    private void openMenu(View v, String title, String app, LinearLayout items, Runnable dragIt) {
        v.getParent().requestDisallowInterceptTouchEvent(true); // keep the finger's moves coming to the icon, not to a scrolling list
        if (menu != null) menu.dismiss(); // two fingers can long-press two icons at once
        did(Tutorial.HOLD);
        android.widget.ScrollView box = new android.widget.ScrollView(this);
        box.addView(items);
        box.setPadding(dp(2), dp(8), dp(2), dp(8)); // rows scroll inside the frame, clear of its corners
        box.setAccessibilityPaneTitle("Menu for " + title);
        box.measure(View.MeasureSpec.makeMeasureSpec(Math.min(dp(320), getWindow().getDecorView().getWidth() - dp(32)), View.MeasureSpec.AT_MOST), View.MeasureSpec.UNSPECIFIED);
        PopupWindow m = new PopupWindow(box, box.getMeasuredWidth(), 0, true);
        m.setBackgroundDrawable(Hud.frame(this, theme.accent, 0xF20D0E14)); // like Hud.show
        m.setInputMethodMode(PopupWindow.INPUT_METHOD_NOT_NEEDED); // leaves the keyboard of the app list search open
        m.setHeight(Math.min(box.getMeasuredHeight(), m.getMaxAvailableHeight(v)));
        View.OnAttachStateChangeListener gone = new View.OnAttachStateChangeListener() { // a rebuilt grid may hold something else in this cell
            @Override public void onViewAttachedToWindow(View x) { }
            @Override public void onViewDetachedFromWindow(View x) { m.dismiss(); }
        };
        v.addOnAttachStateChangeListener(gone);
        m.setOnDismissListener(() -> { v.removeOnAttachStateChangeListener(gone); if (menu == m) menu = null; });
        menu = m; menuOwner = v; menuDrag = dragIt;
        m.showAsDropDown(v);
        slashMenu(v, app, false);
    }

    /** Adds a row to an app or folder menu; its label wraps. icon may be null. */
    private void menuItem(LinearLayout items, CharSequence label, Drawable icon, Runnable action) {
        TextView t = new TextView(this);
        t.setText(label); t.setTextColor(Color.WHITE); t.setTextSize(16); t.setGravity(Gravity.CENTER_VERTICAL);
        t.setMinHeight(dp(48)); t.setPadding(dp(18), dp(8), dp(18), dp(8));
        if (icon != null) { icon.setBounds(0, 0, dp(24), dp(24)); t.setCompoundDrawablesRelative(icon, null, null, null); t.setCompoundDrawablePadding(dp(12)); }
        android.util.TypedValue ripple = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true);
        t.setBackgroundResource(ripple.resourceId);
        t.setOnClickListener(x -> {
            if (menu == null) return; // another finger already picked an item
            menu.dismiss(); action.run();
        });
        items.addView(t, new LinearLayout.LayoutParams(-1, -2));
    }
    private void closeAll() { showDrawer(false); closeFolder(); }

    /** Dialog with the app's own name, image, border, glow and slash style; opens again after each change. */
    private void customize(String key) {
        AppRepo.App a = repo.byKey.get(key);
        if (a == null) return; // uninstalled meanwhile
        JSONObject c = a.custom;
        boolean image = c.has(Custom.IMAGE);
        Integer border = c.has(Custom.BORDER) ? c.optInt(Custom.BORDER) : null, glow = c.has(Custom.GLOW) ? c.optInt(Custom.GLOW) : null;
        String[] items = { "Name: " + a.label, "Image: " + (image ? "Custom" : "App icon"), "Border: " + (border == null ? "Same as other apps" : IconRenderer.STYLES[border]), "Glow: " + (glow == null ? "None" : Hud.colorName(glow)), "Slash" };
        AlertDialog.Builder b = Hud.dialog(this).setTitle("Customize " + a.label).setNegativeButton("Close", null).setItems(items, (d, i) -> {
            if (i == 0) {
                String own = a.info.getLabel().toString();
                show(resettable(Hud.ask(this, "Name", null, a.label, "Name", s -> setCustom(key, Custom.NAME, s.isEmpty() || s.equals(own) ? null : s)), a, Custom.NAME));
            } else if (i == 1) {
                if (image) show(resettable(Hud.dialog(this).setMessage("Use another image for " + a.label + "?").setNegativeButton("Cancel", null).setPositiveButton("Choose image", (x, w) -> pickImage(key)), a, Custom.IMAGE));
                else pickImage(key);
            } else if (i == 2) show(resettable(Hud.dialog(this).setTitle("Border").setSingleChoiceItems(IconRenderer.STYLES, border == null ? -1 : border, (x, w) -> { x.dismiss(); setCustom(key, Custom.BORDER, w); }), a, Custom.BORDER));
            else if (i == 4) slashStyle(key);
            else show(resettable(Hud.pickColor(this, "Glow", null, glow, null, this::show, v -> setCustom(key, Custom.GLOW, v)), a, Custom.GLOW));
        });
        if (c.length() > 0) b.setNeutralButton("Reset all", (d, i) -> setCustom(key, null, null));
        show(b);
    }
    /** Dialog with the app's own slash style. It opens with that slash, also after each change, as the preview. */
    private void slashStyle(String key) {
        AppRepo.App a = repo.byKey.get(key);
        if (a == null) return; // uninstalled meanwhile
        JSONObject c = a.custom;
        String same = "Same as other apps";
        Integer color = c.has(Slash.COLOR) ? c.optInt(Slash.COLOR) : null;
        String[] fields = { Slash.ANGLE, Slash.SPARKS, Slash.HAPTICS, Slash.SOUND }, titles = { "Angle", "Sparks", "Haptics", "Sound" }, offOn = { "Off", "On" };
        String[][] names = { Slash.ANGLES, Slash.AMOUNTS, offOn, offOn };
        int[] at = new int[fields.length]; // -1: same as other apps
        String[] items = new String[fields.length + 2];
        items[0] = "Color: " + (color == null ? same : Hud.colorName(color));
        for (int i = 0; i < fields.length; i++) {
            at[i] = !c.has(fields[i]) ? -1 : names[i] == offOn ? (c.optBoolean(fields[i]) ? 1 : 0) : c.optInt(fields[i]);
            items[i + 1] = titles[i] + ": " + (at[i] < 0 ? same : names[i][at[i]]);
        }
        items[fields.length + 1] = "Preview";
        AlertDialog d = show(Hud.dialog(this).setTitle("Slash for " + a.label).setNegativeButton("Back", (x, w) -> customize(key)).setItems(items, (x, i) -> {
            if (i > fields.length) { slashStyle(key); return; }
            if (i == 0) {
                show(Hud.pickColor(this, "Slash color", null, color, null, this::show, v -> setSlash(key, Slash.COLOR, v))
                        .setNeutralButton(same, (y, w) -> setSlash(key, Slash.COLOR, null)));
                return;
            }
            int f = i - 1;
            List<String> choices = new ArrayList<>(Arrays.asList(names[f])); choices.add(0, same);
            show(Hud.dialog(this).setTitle(titles[f]).setSingleChoiceItems(choices.toArray(new String[0]), at[f] + 1, (y, w) -> {
                y.dismiss();
                setSlash(key, fields[f], w == 0 ? null : names[f] == offOn ? (Object) (w == 2) : (Object) (w - 1));
            }));
        }));
        Slash.play(d.getWindow().getDecorView(), key, Slash.ms(this), true, null); // in place of the dialog's usual slash
    }
    private void setSlash(String key, String field, Object value) { Custom.set(this, key, field, value); repo.load(); redraw(); slashStyle(key); }
    private AlertDialog.Builder resettable(AlertDialog.Builder b, AppRepo.App a, String field) {
        return a.custom.has(field) ? b.setNeutralButton("Reset", (d, i) -> setCustom(a.key, field, null)) : b;
    }
    private void setCustom(String key, String field, Object value) { Custom.set(this, key, field, value); customized(key); }
    private void customized(String key) { repo.load(); redraw(); customize(key); }

    private void pickImage(String key) {
        imageFor = key;
        try { startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), REQ_IMAGE); }
        catch (android.content.ActivityNotFoundException e) { imageFor = null; Toast.makeText(this, "No app to pick an image with", Toast.LENGTH_SHORT).show(); }
    }
    private void readImage(String key, Uri u) {
        reading++;
        new Thread(() -> {
            android.graphics.Bitmap b = null;
            try { b = Custom.read(this, u); } catch (Exception | OutOfMemoryError e) {} // not an image, or the app behind it failed
            android.graphics.Bitmap r = b;
            runOnUiThread(() -> {
                reading--;
                try {
                    if (r == null) throw new java.io.IOException();
                    Custom.setImage(this, key, r);
                    if (!isDestroyed()) customized(key); // shortcut: if the launcher was rebuilt during the read, the image first shows on its next rebuild
                } catch (java.io.IOException e) { Toast.makeText(this, "Could not use that image", Toast.LENGTH_SHORT).show(); }
            });
        }).start();
    }

    /** Puts the app in the first free cell, from the page last looked at on; a full home screen gets a new page. */
    private void addToHome(AppRepo.App a) {
        if (home.has(a.key)) { alreadyOnHome(); return; }
        int at = -1;
        for (int k = 0; k < home.grid && at < 0; k++) {
            int i = (pager.page() * home.pageCells() + k) % home.grid;
            if (free(i) && home.widgetAt(i) == null) at = i;
        }
        if (at < 0) {
            if (home.pages == HomeStore.MAX_PAGES) { noRoom(); return; }
            at = home.grid; home.addPage();
        }
        int page = at / home.pageCells();
        home.cells[at] = a.key; home.save(); buildGrid();
        pager.post(() -> pager.go(page)); // after a new page is laid out
        Toast.makeText(this, home.pages > 1 ? "Added to home, page " + (page + 1) : "Added to home", Toast.LENGTH_SHORT).show();
    }

    private boolean drag(View v, Object state) {
        return v.startDragAndDrop(ClipData.newPlainText("app", String.valueOf(state)), new View.DragShadowBuilder(v), state, 0);
    }

    /** Drags an icon off its cell, which looks empty meanwhile. */
    private void dragIcon(View v, int cell) { if (drag(v, cell)) v.setVisibility(View.INVISIBLE); }

    private View item() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL); l.setGravity(Gravity.CENTER_HORIZONTAL);
        l.setOnTouchListener((x, e) -> { // after a long press, moving past the touch slop swaps the app menu for a drag
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { downX = e.getRawX(); downY = e.getRawY(); downApp = (String) x.getTag(); }
            else if (e.getActionMasked() == MotionEvent.ACTION_MOVE && menu != null && menuOwner == x
                    && Math.hypot(e.getRawX() - downX, e.getRawY() - downY) > ViewConfiguration.get(this).getScaledTouchSlop()) {
                Runnable d = menuDrag; menu.dismiss(); d.run();
            }
            return false;
        });
        l.addView(new ImageView(this), new LinearLayout.LayoutParams(dp(icon), dp(icon)));
        TextView t = new TextView(this);
        t.setTextColor(Color.WHITE); t.setTextSize(11); t.setLetterSpacing(-0.05f); t.setShadowLayer(4, 0, 1, 0xFF0D0E14); // the mono font runs wide; this keeps a gap between neighbours
        t.setSingleLine(); t.setEllipsize(TextUtils.TruncateAt.END); t.setGravity(Gravity.CENTER);
        l.addView(t, new LinearLayout.LayoutParams(dp(labelDp), -2));
        return l;
    }
    /** Two label lines at large font sizes, where rows can grow; home cells can't. Always two, as GridView needs equal heights in a row. */
    private void wrapLabel(View v) {
        if (getResources().getConfiguration().fontScale < 1.3f) return;
        TextView t = (TextView) ((LinearLayout) v).getChildAt(1);
        t.setSingleLine(false); t.setLines(2); t.setEllipsize(TextUtils.TruncateAt.END); t.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        t.getLayoutParams().width = dp(Math.max(labelDp, (getResources().getConfiguration().screenWidthDp - 56) / Math.max(4, home.cols) - 2)); // the whole column; 56dp for the letter rail or the folder's edges
    }

    private void bind(View v, AppRepo.App a) {
        LinearLayout l = (LinearLayout) v;
        icons.bind(a, (ImageView) l.getChildAt(0));
        ((TextView) l.getChildAt(1)).setText(a.label);
        dim((ImageView) l.getChildAt(0), a.key);
        v.setContentDescription(Sheath.sheathed(Sheath.get(this, a.key)) ? a.label + ", sheathed" : a.label);
        dot(l.getChildAt(0), Collections.singletonList(a.key));
    }

    /** Glow-colored dot on an icon (or folder tile) while one of these apps has a notification; kept current by Dots.onChange. */
    private void dot(View icon, List<String> keys) {
        dotted.put(icon, keys);
        boolean on = false;
        for (String k : keys) on |= repo.byKey.containsKey(k) && Dots.packages.contains(k.substring(0, k.indexOf('/')));
        if (on == (icon.getForeground() != null)) return;
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setShape(android.graphics.drawable.GradientDrawable.OVAL); d.setColor(theme.glow); d.setStroke(dp(2), 0xFF0D0E14); d.setSize(dp(14), dp(14));
        icon.setForegroundGravity(Gravity.TOP | Gravity.END);
        icon.setForeground(on ? d : null);
        ((View) icon.getParent()).setStateDescription(on ? "Has notifications" : null);
    }
    private int dp(int x) { return Math.round(x * getResources().getDisplayMetrics().density); }
}
