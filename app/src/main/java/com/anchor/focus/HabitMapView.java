package com.anchor.focus;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Consistency heatmap (Monday-first columns, newest week on the right). Also renders widget bitmaps. */
final class HabitMapView extends View {
    private float[] values = new float[0]; private int weeks = 1;
    HabitMapView(Context c) { super(c); }
    void set(float[] v, int weeks) { values = v; this.weeks = weeks; setContentDescription(describe(v)); invalidate(); }
    @Override protected void onDraw(Canvas c) { draw(c, getWidth(), getHeight(), values, weeks, getResources().getDisplayMetrics().density); }

    static Bitmap bitmap(float[] v, int weeks, int w, int h, float density) {
        Bitmap b = Bitmap.createBitmap(Math.max(1, w), Math.max(1, h), Bitmap.Config.ARGB_8888);
        draw(new Canvas(b), w, h, v, weeks, density); return b;
    }
    static void draw(Canvas c, int w, int h, float[] v, int weeks, float density) {
        if (weeks <= 0 || v.length < weeks * 7) return;
        float gap = 3 * density, cell = Math.min((w - gap * (weeks - 1)) / weeks, (h - gap * 6) / 7f);
        if (cell <= 0) return;
        float left = (w - (cell * weeks + gap * (weeks - 1))) / 2f, top = (h - (cell * 7 + gap * 6)) / 2f, r = cell * .28f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); RectF box = new RectF();
        int lastFilled = -1; for (int i = 0; i < v.length; i++) if (v[i] >= 0) lastFilled = i;
        for (int i = 0; i < weeks * 7; i++) {
            int col = i / 7, row = i % 7;
            box.set(left + col * (cell + gap), top + row * (cell + gap), left + col * (cell + gap) + cell, top + row * (cell + gap) + cell);
            p.setStyle(Paint.Style.FILL);
            p.setColor(v[i] < 0 ? 0x0AFFFFFF : blend(0xFF2E4248, 0xFF9BEFBC, v[i]));
            c.drawRoundRect(box, r, r, p);
            if (i == lastFilled) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f * density); p.setColor(0xFFF3FAF6); c.drawRoundRect(box, r, r, p); }
        }
    }
    private static int blend(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255, br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
        return 0xFF000000 | Math.round(ar + (br - ar) * t) << 16 | Math.round(ag + (bg - ag) * t) << 8 | Math.round(ab + (bb - ab) * t);
    }
    private static String describe(float[] v) {
        int full = 0, days = 0; for (float x : v) if (x >= 0) { days++; if (x >= 1f) full++; }
        return "Consistency map: " + full + " of " + days + " tracked days fully covered";
    }
}
