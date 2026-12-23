package com.anchor.focus;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

/** A glass that fills as you drink: a jug tips in, pours, and the ice rides the rising water. */
final class WaterGlassView extends View {
    private final SceneArt art = new SceneArt(); private final Path path = new Path(), clip = new Path(); private final RectF box = new RectF(); private final android.graphics.Rect visible = new android.graphics.Rect();
    private float level, from, to = -1, q = 1; private boolean pouring, dark; private ValueAnimator run;
    WaterGlassView(Context c) { super(c); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
    void set(float next, boolean dark) {
        this.dark = dark; next = Math.max(0, Math.min(1, next)); if (next == to) { invalidate(); return; }
        if (run != null) run.cancel();
        if (to < 0 || !AnchorMotion.allowed(getContext())) { level = to = next; q = 1; invalidate(); return; }
        pouring = next > to; from = level; to = next;
        run = ValueAnimator.ofFloat(0, 1).setDuration(pouring ? 2100 : 700); run.setInterpolator(null);
        run.addUpdateListener(a -> { q = (float) a.getAnimatedValue(); float f = pouring ? Math.max(0, Math.min(1, (q - .3f) / .5f)) : q; level = from + (to - from) * f * f * (3 - 2 * f); invalidate(); }); run.start();
    }
    @Override protected void onDetachedFromWindow() { if (run != null) run.cancel(); level = Math.max(0, to); q = 1; super.onDetachedFromWindow(); }
    @Override protected void onDraw(Canvas c) {
        boolean moving = AnchorMotion.allowed(getContext()); float t = moving ? SystemClock.uptimeMillis() % 3_600_000L * .001f : 1;
        float s = Math.min(getWidth() / 300f, getHeight() / 280f); c.save(); c.translate((getWidth() - 300 * s) / 2, 24 * s); c.scale(s, s); // 24 units of headroom for the jug
        float topY = 74, botY = 246, tl = 72, tr = 228, bl = 92, br = 208; boolean active = q < 1;
        art.glow(c, 150, 246, 100, dark ? 0x40000000 : 0x22355C80);
        clip.reset(); clip.moveTo(tl + 5, topY); clip.lineTo(bl + 4, botY - 14); clip.quadTo(bl + 6, botY - 6, bl + 16, botY - 6); clip.lineTo(br - 16, botY - 6); clip.quadTo(br - 6, botY - 6, br - 4, botY - 14); clip.lineTo(tr - 5, topY); clip.close();
        c.drawPath(clip, art.fill(dark ? 0x1FFFFFFF : 0x66FFFFFF));
        float y = botY - 6 - (botY - topY - 24) * level, swell = active && pouring && q > .3f ? 5.5f : 1.9f;
        if (pouring && q > .24f && q < .82f) { // stream
            float head = Math.min(1, (q - .24f) / .08f), tail = Math.max(0, (q - .74f) / .08f), y0 = 52; float end = Math.max(y, 60);
            c.drawLine(172, y0 + (end - y0) * tail, 169, y0 + (end - y0) * head, art.line(0xE66FB1E6, 7)); c.drawLine(170.5f, y0 + (end - y0) * tail, 167.5f, y0 + (end - y0) * head, art.line(0x99FFFFFF, 1.8f));
        }
        if (level > .005f) {
            c.save(); c.clipPath(clip);
            for (int layer = 0; layer < 2; layer++) {
                path.reset(); path.moveTo(60, botY); for (int i = 0; i <= 24; i++) { float x = 60 + i * 7.5f; path.lineTo(x, y - (layer == 0 ? 4 : 0) + (float) Math.sin(i * .5f + t * (layer == 0 ? 1.9f : 2.6f) + layer * 1.6f) * swell); } path.lineTo(240, botY); path.close();
                c.drawPath(path, layer == 0 ? art.fill(0x997FBCE8) : art.fade(0, y, 0, botY, 0xF07DBBEA, 0xF04A8FCB, 0xF02F6FAE));
            }
            for (int i = 0; i < 9; i++) { float f = (t * (.16f + i % 3 * .05f) + i * .13f) % 1f, by = botY - 12 - f * (botY - 12 - y); c.drawCircle(104 + i * 11.5f + (float) Math.sin(t * 2 + i) * 2, by, 1.2f + i % 3 * .8f, art.fill(SceneArt.alpha(0xFFFFFFFF, .55f * (1 - f)))); }
            if (level > .16f) for (int i = 0; i < 3; i++) { // ice
                float x = 117 + i * 33, iy = y + 7 + (float) Math.sin(t * 1.5f + i * 1.8f) * (swell * .8f); c.save(); c.rotate(-12 + i * 13 + (float) Math.sin(t * 1.1f + i) * 5, x, iy); box.set(x - 14, iy - 13, x + 14, iy + 13);
                c.drawRoundRect(box, 6, 6, art.fill(0x73F2FAFF)); c.drawRoundRect(box, 6, 6, art.line(0xB3FFFFFF, 1.4f)); c.drawLine(x - 7, iy - 7, x - 1, iy - 8, art.line(0xE6FFFFFF, 2)); c.restore(); }
            c.restore();
        }
        int edge = dark ? 0x80CFE6F2 : 0xA68FAEC4;
        path.reset(); path.moveTo(tl, topY); path.lineTo(bl, botY - 14); path.quadTo(bl + 2, botY, bl + 16, botY); path.lineTo(br - 16, botY); path.quadTo(br - 2, botY, br, botY - 14); path.lineTo(tr, topY); c.drawPath(path, art.line(edge, 2.6f));
        box.set(tl, topY - 6, tr, topY + 6); c.drawOval(box, art.line(edge, 2)); c.drawLine(tl + 14, topY + 20, bl + 9, botY - 34, art.line(0x80FFFFFF, 4));
        for (int i = 1; i < 8; i++) { float my = botY - 6 - (botY - topY - 24) * i / 8f, mx = br + (tr - br) * (botY - my) / (botY - topY); c.drawLine(mx - (i % 2 == 0 ? 17 : 11), my, mx - 5, my, art.line(dark ? 0x73FFFFFF : 0x8C6E93AF, 1.6f)); }
        if (active && pouring) { // jug
            float in = Math.min(1, q / .2f), out = Math.max(0, (q - .84f) / .16f), show = Math.min(in, 1 - out), tip = Math.max(0, Math.min(1, (q - .12f) / .12f)) * (1 - Math.max(0, Math.min(1, (q - .76f) / .1f)));
            c.save(); c.translate(222 + (1 - show) * 46, 34 - (1 - show) * 26); c.rotate(-8 - 40 * tip); int a = Math.round(255 * show); c.saveLayerAlpha(-90, -90, 90, 90, a);
            box.set(14, -20, 44, 18); c.drawOval(box, art.line(dark ? 0xFFCFE6F2 : 0xFF9DB9CC, 5));
            path.reset(); path.moveTo(-40, -28); path.lineTo(-28, -20); path.lineTo(-24, 24); path.quadTo(-23, 31, -14, 31); path.lineTo(16, 31); path.quadTo(25, 31, 26, 24); path.lineTo(30, -28); path.close(); c.drawPath(path, art.fill(0xF2F4FAFD));
            c.save(); c.clipPath(path); c.rotate(8 + 40 * tip, 0, 4); c.drawRect(-80, -4 + 8 * q, 80, 80, art.fade(0, -4, 0, 40, 0xFF7DBBEA, 0xFF4A8FCB)); c.restore(); c.drawPath(path, art.line(dark ? 0xFFCFE6F2 : 0xFF9DB9CC, 2)); c.restore(); c.restore();
        }
        c.restore();
        if (moving && isShown() && getGlobalVisibleRect(visible)) { if (active) postInvalidateOnAnimation(); else postInvalidateDelayed(AnchorMotion.frameDelay(getContext(), 40L)); }
    }
}
