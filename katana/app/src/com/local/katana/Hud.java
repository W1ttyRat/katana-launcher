// Cyber HUD styling: neon frame with angled corner brackets (dock, Remove bar, dialogs), faint scanline overlay, and themed dialogs, also for typing a text and picking a color.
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
import android.text.InputFilter;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;
import java.util.function.Consumer;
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

    /** Dialog with one text field; then gets the trimmed text on OK. */
    static AlertDialog.Builder ask(Context c, String title, String message, String text, String description, Consumer<String> then) {
        int d = Math.round(8 * c.getResources().getDisplayMetrics().density);
        EditText t = new EditText(c);
        t.setFilters(new InputFilter[] { new InputFilter.LengthFilter(HomeStore.MAX_NAME) });
        t.setText(text); t.setSingleLine(); t.setSelectAllOnFocus(true); t.setContentDescription(description);
        FrameLayout box = new FrameLayout(c);
        box.setPadding(3 * d, d, 3 * d, 0); box.addView(t);
        return dialog(c).setTitle(title).setMessage(message).setView(box)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("OK", (x, w) -> then.accept(t.getText().toString().trim()));
    }

    private static final String[] COLOR_NAMES = { "Violet", "Pink", "Cyan", "Blue", "Green", "Amber", "Red", "White" };
    private static final int[] COLORS = { Theme.VIOLET, Theme.PINK, 0xFF00E5FF, 0xFF5AA2FF, 0xFF3DDC97, 0xFFFFC400, 0xFFFF6B6B, 0xFFFFFFFF };

    /** Name of a preset color, else its hex code. */
    static String colorName(int color) {
        for (int i = 0; i < COLORS.length; i++) if (COLORS[i] == color) return COLOR_NAMES[i];
        return String.format("#%06X", color & 0xFFFFFF);
    }
    /** Dialog with the preset colors and any hex color; now is the checked one, null for none. show opens the second dialog, for the hex color. */
    static AlertDialog.Builder pickColor(Context c, String title, String hexHint, Integer now, Consumer<AlertDialog.Builder> show, Consumer<Integer> then) {
        int n = COLORS.length, at = now == null ? -1 : n;
        CharSequence[] items = new CharSequence[n + 1];
        for (int i = 0; i < n; i++) {
            if (now != null && COLORS[i] == now) at = i;
            SpannableString s = new SpannableString("\u25CF  " + COLOR_NAMES[i]);
            s.setSpan(new ForegroundColorSpan(COLORS[i]), 0, 1, 0);
            items[i] = s;
        }
        items[n] = "Custom";
        return dialog(c).setTitle(title).setSingleChoiceItems(items, at, (d, w) -> {
            d.dismiss();
            if (w < n) { then.accept(COLORS[w]); return; }
            show.accept(ask(c, title, hexHint, now == null ? "#" : String.format("#%06X", now & 0xFFFFFF), "Hex color", v -> {
                Integer h = hex(v);
                if (h != null) then.accept(h); else Toast.makeText(c, "Not a color, use 6 hex digits", Toast.LENGTH_LONG).show();
            }));
        });
    }
    /** The opaque color for six hex digits with or without a #, or null. */
    static Integer hex(String s) {
        s = s.replace("#", "");
        return s.matches("[0-9a-fA-F]{6}") ? 0xFF000000 | Integer.parseInt(s, 16) : null;
    }
}
