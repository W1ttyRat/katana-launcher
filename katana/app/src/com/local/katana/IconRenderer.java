// Composes each app icon on the glass tile the same way the icon pack does (iconback, icon at 62%, iconupon), with a choice of rim colors, cached in memory and on disk.
package com.local.katana;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;
import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
class IconRenderer {
    private static final int SIZE = 192; // matches iconback.png / iconupon.png
    static final String[] STYLES = {"Neon (original)", "Black and white", "Violet", "Pink", "Red", "Lavender"};
    private static final int[] TINTS = {0, 0xFFFFFFFF, 0xFF8F86FF, 0xFFFF2D8A, 0xFFE8174F, 0xFFA7A5C4};
    volatile int style;
    private final Context c;
    private final File dir;
    private final LruCache<String, Bitmap> mem = new LruCache<String, Bitmap>(24 << 20) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    private final ExecutorService pool = Executors.newFixedThreadPool(2);
    private final Handler main = new Handler(Looper.getMainLooper());
    private Drawable back, upon;
    IconRenderer(Context c) {
        this.c = c; dir = new File(c.getCacheDir(), "icons"); dir.mkdirs();
        style = c.getSharedPreferences("home", 0).getInt("rim", 0);
    }

    void setStyle(int s) {
        style = s;
        c.getSharedPreferences("home", 0).edit().putInt("rim", s).apply();
        mem.evictAll();
        pool.execute(() -> { // drop other styles' files; dir is gone after "Clear cache"
            File[] fs = dir.listFiles();
            if (fs != null) for (File f : fs) if (!f.getName().startsWith(s + "_")) f.delete();
        });
    }
    /** Drops in-memory icons so changed apps re-check their disk cache. */
    void clear() { mem.evictAll(); }
    void close() { pool.shutdown(); }

    /** Sets the rendered icon on v; renders off the main thread on a cache miss. */
    void bind(AppRepo.App a, ImageView v) {
        v.setTag(a.key);
        Bitmap b = mem.get(style + a.key);
        if (b != null) { v.setImageBitmap(b); return; }
        v.setImageDrawable(null);
        pool.execute(() -> {
            Bitmap r = get(a);
            main.post(() -> { if (a.key.equals(v.getTag())) v.setImageBitmap(r); });
        });
    }
    private Bitmap get(AppRepo.App a) {
        int s = style;
        File f = new File(dir, s + "_" + a.key.replace('/', '_') + ".png");
        long stamp = Math.max(updated(a.info.getComponentName().getPackageName()), updated(c.getPackageName()));
        Bitmap b = f.lastModified() > stamp ? BitmapFactory.decodeFile(f.getPath()) : null;
        if (b == null) {
            b = render(a.info.getIcon(0), s);
            try (FileOutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); } catch (Exception ignored) {}
        }
        mem.put(s + a.key, b);
        return b;
    }
    private long updated(String pkg) {
        try { return c.getPackageManager().getPackageInfo(pkg, 0).lastUpdateTime; } catch (PackageManager.NameNotFoundException e) { return 0; }
    }
    private synchronized Bitmap render(Drawable icon, int s) {
        if (back == null) { back = c.getDrawable(R.drawable.iconback); upon = c.getDrawable(R.drawable.iconupon); }
        Bitmap b = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        back.setBounds(0, 0, SIZE, SIZE); back.draw(cv);
        int inset = Math.round(SIZE * (1 - 0.62f) / 2); // appfilter scale factor
        icon.setBounds(inset, inset, SIZE - inset, SIZE - inset); icon.draw(cv); // adaptive icons draw masked, legacy as-is
        upon.setColorFilter(tint(s)); upon.setBounds(0, 0, SIZE, SIZE); upon.draw(cv);
        return b;
    }
    /** Grayscale, then multiply by the style color; null keeps the original neon colors. */
    private static ColorMatrixColorFilter tint(int s) {
        if (s == 0) return null;
        int t = TINTS[s];
        ColorMatrix m = new ColorMatrix(); m.setSaturation(0);
        ColorMatrix k = new ColorMatrix();
        k.setScale((t >> 16 & 255) / 255f, (t >> 8 & 255) / 255f, (t & 255) / 255f, 1);
        m.postConcat(k);
        return new ColorMatrixColorFilter(m);
    }
}
