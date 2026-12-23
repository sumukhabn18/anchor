package com.anchor.focus;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/** Illustrated objects shared by the living scenes, the habit cards and the planner. Everything is drawn in code. */
final class SceneArt {
    static final int MORNING = 0, DAY = 1, EVENING = 2, NIGHT = 3;
    static final String[] NAMES = {"Morning lake", "Afternoon reef", "Evening pond", "Night lanterns"};
    static final String[] BLOOMS = {"in bloom", "pearls", "lotuses", "lanterns"};
    private static final int[][] PETALS = {{0xFFF4AFA6, 0xFFE4837E}, {0xFFF6B27A, 0xFFE58C4E}, {0xFFA79BEE, 0xFF7F73D6}, {0xFFF8D97E, 0xFFE9B64B}, {0xFFF3A9CB, 0xFFD979A8}};
    private static Bitmap glow;

    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF r = new RectF();

    static int sceneAt(int hour) { return hour >= 5 && hour < 12 ? MORNING : hour >= 12 && hour < 17 ? DAY : hour >= 17 && hour < 20 ? EVENING : NIGHT; }
    static int alpha(int color, float a) { return Color.argb(Math.round(Math.max(0, Math.min(1, a)) * 255), Color.red(color), Color.green(color), Color.blue(color)); }
    static int mix(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        return Color.argb(Math.round(Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * t), Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t),
            Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t), Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }
    Paint fill(int color) { p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(color); return p; }
    Paint line(int color, float width) {
        p.setShader(null); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(width); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); p.setColor(color); return p;
    }
    Paint fade(float x0, float y0, float x1, float y1, int... colors) {
        p.setStyle(Paint.Style.FILL); p.setColor(0xFF000000); p.setShader(new LinearGradient(x0, y0, x1, y1, colors, null, Shader.TileMode.CLAMP)); return p;
    }
    /** Soft light. One small alpha mask is tinted by the paint, so no gradient is built per frame. */
    void glow(Canvas c, float x, float y, float radius, int color) {
        if (glow == null) {
            glow = Bitmap.createBitmap(96, 96, Bitmap.Config.ALPHA_8); Paint g = new Paint();
            g.setShader(new RadialGradient(48, 48, 48, new int[]{0xFF000000, 0x66000000, 0x00000000}, new float[]{0, .4f, 1}, Shader.TileMode.CLAMP));
            new Canvas(glow).drawRect(0, 0, 96, 96, g);
        }
        fill(color); p.setFilterBitmap(true); r.set(x - radius, y - radius, x + radius, y + radius); c.drawBitmap(glow, null, r, p);
    }

    /** One habit's object, standing on (x, y). open: 0 is a bud, 1 is fully out; it may overshoot while springing. */
    void bloom(Canvas c, int scene, int variant, float x, float y, float s, float open, float t) {
        open = Math.max(0, open);
        c.save(); c.translate(x, y);
        if (scene == MORNING) flower(c, variant, s, open, t);
        else if (scene == DAY) clam(c, variant, s, open, t);
        else if (scene == EVENING) lotus(c, variant, s, open);
        else lantern(c, variant, s, open, t);
        c.restore();
    }
    private void flower(Canvas c, int variant, float s, float open, float t) {
        c.rotate((float) Math.sin(t * 1.25f + variant * 1.7f) * 4.5f);
        float top = -s * (.42f + .24f * Math.min(1, open));
        path.reset(); path.moveTo(0, 0); path.quadTo(s * .05f, top * .5f, 0, top); c.drawPath(path, line(0xFF2F6E42, s * .05f));
        for (int side = -1; side <= 1; side += 2) {
            path.reset(); path.moveTo(0, -s * .06f); path.quadTo(side * s * .26f, -s * .14f, side * s * .22f, -s * .36f); path.quadTo(side * s * .04f, -s * .26f, 0, -s * .06f);
            c.drawPath(path, fill(side < 0 ? 0xFF4C9A5C : 0xFF3C8450));
        }
        c.translate(0, top);
        if (open < .04f) { r.set(-s * .055f, -s * .12f, s * .055f, s * .04f); c.drawOval(r, fill(0xFF5DAA68)); return; }
        c.scale(.3f + .7f * open, .3f + .7f * open);
        int[] col = PETALS[variant % PETALS.length];
        if (variant % 3 == 0) { // tulip
            for (int i = -1; i <= 1; i += 2) {
                path.reset(); path.moveTo(0, s * .05f); path.cubicTo(i * s * .24f, s * .02f, i * s * .22f, -s * .2f, i * s * .15f, -s * .3f); path.cubicTo(i * s * .06f, -s * .22f, 0, -s * .1f, 0, s * .05f);
                c.drawPath(path, fill(i < 0 ? col[0] : col[1]));
            }
            path.reset(); path.moveTo(0, s * .05f); path.cubicTo(-s * .16f, -s * .04f, -s * .1f, -s * .24f, 0, -s * .33f); path.cubicTo(s * .1f, -s * .24f, s * .16f, -s * .04f, 0, s * .05f);
            c.drawPath(path, fill(mix(col[0], 0xFFFFFFFF, .22f)));
            return;
        }
        int n = variant % 3 == 1 ? 6 : 5; c.rotate((1 - Math.min(1, open)) * -90);
        for (int i = 0; i < n; i++) {
            c.save(); c.rotate(i * 360f / n); r.set(-s * .085f, -s * .27f, s * .085f, -s * .03f);
            c.drawOval(r, fill(i % 2 == 0 ? col[0] : mix(col[0], col[1], .55f))); c.restore();
        }
        c.drawCircle(0, 0, s * .07f, fill(0xFFFFE7A3)); c.drawCircle(0, 0, s * .035f, fill(0xFFE0A24A));
    }
    private void clam(Canvas c, int variant, float s, float open, float t) {
        float o = Math.min(1.15f, open); int shell = variant % 2 == 0 ? 0xFF9C86D8 : 0xFFE79AB4, dark = mix(shell, 0xFF1B2A66, .38f);
        float back = s * (.36f + .2f * o);
        path.reset(); path.moveTo(-s * .36f, -s * .14f); path.cubicTo(-s * .38f, -s * .14f - back, s * .38f, -s * .14f - back, s * .36f, -s * .14f); path.close();
        c.drawPath(path, fade(0, -s * .14f - back, 0, -s * .1f, mix(shell, 0xFFFFFFFF, .25f), shell));
        for (int i = -2; i <= 2; i++) c.drawLine(i * s * .05f, -s * .15f, i * s * .13f, -s * .1f - back * (.62f - Math.abs(i) * .07f), line(alpha(dark, .5f), s * .018f));
        if (o > .05f) {
            float bob = (float) Math.sin(t * 1.4f + variant) * s * .012f, pr = s * .2f * o, py = -s * .24f + bob;
            glow(c, 0, py, pr * 2.3f, alpha(0xFFFFE6F2, .55f * Math.min(1, o)));
            c.drawCircle(0, py, pr, fade(-pr, py - pr, pr, py + pr, 0xFFFFFFFF, 0xFFF9D5E2));
            if (o > .6f) { // a sleepy pearl
                line(0xFF8A5A78, s * .017f);
                for (int e = -1; e <= 1; e += 2) { r.set(e * pr * .42f - pr * .17f, py - pr * .12f, e * pr * .42f + pr * .17f, py + pr * .16f); c.drawArc(r, 10, 160, false, p); }
                c.drawCircle(-pr * .62f, py + pr * .3f, pr * .13f, fill(0x66F08FB0)); c.drawCircle(pr * .62f, py + pr * .3f, pr * .13f, p);
            }
        }
        path.reset(); path.moveTo(-s * .39f, -s * .17f); path.cubicTo(-s * .34f, s * .06f, s * .34f, s * .06f, s * .39f, -s * .17f); path.quadTo(0, -s * .06f, -s * .39f, -s * .17f);
        c.drawPath(path, fade(0, -s * .17f, 0, s * .03f, shell, dark));
    }
    private void lotus(Canvas c, int variant, float s, float open) {
        c.save(); c.scale(1, .74f);
        r.set(-s * .5f, -s * .5f, s * .5f, s * .5f); c.drawArc(r, 24 + variant * 47, 322, true, fade(-s * .4f, -s * .4f, s * .4f, s * .5f, 0xFF7CC08A, 0xFF3E8F6B));
        for (int i = 0; i < 7; i++) { double a = Math.toRadians(40 + variant * 47 + i * 48); c.drawLine(0, 0, (float) Math.cos(a) * s * .38f, (float) Math.sin(a) * s * .38f, line(0x2EFFFFFF, s * .014f)); }
        c.restore();
        if (open < .04f) { r.set(-s * .05f, -s * .16f, s * .05f, s * .02f); c.drawOval(r, fill(0xFFE9A6C6)); return; }
        c.scale(.35f + .65f * open, (.35f + .65f * open) * .86f);
        int outer = variant % 2 == 0 ? 0xFFF6B4D2 : 0xFFFFF1F6, inner = variant % 2 == 0 ? 0xFFFFE4EF : 0xFFFFFFFF;
        for (int ring = 0; ring < 2; ring++) {
            int n = ring == 0 ? 9 : 6; float len = ring == 0 ? s * .37f : s * .25f, wide = ring == 0 ? s * .1f : s * .08f;
            for (int i = 0; i < n; i++) {
                c.save(); c.rotate(i * 360f / n + ring * 20 - (1 - Math.min(1, open)) * 60);
                path.reset(); path.moveTo(0, 0); path.quadTo(-wide * 1.5f, -len * .55f, 0, -len); path.quadTo(wide * 1.5f, -len * .55f, 0, 0);
                c.drawPath(path, fill(ring == 0 ? (i % 2 == 0 ? outer : mix(outer, 0xFFC86A9C, .22f)) : inner)); c.restore();
            }
        }
        c.drawCircle(0, 0, s * .065f, fill(0xFFF9D36A));
    }
    private void lantern(Canvas c, int variant, float s, float open, float t) {
        float o = Math.min(1, open), lift = open * s * .55f;
        c.translate((float) Math.sin(t * .7f + variant * 1.9f) * s * .07f * o, -lift + (float) Math.sin(t * .9f + variant * 2.3f) * s * .06f * o);
        c.rotate((float) Math.sin(t * .8f + variant) * 4 * o);
        int warm = variant % 3 == 0 ? 0xFFFFB454 : variant % 3 == 1 ? 0xFFFF9A5A : 0xFFFFCF78;
        if (o > .02f) glow(c, 0, -s * .28f, s * .85f, alpha(warm, .5f * o));
        path.reset(); path.moveTo(-s * .17f, 0); path.cubicTo(-s * .32f, -s * .24f, -s * .25f, -s * .56f, 0, -s * .58f); path.cubicTo(s * .25f, -s * .56f, s * .32f, -s * .24f, s * .17f, 0); path.close();
        c.drawPath(path, fade(0, -s * .58f, 0, 0, mix(0xFF4B5F86, mix(warm, 0xFFD9552F, .45f), o), mix(0xFF35476B, mix(warm, 0xFFFFFFFF, .5f), o)));
        for (int i = -1; i <= 1; i++) { path.reset(); path.moveTo(i * s * .08f, 0); path.quadTo(i * s * .17f, -s * .3f, i * s * .03f, -s * .57f); c.drawPath(path, line(alpha(0xFF7A2E1A, .1f + .12f * o), s * .014f)); }
        r.set(-s * .17f, -s * .03f, s * .17f, s * .03f); c.drawRoundRect(r, s * .02f, s * .02f, fill(mix(0xFF2B3A5A, 0xFF8A3F22, o)));
    }

    void pine(Canvas c, float x, float y, float h, int color) {
        c.drawRect(x - h * .035f, y - h * .12f, x + h * .035f, y, fill(mix(color, 0xFF4A3426, .6f)));
        for (int i = 0; i < 4; i++) {
            float base = y - h * (.08f + i * .21f), wide = h * (.25f - i * .045f);
            path.reset(); path.moveTo(x, base - h * .36f); path.quadTo(x + wide * .35f, base - h * .1f, x + wide, base); path.quadTo(x, base + h * .04f, x - wide, base); path.quadTo(x - wide * .35f, base - h * .1f, x, base - h * .36f);
            c.drawPath(path, fill(mix(color, 0xFFFFFFFF, i * .045f)));
        }
    }
    void cloud(Canvas c, float x, float y, float s, int color) {
        fill(color); c.drawCircle(x - s * .5f, y, s * .3f, p); c.drawCircle(x - s * .12f, y - s * .2f, s * .42f, p); c.drawCircle(x + s * .36f, y - s * .06f, s * .34f, p);
        r.set(x - s * .8f, y - s * .06f, x + s * .72f, y + s * .3f); c.drawRoundRect(r, s * .18f, s * .18f, p);
    }
    /** A koi seen from above, swimming along angle (radians). */
    void koi(Canvas c, float x, float y, float angle, float len, float t, int patch) {
        c.save(); c.translate(x, y); c.rotate((float) Math.toDegrees(angle));
        float seg = len / 11f;
        path.reset(); float ty = (float) Math.sin(t * 5 - 3.4f) * seg * 1.5f; path.moveTo(-seg * 5.4f, ty * .6f); path.quadTo(-seg * 7.6f, ty - seg * 1.9f, -seg * 8.6f, ty * 1.4f - seg * 1.2f);
        path.quadTo(-seg * 7.4f, ty, -seg * 8.6f, ty * 1.4f + seg * 1.3f); path.quadTo(-seg * 7.2f, ty + seg * 1.4f, -seg * 5.4f, ty * .6f); c.drawPath(path, fill(0xAAFFE9DC));
        for (int side = -1; side <= 1; side += 2) {
            path.reset(); path.moveTo(seg * 1.6f, side * seg); path.quadTo(seg * .6f, side * seg * (2.9f + .4f * (float) Math.sin(t * 4 + side)), -seg * 1.1f, side * seg * 2.4f); path.quadTo(-seg * .3f, side * seg * 1.2f, seg * 1.6f, side * seg); c.drawPath(path, fill(0x99FFF3EA));
        }
        for (int i = 0; i <= 22; i++) {
            float q = i / 22f, px = seg * 4.4f - q * seg * 10, rad = seg * 1.5f * (float) Math.sin(Math.PI * Math.min(1, .22f + q * .76f)) * (q < .12f ? .75f + q * 2 : 1);
            float py = (float) Math.sin(t * 5 - q * 3.6f) * seg * .9f * q;
            c.drawCircle(px, py, Math.max(seg * .32f, rad), fill(q > .1f && q < .3f || q > .48f && q < .7f ? patch : 0xFFFFF8F1));
        }
        c.drawCircle(seg * 4.5f, -seg * .75f, seg * .24f, fill(0xFF2A2333)); c.drawCircle(seg * 4.5f, seg * .75f, seg * .24f, p);
        c.restore();
    }
    void fish(Canvas c, float x, float y, float s, float dir, int color, float t) {
        c.save(); c.translate(x, y); c.scale(dir, 1); float wag = (float) Math.sin(t * 9) * s * .12f;
        path.reset(); path.moveTo(-s * .4f, 0); path.lineTo(-s * .8f, -s * .28f + wag); path.lineTo(-s * .8f, s * .28f + wag); path.close(); c.drawPath(path, fill(mix(color, 0xFFFFFFFF, .25f)));
        r.set(-s * .55f, -s * .26f, s * .55f, s * .26f); c.drawOval(r, fill(color)); c.drawCircle(s * .32f, -s * .05f, s * .06f, fill(0xFF17263F)); c.restore();
    }
    void butterfly(Canvas c, float x, float y, float s, int color, float t) {
        float flap = .35f + .65f * Math.abs((float) Math.sin(t * 7)); c.save(); c.translate(x, y); c.rotate(-18);
        for (int side = -1; side <= 1; side += 2) { c.save(); c.scale(side * flap, 1); r.set(0, -s * .62f, s * .68f, s * .06f); c.drawOval(r, fill(color)); r.set(0, -s * .06f, s * .46f, s * .46f); c.drawOval(r, fill(mix(color, 0xFFFFFFFF, .35f))); c.restore(); }
        c.drawLine(0, -s * .4f, 0, s * .34f, line(0xFF4B3440, s * .1f)); c.restore();
    }
    void flame(Canvas c, float x, float y, float s, int color) {
        path.reset(); path.moveTo(x, y - s * .55f); path.cubicTo(x + s * .12f, y - s * .2f, x + s * .42f, y - s * .1f, x + s * .36f, y + s * .18f);
        path.cubicTo(x + s * .32f, y + s * .5f, x - s * .32f, y + s * .5f, x - s * .36f, y + s * .18f); path.cubicTo(x - s * .38f, y - s * .04f, x - s * .2f, y - s * .06f, x - s * .16f, y - s * .24f);
        path.cubicTo(x - s * .04f, y - s * .2f, x + s * .02f, y - s * .36f, x, y - s * .55f); c.drawPath(path, line(color, s * .12f));
    }
    /** Dock icons: sunrise, sun, sunset, moon. */
    void icon(Canvas c, int scene, float x, float y, float s, int color) {
        line(color, s * .085f);
        if (scene == NIGHT) {
            path.reset(); path.moveTo(x + s * .1f, y - s * .38f); path.cubicTo(x - s * .5f, y - s * .36f, x - s * .5f, y + s * .4f, x + s * .06f, y + s * .4f);
            path.cubicTo(x + s * .24f, y + s * .4f, x + s * .36f, y + s * .28f, x + s * .4f, y + s * .14f); path.cubicTo(x + s * .02f, y + s * .24f, x - s * .12f, y - s * .14f, x + s * .1f, y - s * .38f); c.drawPath(path, p); return;
        }
        if (scene == DAY) { c.drawCircle(x, y, s * .17f, p); for (int i = 0; i < 8; i++) ray(c, x, y, s * .3f, s * .42f, i * 45); return; }
        float ground = y + s * .2f; r.set(x - s * .19f, ground - s * .19f, x + s * .19f, ground + s * .19f); c.drawArc(r, 180, 180, false, p);
        c.drawLine(x - s * .42f, ground, x + s * .42f, ground, p); c.drawLine(x - s * .24f, ground + s * .17f, x + s * .24f, ground + s * .17f, p);
        for (int i = 1; i < 4; i += 2) ray(c, x, ground, s * .3f, s * .4f, 180 + i * 45);
        float d = scene == MORNING ? -1 : 1, mid = ground - s * .42f; // an arrow up at sunrise, down at sunset
        c.drawLine(x, mid - s * .1f, x, mid + s * .1f, p); c.drawLine(x, mid + d * s * .1f, x - s * .08f, mid + d * s * .02f, p); c.drawLine(x, mid + d * s * .1f, x + s * .08f, mid + d * s * .02f, p);
    }
    private void ray(Canvas c, float x, float y, float from, float to, float deg) {
        float a = (float) Math.cos(Math.toRadians(deg)), b = (float) Math.sin(Math.toRadians(deg)); c.drawLine(x + a * from, y + b * from, x + a * to, y + b * to, p);
    }
    void check(Canvas c, float x, float y, float s, int color, float t) {
        path.reset(); path.moveTo(x - s * .24f, y + s * .02f); float a = Math.min(1, t * 2.4f), b = Math.max(0, (t * 2.4f - 1) / 1.4f);
        path.lineTo(x + s * (-.24f + .16f * a), y + s * (.02f + .17f * a)); if (b > 0) path.lineTo(x + s * (-.08f + .34f * Math.min(1, b)), y + s * (.19f - .36f * Math.min(1, b)));
        c.drawPath(path, line(color, s * .11f));
    }
}
