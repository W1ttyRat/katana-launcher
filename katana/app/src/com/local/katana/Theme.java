// The look picked in Settings > Theme: accent and glow color (or the wallpaper's), glass opacity and corner shape, with the drawables and widget updates built from it. Saved in the "home" prefs.
package com.local.katana;
import android.app.WallpaperColors;
import android.app.WallpaperManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.widget.RemoteViews;
final class Theme {
    static final int VIOLET = 0xFF8F86FF, PINK = 0xFFFF2D8A, DARK = 0xFF0D0E14;
    static final String ACCENT = "accent", GLOW = "glow", WALLPAPER = "wallpaperColors", GLASS = "glass", CORNERS = "corners"; // prefs in "home"
    static final String[] GLASSES = { "Default", "Clear", "Frosted", "Solid" }, SHAPES = { "Default", "Rounded", "Sharp" };
    static final int ROUNDED = 1, SHARP = 2;
    // luminance limits, set by the default colors: text is never darker than the pink, glass never tinted brighter than the violet
    private static final double TEXT_MIN = 0.249, TINT_MAX = 0.302;
    private static volatile Theme now;

    final int accent, glow, glass, corners;
    final String id; // equal for equal themes, safe in a file name

    Theme(int accent, int glow, int glass, int corners) {
        this.accent = readable(accent); this.glow = readable(glow); this.glass = glass; this.corners = corners;
        id = Integer.toHexString(this.accent) + Integer.toHexString(this.glow) + glass + corners;
    }

    static Theme now(Context c) { Theme t = now; return t == null ? load(c) : t; }

    /** Reads the theme again, and redraws the Katana widgets if it changed. */
    static synchronized Theme load(Context c) { // WeatherJob calls it off the main thread
        SharedPreferences p = c.getSharedPreferences("home", 0);
        int a = p.getInt(ACCENT, VIOLET), g = p.getInt(GLOW, PINK);
        boolean wallA = fromWallpaper(p, ACCENT), wallG = fromWallpaper(p, GLOW), wall = wallA || wallG;
        WallpaperColors w = wall ? WallpaperManager.getInstance(c).getWallpaperColors(WallpaperManager.FLAG_SYSTEM) : null;
        if (w != null) { // null for some live wallpapers: keep the picked colors
            int first = IconRenderer.accent(new int[] { w.getPrimaryColor().toArgb() });
            if (wallA) a = first;
            if (wallG) g = w.getSecondaryColor() == null ? first : IconRenderer.accent(new int[] { w.getSecondaryColor().toArgb() });
        }
        Theme t = new Theme(a, g, p.getInt(GLASS, 0), p.getInt(CORNERS, 0)), old = now;
        now = t;
        // on the first load only the wallpaper can have changed since the widgets were drawn
        if (old == null ? wall : !old.id.equals(t.id)) { ClockWidget.update(c); AnalogWidget.update(c); HudWidget.updateAll(c); }
        return t;
    }

    /** Whether ACCENT or GLOW comes from the wallpaper: its own setting (key + WALLPAPER), else the one for both. */
    static boolean fromWallpaper(SharedPreferences p, String key) { return p.getBoolean(key + WALLPAPER, p.getBoolean(WALLPAPER, false)); }

    static int alpha(int color, int a) { return color & 0x00FFFFFF | a << 24; }

    /** The dark glass color; a is its default alpha, moved by the glass setting. */
    int glass(int a) { return alpha(DARK, opacity(a)); }
    private int opacity(int a) { return glass == 1 ? a / 2 : glass == 2 ? a + (255 - a) / 2 : glass == 3 ? a + (255 - a) * 9 / 10 : a; }

    /** Two ends of the card gradient. More opacity adds dark glass, not more accent, so white text stays readable. */
    int[] cardColors() {
        int a = opacity(0x4D);
        return new int[] { glass(0x2E), alpha(mix(DARK, tint(accent), Math.min(1, 0x4D / (double) a)), a) };
    }
    int radius(int dp) { return corners == SHARP ? 4 : dp; }

    /** Glass panel with a thin white edge. */
    GradientDrawable card(Context c, int radiusDp) {
        float d = c.getResources().getDisplayMetrics().density;
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, cardColors());
        g.setCornerRadius(radius(radiusDp) * d); g.setStroke(Math.round(d), 0x8CFFFFFF);
        return g;
    }

    /** Widget layout to use: text shadows can't be recolored in RemoteViews, so other colors get a neutral white glow. */
    int layout(int neon, int plain) { return accent == VIOLET && glow == PINK ? neon : plain; }

    /** Fills a widget's glass background; the small bitmap is stretched and clipped to the corners by the layout. */
    void panel(RemoteViews v, int[] colors, int radiusDp, int edgeAlpha) {
        v.setImageViewBitmap(R.id.panel, bitmap(new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors), 64));
        v.setViewOutlinePreferredRadius(R.id.panel, radius(radiusDp), TypedValue.COMPLEX_UNIT_DIP);
        v.setImageViewResource(R.id.edge, radius(radiusDp) == 4 ? R.drawable.edge_sharp : R.drawable.edge_round);
        v.setInt(R.id.edge, "setImageAlpha", edgeAlpha);
    }
    static Bitmap bitmap(Drawable d, int size) {
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        d.setBounds(0, 0, size, size); d.draw(new Canvas(b));
        return b;
    }

    /** The color, lightened just enough to read as text on the dark panels. */
    static int readable(int c) {
        c = alpha(c, 255);
        int o = c;
        for (int i = 1; luminance(o) < TEXT_MIN; i++) o = mix(c, 0xFFFFFFFF, i / 50.0);
        return o;
    }
    /** The color, darkened just enough for white text on glass tinted with it. */
    static int tint(int c) {
        int o = c;
        for (int i = 1; luminance(o) > TINT_MAX; i++) o = mix(c, 0xFF000000, i / 50.0);
        return o;
    }

    static int mix(int a, int b, double t) {
        int o = 0xFF000000;
        for (int s = 0; s <= 16; s += 8) o |= (int) Math.round((a >> s & 255) * (1 - t) + (b >> s & 255) * t) << s;
        return o;
    }
    /** WCAG relative luminance, 0 to 1. Not Color.luminance, which unit tests can't call. */
    static double luminance(int c) { return 0.2126 * linear(c >> 16 & 255) + 0.7152 * linear(c >> 8 & 255) + 0.0722 * linear(c & 255); }
    private static double linear(int v) { double x = v / 255.0; return x <= 0.04045 ? x / 12.92 : Math.pow((x + 0.055) / 1.055, 2.4); }
}
