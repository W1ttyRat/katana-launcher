// Composes each app icon on the glass tile the same way the icon pack does (iconback, icon at 62%, iconupon), with a choice of six rim styles, cached in memory and on disk.
package com.local.katana;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;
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
    private static final int SIZE = 192, INSET = 4, RADIUS = 48; // match tools/make_icons.py
    static final String[] STYLES = {"White hairline", "Single accent", "Rim from app color", "Top edge only", "Glass tinted by app color", "Red accent, sharp"};
    static final int ACCENT = 0xFF8F86FF, RED = 0xFFE8174F, APP = 0;
    static final int[] SWATCH = {0xFFFFFFFF, ACCENT, APP, 0x99FFFFFF, APP, RED}; // Settings swatch per style
    volatile int style;
    private final Context c;
    private final File dir;
    private final LruCache<String, Bitmap> mem = new LruCache<String, Bitmap>(24 << 20) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    private final ExecutorService pool = Executors.newFixedThreadPool(2);
    private final Handler main = new Handler(Looper.getMainLooper());
    private Drawable back, upon, gloss;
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
        if (back == null) { back = c.getDrawable(R.drawable.iconback); upon = c.getDrawable(R.drawable.iconupon); gloss = c.getDrawable(R.drawable.icongloss); }
        int app = s == 2 || s == 4 ? appColor(icon) : 0;
        Bitmap b = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        back.setBounds(0, 0, SIZE, SIZE); back.draw(cv);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (s == 4) { // tint only the glass tile
            p.setColor(app & 0x00FFFFFF | 0x47000000); p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
            cv.drawPaint(p); p.setXfermode(null);
        }
        int inset = Math.round(SIZE * (1 - 0.62f) / 2); // appfilter scale factor
        icon.setBounds(inset, inset, SIZE - inset, SIZE - inset); icon.draw(cv); // adaptive icons draw masked, legacy as-is
        Drawable top = s == 0 ? upon : gloss; // upon is gloss plus the white hairline, same as the icon pack
        top.setBounds(0, 0, SIZE, SIZE); top.draw(cv);
        switch (s) {
            case 1: rim(cv, p, ACCENT, 3); break;
            case 2: rim(cv, p, app, 3); break;
            case 3: case 4: // light catching the top edge, fading out by 40% height
                p.setShader(new LinearGradient(0, INSET, 0, SIZE * 0.4f, 0xB3FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
                rim(cv, p, 0xFFFFFFFF, 2); break;
            case 5: rim(cv, p, RED, 2); break;
        }
        return b;
    }
    private static void rim(Canvas cv, Paint p, int color, float w) {
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(w); p.setColor(color);
        float o = INSET + w / 2;
        cv.drawRoundRect(new RectF(o, o, SIZE - o, SIZE - o), RADIUS - w / 2, RADIUS - w / 2, p);
    }
    private static int appColor(Drawable icon) {
        int n = 24;
        Bitmap small = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        icon.setBounds(0, 0, n, n); icon.draw(new Canvas(small));
        int[] px = new int[n * n];
        small.getPixels(px, 0, n, 0, 0, n, n);
        return accent(px);
    }
    /** Brightened average of the vivid pixels, weighted by alpha and chroma squared; white for grey or empty icons. */
    static int accent(int[] px) {
        long r = 0, g = 0, b = 0, w = 0;
        for (int p : px) {
            int R = p >> 16 & 255, G = p >> 8 & 255, B = p & 255;
            int chroma = Math.max(R, Math.max(G, B)) - Math.min(R, Math.min(G, B));
            if (chroma < 24) continue; // greys and near-greys say nothing about the brand color
            long k = (long) (p >>> 24) * chroma * chroma;
            r += k * R; g += k * G; b += k * B; w += k;
        }
        if (w == 0) return 0xFFFFFFFF;
        int R = (int) (r / w), G = (int) (g / w), B = (int) (b / w), m = Math.max(R, Math.max(G, B));
        return 0xFF000000 | R * 255 / m << 16 | G * 255 / m << 8 | B * 255 / m;
    }
}
