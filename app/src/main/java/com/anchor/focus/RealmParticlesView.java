package com.anchor.focus;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

import java.util.Random;

/**
 * Environmental motion drawn over the 3D realm: blossom, desert dust, mountain mist, fireflies, sparks, snow,
 * lanterns or twinkling stars, chosen by {@link RealmAtmosphere}. Cheap Canvas drawing at ~30 fps, a few dozen
 * particles, never touching the GPU scene. It stops completely with reduced motion or when hidden.
 */
final class RealmParticlesView extends View {
    private static final int MAX = 34;
    private final float[] x = new float[MAX], y = new float[MAX], vx = new float[MAX], vy = new float[MAX],
            size = new float[MAX], phase = new float[MAX], spin = new float[MAX];
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path petal = new Path();
    private final Random random = new Random(47);
    private RealmAtmosphere.Particles type = RealmAtmosphere.Particles.NONE;
    private boolean night, enabled = true, running;
    private long last;
    private int count;
    private RadialGradient glow;

    RealmParticlesView(Context c) {
        super(c);
        setWillNotDraw(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        petal.moveTo(0, -1); petal.cubicTo(.9f, -.6f, .7f, .7f, 0, 1); petal.cubicTo(-.7f, .7f, -.9f, -.6f, 0, -1); petal.close();
    }

    void setRealm(RealmAtmosphere.Particles particles, boolean isNight) {
        RealmAtmosphere.Particles p = particles;
        // At night petals and dust give way to fireflies; sparks and stars stay.
        if (isNight && (p == RealmAtmosphere.Particles.PETALS || p == RealmAtmosphere.Particles.DUST)) p = RealmAtmosphere.Particles.FIREFLIES;
        if (p == type && night == isNight) return;
        type = p; night = isNight; seed(); invalidate();
    }
    void setMotionEnabled(boolean on) { enabled = on; if (!on) { running = false; invalidate(); } else start(); }
    void start() { if (enabled && type != RealmAtmosphere.Particles.NONE && isAttachedToWindow() && !running) { running = true; last = 0; postInvalidateOnAnimation(); } }
    void stop() { running = false; }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); start(); }
    @Override protected void onDetachedFromWindow() { running = false; super.onDetachedFromWindow(); }
    @Override protected void onWindowVisibilityChanged(int v) { super.onWindowVisibilityChanged(v); if (v == VISIBLE) start(); else running = false; }
    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { super.onSizeChanged(w, h, ow, oh); seed(); }

    private void seed() {
        int w = Math.max(1, getWidth()), h = Math.max(1, getHeight());
        float d = getResources().getDisplayMetrics().density;
        switch (type) {
            case PETALS: count = 22; break;
            case DUST: count = 30; break;
            case MIST: count = 7; break;
            case FIREFLIES: count = 18; break;
            case SPARKS: count = 24; break;
            case SNOW: count = 30; break;
            case LANTERNS: count = 9; break;
            case STARS: count = 34; break;
            default: count = 0;
        }
        for (int i = 0; i < count; i++) {
            x[i] = random.nextFloat() * w; y[i] = random.nextFloat() * h; phase[i] = random.nextFloat() * 6.283f;
            spin[i] = (random.nextFloat() - .5f) * 2.4f;
            switch (type) {
                case PETALS: size[i] = d * (3.5f + random.nextFloat() * 3f); vx[i] = d * (14 + random.nextFloat() * 18); vy[i] = d * (16 + random.nextFloat() * 14); break;
                case DUST: size[i] = d * (0.8f + random.nextFloat() * 1.6f); vx[i] = d * (10 + random.nextFloat() * 22); vy[i] = d * (random.nextFloat() - .6f) * 6; break;
                case MIST: size[i] = d * (90 + random.nextFloat() * 120); vx[i] = d * (4 + random.nextFloat() * 6); vy[i] = 0; y[i] = h * (.45f + random.nextFloat() * .45f); break;
                case FIREFLIES: size[i] = d * (1.6f + random.nextFloat() * 1.4f); vx[i] = d * (random.nextFloat() - .5f) * 10; vy[i] = d * (random.nextFloat() - .5f) * 8; y[i] = h * (.35f + random.nextFloat() * .55f); break;
                case SPARKS: size[i] = d * (1 + random.nextFloat() * 1.6f); vx[i] = d * (random.nextFloat() - .5f) * 8; vy[i] = -d * (8 + random.nextFloat() * 16); break;
                case SNOW: size[i] = d * (1.2f + random.nextFloat() * 2.2f); vx[i] = d * (random.nextFloat() - .3f) * 10; vy[i] = d * (14 + random.nextFloat() * 18); break;
                case LANTERNS: size[i] = d * (4 + random.nextFloat() * 3); vx[i] = d * (random.nextFloat() - .5f) * 4; vy[i] = -d * (5 + random.nextFloat() * 6); y[i] = h * (.3f + random.nextFloat() * .7f); break;
                case STARS: size[i] = d * (0.7f + random.nextFloat() * 1.3f); vx[i] = 0; vy[i] = 0; y[i] = random.nextFloat() * h * .55f; break;
                default: break;
            }
        }
        glow = null;
    }

    @Override protected void onDraw(Canvas canvas) {
        if (type == RealmAtmosphere.Particles.NONE || count == 0) return;
        long now = android.os.SystemClock.uptimeMillis();
        float dt = last == 0 ? 0 : Math.min(0.1f, (now - last) / 1000f);
        if (!running) dt = 0;
        last = now;
        int w = getWidth(), h = getHeight();
        float t = now / 1000f;
        for (int i = 0; i < count; i++) {
            x[i] += vx[i] * dt + (float) Math.sin(t * .7f + phase[i]) * dt * size[i] * 1.5f;
            y[i] += vy[i] * dt;
            float margin = Math.max(20, size[i] * 2);
            if (x[i] > w + margin) x[i] = -margin; if (x[i] < -margin) x[i] = w + margin;
            if (y[i] > h + margin) { y[i] = -margin; x[i] = random.nextFloat() * w; }
            if (y[i] < -margin) { y[i] = h + margin; x[i] = random.nextFloat() * w; }
            draw(canvas, i, t);
        }
        if (running) postInvalidateDelayed(33);
    }

    private void draw(Canvas c, int i, float t) {
        float s = size[i];
        switch (type) {
            case PETALS:
                paint.setColor(0xD9F6BFD0);
                c.save(); c.translate(x[i], y[i]); c.rotate((t * spin[i] * 57f + phase[i] * 57f) % 360f); c.scale(s, s * (0.6f + .4f * (float) Math.abs(Math.sin(t * 1.3f + phase[i])))); c.drawPath(petal, paint); c.restore();
                break;
            case DUST:
                paint.setColor(0x66F7DDB0); c.drawCircle(x[i], y[i], s, paint); break;
            case MIST:
                paint.setShader(new RadialGradient(x[i], y[i], s, 0x30FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
                c.drawOval(x[i] - s * 1.8f, y[i] - s * .45f, x[i] + s * 1.8f, y[i] + s * .45f, paint); paint.setShader(null); break;
            case FIREFLIES: {
                float pulse = .35f + .65f * (float) Math.max(0, Math.sin(t * 2.1f + phase[i] * 3));
                paint.setColor(alpha(0xFFE9F79A, .25f * pulse)); c.drawCircle(x[i], y[i], s * 4.5f, paint);
                paint.setColor(alpha(0xFFF7FFC8, .9f * pulse)); c.drawCircle(x[i], y[i], s, paint); break;
            }
            case SPARKS: {
                float tw = .4f + .6f * (float) Math.abs(Math.sin(t * 3 + phase[i] * 5));
                paint.setColor(alpha(night ? 0xFFC8B8FF : 0xFFFFE6A8, .85f * tw)); c.drawCircle(x[i], y[i], s, paint);
                paint.setColor(alpha(night ? 0xFFC8B8FF : 0xFFFFE6A8, .18f * tw)); c.drawCircle(x[i], y[i], s * 3.2f, paint); break;
            }
            case SNOW:
                paint.setColor(0xCCFFFFFF); c.drawCircle(x[i], y[i], s, paint); break;
            case LANTERNS: {
                float flick = .8f + .2f * (float) Math.sin(t * 6 + phase[i] * 7);
                paint.setColor(alpha(0xFFFFB45A, .22f * flick)); c.drawCircle(x[i], y[i], s * 3.4f, paint);
                paint.setColor(alpha(0xFFFFC878, .95f * flick)); c.drawRoundRect(x[i] - s * .6f, y[i] - s, x[i] + s * .6f, y[i] + s, s * .5f, s * .5f, paint); break;
            }
            case STARS: {
                float tw = .25f + .75f * (float) Math.abs(Math.sin(t * (0.6f + (i % 5) * .25f) + phase[i]));
                paint.setColor(alpha(0xFFFFFFFF, .8f * tw)); c.drawCircle(x[i], y[i], s, paint); break;
            }
            default: break;
        }
    }
    private static int alpha(int color, float a) { return (Math.round(Math.max(0, Math.min(1, a)) * 255) << 24) | (color & 0xFFFFFF); }
}
