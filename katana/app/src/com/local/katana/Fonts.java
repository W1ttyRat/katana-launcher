// The font picked in Settings > Theme: a bundled one, the phone's own, or an imported file. The default comes from styles.xml; any other is set on every text view of a window as views are added to it.
package com.local.katana;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
final class Fonts {
    static final String FONT = "font"; // pref in "home": index in NAMES
    static final String[] NAMES = { "Chakra Petch", "System font", "JetBrains Mono", "Rajdhani", "Imported font" };
    static final int IMPORTED = 4;
    static final int MAX = 32 << 20; // bytes; the largest common fonts, with Chinese or Japanese, are about 20 MB
    private static String loaded;
    private static Typeface font; // null for the default
    private static float squeeze; // horizontal scale that makes the font fit the Katana widgets

    static boolean hasImported(Context c) { return file(c).exists(); }
    private static File file(Context c) { return new File(c.getNoBackupFilesDir(), "font"); } // a large font would push the app over the 25 MB limit of Android's backup, which then saves nothing

    /** The picked font; the default if the imported file is gone. */
    static int picked(Context c) {
        int i = c.getSharedPreferences("home", 0).getInt(FONT, 0);
        return i == IMPORTED && !hasImported(c) ? 0 : i;
    }
    /** Equal for equal fonts; another imported file gives another id. */
    static String id(Context c) {
        int i = picked(c);
        return i == IMPORTED ? i + ":" + file(c).lastModified() : String.valueOf(i);
    }

    /** Saves a font file and picks it. Throws, changing nothing, if it is not a font or too big. Slow, so not for the main thread; one import at a time, as they share a file. */
    static synchronized void add(Context c, InputStream in) throws IOException {
        File t = new File(c.getNoBackupFilesDir(), "font.new");
        try {
            try (OutputStream o = Files.newOutputStream(t.toPath())) {
                byte[] b = new byte[1 << 16];
                int n = 0;
                for (int r; (r = in.read(b)) > 0; ) {
                    if ((n += r) > MAX) throw new IOException("too big");
                    o.write(b, 0, r);
                }
            }
            if (new Typeface.Builder(t).build() == null) throw new IOException("not a font");
            Files.move(t.toPath(), file(c).toPath(), StandardCopyOption.REPLACE_EXISTING);
        } finally { t.delete(); }
        c.getSharedPreferences("home", 0).edit().putInt(FONT, IMPORTED).apply();
    }

    /**
     * Sets the picked font on the text in v, now and as views are added later. Other apps' widgets and the large time of the Katana clock keep their own.
     * shortcut: widgets on another launcher always show the default font, add a layout per bundled font if that matters
     */
    static void watch(View v) {
        String id = id(v.getContext());
        if (!id.equals(loaded)) {
            int i = picked(v.getContext());
            font = i == 0 ? null : i == 1 ? Typeface.DEFAULT : i == IMPORTED ? new Typeface.Builder(file(v.getContext())).build()
                    : v.getResources().getFont(i == 2 ? R.font.jetbrains_mono : R.font.rajdhani);
            if (font != null) {
                Paint p = new Paint(); p.setTypeface(font); p.setTextSize(100);
                String s = "MEMORY 100%";
                squeeze = Math.min(1, HudWidget.EM * 100 * s.length() / Math.max(1, p.measureText(s)));
            }
            loaded = id;
        }
        if (font != null) set(v, false);
    }
    private static void set(View v, boolean widget) {
        if (v instanceof AppWidgetHostView) {
            AppWidgetProviderInfo p = ((AppWidgetHostView) v).getAppWidgetInfo();
            if (p == null || !p.provider.getPackageName().equals(v.getContext().getPackageName())) return;
            widget = true;
        }
        if (v instanceof TextView && v.getId() != R.id.clock_time) {
            TextView t = (TextView) v;
            t.setTypeface(font, t.getTypeface() == null ? Typeface.NORMAL : t.getTypeface().getStyle()); // keeps bold
            if (widget) t.setTextScaleX(squeeze);
        }
        if (!(v instanceof ViewGroup)) return;
        ViewGroup g = (ViewGroup) v;
        boolean inWidget = widget;
        g.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() { // also catches list rows and redrawn widgets, before they are measured
            @Override public void onChildViewAdded(View parent, View child) { set(child, inWidget); }
            @Override public void onChildViewRemoved(View parent, View child) { }
        });
        for (int i = 0; i < g.getChildCount(); i++) set(g.getChildAt(i), widget);
    }
}
