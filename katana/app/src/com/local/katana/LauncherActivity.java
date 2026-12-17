// Home screen: 5x6 grid of glass app shortcuts over the wallpaper, swipe-up app list; long-press drags icons to move, add or remove them.
package com.local.katana;
import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.DragEvent;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
public class LauncherActivity extends Activity {
    private AppRepo repo;
    private IconRenderer icons;
    private HomeStore home;
    private GridLayout grid;
    private GridView drawer;
    private TextView remove;
    private BaseAdapter drawerAdapter;
    private GestureDetector gestures;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        icons = new IconRenderer(this);
        home = new HomeStore(this);
        repo = new AppRepo(this, () -> { icons.clear(); drawerAdapter.notifyDataSetChanged(); buildGrid(); });

        FrameLayout root = new FrameLayout(this);
        grid = new GridLayout(this);
        grid.setColumnCount(HomeStore.COLS); grid.setRowCount(HomeStore.ROWS);
        int pad = dp(8); grid.setPadding(pad, dp(80), pad, dp(16)); // top space holds the Remove bar, so it never covers a cell
        root.addView(grid, new FrameLayout.LayoutParams(-1, -1));

        remove = new TextView(this);
        remove.setText("Remove"); remove.setTextColor(0xFFFF2D8A); remove.setTextSize(16);
        remove.setGravity(Gravity.CENTER); remove.setBackgroundResource(R.drawable.bg_card);
        remove.setVisibility(View.GONE);
        remove.setOnDragListener((v, e) -> {
            if (e.getAction() == DragEvent.ACTION_DROP && e.getLocalState() instanceof Integer) {
                home.cells[(Integer) e.getLocalState()] = null; home.save();
            }
            return e.getLocalState() instanceof Integer;
        });
        FrameLayout.LayoutParams rp = new FrameLayout.LayoutParams(-1, dp(56), Gravity.TOP);
        rp.setMargins(dp(24), dp(16), dp(24), 0);
        root.addView(remove, rp);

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
    @Override protected void onDestroy() { repo.close(); icons.close(); super.onDestroy(); }

    private void showDrawer(boolean show) {
        if (show) drawer.setSelection(0);
        drawer.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private void buildGrid() {
        grid.removeAllViews();
        for (int i = 0; i < home.cells.length; i++) {
            final int cell = i;
            FrameLayout f = new FrameLayout(this);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(GridLayout.spec(i / HomeStore.COLS, 1f), GridLayout.spec(i % HomeStore.COLS, 1f));
            lp.width = 0; lp.height = 0;
            grid.addView(f, lp);
            AppRepo.App a = home.cells[i] == null ? null : repo.byKey.get(home.cells[i]);
            if (a != null) {
                View v = item(); bind(v, a);
                v.setOnClickListener(x -> repo.launch(a, x));
                v.setOnLongClickListener(x -> { drag(x, cell); x.setVisibility(View.INVISIBLE); return true; });
                f.addView(v, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
            }
            f.setOnDragListener((v, e) -> onCellDrag(f, cell, e));
            f.setOnLongClickListener(x -> { pickStyle(); return true; }); // long-press empty space
        }
    }

    private boolean onCellDrag(View f, int cell, DragEvent e) {
        Object s = e.getLocalState();
        switch (e.getAction()) {
            case DragEvent.ACTION_DRAG_STARTED: if (s instanceof Integer) remove.setVisibility(View.VISIBLE); return true;
            case DragEvent.ACTION_DRAG_ENTERED: f.setBackgroundResource(R.drawable.bg_card); return true;
            case DragEvent.ACTION_DRAG_EXITED: f.setBackground(null); return true;
            case DragEvent.ACTION_DROP:
                if (s instanceof Integer) { // move, swapping with whatever is in the target cell
                    int from = (Integer) s; String t = home.cells[cell]; home.cells[cell] = home.cells[from]; home.cells[from] = t;
                } else if (home.cells[cell] == null || !repo.byKey.containsKey(home.cells[cell])) home.cells[cell] = (String) s; // a missing app's cell is kept (it may come back) but shown empty, so it can be reused
                else return false; // cell taken, new shortcut is not placed
                home.save(); return true;
            case DragEvent.ACTION_DRAG_ENDED:
                // every cell gets this; rebuild once, after the current dispatch
                if (cell == 0) { remove.setVisibility(View.GONE); grid.post(this::buildGrid); }
                return true;
        }
        return true;
    }

    private void pickStyle() {
        new android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Icon border")
                .setSingleChoiceItems(IconRenderer.STYLES, icons.style, (d, w) -> {
                    icons.setStyle(w); buildGrid(); drawerAdapter.notifyDataSetChanged(); d.dismiss();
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
