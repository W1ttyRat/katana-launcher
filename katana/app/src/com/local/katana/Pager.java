// Horizontal pager for the home screen: equal-width pages in a row that follow the finger and settle on a whole page.
package com.local.katana;
import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
class Pager extends HorizontalScrollView {
    final LinearLayout pages;
    private final Runnable scrolled;
    private float downX, downY;
    private int fling; // direction of the fling that ended the touch, 0 if none
    Pager(Context c, Runnable scrolled) {
        super(c);
        this.scrolled = scrolled;
        pages = new LinearLayout(c);
        addView(pages, new LayoutParams(-2, -1));
        setHorizontalScrollBarEnabled(false); setOverScrollMode(OVER_SCROLL_NEVER);
    }
    int page() { return getWidth() == 0 ? 0 : Math.round(getScrollX() / (float) getWidth()); }
    void go(int p) { smoothScrollTo(Math.max(0, Math.min(pages.getChildCount() - 1, p)) * getWidth(), 0); }

    @Override protected void onMeasure(int w, int h) {
        for (int i = 0; i < pages.getChildCount(); i++) {
            View v = pages.getChildAt(i);
            if (v.getLayoutParams().width != MeasureSpec.getSize(w)) { v.getLayoutParams().width = MeasureSpec.getSize(w); v.forceLayout(); pages.forceLayout(); }
        }
        super.onMeasure(w, h);
    }
    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { downX = e.getX(); downY = e.getY(); }
        // a mostly vertical swipe opens the app list, so it must not drag the page sideways
        else if (e.getActionMasked() == MotionEvent.ACTION_MOVE && Math.abs(e.getY() - downY) > Math.abs(e.getX() - downX)) return false;
        return super.onInterceptTouchEvent(e);
    }
    @Override public void fling(int vx) { fling = vx > 0 ? 1 : -1; }
    @Override public boolean onTouchEvent(MotionEvent e) {
        boolean r = super.onTouchEvent(e);
        int a = e.getActionMasked(), w = getWidth();
        if ((a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) && w > 0) {
            go(fling > 0 ? (getScrollX() + w - 1) / w : fling < 0 ? getScrollX() / w : page());
            fling = 0;
        }
        return r;
    }
    @Override protected void onScrollChanged(int l, int t, int ol, int ot) { super.onScrollChanged(l, t, ol, ot); scrolled.run(); }
}
