// Dialog with a search field over a list of rows with pictures, for picking widgets and gesture actions: optional headings, a marked current choice, and pictures loaded in the background as rows come into view.
package com.local.katana;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.Process;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
final class Picker {
    static class Row {
        final String title, sub, find; // sub: second line or null; find: folded text the search looks in, null for a heading
        final boolean on; // the current choice
        final Supplier<Drawable> image; // called off the main thread, on one that has a Looper; may return null or throw
        final Runnable pick;
        Row(String title, String sub, String find, boolean on, Supplier<Drawable> image, Runnable pick) {
            this.title = title; this.sub = sub; this.find = LauncherActivity.fold(find); this.on = on; this.image = image; this.pick = pick;
        }
        /** A heading, shown while one of the rows below it is. */
        Row(String title, Supplier<Drawable> image) { this.title = title; this.image = image; sub = find = null; on = false; pick = null; }
    }

    /** Shows the rows under a search field. title may be null; none is the text for no match; w and h are the size of the pictures in dp. */
    static void show(Context c, String title, String hint, String none, int w, int h, List<Row> rows, Function<AlertDialog.Builder, AlertDialog> show) {
        float d = c.getResources().getDisplayMetrics().density;
        int gap = Math.round(16 * d), pw = Math.round(w * d), ph = Math.round(h * d), head = Math.round(24 * d);
        Theme theme = Theme.now(c);
        AlertDialog.Builder b = Hud.dialog(c);
        Context dc = b.getContext();
        List<Row> shown = new ArrayList<>(rows);
        LruCache<Row, Bitmap> pictures = new LruCache<Row, Bitmap>(16 << 20) { @Override protected int sizeOf(Row r, Bitmap p) { return p.getByteCount(); } };
        HandlerThread thread = new HandlerThread("pictures", Process.THREAD_PRIORITY_BACKGROUND);
        thread.start();
        Handler back = new Handler(thread.getLooper()), main = new Handler(Looper.getMainLooper());
        BaseAdapter list = new BaseAdapter() {
            @Override public int getCount() { return shown.size(); }
            @Override public Object getItem(int i) { return shown.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public int getViewTypeCount() { return 2; }
            @Override public int getItemViewType(int i) { return shown.get(i).find == null ? 1 : 0; }
            @Override public boolean areAllItemsEnabled() { return false; }
            @Override public boolean isEnabled(int i) { return shown.get(i).find != null; }
            @Override public View getView(int i, View v, ViewGroup parent) {
                Row r = shown.get(i);
                boolean heading = r.find == null;
                if (v == null) {
                    LinearLayout l = new LinearLayout(dc);
                    l.setGravity(Gravity.CENTER_VERTICAL); l.setPadding(gap * 3 / 2, heading ? gap : gap / 2, gap * 3 / 2, gap / 2);
                    l.addView(new ImageView(dc), new LinearLayout.LayoutParams(heading ? head : pw, heading ? head : ph));
                    LinearLayout t = new LinearLayout(dc);
                    t.setOrientation(LinearLayout.VERTICAL); t.setPaddingRelative(heading ? gap / 2 : gap, 0, 0, 0);
                    TextView name = new TextView(dc), sub = new TextView(dc);
                    name.setTextSize(heading ? 14 : 16); sub.setTextSize(13); sub.setTextColor(0xFFA7A5C4);
                    t.addView(name); t.addView(sub);
                    l.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
                    l.setAccessibilityHeading(heading);
                    v = l;
                }
                LinearLayout l = (LinearLayout) v, t = (LinearLayout) l.getChildAt(1);
                TextView name = (TextView) t.getChildAt(0), sub = (TextView) t.getChildAt(1);
                name.setText(r.title); name.setTextColor(heading || r.on ? theme.accent : 0xFFECEBF5);
                sub.setText(r.on ? r.sub == null ? "Current" : "Current, " + r.sub : r.sub); sub.setVisibility(r.on || r.sub != null ? View.VISIBLE : View.GONE);
                l.setBackgroundColor(r.on ? Theme.alpha(theme.accent, 0x26) : 0);
                picture(r, (ImageView) l.getChildAt(0), heading ? head : pw, heading ? head : ph);
                return v;
            }
            void picture(Row r, ImageView v, int w, int h) {
                v.setTag(r);
                Bitmap p = pictures.get(r);
                v.setImageBitmap(p);
                if (p == null) back.post(() -> {
                    if (v.getTag() != r) return; // scrolled past already
                    Bitmap n;
                    try { n = draw(r.image.get(), w, h); } catch (RuntimeException | OutOfMemoryError e) { return; } // another app's picture may be broken
                    main.post(() -> { pictures.put(r, n); if (v.getTag() == r) v.setImageBitmap(n); });
                });
            }
        };

        TextView empty = new TextView(dc);
        empty.setText(none); empty.setTextSize(16); empty.setPadding(gap / 2, gap, gap / 2, gap / 2); empty.setVisibility(View.GONE);
        empty.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        LinearLayout box = new LinearLayout(dc); // in the title, because a long list pushes a view set with setView off the dialog
        box.setOrientation(LinearLayout.VERTICAL); box.setPadding(gap, gap, gap, gap / 2);
        if (title != null) {
            TextView t = new TextView(dc);
            t.setText(title); t.setTextSize(20); t.setTextColor(0xFFECEBF5); t.setPadding(gap / 2, 0, gap / 2, gap * 3 / 4);
            box.addView(t);
        }
        AlertDialog[] a = new AlertDialog[1];
        EditText[] find = new EditText[1];
        find[0] = Hud.searchBox(c, hint, EditorInfo.IME_ACTION_DONE, () -> {
            shown.clear(); shown.addAll(match(rows, LauncherActivity.fold(find[0].getText().toString().trim())));
            list.notifyDataSetChanged();
            empty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
            a[0].getListView().setSelection(0);
        });
        box.addView(find[0], new LinearLayout.LayoutParams(-1, Math.round(52 * d)));
        box.addView(empty);

        a[0] = show.apply(b.setCustomTitle(box).setAdapter(list, (x, i) -> shown.get(i).pick.run()));
        a[0].getWindow().getDecorView().addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() { // a rotation removes the window without a dismiss
            @Override public void onViewAttachedToWindow(View v) { }
            @Override public void onViewDetachedFromWindow(View v) { thread.quitSafely(); }
        });
        for (int i = 0; i < rows.size(); i++) if (rows.get(i).on) { a[0].getListView().setSelection(Math.max(0, i - 2)); break; }
        Window win = a[0].getWindow();
        win.clearFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM); // AlertDialog blocks the keyboard unless setView has a text field
        win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        win.setGravity(Gravity.TOP); // search stays put while the list shrinks
    }

    /** The rows whose text holds q, which is folded, under their headings. */
    static List<Row> match(List<Row> rows, String q) {
        List<Row> l = new ArrayList<>();
        Row heading = null;
        for (Row r : rows) {
            if (r.find == null) heading = r;
            else if (r.find.contains(q)) {
                if (heading != null) { l.add(heading); heading = null; }
                l.add(r);
            }
        }
        return l;
    }

    /** For names that occur more than once the matching entry of more, which tells them apart, else null. */
    static String[] hints(String[] names, String[] more) {
        Map<String, Integer> n = new HashMap<>();
        for (String s : names) n.merge(s, 1, Integer::sum);
        String[] h = new String[names.length];
        for (int i = 0; i < h.length; i++) if (n.get(names[i]) > 1) h[i] = more[i];
        return h;
    }

    /** The drawable at the largest size that fits w by h pixels. */
    private static Bitmap draw(Drawable d, int w, int h) {
        float iw = d.getIntrinsicWidth() > 0 ? d.getIntrinsicWidth() : w, ih = d.getIntrinsicHeight() > 0 ? d.getIntrinsicHeight() : h, k = Math.min(w / iw, h / ih);
        Bitmap b = Bitmap.createBitmap(Math.max(1, Math.round(iw * k)), Math.max(1, Math.round(ih * k)), Bitmap.Config.ARGB_8888);
        d.setBounds(0, 0, b.getWidth(), b.getHeight()); d.draw(new Canvas(b));
        return b;
    }
}
