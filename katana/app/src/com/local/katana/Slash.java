// Blade slash, game style: a glowing cut strikes through the middle of a view at a slight angle, sparks burst off it, and the view splits open from the cut. Settings per place and speed live in the "home" prefs. Also the blade that follows a finger cutting across the home screen, and the directions such a cut can have.
package com.local.katana;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.PowerManager;
import android.view.Choreographer;
import android.view.View;
import android.view.ViewOutlineProvider;
import java.util.Arrays;
import java.util.Random;
class Slash {
    static final String LIST = "slashList", LAUNCH = "slashLaunch", HOME = "slashHome", MENU = "slashMenu", SPEED = "slashMs";
    static final String[] SPEEDS = { "Fast (150 ms)", "Normal (250 ms)", "Slow (400 ms)" };
    static final int[] MS = { 150, 250, 400 };
    static final String[] CUTS = { "cutUpLeft", "cutUpRight", "cutDownLeft", "cutDownRight" }; // prefs, by direction(): an app key, a folder key, SHORTCUT + package/id, or Loadouts.CUT + id
    static final String[] CUT_NAMES = { "Up and left", "Up and right", "Down and left", "Down and right" };
    static final String SHORTCUT = "shortcut:";
    private static final float STRIKE = 0.35f; // share of the time the cut takes to cross; the rest opens the view
    private static final int SPARKS = 14;
    private static final Random RNG = new Random();

    /** Whether a place plays: its toggle (launch is off by default), and never in power saving. Plays even with system animations off, by choice. */
    static boolean on(Context c, String place) {
        if (c.getSystemService(PowerManager.class).isPowerSaveMode()) return false;
        return enabled(c.getSharedPreferences("home", 0), place);
    }
    /** The place's toggle alone: launch is off by default, the rest on. */
    static boolean enabled(SharedPreferences p, String place) { return p.getBoolean(place, !LAUNCH.equals(place)); }
    static int ms(Context c) { return c.getSharedPreferences("home", 0).getInt(SPEED, 250); }

    static final int SHORT = -2; // direction() of a stroke that can still become anything
    /** Index in CUTS for a finger that moved by dx, dy, SHORT if that is less than min, or -1 if it is not diagonal: page swipes are flatter, the app list swipe is steeper. */
    static int direction(float dx, float dy, float min) {
        float x = Math.abs(dx), y = Math.abs(dy);
        if (Math.hypot(x, y) < min) return SHORT;
        if (y < 0.65f * x || y > (dy < 0 ? 1.5f : 2.5f) * x) return -1; // 33 to 56 degrees up; down has no gesture of its own, so to 68
        return (dy < 0 ? 0 : 2) + (dx < 0 ? 0 : 1);
    }

    /** The glowing cut from (sx, sy) to (hx, hy) in v's overlay, and the sparks and flash as open goes from 0 to 1. */
    static class Blade extends Drawable {
        private final View v;
        private final float d;
        private final Theme th;
        private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG), core = new Paint(Paint.ANTI_ALIAS_FLAG), sp = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float[] spark = new float[SPARKS * 4]; // per spark: place along the cut (-1..1), side (+-1), reach (0..1), length (0..1)
        private float sx, sy, hx, hy, r, open; // r: half the length of the whole cut
        Blade(View v) {
            this.v = v; d = v.getResources().getDisplayMetrics().density; th = Theme.now(v.getContext());
            for (int i = 0; i < SPARKS; i++) {
                spark[i * 4] = RNG.nextFloat() * 1.6f - 0.8f; spark[i * 4 + 1] = RNG.nextBoolean() ? 1 : -1;
                spark[i * 4 + 2] = 0.15f + RNG.nextFloat() * 0.35f; spark[i * 4 + 3] = 0.3f + RNG.nextFloat() * 0.7f;
            }
            core.setColor(0xFFFFFFFF); core.setShadowLayer(10 * d, 0, 0, th.glow); // white-hot edge with a glow
            sp.setStrokeCap(Paint.Cap.ROUND); sp.setStrokeWidth(2 * d); sp.setShadowLayer(4 * d, 0, 0, th.glow);
            v.getOverlay().add(this);
        }
        void set(float sx, float sy, float hx, float hy, float r, float open) {
            this.sx = sx; this.sy = sy; this.hx = hx; this.hy = hy; this.r = r; this.open = open;
            setBounds(0, 0, v.getWidth(), v.getHeight());
            v.invalidate();
        }
        /** Follows the finger. */
        void follow(float sx, float sy, float hx, float hy) { set(sx, sy, hx, hy, (float) Math.hypot(hx - sx, hy - sy) / 2, 0); }
        void remove() { v.getOverlay().remove(this); }
        /** The finger is up: sparks fly and the cut fades within ms, then it is gone. */
        void burst(long ms) {
            long[] start = { 0 };
            Choreographer.getInstance().postFrameCallback(new Choreographer.FrameCallback() {
                @Override public void doFrame(long now) {
                    if (start[0] == 0) start[0] = now;
                    float t = (now - start[0]) / 1e6f / ms;
                    if (t >= 1) { remove(); return; }
                    set(sx, sy, hx, hy, r, t);
                    Choreographer.getInstance().postFrameCallback(this);
                }
            });
        }
        @Override public void draw(Canvas c) {
            float len = (float) Math.hypot(hx - sx, hy - sy);
            if (len == 0) return;
            float ux = (hx - sx) / len, uy = (hy - sy) / len, nx = -uy, ny = ux, cx = (sx + hx) / 2, cy = (sy + hy) / 2, fade = 1 - out(open);
            float thick = Math.min(9 * d, r / 5) * (0.3f + 0.7f * fade);
            if (open > 0 && open < 0.25f) c.drawColor(((int) (70 * (1 - open / 0.25f)) << 24) | 0xFFFFFF); // impact flash
            if (fade > 0.02f) {
                glow.setShader(new LinearGradient(sx, sy, hx, hy, Theme.alpha(th.accent, 0), th.glow, Shader.TileMode.CLAMP));
                glow.setAlpha((int) (200 * fade)); core.setAlpha((int) (255 * fade));
                c.drawPath(crescent(sx, sy, hx, hy, nx, ny, thick * 2.5f), glow);
                c.drawPath(crescent(sx, sy, hx, hy, nx, ny, thick), core);
            }
            if (open > 0) for (int i = 0; i < SPARKS; i++) { // sparks fly off both sides of the cut and fade
                float q = out(open), side = spark[i * 4 + 1], reach = spark[i * 4 + 2] * r * q, l = spark[i * 4 + 3] * r * 0.15f * (1 - q);
                float bx = cx + ux * spark[i * 4] * r, by = cy + uy * spark[i * 4] * r;
                float px = bx + nx * side * reach, py = by + ny * side * reach;
                sp.setColor(i % 3 == 0 ? 0xFFFFFFFF : th.glow); sp.setAlpha((int) (255 * (1 - open)));
                c.drawLine(px, py, px - nx * side * l, py - ny * side * l, sp);
            }
        }
        @Override public void setAlpha(int x) {}
        @Override public void setColorFilter(ColorFilter f) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** Plays the slash over v. With clip, v stays hidden but for the glowing cut, then opens outward from it. end may be null. */
    static void play(View v, long ms, boolean clip, Runnable end) {
        Runnable old = running.get(v);
        if (old != null) old.run(); // finish the last slash first, so its outline is restored before this one saves it
        float d = v.getResources().getDisplayMetrics().density;
        // the cut: 20 to 35 degrees off horizontal, rising or falling, struck from either side
        double a = Math.toRadians(20 + RNG.nextInt(16)) * (RNG.nextBoolean() ? 1 : -1);
        float sign = RNG.nextBoolean() ? 1 : -1;
        float ux = (float) Math.cos(a) * sign, uy = (float) Math.sin(a) * sign, nx = -uy, ny = ux; // u along the cut, n across it
        float[] t = { 0 };
        Blade blade = new Blade(v);
        ViewOutlineProvider oldOutline = v.getOutlineProvider();
        boolean oldClip = v.getClipToOutline();
        if (clip) {
            v.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View x, Outline o) {
                    float w = x.getWidth(), h = x.getHeight(), r = (float) Math.hypot(w, h) / 2, cx = w / 2, cy = h / 2;
                    float open = t[0] <= STRIKE ? 0 : (t[0] - STRIKE) / (1 - STRIKE);
                    float half = 24 * d + out(open) * r; // the cut's glow, then the opening
                    float reach = -r + 2 * r * strike(t[0]) + half; // only as far as the cut has gone
                    o.setPath(band(w, h, cx, cy, ux, uy, nx, ny, half, reach));
                }
            });
            Outline probe = new Outline(); probe.setPath(band(1, 1, 0, 0, 1, 0, 0, 1, 1, 1));
            v.setClipToOutline(probe.canClip()); // path clipping needs Android 13; older devices get the cut over the view
        }
        long[] start = { 0 };
        // frame callbacks instead of ValueAnimator, which the system animation scale would cut to nothing
        Choreographer.FrameCallback[] tick = new Choreographer.FrameCallback[1];
        Runnable finish = () -> {
            Choreographer.getInstance().removeFrameCallback(tick[0]);
            running.remove(v);
            blade.remove();
            if (clip) { v.setOutlineProvider(oldOutline); v.setClipToOutline(oldClip); }
            if (end != null) end.run();
        };
        tick[0] = now -> {
            if (start[0] == 0) start[0] = now;
            t[0] = Math.min(1, (now - start[0]) / 1e6f / ms);
            float w = v.getWidth(), h = v.getHeight(), r = (float) Math.hypot(w, h) / 2, sx = w / 2 - ux * r, sy = h / 2 - uy * r, head = 2 * r * strike(t[0]);
            if (clip) v.invalidateOutline();
            blade.set(sx, sy, sx + ux * head, sy + uy * head, r, t[0] <= STRIKE ? 0 : (t[0] - STRIKE) / (1 - STRIKE));
            if (t[0] < 1) Choreographer.getInstance().postFrameCallback(tick[0]);
            else finish.run();
        };
        running.put(v, finish);
        Choreographer.getInstance().postFrameCallback(tick[0]);
    }
    static final java.util.WeakHashMap<View, Runnable> running = new java.util.WeakHashMap<>();

    private static float strike(float t) { float x = Math.min(1, t / STRIKE); return 1 - (1 - x) * (1 - x); } // gentler brake than out(), so the cut doesn't stall
    private static float out(float x) { return 1 - (1 - x) * (1 - x) * (1 - x); } // ease out: fast, then braking

    /** Blade from (sx, sy) to (hx, hy): bowed forward along n by thick, slightly hollow behind, tapered to points at both ends. */
    private static Path crescent(float sx, float sy, float hx, float hy, float nx, float ny, float thick) {
        float mx = (sx + hx) / 2, my = (sy + hy) / 2;
        Path p = new Path();
        p.moveTo(sx, sy);
        p.quadTo(mx + nx * thick * 2, my + ny * thick * 2, hx, hy);
        p.quadTo(mx - nx * thick * 0.4f, my - ny * thick * 0.4f, sx, sy);
        p.close();
        return p;
    }

    /** The w x h rectangle cut to the band within half of the line through (cx, cy) along u, and to u-distance <= reach from that point. Convex. */
    static Path band(float w, float h, float cx, float cy, float ux, float uy, float nx, float ny, float half, float reach) {
        float[] pts = { 0, 0, w, 0, w, h, 0, h };
        float cn = nx * cx + ny * cy, cu = ux * cx + uy * cy;
        pts = keep(pts, nx, ny, cn + half);
        pts = keep(pts, -nx, -ny, -cn + half);
        pts = keep(pts, ux, uy, cu + reach);
        Path p = new Path();
        if (pts.length < 6) { p.addRect(-2, -2, -1, -1, Path.Direction.CW); return p; } // nothing open yet: clip to a spot off the view
        p.moveTo(pts[0], pts[1]);
        for (int i = 2; i < pts.length; i += 2) p.lineTo(pts[i], pts[i + 1]);
        p.close();
        return p;
    }

    /** Clips polygon pts (x, y pairs) to the half-plane a*x + b*y <= c. */
    static float[] keep(float[] pts, float a, float b, float c) {
        float[] o = new float[pts.length + 4];
        int n = 0;
        for (int i = 0; i < pts.length; i += 2) {
            int j = (i + 2) % pts.length;
            float da = a * pts[i] + b * pts[i + 1] - c, db = a * pts[j] + b * pts[j + 1] - c;
            if (da <= 0) { o[n++] = pts[i]; o[n++] = pts[i + 1]; }
            if (da < 0 && db > 0 || da > 0 && db < 0) { // edge strictly crosses the line; a corner on it was kept above
                float k = da / (da - db);
                o[n++] = pts[i] + k * (pts[j] - pts[i]); o[n++] = pts[i + 1] + k * (pts[j + 1] - pts[i + 1]);
            }
        }
        return Arrays.copyOf(o, n);
    }
}
