// Blade slash, game style: a glowing cut strikes through the middle of a view at a slight angle, sparks burst off it, and the view splits open from the cut. Settings per place, speed and style (color, angle, sparks, haptics, sound) live in the "home" prefs, and an app can have its own style in Custom. Also the blade that follows a finger cutting across the home screen, and the directions such a cut can have.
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
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.PowerManager;
import android.view.Choreographer;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewOutlineProvider;
import java.util.Arrays;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONObject;
class Slash {
    static final String LIST = "slashList", LAUNCH = "slashLaunch", HOME = "slashHome", MENU = "slashMenu", SPEED = "slashMs";
    static final String[] SPEEDS = { "Fast (150 ms)", "Normal (250 ms)", "Slow (400 ms)" };
    static final int[] MS = { 150, 250, 400 };
    static final String[] CUTS = { "cutUpLeft", "cutUpRight", "cutDownLeft", "cutDownRight" }; // prefs, by direction(): an app key, a folder key, SHORTCUT + package/id, or Loadouts.CUT + id
    static final String[] CUT_NAMES = { "Up and left", "Up and right", "Down and left", "Down and right" };
    static final String SHORTCUT = "shortcut:";
    static final String COLOR = "slashColor", ANGLE = "slashAngle", SPARKS = "slashSparks", HAPTICS = "slashHaptics", SOUND = "slashSound"; // style: prefs, and fields of an app in Custom
    static final String[] ANGLES = { "Slight", "Flat", "Steep" }, AMOUNTS = { "Normal", "None", "Few", "Many" };
    private static final int[] DEGREES = { 20, 0, 45 }, COUNTS = { 14, 0, 6, 40 }; // by the index in ANGLES (flattest, up to 15 more) and AMOUNTS
    private static final float STRIKE = 0.35f; // share of the time the cut takes to cross; the rest opens the view
    private static final Random RNG = new Random();

    /** Whether a place plays: its toggle (launch is off by default), and never in power saving. Plays even with system animations off, by choice. */
    static boolean on(Context c, String place) {
        if (c.getSystemService(PowerManager.class).isPowerSaveMode()) return false;
        return enabled(c.getSharedPreferences("home", 0), place);
    }
    /** The place's toggle alone: launch is off by default, the rest on. */
    static boolean enabled(SharedPreferences p, String place) { return p.getBoolean(place, !LAUNCH.equals(place)); }
    static int ms(Context c) { return c.getSharedPreferences("home", 0).getInt(SPEED, 250); }

    /** How a slash looks and feels: the app's own choices, then the ones in Settings. app may be null or no app at all. */
    private static class Style {
        final int color, angle, sparks; // color 0: the theme's
        final boolean haptics, sound;
        Style(Context c, String app) {
            SharedPreferences p = c.getSharedPreferences("home", 0);
            JSONObject own = app == null ? null : Custom.apps(c).optJSONObject(app), a = own == null ? new JSONObject() : own;
            color = a.optInt(COLOR, p.getInt(COLOR, 0));
            angle = DEGREES[a.optInt(ANGLE, p.getInt(ANGLE, 0))];
            sparks = COUNTS[a.optInt(SPARKS, p.getInt(SPARKS, 0))];
            haptics = a.optBoolean(HAPTICS, p.getBoolean(HAPTICS, false));
            sound = a.optBoolean(SOUND, p.getBoolean(SOUND, false));
        }
    }

    private static final int RATE = 44100;
    private static final ExecutorService AUDIO = Executors.newSingleThreadExecutor(); // setting up a track can take longer than a frame
    private static AudioTrack track; // the last sound; only AUDIO touches it
    private static void sound(Context c) {
        if (c.getSystemService(AudioManager.class).getRingerMode() != AudioManager.RINGER_MODE_NORMAL) return; // silent or vibrate
        AUDIO.execute(() -> {
            try {
                if (track != null) track.release();
                track = null;
                short[] s = swish();
                track = new AudioTrack.Builder().setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(s.length * 2)
                        .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                        .setAudioFormat(new AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()).build();
                track.write(s, 0, s.length);
                track.play();
            } catch (RuntimeException e) {} // no audio right now: the slash goes on without it
        });
    }
    /** A blade through the air, 220 ms: noise through a narrow filter that sweeps up, swelling fast and fading out. */
    static short[] swish() {
        short[] s = new short[RATE * 220 / 1000];
        double low = 0, band = 0;
        for (int i = 0; i < s.length; i++) {
            double t = i / (double) s.length, f = 2 * Math.sin(Math.PI * (1500 + 4500 * t) / RATE);
            low += f * band;
            band += f * (RNG.nextDouble() * 2 - 1 - low - 0.4 * band);
            double loud = t < 0.25 ? t / 0.25 : Math.pow((1 - t) / 0.75, 2);
            s[i] = (short) (Math.max(-1, Math.min(1, band * loud * 0.5)) * Short.MAX_VALUE);
        }
        return s;
    }

    static final int SHORT = -2; // direction() of a stroke that can still become anything
    /** Index in CUTS for a finger that moved by dx, dy, SHORT if that is less than min, or -1 if it is not diagonal: page swipes are flatter, the app list swipe is steeper. */
    static int direction(float dx, float dy, float min) {
        float x = Math.abs(dx), y = Math.abs(dy);
        if (Math.hypot(x, y) < min) return SHORT;
        if (y < 0.65f * x || y > (dy < 0 ? 1.5f : 2.5f) * x) return -1; // 33 to 56 degrees up; down to 68, as only icon swipes go that way
        return (dy < 0 ? 0 : 2) + (dx < 0 ? 0 : 1);
    }

    /** The glowing cut from (sx, sy) to (hx, hy) in v's overlay, and the sparks and flash as open goes from 0 to 1. */
    static class Blade extends Drawable {
        private final View v;
        private final float d;
        private final Style style;
        private final int tail, color;
        private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG), core = new Paint(Paint.ANTI_ALIAS_FLAG), sp = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float[] spark; // per spark: place along the cut (-1..1), side (+-1), reach (0..1), length (0..1)
        private float sx, sy, hx, hy, r, open; // r: half the length of the whole cut
        /** app: key of the app it is for, which may have its own style; else anything or null. */
        Blade(View v, String app) {
            this.v = v; d = v.getResources().getDisplayMetrics().density; style = new Style(v.getContext(), app);
            Theme th = Theme.now(v.getContext());
            color = style.color == 0 ? th.glow : Theme.readable(style.color); tail = style.color == 0 ? th.accent : color;
            spark = new float[style.sparks * 4];
            for (int i = 0; i < style.sparks; i++) {
                spark[i * 4] = RNG.nextFloat() * 1.6f - 0.8f; spark[i * 4 + 1] = RNG.nextBoolean() ? 1 : -1;
                spark[i * 4 + 2] = 0.15f + RNG.nextFloat() * 0.35f; spark[i * 4 + 3] = 0.3f + RNG.nextFloat() * 0.7f;
            }
            core.setColor(0xFFFFFFFF); core.setShadowLayer(10 * d, 0, 0, color); // white-hot edge with a glow
            sp.setStrokeCap(Paint.Cap.ROUND); sp.setStrokeWidth(2 * d); sp.setShadowLayer(4 * d, 0, 0, color);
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
        private void swing() { if (style.sound) sound(v.getContext()); }
        private void hit() { if (style.haptics) v.performHapticFeedback(HapticFeedbackConstants.CONFIRM); } // none if touch feedback is off in the system
        /** The finger is up: sparks fly and the cut fades within ms, then it is gone. */
        void burst(long ms) {
            swing(); hit();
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
                glow.setShader(new LinearGradient(sx, sy, hx, hy, Theme.alpha(tail, 0), color, Shader.TileMode.CLAMP));
                glow.setAlpha((int) (200 * fade)); core.setAlpha((int) (255 * fade));
                c.drawPath(crescent(sx, sy, hx, hy, nx, ny, thick * 2.5f), glow);
                c.drawPath(crescent(sx, sy, hx, hy, nx, ny, thick), core);
            }
            if (open > 0) for (int i = 0; i < style.sparks; i++) { // sparks fly off both sides of the cut and fade
                float q = out(open), side = spark[i * 4 + 1], reach = spark[i * 4 + 2] * r * q, l = spark[i * 4 + 3] * r * 0.15f * (1 - q);
                float bx = cx + ux * spark[i * 4] * r, by = cy + uy * spark[i * 4] * r;
                float px = bx + nx * side * reach, py = by + ny * side * reach;
                sp.setColor(i % 3 == 0 ? 0xFFFFFFFF : color); sp.setAlpha((int) (255 * (1 - open)));
                c.drawLine(px, py, px - nx * side * l, py - ny * side * l, sp);
            }
        }
        @Override public void setAlpha(int x) {}
        @Override public void setColorFilter(ColorFilter f) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** Plays the slash over v, in the style of app if that key has its own. With clip, v stays hidden but for the glowing cut, then opens outward from it. end may be null. */
    static void play(View v, String app, long ms, boolean clip, Runnable end) {
        Runnable old = running.get(v);
        if (old != null) old.run(); // finish the last slash first, so its outline is restored before this one saves it
        float d = v.getResources().getDisplayMetrics().density;
        Blade blade = new Blade(v, app);
        // the cut: 20 to 35 degrees off horizontal unless the style says otherwise, rising or falling, struck from either side
        double a = Math.toRadians(blade.style.angle + RNG.nextInt(16)) * (RNG.nextBoolean() ? 1 : -1);
        float sign = RNG.nextBoolean() ? 1 : -1;
        float ux = (float) Math.cos(a) * sign, uy = (float) Math.sin(a) * sign, nx = -uy, ny = ux; // u along the cut, n across it
        float[] t = { 0 };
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
            if (start[0] == 0) { start[0] = now; blade.swing(); } // not before the first frame, so a slash replaced right away makes no sound
            boolean before = t[0] < STRIKE;
            t[0] = Math.min(1, (now - start[0]) / 1e6f / ms);
            if (before && t[0] >= STRIKE) blade.hit();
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
