// Cyber HUD styling: neon frame with angled corner brackets (dock, Remove bar, dialogs), faint scanline overlay, and themed dialogs, also for typing a text and picking a color.
package com.local.katana;
import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.SpannableString;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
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
        Fonts.watch(a.getWindow().getDecorView());
        return a;
    }

    /** Search field on a glass card; ime is the keyboard's enter action. */
    static EditText searchBox(Context c, String hint, int ime, Runnable changed) {
        int pad = Math.round(20 * c.getResources().getDisplayMetrics().density);
        EditText t = new EditText(c);
        t.setHint(hint); t.setSingleLine(); t.setTextColor(Color.WHITE); t.setHintTextColor(0x99FFFFFF);
        t.setBackground(Theme.now(c).card(c, 28)); t.setPadding(pad, 0, pad, 0);
        t.setImeOptions(ime);
        t.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int n) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int n) { }
            @Override public void afterTextChanged(Editable e) { changed.run(); }
        });
        return t;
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
        return code(color);
    }
    /**
     * Dialog with the preset colors and any other; now is the checked one, null for none. show opens the second dialog, for the other colors; hint is its message, or null.
     * wall adds "From wallpaper", for which then gets null, checked if true; null leaves it out.
     */
    static AlertDialog.Builder pickColor(Context c, String title, String hint, Integer now, Boolean wall, Function<AlertDialog.Builder, AlertDialog> show, Consumer<Integer> then) {
        List<CharSequence> items = new ArrayList<>();
        if (wall != null) items.add("From wallpaper");
        int first = items.size(), n = first + COLORS.length, at = now != null ? n : wall != null && wall ? 0 : -1;
        for (int i = 0; i < COLORS.length; i++) {
            if (now != null && COLORS[i] == now) at = first + i;
            SpannableString s = new SpannableString("\u25CF  " + COLOR_NAMES[i]);
            s.setSpan(new ForegroundColorSpan(COLORS[i]), 0, 1, 0);
            items.add(s);
        }
        items.add("Custom");
        return dialog(c).setTitle(title).setSingleChoiceItems(items.toArray(new CharSequence[0]), at, (d, w) -> {
            d.dismiss();
            if (w == n) mixColor(c, title, hint, now == null ? Theme.VIOLET : now, show, then);
            else then.accept(w < first ? null : COLORS[w - first]);
        });
    }

    /** Dialog with sliders for hue, saturation and brightness, a preview, and the hex code, which can be typed too. A bad code keeps it open. */
    private static void mixColor(Context c, String title, String hint, int now, Function<AlertDialog.Builder, AlertDialog> show, Consumer<Integer> then) {
        float d = c.getResources().getDisplayMetrics().density;
        int pad = Math.round(24 * d);
        float[] hsv = new float[3], max = { 360, 1, 1 }; // kept apart from the color, which forgets the hue when it is grey
        String[] names = { "Hue", "Saturation", "Brightness" };
        SeekBar[] bars = new SeekBar[3];
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL); box.setPadding(pad, pad / 3, pad, 0);
        GradientDrawable preview = new GradientDrawable();
        preview.setCornerRadius(8 * d); preview.setStroke(Math.round(d), 0x33FFFFFF);
        View swatch = new View(c); swatch.setBackground(preview);
        box.addView(swatch, new LinearLayout.LayoutParams(-1, Math.round(40 * d)));
        EditText code = new EditText(c);
        code.setSingleLine(); code.setContentDescription("Hex color"); code.setHint("#8F86FF");
        code.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        boolean[] own = new boolean[1]; // a change made here, not by the user
        Runnable paint = () -> {
            preview.setColor(Color.HSVToColor(hsv));
            for (int i = 0; i < 3; i++) {
                int[] ends = new int[i == 0 ? 7 : 2]; // the hues, or from none to all of the other two
                for (int k = 0; k < ends.length; k++) {
                    float[] x = i == 0 ? new float[] { 60 * k, 1, 1 } : hsv.clone();
                    if (i > 0) x[i] = k;
                    ends[k] = Color.HSVToColor(x);
                }
                ((GradientDrawable) bars[i].getProgressDrawable()).setColors(ends);
            }
        };
        Runnable place = () -> { own[0] = true; for (int i = 0; i < 3; i++) bars[i].setProgress(Math.round(hsv[i] / max[i] * bars[i].getMax())); own[0] = false; };
        for (int i = 0; i < 3; i++) {
            int at = i;
            TextView label = new TextView(c); label.setText(names[i]); label.setPadding(0, pad / 2, 0, 0);
            SeekBar b = bars[i] = new SeekBar(c);
            GradientDrawable track = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, null);
            track.setCornerRadius(6 * d);
            b.setProgressDrawable(track); b.setMinHeight(Math.round(12 * d)); b.setMaxHeight(Math.round(12 * d));
            b.setThumbTintList(ColorStateList.valueOf(Color.WHITE)); b.setSplitTrack(false);
            b.setMax(i == 0 ? 360 : 100); b.setContentDescription(names[i]);
            b.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar s, int p, boolean user) {
                    if (own[0]) return;
                    hsv[at] = p * max[at] / s.getMax(); paint.run();
                    own[0] = true; code.setText(code(Color.HSVToColor(hsv))); code.setError(null); own[0] = false;
                }
                @Override public void onStartTrackingTouch(SeekBar s) { s.getParent().requestDisallowInterceptTouchEvent(true); } // the dialog scrolls on a low screen
                @Override public void onStopTrackingTouch(SeekBar s) { }
            });
            box.addView(label); box.addView(b, new LinearLayout.LayoutParams(-1, Math.round(40 * d)));
        }
        Color.colorToHSV(now, hsv); place.run(); paint.run();
        code.setText(code(now));
        code.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int n) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int n) { }
            @Override public void afterTextChanged(Editable e) {
                Integer h = own[0] ? null : hex(e.toString().trim());
                if (h != null) { Color.colorToHSV(h, hsv); place.run(); paint.run(); }
            }
        });
        box.addView(code);
        ScrollView scroll = new ScrollView(c); scroll.addView(box);
        AlertDialog a = show.apply(dialog(c).setTitle(title).setMessage(hint).setView(scroll).setNegativeButton("Cancel", null).setPositiveButton("OK", null));
        a.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> { // set here, as the builder's listener always closes the dialog
            Integer h = hex(code.getText().toString().trim());
            if (h == null) { code.requestFocus(); code.setError("Not a color. Use 6 hex digits, like #8F86FF."); return; }
            a.dismiss(); then.accept(h);
        });
    }
    private static String code(int color) { return String.format("#%06X", color & 0xFFFFFF); }
    /** The opaque color for six hex digits with or without a #, or null. */
    static Integer hex(String s) {
        s = s.replace("#", "");
        return s.matches("[0-9a-fA-F]{6}") ? 0xFF000000 | Integer.parseInt(s, 16) : null;
    }
}
