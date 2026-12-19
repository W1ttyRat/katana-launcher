// Cyber HUD styling: neon frame with angled corner brackets (dock, Remove bar, dialogs), faint scanline overlay, and themed dialogs.
package com.local.katana;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.InsetDrawable;
final class Hud {
    static final String SCANLINES = "scanlines"; // pref in "home", off by default

    /** Panel with cut, rounded or square corners as the theme says: fill, a faint hairline of the line color, and solid brackets over the four corners. */
    static Drawable frame(Context c, int line, int fill) {
        float d = c.getResources().getDisplayMetrics().density;
        int shape = Theme.now(c).corners;
        return new Drawable() {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            final Path outline = new Path(), brackets = new Path();
            @Override protected void onBoundsChange(Rect b) {
                float w = 2 * d, cut = (shape == Theme.SHARP ? 0 : shape == Theme.ROUNDED ? 16 : 8) * d, leg = 12 * d; // bracket weight, corner cut, bracket leg
                float l = b.left + w / 2, t = b.top + w / 2, r = b.right - w / 2, bt = b.bottom - w / 2; // strokes stay inside the bounds
                outline.reset();
                outline.moveTo(l + cut, t); outline.lineTo(r - cut, t); turn(outline, r, t, r, t + cut); outline.lineTo(r, bt - cut);
                turn(outline, r, bt, r - cut, bt); outline.lineTo(l + cut, bt); turn(outline, l, bt, l, bt - cut); outline.lineTo(l, t + cut); turn(outline, l, t, l + cut, t); outline.close();
                brackets.reset();
                float[][] corners = { { l, t, 1, 1 }, { r, t, -1, 1 }, { r, bt, -1, -1 }, { l, bt, 1, -1 } }; // x, y and the direction inward
                for (float[] k : corners) {
                    brackets.moveTo(k[0], k[1] + k[3] * (cut + leg)); brackets.lineTo(k[0], k[1] + k[3] * cut);
                    turn(brackets, k[0], k[1], k[0] + k[2] * cut, k[1]); brackets.lineTo(k[0] + k[2] * (cut + leg), k[1]);
                }
            }
            /** Goes around the corner at (cx, cy) to (x, y): curved, or straight across the cut. */
            void turn(Path q, float cx, float cy, float x, float y) { if (shape == Theme.ROUNDED) q.quadTo(cx, cy, x, y); else q.lineTo(x, y); }
            @Override public void draw(Canvas cv) {
                p.setStyle(Paint.Style.FILL); p.setColor(fill); cv.drawPath(outline, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor(line & 0x00FFFFFF | 0x73000000); cv.drawPath(outline, p);
                p.setStrokeWidth(2 * d); p.setColor(line); cv.drawPath(brackets, p);
            }
            @Override public void setAlpha(int a) { p.setAlpha(a); }
            @Override public void setColorFilter(ColorFilter f) { p.setColorFilter(f); }
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        };
    }

    /** Thin dark lines every 3dp, faint enough to leave the wallpaper readable. */
    static Drawable scanlines(Context c) {
        float d = c.getResources().getDisplayMetrics().density;
        return new Drawable() {
            final Paint p = new Paint();
            { p.setColor(0x24000000); }
            @Override public void draw(Canvas cv) {
                Rect b = getBounds();
                for (float y = b.top; y < b.bottom; y += 3 * d) cv.drawRect(b.left, y, b.right, y + d, p);
            }
            @Override public void setAlpha(int a) { p.setAlpha(a); }
            @Override public void setColorFilter(ColorFilter f) { p.setColorFilter(f); }
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        };
    }

    static AlertDialog.Builder dialog(Context c) { return new AlertDialog.Builder(c, R.style.Katana_Dialog); }

    /** Shows the dialog on an opaque HUD frame, inset like the stock dialog background. */
    static AlertDialog show(AlertDialog.Builder b) {
        AlertDialog a = b.create();
        int in = Math.round(16 * b.getContext().getResources().getDisplayMetrics().density);
        a.getWindow().setBackgroundDrawable(new InsetDrawable(frame(b.getContext(), Theme.now(b.getContext()).accent, 0xF20D0E14), in));
        a.show();
        return a;
    }
}
