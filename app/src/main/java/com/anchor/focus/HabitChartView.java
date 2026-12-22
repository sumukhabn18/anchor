package com.anchor.focus;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

/** One-series habit charts: line, columns and a progress ring. Touch or drag to read any point. */
final class HabitChartView extends View {
    static final int LINE = 0, BARS = 1, RING = 2;
    private static final int MINT = 0xFF9BEFBC, AMBER = 0xFFF2C46D, TEXT = 0xFFEAF6EF, MUTED = 0xFFABBDB7, GRID = 0x24FFFFFF, SURFACE = 0xFF1A3037;

    /** values below zero are gaps; axis entries may be null; warn is a bar to flag in amber, or -1. */
    static final class Data {
        final int kind; final float[] values; final float max; final String[] axis, tips; final String unit; int warn = -1;
        Data(int kind, float[] values, float max, String[] axis, String[] tips, String unit) {
            this.kind = kind; this.values = values; this.max = Math.max(1, max); this.axis = axis; this.tips = tips; this.unit = unit;
        }
    }
    private Data data; private int picked = -1;
    HabitChartView(Context c) { super(c); }
    void set(Data d, String title) {
        data = d; picked = -1;
        StringBuilder s = new StringBuilder(title).append(". ");
        if (d.kind == RING) s.append(Math.round(d.values[0])).append(" of ").append(Math.round(d.max));
        else if (d.kind == LINE) { int n = d.values.length; s.append("From ").append(Math.max(0, Math.round(d.values[0]))).append(" to ").append(Math.max(0, Math.round(d.values[n - 1]))); }
        else for (String t : d.tips) s.append(t).append(". ");
        setContentDescription(s); invalidate();
    }
    @Override protected void onDraw(Canvas c) { if (data != null) draw(c, getWidth(), getHeight(), data, picked, getResources().getDisplayMetrics().density); }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (data == null || data.kind == RING) return super.onTouchEvent(e);
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE) {
            float d = getResources().getDisplayMetrics().density, left = 34 * d, slot = (getWidth() - left - 8 * d) / data.values.length;
            int i = Math.max(0, Math.min(data.values.length - 1, (int) ((e.getX() - left) / slot)));
            if (i != picked) { picked = i; invalidate(); }
        } else if (a == MotionEvent.ACTION_UP) performClick(); // the reading stays up until another point is touched
        else if (a == MotionEvent.ACTION_CANCEL) { picked = -1; invalidate(); } // it was a scroll, not a reading
        return true;
    }
    @Override public boolean performClick() { return super.performClick(); }

    static Bitmap bitmap(Data data, int w, int h, float density) {
        Bitmap b = Bitmap.createBitmap(Math.max(1, w), Math.max(1, h), Bitmap.Config.ARGB_8888);
        draw(new Canvas(b), w, h, data, -1, density); return b;
    }

    private static void draw(Canvas c, int w, int h, Data v, int picked, float d) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        if (v.kind == RING) { ring(c, w, h, v, p, d); return; }
        int n = v.values.length; if (n == 0) return;
        float left = 34 * d, right = w - 8 * d, top = 24 * d, bottom = h - 20 * d, slot = (right - left) / n;
        if (slot <= 0 || bottom <= top) return;

        p.setTextSize(10 * d); p.setTextAlign(Paint.Align.RIGHT);
        for (int g = 0; g <= 2; g++) {
            if (g == 1 && v.max % 2 != 0) continue; // only whole-number ticks
            float y = bottom - (bottom - top) * g / 2f;
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor(GRID); c.drawLine(left, y, right, y, p);
            p.setStyle(Paint.Style.FILL); p.setColor(MUTED); c.drawText(String.valueOf(Math.round(v.max * g / 2f)), left - 7 * d, y + 3.5f * d, p);
        }
        for (int i = 0; i < n; i++) if (v.axis[i] != null) {
            float half = p.measureText(v.axis[i]) / 2, x = Math.max(left + half, Math.min(right - half, left + slot * (i + .5f)));
            p.setTextAlign(Paint.Align.CENTER); c.drawText(v.axis[i], x, h - 5 * d, p);
        }
        int label = v.kind == LINE ? n - 1 : v.warn;
        if (v.kind == BARS && label < 0) { for (int i = 0; i < n; i++) if (v.values[i] > 0 && (label < 0 || v.values[i] >= v.values[label])) label = i; }

        if (v.kind == LINE) {
            Path line = new Path(), wash = new Path(); int first = -1; float x = 0;
            for (int i = 0; i < n; i++) { if (v.values[i] < 0) continue;
                x = left + slot * (i + .5f); float y = y(v, i, top, bottom);
                if (first < 0) { first = i; line.moveTo(x, y); wash.moveTo(x, bottom); } else line.lineTo(x, y);
                wash.lineTo(x, y); }
            if (first < 0) return;
            wash.lineTo(x, bottom); wash.close();
            p.setStyle(Paint.Style.FILL); p.setColor(0x1F9BEFBC); c.drawPath(wash, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2 * d); p.setStrokeJoin(Paint.Join.ROUND); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(MINT); c.drawPath(line, p);
        } else for (int i = 0; i < n; i++) { if (v.values[i] <= 0) continue;
            float half = Math.min(24 * d, slot - 2 * d) / 2, x = left + slot * (i + .5f), y = y(v, i, top, bottom), r = Math.min(4 * d, Math.min(half, bottom - y));
            Path bar = new Path(); bar.addRoundRect(new RectF(x - half, y, x + half, bottom), new float[]{r, r, r, r, 0, 0, 0, 0}, Path.Direction.CW);
            p.setStyle(Paint.Style.FILL); p.setColor(i == v.warn ? AMBER : MINT); p.setAlpha(picked >= 0 && picked != i ? 110 : 255); c.drawPath(bar, p); }

        int at = picked >= 0 ? picked : label; if (at < 0 || at >= n) return;
        float x = left + slot * (at + .5f), y = v.values[at] < 0 ? bottom : y(v, at, top, bottom);
        if (picked >= 0) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor(0x66FFFFFF); if (v.kind == LINE) c.drawLine(x, top, x, bottom, p); }
        if (v.kind == LINE && v.values[at] >= 0) { p.setStyle(Paint.Style.FILL); p.setColor(SURFACE); c.drawCircle(x, y, 6 * d, p); p.setColor(MINT); c.drawCircle(x, y, 4 * d, p); }
        String s = picked >= 0 ? v.tips[at] : Math.round(Math.max(0, v.values[at])) + v.unit;
        p.setStyle(Paint.Style.FILL); p.setTextSize(12 * d); p.setTextAlign(Paint.Align.CENTER); p.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        float half = p.measureText(s) / 2 + (picked >= 0 ? 8 * d : 0), tx = Math.max(half, Math.min(w - half, x)), ty = picked >= 0 ? 15 * d : y - 9 * d;
        if (picked >= 0) { p.setColor(0xFF31505A); c.drawRoundRect(new RectF(tx - half, 0, tx + half, 21 * d), 7 * d, 7 * d, p); }
        p.setColor(TEXT); c.drawText(s, tx, ty, p);
    }
    private static float y(Data v, int i, float top, float bottom) { return bottom - (bottom - top) * Math.min(1, v.values[i] / v.max); }
    private static void ring(Canvas c, int w, int h, Data v, Paint p, float d) {
        float stroke = 8 * d, r = Math.min(w, h) / 2f - stroke / 2 - d, x = w / 2f, y = h / 2f;
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(stroke); p.setColor(0x339BEFBC); c.drawCircle(x, y, r, p);
        p.setStrokeCap(Paint.Cap.ROUND); p.setColor(MINT);
        if (v.values[0] > 0) c.drawArc(new RectF(x - r, y - r, x + r, y + r), -90, 360 * Math.min(1, v.values[0] / v.max), false, p);
        p.setStyle(Paint.Style.FILL); p.setColor(TEXT); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(20 * d); p.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        c.drawText(Math.round(v.values[0]) + "/" + Math.round(v.max), x, y + 7 * d, p);
    }

    /** Momentum over the days ending today, dated on the axis. */
    static Data momentum(float[] series) {
        int n = series.length; String[] axis = new String[n], tips = new String[n]; java.time.LocalDate t = java.time.LocalDate.now();
        java.time.format.DateTimeFormatter f = java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale.getDefault());
        for (int i = 0; i < n; i++) tips[i] = t.minusDays(n - 1L - i).format(f) + "  ·  " + (series[i] < 0 ? "not started" : String.valueOf(Math.round(series[i])));
        axis[n - 1] = "Today";
        if (n >= 14) { axis[0] = t.minusDays(n - 1L).format(f); axis[(n - 1) / 2] = t.minusDays(n - 1L - (n - 1) / 2).format(f); }
        return new Data(LINE, series, 100, axis, tips, "");
    }
}
