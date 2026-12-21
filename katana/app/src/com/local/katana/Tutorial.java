// First-use tutorial: a card on the home screen with three things to try, for new installs only. Doing a step, or tapping Next, shows the following one.
package com.local.katana;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
final class Tutorial {
    static final int APPS = 0, HOLD = 1, CUT = 2, DONE = 3; // steps
    static final String DEMO = "tutorial"; // action of a cut drawn for the CUT step in a direction that has none; does nothing
    private static final String STEP = "tutorial"; // pref in "home": the step reached
    private static final String[] TITLES = { "Swipe up", "Long-press", "Draw a cut" }, TEXTS = {
            "All your apps are one swipe up from anywhere on this screen.",
            "Hold an empty spot to add widgets or open the settings, or an app for its options.",
            "Make one quick diagonal stroke. What each direction opens is up to you, in Settings > Cut gestures." },
            TALKBACK = { "With TalkBack, swipe with two fingers.", "With TalkBack, double-tap and hold.", "With TalkBack, draw with two fingers." };

    private final Context c;
    private final FrameLayout desk;
    private final LinearLayout card;
    private final TextView title, text, next;
    int step;

    /** Whether to show it: not finished, and the app was never updated, so nobody who already knows Katana sees it. */
    static boolean due(Context c) {
        try {
            PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return due(c.getSharedPreferences("home", 0).getInt(STEP, APPS), p.firstInstallTime, p.lastUpdateTime);
        } catch (PackageManager.NameNotFoundException e) { return false; }
    }
    static boolean due(int step, long installed, long updated) { return step < DONE && installed == updated; }

    /** Puts the card on desk, above the dock. It takes no touches but on its buttons. */
    Tutorial(Context c, FrameLayout desk) {
        this.c = c; this.desk = desk;
        Theme theme = Theme.now(c);
        int d = Math.round(8 * c.getResources().getDisplayMetrics().density);
        card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL); card.setPadding(3 * d, 2 * d, d, d);
        card.setBackground(Hud.frame(c, theme.accent, 0xF20D0E14));
        title = new TextView(c); title.setTextSize(18); title.setTextColor(theme.accent);
        text = new TextView(c); text.setTextSize(15); text.setTextColor(Color.WHITE); text.setPadding(0, d / 2, 2 * d, d);
        LinearLayout words = new LinearLayout(c); // read out as one when the step changes
        words.setOrientation(LinearLayout.VERTICAL); words.addView(title); words.addView(text);
        words.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); words.setScreenReaderFocusable(true);
        card.addView(words);
        LinearLayout buttons = new LinearLayout(c);
        buttons.setGravity(Gravity.END);
        buttons.addView(button("Skip tutorial", 0xFFA7A5C4, () -> go(DONE)));
        next = button("Next", theme.accent, () -> go(step + 1));
        buttons.addView(next);
        card.addView(buttons, new LinearLayout.LayoutParams(-1, -2));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        lp.setMargins(2 * d, 0, 2 * d, 15 * d); // the dock and page dots take 108dp
        desk.addView(card, lp);
        go(c.getSharedPreferences("home", 0).getInt(STEP, APPS));
    }
    private TextView button(String label, int color, Runnable tap) {
        int d = Math.round(8 * c.getResources().getDisplayMetrics().density);
        android.widget.Button b = new android.widget.Button(c, null, android.R.attr.borderlessButtonStyle);
        b.setText(label); b.setAllCaps(false); b.setTextColor(color); b.setTextSize(15); b.setMinHeight(6 * d); b.setOnClickListener(v -> tap.run());
        return b;
    }

    /** The user just did what a step asks for. */
    void did(int s) { if (s == step) go(s + 1); }

    private void go(int s) {
        if (s != step) c.getSharedPreferences("home", 0).edit().putInt(STEP, s).apply();
        step = s;
        if (s == DONE) { desk.removeView(card); return; }
        title.setText(TITLES[s] + "  " + (s + 1) + "/3");
        text.setText(c.getSystemService(AccessibilityManager.class).isTouchExplorationEnabled() ? TEXTS[s] + " " + TALKBACK[s] : TEXTS[s]);
        next.setText(s == CUT ? "Done" : "Next");
    }
}
