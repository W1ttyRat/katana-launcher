// Composes each app icon on the glass tile the same way the icon pack does (iconback, icon at 62%, iconupon), cached in memory and on disk.
package com.local.katana;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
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
    private final Context c;
    private final File dir;
    private final LruCache<String, Bitmap> mem = new LruCache<String, Bitmap>(24 << 20) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    private final ExecutorService pool = Executors.newFixedThreadPool(2);
    private final Handler main = new Handler(Looper.getMainLooper());
    private Drawable back, upon;
    IconRenderer(Context c) { this.c = c; dir = new File(c.getCacheDir(), "icons"); dir.mkdirs(); }

    /** Sets the rendered icon on v; renders off the main thread on a cache miss. */
    void bind(AppRepo.App a, ImageView v) {
        v.setTag(a.key);
        Bitmap b = mem.get(a.key);
        if (b != null) { v.setImageBitmap(b); return; }
        v.setImageDrawable(null);
        pool.execute(() -> {
            Bitmap r = get(a);
            main.post(() -> { if (a.key.equals(v.getTag())) v.setImageBitmap(r); });
        });
    }
    private Bitmap get(AppRepo.App a) {
        File f = new File(dir, a.key.replace('/', '_') + ".png");
        long stamp = Math.max(updated(a.info.getComponentName().getPackageName()), updated(c.getPackageName()));
        Bitmap b = f.lastModified() > stamp ? BitmapFactory.decodeFile(f.getPath()) : null;
        if (b == null) {
            b = render(a.info.getIcon(0));
            try (FileOutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); } catch (Exception ignored) {}
        }
        mem.put(a.key, b);
        return b;
    }
    private long updated(String pkg) {
        try { return c.getPackageManager().getPackageInfo(pkg, 0).lastUpdateTime; } catch (PackageManager.NameNotFoundException e) { return 0; }
    }
    private synchronized Bitmap render(Drawable icon) {
        if (back == null) { back = c.getDrawable(R.drawable.iconback); upon = c.getDrawable(R.drawable.iconupon); }
        Bitmap b = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        back.setBounds(0, 0, SIZE, SIZE); back.draw(cv);
        int inset = Math.round(SIZE * (1 - 0.62f) / 2); // appfilter scale factor
        icon.setBounds(inset, inset, SIZE - inset, SIZE - inset); icon.draw(cv); // adaptive icons draw masked, legacy as-is
        upon.setBounds(0, 0, SIZE, SIZE); upon.draw(cv);
        return b;
    }
}
