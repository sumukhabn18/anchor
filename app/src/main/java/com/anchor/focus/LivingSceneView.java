package com.anchor.focus;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import java.util.Random;

/**
 * A place that changes with the day: a lake, a reef, a koi pond or an aurora with lanterns.
 * Every habit owns one object in it, which opens as the habit is done. Still scenery is painted once
 * into two bitmaps; only the moving parts are redrawn, and only while the view is on screen.
 */
final class LivingSceneView extends View {
    private static final float W = 360;
    private final SceneArt art = new SceneArt();
    private final Path path = new Path(); private final RectF box = new RectF(); private final Rect visible = new Rect(); private final Paint copy = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final boolean tall; // the planner's full-screen backdrop keeps its horizon near the top
    private int scene = -1; private float h = 1, k = 1, horizon;
    private Bitmap back, front, old; private long fadeFrom;
    private float[] target = {}, open = {}, speed = {};
    private long last, tapAt; private float tapX, tapY;
    private final float[][] sparks = new float[60][]; private int spark; // x, y, vx, vy, life, color bits

    LivingSceneView(Context c, boolean tall) { super(c); this.tall = tall; setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }

    /** openness: one value from 0 to 1 per habit, in a stable order. */
    void set(int newScene, float[] openness) {
        boolean first = scene < 0, moving = AnchorMotion.allowed(getContext());
        if (newScene != scene) { if (!first && moving && front != null) { old = flat(); fadeFrom = SystemClock.uptimeMillis(); } scene = newScene; paintStill(); }
        if (openness.length != target.length) { open = moving && first ? new float[openness.length] : openness.clone(); speed = new float[openness.length]; }
        else if (moving && !first) for (int i = 0; i < target.length; i++) if (openness[i] >= 1 && target[i] < 1) burst(slotX(i), slotY(i) - size() * .5f);
        target = openness.clone(); if (!moving) open = target.clone();
        invalidate();
    }
    private Bitmap flat() { Bitmap b = back.copy(Bitmap.Config.ARGB_8888, true); new Canvas(b).drawBitmap(front, 0, 0, null); return b; }
    @Override protected void onSizeChanged(int w, int hh, int ow, int oh) { paintStill(); }

    // Each object's place. The golden ratio spreads any number of habits evenly without a visible grid.
    private float size() { return tall ? 30 : Math.max(26, 50 - target.length * 1.5f) * (scene == SceneArt.EVENING ? 1.12f : 1); }
    private float slotX(int i) { return tall ? 112 + 228 * ((i * .618034f + .14f) % 1f) : 26 + 308 * ((i * .618034f + .14f) % 1f); }
    private float slotY(int i) {
        float q = (i * .754877f + .35f) % 1f, x = slotX(i);
        if (scene == SceneArt.MORNING) return hill(x) + 26 + q * h * .1f;
        if (scene == SceneArt.DAY) return h * (.76f + .1f * q);
        if (scene == SceneArt.EVENING) return h * (x < 140 ? .67f + .17f * q : .42f + .42f * q); // the greeting sits above on the left
        return tall ? h * (.06f + .085f * q) : horizon + h * (.12f + .16f * q);
    }
    private float hill(float x) { return h * (.715f - .055f * (float) Math.cos(x / W * Math.PI * 2)); }
    private void burst(float x, float y) {
        Random r = new Random();
        for (int i = 0; i < 16; i++) { double a = r.nextDouble() * Math.PI * 2; float v = 24 + r.nextFloat() * 54; sparks[spark++ % sparks.length] = new float[]{x, y, (float) Math.cos(a) * v, (float) Math.sin(a) * v - 22, 1, r.nextInt(4)}; }
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (tall) return false;
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) return true;
        if (e.getActionMasked() == MotionEvent.ACTION_UP && AnchorMotion.allowed(getContext())) { tapX = e.getX() / k; tapY = e.getY() / k; tapAt = SystemClock.uptimeMillis(); burst(tapX, tapY); invalidate(); }
        return true;
    }

    // ---- still scenery ----
    private void paintStill() {
        if (getWidth() < 1 || getHeight() < 1 || scene < 0) return;
        k = getWidth() / W; h = getHeight() / k; horizon = h * (tall ? .36f : scene == SceneArt.MORNING ? .57f : .52f);
        back = Bitmap.createBitmap(getWidth(), getHeight(), Bitmap.Config.ARGB_8888); front = Bitmap.createBitmap(getWidth(), getHeight(), Bitmap.Config.ARGB_8888);
        Canvas b = new Canvas(back), f = new Canvas(front); b.scale(k, k); f.scale(k, k); Random r = new Random(7);
        if (scene == SceneArt.MORNING) morning(b, f, r); else if (scene == SceneArt.DAY) reef(b, f, r); else if (scene == SceneArt.EVENING) pond(b, f, r); else night(b, f, r);
    }
    private void sky(Canvas c, int... colors) { c.drawRect(0, 0, W, h, art.fade(0, 0, 0, h, colors)); }
    private void shape(Canvas c, float bottom, int top, int low, float... pts) { // start point, then cubic segments; closed along the bottom edge
        path.reset(); path.moveTo(pts[0], pts[1]); float min = pts[1];
        for (int i = 2; i + 5 < pts.length; i += 6) { path.cubicTo(pts[i], pts[i + 1], pts[i + 2], pts[i + 3], pts[i + 4], pts[i + 5]); min = Math.min(min, pts[i + 5]); }
        path.lineTo(pts[pts.length - 2], bottom); path.lineTo(pts[0], bottom); path.close(); c.drawPath(path, art.fade(0, min, 0, bottom, top, low));
    }
    private void morning(Canvas b, Canvas f, Random r) {
        sky(b, 0xFF86B7E2, 0xFFC4D3DC, 0xFFF7DDB2, 0xFFFBE6C6);
        float hz = horizon;
        shape(f, hz + 6, 0xFF9CC4B4, 0xFF7FB09E, 0, hz - 16, 50, hz - 40, 90, hz - 34, 140, hz - 14, 190, hz - 4, 240, hz - 44, 300, hz - 34, 330, hz - 28, 345, hz - 20, 360, hz - 24);
        f.drawRect(0, hz, W, h * .8f, art.fade(0, hz, 0, h * .8f, 0xFFFBE3C2, 0xFFE3C9CF, 0xFFA9B9D8));
        art.glow(f, 232, hz + 10, 70, 0x66FFF0C8);
        shape(f, h, 0xFF8ABD83, 0xFF4F8E5B, 0, hz - 2, 46, hz - 12, 96, hz + 4, 158, h * .75f);
        shape(f, h, 0xFF93C489, 0xFF4F8E5B, 360, hz - 8, 316, hz - 14, 264, hz + 6, 206, h * .75f);
        for (int i = 0; i < 9; i++) art.pine(f, 4 + i * 11.5f, hz + 8 + i * i * .42f, 44 - i * 2.2f + r.nextInt(9), i % 2 == 0 ? 0xFF3F7F5B : 0xFF4C8D66);
        for (int i = 0; i < 5; i++) art.pine(f, 358 - i * 11, hz + 6 + i * 2, 46 - i * 3 + r.nextInt(8), i % 2 == 0 ? 0xFF3F7F5B : 0xFF4C8D66);
        house(f, 286, hz + 26, 46);
        path.reset(); path.moveTo(0, hill(0)); for (int x = 0; x <= 360; x += 12) path.lineTo(x, hill(x)); path.lineTo(W, h); path.lineTo(0, h); path.close();
        f.drawPath(path, art.fade(0, h * .66f, 0, h, 0xFF6BAA66, 0xFF3C7F4D, 0xFF2A6340));
        for (int i = 0; i < 90; i++) { float x = r.nextFloat() * W, y = hill(x) + 4 + r.nextFloat() * h * .24f, s = 3 + r.nextFloat() * 5; art.line(i % 3 == 0 ? 0x66A5D58C : 0x55245538, .9f); f.drawLine(x, y, x - s * .3f, y - s, art.p); f.drawLine(x, y, x + s * .35f, y - s * .9f, art.p); }
        for (int i = 0; i < 26; i++) { float x = r.nextFloat() * W; f.drawCircle(x, hill(x) + 8 + r.nextFloat() * h * .2f, 1.1f, art.fill(i % 2 == 0 ? 0xCCFFF4D0 : 0xBBF7C6BE)); }
    }
    private void house(Canvas c, float x, float y, float s) {
        c.drawRect(x + s * .62f, y - s * 1.02f, x + s * .76f, y - s * .6f, art.fill(0xFF9C4632));
        c.drawRect(x, y - s * .52f, x + s * .92f, y, art.fade(x, 0, x + s, 0, 0xFFFFF6E4, 0xFFEBD8BE));
        path.reset(); path.moveTo(x - s * .1f, y - s * .5f); path.lineTo(x + s * .2f, y - s * .92f); path.lineTo(x + s * .78f, y - s * .92f); path.lineTo(x + s * 1.02f, y - s * .5f); path.close();
        c.drawPath(path, art.fade(0, y - s * .92f, 0, y - s * .5f, 0xFFCB6548, 0xFFA94A35));
        c.drawRect(x + s * .56f, y - s * .36f, x + s * .74f, y, art.fill(0xFF8A5A3C));
        c.drawRect(x + s * .14f, y - s * .38f, x + s * .4f, y - s * .16f, art.fill(0xFF8FC3D9)); art.line(0xFFFFFFFF, s * .03f);
        c.drawRect(x + s * .14f, y - s * .38f, x + s * .4f, y - s * .16f, art.p); c.drawLine(x + s * .27f, y - s * .38f, x + s * .27f, y - s * .16f, art.p);
    }
    private void reef(Canvas b, Canvas f, Random r) {
        sky(b, 0xFF2E93B4, 0xFF1C6C9E, 0xFF134A82, 0xFF0D3264);
        shape(f, h, 0x99205F92, 0xCC154A7E, 0, h * .58f, 40, h * .5f, 70, h * .62f, 120, h * .57f, 170, h * .51f, 210, h * .66f, 260, h * .58f, 300, h * .52f, 330, h * .56f, 360, h * .53f);
        shape(f, h, 0xFF184F84, 0xFF123C6C, 0, h * .7f, 60, h * .62f, 110, h * .72f, 170, h * .69f, 230, h * .66f, 290, h * .75f, 360, h * .66f);
        for (int i = 0; i < 7; i++) coral(f, 18 + i * 54 + r.nextInt(18), h * (.72f + .06f * r.nextFloat()), 24 + r.nextInt(16), new int[]{0xFFE9886A, 0xFFD77CA5, 0xFFF0B06A, 0xFF9A84D8}[i % 4], i % 3 == 1);
        shape(f, h, 0xFF1D5486, 0xFF0B2A56, 0, h * .84f, 80, h * .78f, 150, h * .86f, 210, h * .83f, 270, h * .8f, 320, h * .86f, 360, h * .82f);
        for (int i = 0; i < 40; i++) f.drawCircle(r.nextFloat() * W, h * (.86f + .12f * r.nextFloat()), .8f + r.nextFloat(), art.fill(0x33BEE3F5));
    }
    private void coral(Canvas c, float x, float y, float s, int color, boolean table) {
        if (table) { c.drawLine(x, y, x, y - s * .6f, art.line(SceneArt.mix(color, 0xFF14305E, .4f), s * .14f)); for (int i = 0; i < 3; i++) { box.set(x - s * (.7f - i * .16f), y - s * (.62f + i * .16f), x + s * (.7f - i * .16f), y - s * (.46f + i * .16f)); c.drawRoundRect(box, s * .08f, s * .08f, art.fill(SceneArt.mix(color, 0xFFFFFFFF, i * .13f))); } return; }
        art.line(color, s * .11f); for (int i = -2; i <= 2; i++) { path.reset(); path.moveTo(x, y); path.quadTo(x + i * s * .12f, y - s * .5f, x + i * s * .3f, y - s * (1 - Math.abs(i) * .16f)); c.drawPath(path, art.p); c.drawCircle(x + i * s * .3f, y - s * (1 - Math.abs(i) * .16f), s * .08f, art.fill(SceneArt.mix(color, 0xFFFFFFFF, .35f))); art.line(color, s * .11f); }
    }
    private void pond(Canvas b, Canvas f, Random r) {
        sky(b, 0xFF5C6FB4, 0xFF47589F, 0xFF3B4A92, 0xFF4B5AA6);
        for (int i = 0; i < 46; i++) art.glow(b, r.nextFloat() * W, r.nextFloat() * h, 26 + r.nextFloat() * 56, SceneArt.alpha(new int[]{0xFF8FA6E6, 0xFF2C3A80, 0xFFB79BE0, 0xFF26357A}[i % 4], .34f));
        art.glow(b, 292, 26, 120, 0x70FFC58A); art.glow(b, 40, h * .32f, 130, 0x66222C6E);
        for (int i = 0; i < 9; i++) { float x = 100 + r.nextFloat() * 240, y = h * (.08f + .8f * r.nextFloat()), s = 9 + r.nextInt(9); f.save(); f.translate(x, y); f.scale(1, .74f); box.set(-s, -s, s, s); f.drawArc(box, r.nextInt(360), 318, true, art.fade(-s, -s, s, s, 0xCC78BC8C, 0xCC3C8A6C)); f.restore(); }
        int[] leaf = {0xFF3D8E6E, 0xFF2F7560, 0xFF5BA87A};
        for (int i = 0; i < 26; i++) { boolean left = i % 2 == 0; float x = left ? -4 : W + 4, y = h * (.3f + .62f * r.nextFloat()), a = (left ? -1 : 1) * (18 + r.nextInt(60)); frond(f, x, y, 34 + r.nextInt(28), left ? 90 + a : -90 + a, leaf[i % 3]); }
        for (int i = 0; i < 10; i++) { boolean left = i % 2 == 0; float x = left ? 6 + r.nextInt(24) : W - 6 - r.nextInt(24), y = h * (.44f + .42f * r.nextFloat()); for (int j = 0; j < 5; j++) { double a = j * Math.PI * .4; f.drawCircle(x + (float) Math.cos(a) * 3.6f, y + (float) Math.sin(a) * 3.6f, 3, art.fill(i % 3 == 0 ? 0xFFF7A8CF : 0xFFE465A4)); } f.drawCircle(x, y, 2, art.fill(0xFFFFE08A)); }
    }
    private void frond(Canvas c, float x, float y, float len, float deg, int color) {
        c.save(); c.translate(x, y); c.rotate(deg); path.reset(); path.moveTo(0, 0); path.quadTo(-len * .2f, -len * .5f, 0, -len); path.quadTo(len * .2f, -len * .5f, 0, 0); c.drawPath(path, art.fill(color)); c.drawLine(0, 0, 0, -len * .9f, art.line(0x33FFFFFF, .8f)); c.restore();
    }
    private void night(Canvas b, Canvas f, Random r) {
        float hz = horizon;
        b.drawRect(0, 0, W, h, art.fade(0, 0, 0, hz * 1.1f, 0xFF161A45, 0xFF1F3468, 0xFF2D6780));
        for (int i = 0; i < 90; i++) b.drawCircle(r.nextFloat() * W, r.nextFloat() * hz, .4f + r.nextFloat() * .7f, art.fill(SceneArt.alpha(0xFFFFFFFF, .3f + .5f * r.nextFloat())));
        float mx = tall ? 292 : 172, my = tall ? h * .075f : h * .22f;
        art.glow(b, mx, my, 76, 0x66E9F2FF); b.drawCircle(mx, my, 17, art.fade(mx - 17, my - 17, mx + 17, my + 17, 0xFFFFFFFF, 0xFFD5E2F5)); b.drawCircle(mx - 5, my - 3, 3, art.fill(0x229CB2D6)); b.drawCircle(mx + 5, my + 5, 4, art.p);
        ridge(f, hz, 74, 0xFF3B6F8E, 0xFF2B5679, 21); ridge(f, hz, 46, 0xFF234B6E, 0xFF183957, 5);
        f.drawRect(0, hz, W, h, art.fade(0, hz, 0, h, 0xFF2C6A80, 0xFF153F60, 0xFF0A1F38, 0xFF08172B));
        art.glow(f, mx, hz + 20, 60, 0x3DE9F2FF);
        for (int i = 0; i < 16; i++) { float x = i < 8 ? i * 12 : W - (i - 8) * 12; art.pine(f, x, hz + 5 + r.nextInt(5), 26 + r.nextInt(24), 0xFF102C3E); }
        shape(f, hz + 14, 0xFF102C3E, 0x00102C3E, 0, hz + 2, 40, hz - 2, 80, hz + 6, 110, hz + 10); shape(f, hz + 14, 0xFF102C3E, 0x00102C3E, 360, hz + 1, 320, hz - 2, 280, hz + 6, 250, hz + 10);
    }
    private void ridge(Canvas c, float hz, float tallest, int top, int low, int seed) {
        Random r = new Random(seed); path.reset(); path.moveTo(0, hz); float x = 0; boolean up = true;
        while (x < W + 30) { path.lineTo(x, hz - tallest * (up ? .6f + .4f * r.nextFloat() : .14f + .22f * r.nextFloat())); x += 20 + r.nextInt(24); up = !up; }
        path.lineTo(W + 30, hz); path.close(); c.drawPath(path, art.fade(0, hz - tallest, 0, hz, top, low));
    }

    // ---- living parts ----
    @Override protected void onDraw(Canvas c) {
        if (back == null) return;
        boolean moving = AnchorMotion.allowed(getContext()); long now = SystemClock.uptimeMillis();
        float t = moving ? now % 3_600_000L * .001f : 3, dt = last == 0 ? 0 : Math.min(.05f, (now - last) * .001f); last = now;
        c.drawBitmap(back, 0, 0, null); c.save(); c.scale(k, k);
        if (scene == SceneArt.MORNING) dawn(c, t); else if (scene == SceneArt.DAY) shafts(c, t); else if (scene == SceneArt.EVENING) koi(c, t); else aurora(c, t);
        c.restore(); c.drawBitmap(front, 0, 0, null); c.save(); c.scale(k, k);
        if (scene == SceneArt.MORNING) lakeLife(c, t); else if (scene == SceneArt.DAY) reefLife(c, t); else if (scene == SceneArt.EVENING) ripples(c, t); else shimmer(c, t);
        for (int i = 0; i < open.length; i++) {
            if (moving) { speed[i] += ((target[i] - open[i]) * 95 - speed[i] * 9.5f) * dt; open[i] += speed[i] * dt; }
            if (tall && target[i] <= 0) continue; // the planner sky only holds what is done
            art.bloom(c, scene, i, slotX(i), slotY(i), size(), open[i], t);
        }
        boolean lively = sparks(c, dt);
        if (tapAt > 0 && now - tapAt < 900) { float q = (now - tapAt) / 900f; for (int i = 0; i < 3; i++) c.drawCircle(tapX, tapY, 6 + q * (28 + i * 13), art.line(SceneArt.alpha(0xFFFFFFFF, (1 - q) * (.7f - i * .2f)), 1.4f)); lively = true; }
        c.restore();
        if (old != null) { float q = (now - fadeFrom) / 700f; if (q >= 1) old = null; else { copy.setAlpha(Math.round(255 * (1 - q))); c.drawBitmap(old, 0, 0, copy); lively = true; } }
        if (!moving || !isShown() || !getGlobalVisibleRect(visible)) return; // a scroll back into view redraws and restarts the loop
        for (int i = 0; i < open.length && !lively; i++) lively = Math.abs(speed[i]) > .02f;
        if (lively) postInvalidateOnAnimation(); else postInvalidateDelayed(AnchorMotion.frameDelay(getContext(), 33L));
    }
    private boolean sparks(Canvas c, float dt) {
        int[] colors = scene == SceneArt.NIGHT ? new int[]{0xFFFFD27A, 0xFFFFA95C, 0xFFFFF1C9, 0xFF9BEFBC} : new int[]{0xFFFFFFFF, 0xFFFFE08A, 0xFFF7B0C9, 0xFFBFE3B0}; boolean any = false;
        for (float[] s : sparks) if (s != null && s[4] > 0) { s[4] -= dt * 1.15f; s[0] += s[2] * dt; s[1] += s[3] * dt; s[3] += 46 * dt; c.drawCircle(s[0], s[1], 2.2f * Math.max(0, s[4]) + .4f, art.fill(SceneArt.alpha(colors[(int) s[5]], s[4]))); any = true; }
        return any;
    }
    private void dawn(Canvas c, float t) {
        float x = 236, y = horizon - h * .13f; art.glow(c, x, y, 110, 0x99FFE9A8);
        c.save(); c.rotate(t * 2.4f, x, y);
        for (int i = 0; i < 14; i++) { c.rotate(360f / 14, x, y); path.reset(); path.moveTo(x - 3, y - 34); path.lineTo(x - 13, y - 190); path.lineTo(x + 13, y - 190); path.lineTo(x + 3, y - 34); path.close(); c.drawPath(path, art.fill(0x1CFFF6CE)); }
        c.restore(); c.drawCircle(x, y, 23 + (float) Math.sin(t * .8f) * .8f, art.fade(x, y - 23, x, y + 23, 0xFFFFE07A, 0xFFFFC04D));
        art.cloud(c, (190 + t * 3.1f) % 460 - 50, h * .27f, 44, 0xF2FFFFFF); art.cloud(c, (20 + t * 2.1f) % 460 - 50, h * .4f, 27, 0xCCFFFFFF); art.cloud(c, (330 + t * 1.5f) % 460 - 50, h * .17f, 25, 0xA6FFFFFF);
        for (int i = 0; i < 4; i++) { float bx = (90 + i * 13 + t * 7) % 420 - 30, by = h * .36f + i % 2 * 9 + (float) Math.sin(t + i) * 3, f = 3 + (float) Math.sin(t * 6 + i) * 2; path.reset(); path.moveTo(bx - 5, by - f); path.quadTo(bx - 2, by - f, bx, by); path.quadTo(bx + 2, by - f, bx + 5, by - f); c.drawPath(path, art.line(0xAA3B5568, 1.2f)); }
    }
    private void lakeLife(Canvas c, float t) {
        for (int i = 0; i < 9; i++) { float y = horizon + 5 + i * 5.2f, x = 188 + (float) Math.sin(t * .6f + i * 1.9f) * (12 - i * .6f), w = 9 + 7 * (float) Math.sin(t * .9f + i * 2.4f); c.drawLine(x - w, y, x + w, y, art.line(0x66FFFFFF, 1)); }
        float bx = 172 + (float) Math.sin(t * .13f) * 13, by = horizon + 17 + (float) Math.sin(t * 1.3f) * .9f; c.save(); c.rotate((float) Math.sin(t * 1.1f) * 2.4f, bx, by);
        path.reset(); path.moveTo(bx - 11, by); path.quadTo(bx, by + 9, bx + 11, by); path.close(); c.drawPath(path, art.fill(0xFFB4583F));
        path.reset(); path.moveTo(bx + 1, by - 2); path.lineTo(bx + 1, by - 25); path.quadTo(bx + 12, by - 12, bx + 11, by - 2); path.close(); c.drawPath(path, art.fill(0xFFFFFBF2));
        path.reset(); path.moveTo(bx - 1, by - 2); path.lineTo(bx - 1, by - 21); path.quadTo(bx - 8, by - 9, bx - 9, by - 2); path.close(); c.drawPath(path, art.fill(0xFFF3CBB2)); c.restore();
        for (int i = 0; i < 4; i++) { float q = (t * .22f + i * .25f) % 1f; c.drawCircle(317.5f + q * 13 + (float) Math.sin(t + i) * 2, horizon - 23 - q * 27, 2.4f + q * 5, art.fill(SceneArt.alpha(0xFFFFFFFF, .5f * (1 - q)))); }
        for (int i = 0; i < 3; i++) art.butterfly(c, 80 + i * 96 + (float) Math.sin(t * .5f + i * 2) * 38, h * .64f + (float) Math.sin(t * 1.1f + i * 1.4f) * 13, 8, new int[]{0xFFF08A4B, 0xFF8C7BE0, 0xFFF3B6C8}[i], t + i);
    }
    private void shafts(Canvas c, float t) {
        for (int i = 0; i < 6; i++) { float x = 14 + i * 66 + (float) Math.sin(t * .22f + i * 1.7f) * 20, w = 15 + i % 3 * 10; path.reset(); path.moveTo(x, -4); path.lineTo(x + w, -4); path.lineTo(x + w - 44, h * .84f); path.lineTo(x - 84, h * .84f); path.close(); c.drawPath(path, art.fill(SceneArt.alpha(0xFFBDF1F5, .07f + .045f * (float) Math.sin(t * .6f + i * 2.1f)))); }
        for (int i = 0; i < 15; i++) { float x = (t * (9 + i % 4 * 2) + i * 57) % 440 - 40, y = h * (.4f + .012f * (i % 5) * 4) + (float) Math.sin(t * 1.2f + i) * 7; art.fish(c, x, y, 7 + i % 3 * 1.5f, 1, i % 4 == 0 ? 0xFFF6C766 : i % 4 == 1 ? 0xFFEE7F6A : 0xFFA9DDF0, t + i); }
        for (int i = 0; i < 4; i++) { float x = 400 - (t * 13 + i * 120) % 480, y = h * (.5f + .03f * i) + (float) Math.sin(t + i * 2) * 5; art.fish(c, x, y, 12, -1, i % 2 == 0 ? 0xFFFF9D5C : 0xFFF4D06F, t * .8f + i); }
    }
    private void reefLife(Canvas c, float t) {
        for (int i = 0; i < 10; i++) { float x = (i < 5 ? 5 + i * 9 : 318 + (i - 5) * 9), len = h * (.2f + .035f * (i * 3 % 5)), sway = (float) Math.sin(t * .8f + i * .7f) * 13; path.reset(); path.moveTo(x, h * .9f); path.cubicTo(x - 7, h * .9f - len * .35f, x + sway * .4f + 7, h * .9f - len * .7f, x + sway, h * .9f - len); c.drawPath(path, art.line(i % 2 == 0 ? 0xFF2F8F86 : 0xFF217370, 4.6f)); }
        for (int i = 0; i < 16; i++) { float q = (t * (.05f + .012f * (i % 4)) + i * .137f) % 1f, x = (i * 71 + 23) % 360 + (float) Math.sin(t * 1.6f + i) * 4, r = 1.3f + i % 4 * .8f; c.drawCircle(x, h * (.88f - .84f * q), r, art.line(SceneArt.alpha(0xFFE2F8FF, .65f * (1 - q)), .9f)); }
    }
    private void koi(Canvas c, float t) {
        int[] patch = {0xFFF07B3F, 0xFFE9573F, 0xFFF2A33A, 0xFF3A3F5C};
        for (int i = 0; i < 4; i++) {
            float a = t * (.11f + .018f * i) + i * 1.6f, x = 180 + 138 * (float) Math.sin(a), y = h * (.47f + .3f * (float) Math.sin(a * 1.37f + i)), dx = 138 * (float) Math.cos(a), dy = h * .3f * 1.37f * (float) Math.cos(a * 1.37f + i);
            art.glow(c, x + 5, y + 9, 25, 0x55101B4A); art.koi(c, x, y, (float) Math.atan2(dy, dx), 40 + i % 3 * 7, t * .8f + i, patch[i]);
        }
    }
    private void ripples(Canvas c, float t) {
        for (int i = 0; i < 5; i++) { float q = (t * .2f + i * .2f) % 1f; int cycle = (int) (t * .2f + i * .2f); float x = 40 + (cycle * 97 + i * 71) % 280, y = h * (.2f + ((cycle * 37 + i * 23) % 60) / 100f); box.set(x - q * 34, y - q * 24, x + q * 34, y + q * 24); c.drawOval(box, art.line(SceneArt.alpha(0xFFFFFFFF, .34f * (1 - q)), 1.1f)); }
        for (int i = 0; i < 12; i++) { float a = .5f + .5f * (float) Math.sin(t * 1.1f + i * 1.9f); art.glow(c, (i * 83 + 20 + (float) Math.sin(t * .3f + i) * 14) % 360, h * (.12f + (i * 29 % 70) / 100f), 5, SceneArt.alpha(0xFFFFE6A6, .85f * a)); }
        for (int i = 0; i < 6; i++) { float q = (t * .035f + i * .17f) % 1f; c.save(); c.translate((i * 67 + 30 + q * 70) % 360, h * (.05f + .85f * q)); c.rotate(t * 24 + i * 60); box.set(-3.6f, -2, 3.6f, 2); c.drawOval(box, art.fill(SceneArt.alpha(0xFFFFC4DC, .9f * (float) Math.sin(Math.PI * q)))); c.restore(); }
    }
    private void aurora(Canvas c, float t) {
        int[] colors = {0xFF5FF0B5, 0xFF48D9D0, 0xFF8C7DF0, 0xFF7BF2A0}; float top = tall ? h * .03f : h * .06f;
        for (int band = 0; band < 4; band++) for (int i = 0; i < 40; i++) { // soft vertical curtains whose tops ride a slow wave
            float q = i / 39f, x = -20 + q * 400, wave = (float) (Math.sin(q * 5.2f + t * .22f + band * 1.5f) + .5f * Math.sin(q * 11 - t * .31f + band));
            float y = top + horizon * (.2f + band * .13f) + wave * horizon * .11f, len = horizon * (.34f + .1f * (float) Math.sin(q * 9 + t * .5f + band * 2));
            float a = (.075f + .05f * (float) Math.sin(q * 14 + t * .7f + band * 1.8f)) * (float) Math.sin(Math.PI * q); if (a <= .01f) continue;
            c.save(); c.translate(x, y); c.scale(1, len / 20); art.glow(c, 0, 0, 20, SceneArt.alpha(colors[band], a * 2.1f)); c.restore();
        }
        for (int i = 0; i < 14; i++) { float a = .5f + .5f * (float) Math.sin(t * 1.7f + i * 2.3f); art.glow(c, (i * 89 + 17) % 360, horizon * ((i * 37 % 80) / 100f), 3.4f, SceneArt.alpha(0xFFFFFFFF, a)); }
        float s = t % 11; if (s < .7f) { float q = s / .7f, x = 70 + q * 130, y = horizon * (.12f + .2f * q); c.drawLine(x, y, x - 32 * (1 - q * .4f), y - 12, art.line(SceneArt.alpha(0xFFFFFFFF, .9f * (1 - q)), 1.4f)); }
    }
    private void shimmer(Canvas c, float t) {
        float deep = h - horizon;
        for (int i = 0; i < 26; i++) { float q = (i + .5f) / 26, y = horizon + 8 + q * q * deep * .9f, x = (i * 97 + (float) Math.sin(t * .35f + i) * 24) % 360, w = (10 + 30 * q) * (.6f + .4f * (float) Math.sin(t * .8f + i * 1.7f)); c.drawLine(x - w, y, x + w, y, art.line(SceneArt.alpha(i % 3 == 0 ? 0xFF7FF0CB : 0xFFA9D8EE, .16f * (1 - q * .5f)), 1.3f)); }
        for (int i = 0; i < 9; i++) { float a = Math.max(0, (float) Math.sin(t * .9f + i * 2.1f)); art.glow(c, (i * 61 + 24 + (float) Math.sin(t * .4f + i) * 12) % 360, horizon + 4 + (float) Math.sin(t * .5f + i * 1.3f) * 9, 4.5f, SceneArt.alpha(0xFFE7F98C, a * .9f)); }
    }
}
