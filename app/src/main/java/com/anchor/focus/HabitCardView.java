package com.anchor.focus;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import java.util.Random;

/** One habit in the grid. A check-in fills the card like liquid, opens its flower and shows the momentum it earned. */
final class HabitCardView extends View {
    private final SceneArt art = new SceneArt(); private final Path wave = new Path(); private final TextPaint type = new TextPaint(Paint.ANTI_ALIAS_FLAG); private final float d;
    private String icon = "", name = "", status = "", reward = ""; private int scene, index, streak; private boolean done, warn; private ScenePalette colors = ScenePalette.of(0);
    private float level, from, to = -1; private long started; private ValueAnimator pour; private final float[][] bits = new float[22][];

    HabitCardView(Context c) {
        super(c); d = getResources().getDisplayMetrics().density; setClickable(true); setFocusable(true); setLongClickable(true);
        setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), 26 * d); } }); setClipToOutline(true);
        AnchorMotion.touch(this);
    }
    void bind(HabitStore.Habit h, int scene, int index, int gained) {
        this.scene = scene; this.index = index; colors = ScenePalette.of(scene); icon = h.icon; name = h.name; done = h.doneToday(); int[] chain = h.chain(); streak = chain[0];
        warn = chain[2] == 1 && !h.coveredToday();
        status = h.quit ? (done ? "Clean today" : "Slipped today") : h.target > 1 ? h.today() + " of " + h.target + (h.unit.isEmpty() ? "" : " " + h.unit) : done ? "Done" : warn ? "Save your chain" : "Not yet";
        if (warn && h.target > 1) status += " · save your chain";
        float next = level(h); boolean animate = to >= 0 && next != to && AnchorMotion.allowed(getContext());
        if (pour != null) pour.cancel();
        if (animate) {
            reward = next > to && gained > 0 ? "+" + gained + " momentum" : ""; from = level; started = SystemClock.uptimeMillis();
            if (next >= 1) { Random r = new Random(); for (int i = 0; i < bits.length; i++) bits[i] = new float[]{.15f + .7f * r.nextFloat(), .2f + .7f * r.nextFloat(), r.nextFloat() - .5f, .35f + r.nextFloat() * .7f, r.nextInt(3)}; } else java.util.Arrays.fill(bits, null);
            pour = ValueAnimator.ofFloat(0, 1).setDuration(1500); pour.addUpdateListener(a -> { float q = (float) a.getAnimatedValue(); level = from + (to - from) * new DecelerateInterpolator(1.7f).getInterpolation(Math.min(1, q * 1.7f)); invalidate(); }); to = next; pour.start();
        } else { to = level = next; started = 0; }
        setContentDescription(h.name + ". " + status + ". " + streak + (h.quit ? " clean days. " : " day chain. ") + (h.quit ? (done ? "Tap to log a slip" : "Tap to undo the slip") : done ? "Tap to undo" : "Tap to check in") + ". Hold for more.");
        invalidate();
    }
    static float level(HabitStore.Habit h) { return h.quit ? (h.doneToday() ? 1 : 0) : Math.min(1, h.today() / (float) h.target); }
    @Override protected void onDetachedFromWindow() { if (pour != null) pour.cancel(); level = Math.max(0, to); super.onDetachedFromWindow(); }

    private TextPaint type(float size, int color, boolean bold) { type.setTextSize(size * getResources().getDisplayMetrics().scaledDensity); type.setColor(color); type.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL)); return type; }
    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), age = started == 0 ? 9 : (SystemClock.uptimeMillis() - started) * .001f; int fill = colors.fill(index);
        c.drawColor(colors.card);
        if (level > 0) { // liquid: two waves that settle after a pour
            float swell = Math.max(0, 1 - age / 1.4f) * 9 * d, top = h * (1 - level) - (level >= .999f && age > 1.4f ? 12 * d : 0);
            for (int layer = 0; layer < 2; layer++) {
                wave.reset(); wave.moveTo(0, h);
                for (int i = 0; i <= 16; i++) { float x = w * i / 16f; wave.lineTo(x, top - (layer == 0 ? swell * .5f : 0) + (float) Math.sin(i * .62f + age * (layer == 0 ? 7 : 9) + layer * 2) * swell); }
                wave.lineTo(w, h); wave.close(); c.drawPath(wave, art.fill(layer == 0 ? SceneArt.mix(colors.card, fill, .55f) : fill));
            }
        }
        float cx = 31 * d, cy = 32 * d, r = 17 * d; int mark = SceneArt.mix(fill, colors.dark() ? 0xFFFFFFFF : colors.ink, .55f);
        c.drawCircle(cx, cy, r, art.line(SceneArt.alpha(mark, .3f), 2 * d));
        if (level > 0) { c.save(); c.rotate(-90, cx, cy); c.drawArc(cx - r, cy - r, cx + r, cy + r, 0, 360 * level, false, art.line(mark, 2.4f * d)); c.restore(); }
        if (done) { float pop = age < .5f ? 1 + .25f * (float) Math.sin(Math.PI * age / .5f) : 1; c.drawCircle(cx, cy, r * .78f * pop, art.fill(colors.dark() ? 0xFFEAF6EF : SceneArt.mix(fill, colors.ink, .72f))); art.check(c, cx, cy, r * 1.35f, colors.dark() ? 0xFF14313A : 0xFFFFFFFF, age * 2.4f); }
        else { type(16, colors.ink, false).setTextAlign(Paint.Align.CENTER); c.drawText(icon, cx, cy + 6 * d, type); }
        int soft = level > 0 ? SceneArt.mix(colors.muted, colors.ink, .6f) : colors.muted;
        art.flame(c, cx + 34 * d, cy, 13 * d, soft); type(14, soft, true).setTextAlign(Paint.Align.LEFT); c.drawText(String.valueOf(streak), cx + 44 * d, cy + 5 * d, type);

        float bloom = started == 0 || age > 1.3f ? level : Math.max(0, from + (to - from) * spring(Math.min(1, age / 1.1f)));
        art.bloom(c, scene, index, w - 32 * d, h - (scene == SceneArt.EVENING ? 30 : 14) * d, 58 * d, bloom, age < 1.4f ? age * 3 : 0);

        int wide = Math.max(1, Math.round(w - 78 * d)); type(16, colors.ink, true).setTextAlign(Paint.Align.LEFT);
        StaticLayout title = StaticLayout.Builder.obtain(name, 0, name.length(), type, wide).setMaxLines(2).setEllipsize(TextUtils.TruncateAt.END).setAlignment(Layout.Alignment.ALIGN_NORMAL).build();
        CharSequence below = status; TextPaint small = new TextPaint(type(12.5f, warn && !done ? (colors.dark() ? 0xFFFFC677 : 0xFF9A3B12) : soft, warn && !done));
        StaticLayout note = StaticLayout.Builder.obtain(below, 0, below.length(), small, wide).setMaxLines(2).setEllipsize(TextUtils.TruncateAt.END).build();
        type(16, colors.ink, true); c.save(); c.translate(16 * d, h - 14 * d - note.getHeight() - title.getHeight() - 2 * d); title.draw(c); c.translate(0, title.getHeight() + 2 * d); note.draw(c); c.restore();

        if (age < 1.5f) {
            if (!reward.isEmpty()) { type(13, SceneArt.alpha(colors.ink, Math.min(1, age * 5) * Math.min(1, (1.5f - age) * 3)), true).setTextAlign(Paint.Align.RIGHT); c.drawText(reward, w - 16 * d, h * .53f - age * 11 * d, type); }
            for (float[] b : bits) if (b != null) { float a = Math.max(0, 1 - age / 1.3f); c.save(); c.translate(w * b[0] + b[2] * age * 60 * d, h * b[1] - b[3] * age * 95 * d + age * age * 70 * d); c.rotate(age * 300 * b[2]); c.drawOval(-3.4f * d, -1.7f * d, 3.4f * d, 1.7f * d, art.fill(SceneArt.alpha(b[4] == 0 ? 0xFFFFFFFF : SceneArt.mix(fill, b[4] == 1 ? colors.ink : 0xFFFFFFFF, .4f), a))); c.restore(); }
        }
    }
    static float spring(float q) { return 1 - (float) (Math.exp(-6 * q) * Math.cos(9 * q)) * (1 - q); }
}
