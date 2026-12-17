// Home screen: 5x6 grid of glass app shortcuts and hosted widgets over the wallpaper, a 4-slot dock, swipe-up app list; long-press drags icons, long-press empty space adds widgets.
package com.local.katana;
import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Point;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.SizeF;
import android.view.DragEvent;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
public class LauncherActivity extends Activity {
    private static final int HOST_ID = 1024, REQ_BIND = 1, REQ_CONFIG = 2;
    private AppRepo repo;
    private IconRenderer icons;
    private HomeStore home;
    private AppWidgetHost host;
    private AppWidgetManager widgets;
    private GridLayout grid;
    private LinearLayout dock;
    private GridView drawer;
    private TextView remove;
    private BaseAdapter drawerAdapter;
    private GestureDetector gestures;
    private int[] pending; // widget being bound/configured: {appWidgetId, cell, w, h}
    private boolean rebuildPosted;
    private int dragOffset; // cell grabbed within the dragged widget, as row * COLS + col

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        icons = new IconRenderer(this);
        home = new HomeStore(this);
        widgets = AppWidgetManager.getInstance(this);
        host = new AppWidgetHost(this, HOST_ID);
        if (b != null) pending = b.getIntArray("pending"); // recreated while a widget was being bound or configured
        for (int id : host.getAppWidgetIds()) { // free ids left by an interrupted add
            boolean used = pending != null && pending[0] == id;
            for (int[] w : home.widgets) used |= w[0] == id;
            if (!used) host.deleteAppWidgetId(id);
        }
        repo = new AppRepo(this, () -> { icons.clear(); drawerAdapter.notifyDataSetChanged(); buildGrid(); });

        FrameLayout root = new FrameLayout(this);
        FrameLayout desk = new FrameLayout(this); // home content, kept between the system bars
        root.addView(desk, new FrameLayout.LayoutParams(-1, -1));
        grid = new GridLayout(this);
        grid.setColumnCount(HomeStore.COLS); grid.setRowCount(HomeStore.ROWS);
        int pad = dp(8); grid.setPadding(pad, dp(8), pad, 0); // the Remove bar overlays the top row while dragging; drops on the rest of that row still land
        FrameLayout.LayoutParams gp = new FrameLayout.LayoutParams(-1, -1);
        gp.bottomMargin = dp(108); // room for the dock
        desk.addView(grid, gp);

        dock = new LinearLayout(this);
        dock.setBackgroundResource(R.drawable.bg_card);
        FrameLayout.LayoutParams kp = new FrameLayout.LayoutParams(-1, dp(88), Gravity.BOTTOM);
        kp.setMargins(dp(16), 0, dp(16), dp(12));
        desk.addView(dock, kp);

        remove = new TextView(this);
        remove.setText("Remove"); remove.setTextColor(0xFFFF2D8A); remove.setTextSize(16);
        remove.setGravity(Gravity.CENTER); remove.setBackgroundResource(R.drawable.bg_card);
        remove.setVisibility(View.GONE);
        remove.setOnDragListener((v, e) -> {
            Object s = e.getLocalState();
            if (e.getAction() == DragEvent.ACTION_DROP && s instanceof Integer) { home.cells[(Integer) s] = null; home.save(); }
            if (e.getAction() == DragEvent.ACTION_DROP && s instanceof int[]) { home.widgets.remove(s); host.deleteAppWidgetId(((int[]) s)[0]); home.save(); }
            return !(s instanceof String);
        });
        FrameLayout.LayoutParams rp = new FrameLayout.LayoutParams(-1, dp(56), Gravity.TOP);
        rp.setMargins(dp(24), dp(16), dp(24), 0);
        desk.addView(remove, rp);

        drawer = new GridView(this);
        drawer.setNumColumns(HomeStore.COLS);
        drawer.setVerticalSpacing(dp(12));
        drawer.setPadding(pad, dp(48), pad, dp(24)); drawer.setClipToPadding(false);
        drawer.setBackgroundColor(0xE60D0E14);
        drawer.setVisibility(View.GONE);
        drawerAdapter = new BaseAdapter() {
            @Override public int getCount() { return repo.apps.size(); }
            @Override public Object getItem(int i) { return repo.apps.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View v, ViewGroup p) {
                AppRepo.App a = repo.apps.get(i);
                if (v == null) v = item();
                bind(v, a);
                v.setOnClickListener(x -> { repo.launch(a, x); showDrawer(false); });
                v.setOnLongClickListener(x -> { drag(x, a.key); showDrawer(false); return true; });
                return v;
            }
        };
        drawer.setAdapter(drawerAdapter);
        root.addView(drawer, new FrameLayout.LayoutParams(-1, -1));
        root.setOnApplyWindowInsetsListener((v, in) -> {
            // without this the status bar swallows drops on Remove and the navigation bar covers the dock
            Insets bars = in.getInsets(WindowInsets.Type.systemBars());
            desk.setPadding(0, bars.top, 0, bars.bottom);
            drawer.setPadding(pad, dp(48) + bars.top, pad, dp(24) + bars.bottom);
            return in;
        });
        setContentView(root);
        buildGrid();

        gestures = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (Math.abs(vy) < Math.abs(vx) || Math.abs(vy) < 1500) return false;
                boolean open = drawer.getVisibility() == View.VISIBLE;
                if (!open && vy < 0) showDrawer(true);
                else if (open && vy > 0 && !drawer.canScrollVertically(-1)) showDrawer(false);
                else return false;
                return true;
            }
        });
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e) { gestures.onTouchEvent(e); return super.dispatchTouchEvent(e); }
    @Override public void onBackPressed() { showDrawer(false); } // home screen never finishes on back
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); showDrawer(false); }
    @Override protected void onStart() { super.onStart(); host.startListening(); }
    @Override protected void onStop() { host.stopListening(); super.onStop(); }
    @Override protected void onDestroy() { repo.close(); icons.close(); super.onDestroy(); }

    private void showDrawer(boolean show) {
        if (show) drawer.setSelection(0);
        drawer.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private void buildGrid() {
        grid.removeAllViews(); dock.removeAllViews();
        // every grid cell gets a view so rows and columns keep equal weight; cells under a widget stay inert
        for (int i = 0; i < HomeStore.GRID; i++) {
            FrameLayout f = new FrameLayout(this);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(GridLayout.spec(i / HomeStore.COLS, 1f), GridLayout.spec(i % HomeStore.COLS, 1f));
            lp.width = 0; lp.height = 0;
            grid.addView(f, lp);
            final int cell = i;
            if (home.widgetAt(i) == null) fillCell(f, i, false);
            else f.setOnDragListener((v, e) -> onCellDrag(f, cell, e)); // target for moving that widget by a few cells
        }
        for (int i = HomeStore.GRID; i < home.cells.length; i++) {
            FrameLayout f = new FrameLayout(this);
            dock.addView(f, new LinearLayout.LayoutParams(0, -1, 1f));
            fillCell(f, i, true);
        }
        for (int[] w : new ArrayList<>(home.widgets)) {
            AppWidgetProviderInfo info = widgets.getAppWidgetInfo(w[0]);
            if (info == null) { home.widgets.remove(w); host.deleteAppWidgetId(w[0]); home.save(); continue; } // provider uninstalled
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                    GridLayout.spec(w[1] / HomeStore.COLS, w[3], GridLayout.FILL), GridLayout.spec(w[1] % HomeStore.COLS, w[2], GridLayout.FILL));
            lp.width = 0; lp.height = 0;
            grid.addView(widgetView(w, info), lp);
        }
    }

    private void fillCell(FrameLayout f, int cell, boolean inDock) {
        AppRepo.App a = home.cells[cell] == null ? null : repo.byKey.get(home.cells[cell]);
        if (a != null) {
            View v = item(); bind(v, a);
            if (inDock) ((LinearLayout) v).getChildAt(1).setVisibility(View.GONE);
            v.setOnClickListener(x -> repo.launch(a, x));
            v.setOnLongClickListener(x -> { drag(x, cell); x.setVisibility(View.INVISIBLE); return true; });
            f.addView(v, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        }
        f.setOnDragListener((v, e) -> onCellDrag(f, cell, e));
        if (!inDock) f.setOnLongClickListener(x -> { homeMenu(cell); return true; }); // long-press empty space
    }

    private boolean onCellDrag(View f, int cell, DragEvent e) {
        Object s = e.getLocalState();
        switch (e.getAction()) {
            case DragEvent.ACTION_DRAG_STARTED: if (!(s instanceof String)) remove.setVisibility(View.VISIBLE); return true;
            case DragEvent.ACTION_DRAG_ENTERED: f.setBackgroundResource(R.drawable.bg_card); return true;
            case DragEvent.ACTION_DRAG_EXITED: f.setBackground(null); return true;
            case DragEvent.ACTION_DROP:
                if (s instanceof int[]) return dropWidget((int[]) s, cell);
                if (home.widgetAt(cell) != null) return false; // under a widget
                if (s instanceof Integer) { // move, swapping with whatever is in the target cell
                    int from = (Integer) s; String t = home.cells[cell]; home.cells[cell] = home.cells[from]; home.cells[from] = t;
                } else if (free(cell)) home.cells[cell] = (String) s;
                else return false; // cell taken, new shortcut is not placed
                home.save(); return true;
            case DragEvent.ACTION_DRAG_ENDED:
                // every cell gets this; rebuild once, after the current dispatch
                if (!rebuildPosted) {
                    rebuildPosted = true;
                    grid.post(() -> { rebuildPosted = false; remove.setVisibility(View.GONE); buildGrid(); });
                }
                return true;
        }
        return true;
    }

    /** Moves a dragged widget so the cell it was grabbed by lands on the drop cell; dropping it in place opens its menu. */
    private boolean dropWidget(int[] w, int cell) {
        if (cell >= HomeStore.GRID) return false;
        // clamp, so a drop near an edge snaps into the grid instead of failing
        int row = Math.max(0, Math.min(HomeStore.ROWS - w[3], cell / HomeStore.COLS - dragOffset / HomeStore.COLS));
        int col = Math.max(0, Math.min(HomeStore.COLS - w[2], cell % HomeStore.COLS - dragOffset % HomeStore.COLS));
        int to = row * HomeStore.COLS + col;
        if (to == w[1]) { grid.post(() -> widgetMenu(w, widgets.getAppWidgetInfo(w[0]))); return false; }
        // icons under the new spot move to the nearest free cells; other widgets are never moved
        List<Integer> bumped = new ArrayList<>(), spots = new ArrayList<>();
        for (int i = 0; i < HomeStore.GRID; i++) {
            int r = i / HomeStore.COLS - row, c = i % HomeStore.COLS - col; int[] o = home.widgetAt(i);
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
    private static int dist(int a, int b) {
        int r = a / HomeStore.COLS - b / HomeStore.COLS, c = a % HomeStore.COLS - b % HomeStore.COLS;
        return r * r + c * c;
    }
    private void noRoom() { Toast.makeText(this, "No room there", Toast.LENGTH_SHORT).show(); }

    /** A missing app's cell is kept (it may come back) but shown empty, so it can be reused. */
    private boolean free(int cell) { return home.cells[cell] == null || !repo.byKey.containsKey(home.cells[cell]); }

    private boolean fits(int cell, int w, int h, int[] ignore) {
        int row = cell / HomeStore.COLS, col = cell % HomeStore.COLS;
        if (col + w > HomeStore.COLS || row + h > HomeStore.ROWS) return false;
        for (int r = row; r < row + h; r++)
            for (int c = col; c < col + w; c++) {
                int i = r * HomeStore.COLS + c; int[] o = home.widgetAt(i);
                if (!free(i) || (o != null && o != ignore)) return false;
            }
        return true;
    }

    private void homeMenu(int cell) {
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setItems(new String[] { "Add widget", "Icon border" }, (d, w) -> { if (w == 0) pickWidget(cell); else pickStyle(); })
                .show();
    }

    private void pickStyle() {
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Icon border")
                .setSingleChoiceItems(IconRenderer.STYLES, icons.style, (d, w) -> {
                    icons.setStyle(w); buildGrid(); drawerAdapter.notifyDataSetChanged(); d.dismiss();
                }).show();
    }

    // ---- widgets ----

    private void pickWidget(int cell) {
        List<AppWidgetProviderInfo> ps = widgets.getInstalledProviders();
        String[] names = new String[ps.size()];
        for (int i = 0; i < names.length; i++) {
            AppWidgetProviderInfo p = ps.get(i); int[] s = cellSize(p);
            names[i] = p.getActivityInfo().applicationInfo.loadLabel(getPackageManager()) + ": " + p.loadLabel(getPackageManager()) + " (" + s[0] + "x" + s[1] + ")";
        }
        Integer[] order = new Integer[names.length];
        for (int i = 0; i < order.length; i++) order[i] = i;
        // Katana's own widgets first, then the rest by name
        java.util.Arrays.sort(order, java.util.Comparator.<Integer, Boolean>comparing(i -> !getPackageName().equals(ps.get(i).provider.getPackageName()))
                .thenComparing(i -> names[i], String.CASE_INSENSITIVE_ORDER));
        String[] sorted = new String[names.length];
        for (int i = 0; i < order.length; i++) sorted[i] = names[order[i]];
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Widgets")
                .setItems(sorted, (d, w) -> addWidget(ps.get(order[w]), cell))
                .show();
    }

    /** Default size in cells: the provider's target size, else enough cells for its minimum size. */
    private int[] cellSize(AppWidgetProviderInfo p) {
        float cw = Math.max(1, grid.getWidth() - grid.getPaddingLeft() - grid.getPaddingRight()) / (float) HomeStore.COLS;
        float ch = Math.max(1, grid.getHeight() - grid.getPaddingTop() - grid.getPaddingBottom()) / (float) HomeStore.ROWS;
        int w = p.targetCellWidth > 0 ? p.targetCellWidth : (int) Math.ceil(p.minWidth / cw);
        int h = p.targetCellHeight > 0 ? p.targetCellHeight : (int) Math.ceil(p.minHeight / ch);
        return new int[] { Math.max(1, Math.min(w, HomeStore.COLS)), Math.max(1, Math.min(h, HomeStore.ROWS)) };
    }

    private void addWidget(AppWidgetProviderInfo p, int cell) {
        int[] s = cellSize(p);
        // nearest free spot to the pressed cell, so a wide widget pressed near the right edge still fits
        int want = Math.min(cell / HomeStore.COLS, HomeStore.ROWS - s[1]) * HomeStore.COLS + Math.min(cell % HomeStore.COLS, HomeStore.COLS - s[0]);
        int at = -1;
        for (int i = 0; i < HomeStore.GRID; i++) if (fits(i, s[0], s[1], null) && (at < 0 || dist(i, want) < dist(at, want))) at = i;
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
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (pending == null || (req != REQ_BIND && req != REQ_CONFIG)) return;
        if (res != RESULT_OK) { host.deleteAppWidgetId(pending[0]); pending = null; }
        else if (req == REQ_BIND) configure();
        else placePending();
    }

    private void placePending() {
        int[] w = pending; pending = null;
        if (!fits(w[1], w[2], w[3], null)) { host.deleteAppWidgetId(w[0]); return; } // grid changed meanwhile
        cover(w); home.widgets.add(w); home.save(); buildGrid();
    }

    /** Drops hidden missing-app keys under a widget, so a reinstalled app never ends up stuck beneath it. */
    private void cover(int[] w) {
        for (int r = 0; r < w[3]; r++) for (int c = 0; c < w[2]; c++) home.cells[w[1] + r * HomeStore.COLS + c] = null;
    }

    private View widgetView(int[] w, AppWidgetProviderInfo info) {
        AppWidgetHostView v = host.createView(this, w[0], info);
        // intercepts a long press anywhere on the widget, even over its clickable children
        FrameLayout wrap = new FrameLayout(this) {
            boolean longPressed; float x, y;
            final Runnable press = () -> { // long press picks the widget up; dropping it in place opens its menu
                longPressed = true; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                dragOffset = Math.min(w[3] - 1, (int) (y * w[3] / getHeight())) * HomeStore.COLS + Math.min(w[2] - 1, (int) (x * w[2] / getWidth()));
                startDragAndDrop(ClipData.newPlainText("widget", String.valueOf(w[0])), new View.DragShadowBuilder(this) {
                    @Override public void onProvideShadowMetrics(Point size, Point touch) { // shadow stays where it was grabbed, matching dragOffset
                        super.onProvideShadowMetrics(size, touch); touch.set((int) x, (int) y);
                    }
                }, w, 0);
                setVisibility(View.INVISIBLE);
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
        for (int h = 1; h <= HomeStore.ROWS; h++)
            for (int c = 1; c <= HomeStore.COLS; c++)
                if ((hz || c == w[2]) && (vt || h == w[3]) && (c != w[2] || h != w[3]) && fits(w[1], c, h, w)) sizes.add(new int[] { c, h });
        String[] items = new String[sizes.size() + 1];
        items[0] = "Remove";
        for (int i = 0; i < sizes.size(); i++) items[i + 1] = "Resize to " + sizes.get(i)[0] + "x" + sizes.get(i)[1];
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(info.loadLabel(getPackageManager()) + " (" + w[2] + "x" + w[3] + ")")
                .setItems(items, (d, i) -> {
                    if (i == 0) { home.widgets.remove(w); host.deleteAppWidgetId(w[0]); }
                    else { w[2] = sizes.get(i - 1)[0]; w[3] = sizes.get(i - 1)[1]; cover(w); }
                    home.save(); buildGrid();
                }).show();
    }

    private void drag(View v, Object state) {
        v.startDragAndDrop(ClipData.newPlainText("app", String.valueOf(state)), new View.DragShadowBuilder(v), state, 0);
    }

    private View item() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL); l.setGravity(Gravity.CENTER_HORIZONTAL);
        l.addView(new ImageView(this), new LinearLayout.LayoutParams(dp(56), dp(56)));
        TextView t = new TextView(this);
        t.setTextColor(Color.WHITE); t.setTextSize(12); t.setShadowLayer(4, 0, 1, 0xFF0D0E14);
        t.setSingleLine(); t.setEllipsize(TextUtils.TruncateAt.END); t.setGravity(Gravity.CENTER);
        l.addView(t, new LinearLayout.LayoutParams(dp(72), -2));
        return l;
    }
    private void bind(View v, AppRepo.App a) {
        LinearLayout l = (LinearLayout) v;
        icons.bind(a, (ImageView) l.getChildAt(0));
        ((TextView) l.getChildAt(1)).setText(a.label);
        v.setContentDescription(a.label);
    }
    private int dp(int x) { return Math.round(x * getResources().getDisplayMetrics().density); }
}
