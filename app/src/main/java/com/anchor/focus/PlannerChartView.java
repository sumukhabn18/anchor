package com.anchor.focus;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;

/** The planner's glowing charts. Each one plays when it first comes into view and glides to every new value after that. */
final class PlannerChartView extends View {
    static final int SCORE = 0, BARS = 1, DOTS = 2, YEAR = 3, GOAL = 4;
    static final int LIT = 0xFFFFA544, PALE = 0xFFFFD698, REST = 0xFFA9C6DA, EMPTY = 0x24DCEEFF, TEXT = 0xFFF1F8FA, MUTED = 0xFFBBD0DA;
    private final SceneArt art = new SceneArt(); private final RectF box = new RectF(); private final android.graphics.Rect visible = new android.graphics.Rect(); private final float d; private final int kind;
    private float[] from = {}, to = {}, shown = {}; private int[] counts = {}; private boolean started; private int picked = -1; private long partyAt; private ValueAnimator run; private LocalDate first;

    PlannerChartView(Context c, int kind) { super(c); this.kind = kind; d = getResources().getDisplayMetrics().density; }
    /** values are 0..1 (below zero: not yet); counts are the real numbers behind them; first is the date of the first value. */
    void set(float[] values, int[] counts, LocalDate first, String description) {
        setContentDescription(description); this.counts = counts; this.first = first; if (java.util.Arrays.equals(values, to)) return;
        boolean reached = kind == SCORE && started && to.length == 1 && to[0] < 1 && values[0] >= 1; from = shown.length == values.length ? shown.clone() : new float[values.length]; to = values.clone();
        if (!AnchorMotion.allowed(getContext())) { shown = to.clone(); started = true; invalidate(); return; }
        if (shown.length != values.length) shown = from.clone(); if (reached) partyAt = SystemClock.uptimeMillis() + 700; if (started) play(); else invalidate();
    }
    /** Starts the entrance once at least half of the chart is on screen. */
    void reveal() { if (started || to.length == 0 || !isShown() || getHeight() == 0 || !getGlobalVisibleRect(visible) || visible.height() < getHeight() / 2) return; started = true; play(); }
    private void play() {
        if (run != null) run.cancel(); run = ValueAnimator.ofFloat(0, 1).setDuration(kind == YEAR ? 1900 : 1150); run.setInterpolator(null);
        run.addUpdateListener(a -> { float q = (float) a.getAnimatedValue(), n = to.length; for (int i = 0; i < n; i++) { float lag = n < 2 ? 0 : i / (n - 1) * (kind == YEAR ? .72f : .45f), f = Math.max(0, Math.min(1, (q - lag) / (1 - (n < 2 ? 0 : kind == YEAR ? .72f : .45f)))); f = 1 - (1 - f) * (1 - f) * (1 - f); shown[i] = from[i] + (Math.max(0, to[i]) - from[i]) * f; } invalidate(); }); run.start();
    }
    @Override protected void onDetachedFromWindow() { if (run != null) run.cancel(); super.onDetachedFromWindow(); }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (kind != YEAR) return super.onTouchEvent(e); int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE) { float slot = slot(); int col = (int) (e.getX() / slot), row = (int) ((e.getY() - 18 * d) / slot), i = col * 7 + row - lead(); picked = row < 0 || row > 6 || i < 0 || i >= to.length || to[i] < 0 ? -1 : i; invalidate(); }
        else if (a == MotionEvent.ACTION_UP) performClick(); else if (a == MotionEvent.ACTION_CANCEL) { picked = -1; invalidate(); }
        return true;
    }
    @Override public boolean performClick() { return super.performClick(); }
    private int lead() { return first.getDayOfWeek().getValue() - 1; }
    private float slot() { return getWidth() / 54f; }
    private Paint type(float size, int color, boolean bold, Paint.Align align) { Paint p = art.fill(color); p.setTextSize(size * getResources().getDisplayMetrics().scaledDensity); p.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL)); p.setTextAlign(align); return p; }

    @Override protected void onDraw(Canvas c) {
        if (to.length == 0) return; if (!started) post(this::reveal); float w = getWidth(), h = getHeight();
        if (kind == SCORE) score(c, w, h); else if (kind == BARS) bars(c, w, h); else if (kind == YEAR) year(c, w, h);
        else if (kind == GOAL) { box.set(0, 0, w, h); c.drawRoundRect(box, h / 2, h / 2, art.fill(EMPTY)); if (shown[0] > 0) { box.right = Math.max(h, w * shown[0]); c.drawRoundRect(box, h / 2, h / 2, art.fade(0, 0, box.right, 0, PALE, LIT)); art.glow(c, box.right - h / 2, h / 2, h * 1.6f, 0x66FFE3B0); } }
        else { float s = Math.min(h, w / 7f - 3 * d); for (int i = 0; i < 7; i++) { float x = (i + .5f) * w / 7f, v = shown[i]; cell(c, x, h / 2, s * (to[i] > 0 ? .8f + .2f * v : .8f), to[i] < 0 ? 0x12DCEEFF : SceneArt.mix(EMPTY, LIT, v), .3f); } }
    }
    private void cell(Canvas c, float x, float y, float s, int color, float round) { box.set(x - s / 2, y - s / 2, x + s / 2, y + s / 2); c.drawRoundRect(box, s * round, s * round, art.fill(color)); }
    private void score(Canvas c, float w, float h) {
        float s = Math.min(w, h), r = s * .41f, x = w / 2, y = h / 2, v = shown[0]; art.glow(c, x, y, r * 1.35f, SceneArt.alpha(LIT, .1f + .3f * v)); c.drawCircle(x, y, r, art.line(EMPTY, s * .085f));
        if (v > .002f) { c.save(); c.rotate(-90, x, y); Paint p = art.line(0xFF000000, s * .085f); p.setShader(new android.graphics.SweepGradient(x, y, new int[]{PALE, LIT, 0xFFFF8A3A, PALE}, new float[]{0, .5f, .96f, 1})); box.set(x - r, y - r, x + r, y + r); c.drawArc(box, 0, 360 * v, false, p); c.restore(); }
        Paint t = type(1, TEXT, true, Paint.Align.CENTER); t.setTextSize(s * .3f); c.drawText(String.valueOf(Math.round(v * 100)), x, y + s * .105f, t);
        long age = SystemClock.uptimeMillis() - partyAt; if (partyAt == 0 || age > 1300) return;
        if (age >= 0) { float q = age / 1300f; int[] col = {PALE, LIT, 0xFF7FF0CB, 0xFFC1A8F5, 0xFFFFFFFF}; for (int i = 0; i < 34; i++) { c.save(); c.rotate(i * 10.6f + i % 3 * 4, x, y); float out = r * (.75f + q * (.55f + i % 5 * .12f)); c.drawLine(x, y - out, x, y - out - s * .05f * (1 - q), art.line(SceneArt.alpha(col[i % 5], 1 - q), s * .022f)); c.restore(); } }
        postInvalidateOnAnimation();
    }
    private void bars(Canvas c, float w, float h) {
        float slot = w / 7f, wide = Math.min(24 * d, slot * .62f), base = h - 21 * d, tall = base - 20 * d; int today = -1; for (int i = 0; i < 7; i++) if (to[i] >= 0) today = i;
        for (int i = 0; i < 7; i++) { float x = slot * (i + .5f), top = base - Math.max(3 * d, tall * shown[i]); boolean now = i == today; box.set(x - wide / 2, top, x + wide / 2, base); float r = Math.min(6 * d, box.height() / 2);
            c.drawRoundRect(box, r, r, to[i] <= 0 ? art.fill(EMPTY) : now ? art.fade(0, top, 0, base, PALE, LIT) : art.fade(0, top, 0, base, 0xFFD6E6F0, 0xFF7FA3BD));
            if (counts[i] > 0) c.drawText(String.valueOf(Math.round(counts[i] * Math.min(1, to[i] <= 0 ? 1 : shown[i] / to[i]))), x, top - 5 * d, type(12, now ? PALE : TEXT, true, Paint.Align.CENTER));
            c.drawText(first.plusDays(i).getDayOfWeek().getDisplayName(TextStyle.NARROW, Locale.getDefault()), x, h - 4 * d, type(12, now ? PALE : MUTED, now, Paint.Align.CENTER)); }
    }
    private void year(Canvas c, float w, float h) {
        float slot = slot(), s = slot * .78f, top = 18 * d; int lead = lead();
        if (picked >= 0) c.drawText(first.plusDays(picked).format(DateTimeFormatter.ofPattern("d MMMM", Locale.getDefault())) + "  ·  " + counts[picked] + (counts[picked] == 1 ? " win" : " wins"), 0, 11 * d, type(12, PALE, true, Paint.Align.LEFT));
        else for (int m = 1; m <= 12; m++) { int i = first.withMonth(m).getDayOfYear() - 1; c.drawText(first.withMonth(m).getMonth().getDisplayName(TextStyle.SHORT, Locale.getDefault()), (i + lead) / 7 * slot, 11 * d, type(9.5f, MUTED, false, Paint.Align.LEFT)); }
        for (int i = 0; i < to.length; i++) { int at = i + lead; float x = (at / 7 + .5f) * slot, y = top + (at % 7 + .5f) * slot; cell(c, x, y, s, to[i] < 0 ? 0x12DCEEFF : SceneArt.mix(EMPTY, SceneArt.mix(0xFFB9763C, 0xFFFFC26B, shown[i]), shown[i] <= 0 ? 0 : .35f + .65f * shown[i]), .28f);
            if (i == picked || to[i] >= 0 && (i == to.length - 1 || to[i + 1] < 0)) c.drawRoundRect(box, s * .28f, s * .28f, art.line(0xFFFFFFFF, d)); }
    }
}
