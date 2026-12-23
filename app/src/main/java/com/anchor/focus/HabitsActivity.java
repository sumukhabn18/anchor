package com.anchor.focus;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Habit tracker: a living scene that follows the day, with one object in it for every habit. */
public final class HabitsActivity extends Activity {
    static final String EXTRA_NEW = "com.anchor.focus.NEW_HABIT";
    private static final int MINT = 0xFF9BEFBC, TEXT = 0xFFEAF6EF; // dialogs keep Anchor's dark look
    private static final String[] FREQUENCY = {"Every day", "6× a week", "5× a week", "4× a week", "3× a week", "2× a week", "1× a week"};
    private static final String[] FACES = {"😞", "🙁", "😐", "🙂", "😄"}, FEELINGS = {"Rough", "Low", "Okay", "Good", "Great"};
    private int scene, filter, inset; private boolean intro = true, compact; private ScenePalette colors;
    private FrameLayout frame, hero; private ScrollView scroller; private LivingSceneView living; private LinearLayout root, heading, content, sticky;
    private TextView stickyCount, bloomCount; private DockRing dockRing; private final TextView[] chips = new TextView[3];
    private final List<Runnable> live = new ArrayList<>(); // refreshes parts of the page in place, so a check-in can animate

    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private TextView text(String value, float size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL)); return t;
    }
    private TextView serif(String value, float size, int color) { TextView t = text(value, size, color, false); ScenePalette.serif(t); return t; }
    private void space(LinearLayout box, int h) { box.addView(new View(this), new LinearLayout.LayoutParams(1, dp(h))); }
    private LinearLayout vertical() { LinearLayout b = new LinearLayout(this); b.setOrientation(LinearLayout.VERTICAL); return b; }
    private LinearLayout row() { LinearLayout b = new LinearLayout(this); b.setOrientation(LinearLayout.HORIZONTAL); b.setGravity(Gravity.CENTER_VERTICAL); return b; }
    private GradientDrawable round(int color, float radius) { GradientDrawable g = new GradientDrawable(); g.setColor(color); g.setCornerRadius(dp(radius)); return g; }
    private void pressable(View v, int color, float radius) { v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22808080), round(color, radius), null)); v.setClickable(true); v.setFocusable(true); AnchorMotion.touch(v); }
    private LinearLayout card(int color) { LinearLayout c = vertical(); c.setBackground(round(color, 28)); c.setPadding(dp(18), dp(18), dp(18), dp(18)); return c; }
    private void add(View v, int bottom) { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.bottomMargin = dp(bottom); content.addView(v, lp); }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) { filter = state.getInt("filter"); intro = false; }
        getWindow().setStatusBarColor(Color.TRANSPARENT); getWindow().setNavigationBarColor(Color.TRANSPARENT);
        frame = new FrameLayout(this); scroller = new ScrollView(this); scroller.setFillViewport(true); scroller.setVerticalScrollBarEnabled(false); scroller.setClipToPadding(false);
        root = vertical(); scroller.addView(root); frame.addView(scroller, new FrameLayout.LayoutParams(-1, -1));
        hero = new FrameLayout(this); living = new LivingSceneView(this, false); hero.addView(living, new FrameLayout.LayoutParams(-1, -1));
        hero.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, -dp(40), v.getWidth(), v.getHeight(), dp(34)); } }); hero.setClipToOutline(true);
        heading = vertical(); hero.addView(heading, new FrameLayout.LayoutParams(-1, -2)); root.addView(hero, new LinearLayout.LayoutParams(-1, dp(372)));
        content = vertical(); LinearLayout.LayoutParams under = new LinearLayout.LayoutParams(-1, -2); under.topMargin = -dp(36); root.addView(content, under); // the dock overlaps the scene
        content.setClipToPadding(false);
        sticky = row(); sticky.setVisibility(View.INVISIBLE); frame.addView(sticky, new FrameLayout.LayoutParams(-1, -2));
        scroller.setOnScrollChangeListener((v, x, y, ox, oy) -> { living.setTranslationY(y * .35f); living.invalidate(); showSticky(y > hero.getHeight() - dp(70)); wake(content); });
        frame.setOnApplyWindowInsetsListener((v, in) -> { int top = in.getSystemWindowInsetTop(), bottom = in.getSystemWindowInsetBottom(); scroller.setPadding(0, 0, 0, bottom);
            if (top != inset) { inset = top; hero.getLayoutParams().height = dp(352) + top; hero.requestLayout(); if (colors != null) render(); } return in; });
        setContentView(frame);
        if (getIntent().getBooleanExtra(EXTRA_NEW, false)) { getIntent().removeExtra(EXTRA_NEW); root.post(() -> edit(null)); }
    }
    @Override protected void onSaveInstanceState(Bundle out) { super.onSaveInstanceState(out); out.putInt("filter", filter); }
    @Override protected void onResume() { super.onResume(); render(); }
    /** The water glass stops drawing off screen; scrolling it back restarts it. */
    private void wake(View v) { if (v instanceof WaterGlassView) v.invalidate(); else if (v instanceof android.view.ViewGroup) for (int i = 0; i < ((android.view.ViewGroup) v).getChildCount(); i++) wake(((android.view.ViewGroup) v).getChildAt(i)); }
    private void bars() {
        int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        if (!colors.dark()) { flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR; if (compact || scene == SceneArt.MORNING) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR; }
        getWindow().getDecorView().setSystemUiVisibility(flags);
    }
    private void showSticky(boolean show) {
        if (show == compact) return; compact = show; bars(); sticky.animate().cancel(); sticky.setVisibility(View.VISIBLE);
        if (show) { sticky.setAlpha(0); sticky.setTranslationY(-dp(20)); }
        sticky.animate().alpha(show ? 1 : 0).translationY(show ? 0 : -dp(20)).setDuration(AnchorMotion.allowed(this) ? 220 : 0).withEndAction(() -> { if (!compact) sticky.setVisibility(View.INVISIBLE); }).start();
    }

    // ---- page ----
    private void render() {
        List<HabitStore.Habit> habits = HabitStore.all(this); int pinned = PlannerStore.pinnedScene(this);
        scene = pinned >= 0 ? pinned : SceneArt.sceneAt(LocalTime.now().getHour()); colors = ScenePalette.of(scene);
        live.clear(); content.removeAllViews(); content.setPadding(dp(16), 0, dp(16), dp(30)); frame.setBackgroundColor(colors.page); bars();
        greeting(habits); header();
        if (habits.isEmpty()) { living.set(scene, new float[]{1, 1, 1, 1, 1}); starters(); }
        else {
            dock(habits); chips(habits); grid(habits); feeling(); progress(habits);
            add(text("Never miss twice: one missed day bends your chain, two in a row break it. Momentum rises with every check-in and fades slowly, so one bad day never erases weeks of work.", 13, colors.muted, false), 0);
        }
        sync(habits);
        if (intro) { intro = false; for (int i = 0; i < Math.min(9, content.getChildCount()); i++) AnchorMotion.enter(content.getChildAt(i), 90 + i * 55); }
    }
    /** Updates counts and the scene after a check-in without rebuilding the page. */
    private void sync(List<HabitStore.Habit> habits) {
        if (habits.isEmpty()) return;
        float[] open = new float[habits.size()]; for (int i = 0; i < open.length; i++) open[i] = HabitCardView.level(habits.get(i)); living.set(scene, open);
        int done = HabitStore.doneToday(habits), n = habits.size(); stickyCount.setText(done + " of " + n + " done"); bloomCount.setText(done + "/" + n); dockRing.set(done / (float) n);
        String[] names = {"All  " + n, "To do  " + (n - done), "Done  " + done}; for (int i = 0; i < 3; i++) chips[i].setText(names[i]);
        for (Runnable r : live) r.run();
    }
    private void greeting(List<HabitStore.Habit> habits) {
        heading.removeAllViews(); heading.setPadding(dp(20), inset + dp(10), dp(18), 0); int hour = LocalTime.now().getHour(), ink = colors.heading;
        LinearLayout top = row(); TextView back = text("‹  Home", 15, ink, true); back.setGravity(Gravity.CENTER_VERTICAL); back.setMinHeight(dp(48)); back.setPadding(0, 0, dp(18), 0); back.setOnClickListener(v -> finish()); top.addView(back, new LinearLayout.LayoutParams(-2, -2));
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        if (!habits.isEmpty()) { top.addView(stat(habits, true)); space(top, 1); top.addView(stat(habits, false)); }
        heading.addView(top);
        heading.addView(text(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault())), 14, ink, true));
        heading.addView(serif("Good\n" + (hour < 5 ? "night" : hour < 12 ? "morning" : hour < 17 ? "afternoon" : hour < 21 ? "evening" : "night"), 38, ink));
    }
    private View stat(List<HabitStore.Habit> habits, boolean chain) {
        LinearLayout pill = row(); pill.setBackground(round(scene == SceneArt.MORNING ? 0xB3FFFFFF : 0x4D0B1E3A, 18)); pill.setPadding(dp(11), dp(6), dp(12), dp(6)); int ink = colors.heading;
        View icon = new View(this) { final SceneArt art = new SceneArt(); @Override protected void onDraw(Canvas c) { if (chain) art.flame(c, getWidth() / 2f, getHeight() / 2f, getHeight() * .8f, ink); else art.icon(c, SceneArt.DAY, getWidth() / 2f, getHeight() / 2f, getHeight(), ink); } };
        pill.addView(icon, new LinearLayout.LayoutParams(dp(16), dp(16))); TextView value = text("", 14, ink, true); value.setPadding(dp(6), 0, 0, 0); pill.addView(value);
        Runnable fill = () -> { List<HabitStore.Habit> now = HabitStore.all(this); int best = 0; for (HabitStore.Habit h : now) best = Math.max(best, h.chain()[0]); int v = chain ? best : HabitStore.overallMomentum(now); value.setText(String.valueOf(v)); pill.setContentDescription(chain ? "Longest running chain: " + v + " days" : "Overall momentum " + v); };
        fill.run(); live.add(fill); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.leftMargin = dp(8); pill.setLayoutParams(lp); return pill;
    }
    private void header() {
        sticky.removeAllViews(); sticky.setPadding(dp(20), inset + dp(8), dp(16), dp(10)); sticky.setBackgroundColor(colors.page); sticky.setElevation(dp(3)); sticky.setClickable(true); sticky.setOnClickListener(v -> scroller.smoothScrollTo(0, 0)); sticky.setContentDescription("Today. Back to top");
        LinearLayout names = vertical(); names.addView(serif("Today", 24, colors.ink)); names.addView(text(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault())), 12, colors.muted, false)); sticky.addView(names, new LinearLayout.LayoutParams(0, -2, 1));
        stickyCount = text("", 14, colors.ink, true); stickyCount.setBackground(round(colors.card, 20)); stickyCount.setPadding(dp(15), dp(10), dp(15), dp(10)); sticky.addView(stickyCount);
    }
    private static final class DockRing extends View {
        private final SceneArt art = new SceneArt(); private final int scene; private final ScenePalette colors; private float value = -1, to; private android.animation.ValueAnimator run;
        DockRing(Activity a, int scene, ScenePalette colors) { super(a); this.scene = scene; this.colors = colors; setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
        void set(float v) { if (value < 0 || !AnchorMotion.allowed(getContext())) { value = to = v; invalidate(); return; } if (v == to) return; if (run != null) run.cancel(); to = v; run = android.animation.ValueAnimator.ofFloat(value, v).setDuration(900); run.addUpdateListener(x -> { value = (float) x.getAnimatedValue(); invalidate(); }); run.start(); }
        @Override protected void onDraw(Canvas c) { float s = getWidth(), r = s * .43f, m = s / 2; c.drawCircle(m, m, r, art.line(SceneArt.alpha(colors.ink, .14f), s * .07f)); if (value > 0) { c.save(); c.rotate(-90, m, m); c.drawArc(m - r, m - r, m + r, m + r, 0, 360 * value, false, art.line(colors.strong, s * .07f)); c.restore(); }
            art.bloom(c, scene, 0, m, m + s * (scene == SceneArt.EVENING ? 0 : scene == SceneArt.NIGHT ? .42f : scene == SceneArt.DAY ? .16f : .28f), s * .56f, .35f + .65f * Math.max(0, value), 0); }
    }
    private void dock(List<HabitStore.Habit> habits) {
        LinearLayout dock = row(); dock.setBackground(round(colors.card, 30)); dock.setPadding(dp(12), dp(9), dp(9), dp(9)); dock.setElevation(dp(8));
        dockRing = new DockRing(this, scene, colors); dock.addView(dockRing, new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout words = vertical(); words.setPadding(dp(10), 0, 0, 0); bloomCount = serif("", 20, colors.ink); words.addView(bloomCount); words.addView(text(SceneArt.BLOOMS[scene], 12, colors.muted, false)); dock.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout times = row(); times.setBackground(round(SceneArt.alpha(colors.ink, .07f), 24)); int pinned = PlannerStore.pinnedScene(this);
        for (int i = 0; i < 4; i++) { int pick = i; boolean on = i == scene; View b = new View(this) { final SceneArt art = new SceneArt(); @Override protected void onDraw(Canvas c) { float s = getWidth(); if (on) c.drawCircle(s / 2, s / 2, s * .44f, art.fill(colors.strong)); art.icon(c, pick, s / 2, s / 2, s * .46f, on ? colors.onStrong : colors.ink); } };
            b.setClickable(true); b.setFocusable(true); b.setSelected(on); b.setContentDescription(SceneArt.NAMES[i] + (pinned == i ? ", pinned. Tap to follow the clock" : "")); AnchorMotion.touch(b);
            b.setOnClickListener(v -> { boolean free = PlannerStore.pinnedScene(this) == pick; PlannerStore.pinScene(this, free ? -1 : pick); v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                Toast.makeText(this, free ? "The scene follows your day again" : "Staying on " + SceneArt.NAMES[pick].toLowerCase(Locale.ROOT) + ". Tap it again to follow the clock.", Toast.LENGTH_SHORT).show(); render(); });
            times.addView(b, new LinearLayout.LayoutParams(dp(46), dp(46))); }
        dock.addView(times); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.bottomMargin = dp(16); content.addView(dock, lp);
    }
    private void chips(List<HabitStore.Habit> habits) {
        LinearLayout line = row();
        for (int i = 0; i < 3; i++) { int pick = i; boolean on = i == filter; TextView c = text("", 14, on ? colors.onStrong : colors.ink, true); chips[i] = c; c.setGravity(Gravity.CENTER); c.setMinHeight(dp(48)); c.setPadding(dp(17), 0, dp(17), 0); pressable(c, on ? colors.strong : colors.card, 24); c.setSelected(on);
            c.setOnClickListener(v -> { filter = pick; render(); }); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.rightMargin = dp(8); line.addView(c, lp); }
        line.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1)); TextView plus = text("+", 24, colors.ink, false); plus.setGravity(Gravity.CENTER); plus.setContentDescription("New habit"); pressable(plus, colors.card, 24); plus.setOnClickListener(v -> edit(null)); line.addView(plus, new LinearLayout.LayoutParams(dp(48), dp(48)));
        add(line, 14);
    }
    private void grid(List<HabitStore.Habit> all) {
        List<Integer> small = new ArrayList<>(), water = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) { HabitStore.Habit h = all.get(i); if (filter == 1 && h.doneToday() || filter == 2 && !h.doneToday()) continue; (drink(h) ? water : small).add(i); }
        if (small.isEmpty() && water.isEmpty()) { LinearLayout none = card(colors.card); none.addView(serif(filter == 1 ? "All done for today" : "Nothing done yet", 22, colors.ink)); space(none, 4); none.addView(text(filter == 1 ? "Every habit is handled. Enjoy the view." : "Your first check-in will show up here.", 14, colors.muted, false)); add(none, 14); }
        for (int i = 0; i < small.size(); i += 2) { LinearLayout line = row();
            for (int j = i; j < Math.min(i + 2, small.size()); j++) { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(166), 1); if (j > i) lp.leftMargin = dp(12); line.addView(tile(all.get(small.get(j)), small.get(j)), lp); }
            add(line, 12); }
        for (int i : water) add(glass(all.get(i)), 12);
    }
    private static boolean drink(HabitStore.Habit h) { String s = (h.unit + " " + h.name).toLowerCase(Locale.ROOT); return !h.quit && h.target > 1 && (s.contains("glass") || s.contains("water")); }
    private View more(HabitStore.Habit h, int color) { TextView m = text("•••", 13, color, true); m.setGravity(Gravity.CENTER); m.setContentDescription("More for " + h.name); m.setOnClickListener(v -> options(h.id)); return m; }
    private View tile(HabitStore.Habit h, int index) {
        FrameLayout box = new FrameLayout(this); HabitCardView view = new HabitCardView(this); view.bind(h, scene, index, 0); box.addView(view, new FrameLayout.LayoutParams(-1, -1));
        box.addView(more(h, colors.ink), new FrameLayout.LayoutParams(dp(52), dp(52), Gravity.END)); live.add(() -> { HabitStore.Habit now = HabitStore.find(this, h.id); if (now != null) view.bind(now, scene, index, gained); });
        view.setOnClickListener(v -> tap(h.id)); view.setOnLongClickListener(v -> { options(h.id); return true; }); return box;
    }
    private int gained;
    private void change(String id, int delta) {
        HabitStore.Habit before = HabitStore.find(this, id); if (before == null) return; int was = before.momentum(); boolean done = before.doneToday();
        HabitStore.adjust(this, id, delta); HabitStore.Habit after = HabitStore.find(this, id); gained = after == null ? 0 : after.momentum() - was;
        frame.performHapticFeedback(after != null && after.doneToday() && !done ? HapticFeedbackConstants.LONG_PRESS : HapticFeedbackConstants.KEYBOARD_TAP);
        List<HabitStore.Habit> all = HabitStore.all(this); sync(all); gained = 0;
        if (after != null && after.doneToday() && !done && HabitStore.doneToday(all) == all.size()) Toast.makeText(this, "Everything is done today", Toast.LENGTH_SHORT).show();
        if (filter != 0 && after != null && after.doneToday() != done) content.postDelayed(() -> { if (!isFinishing()) render(); }, AnchorMotion.allowed(this) ? 1500 : 0);
    }
    private void tap(String id) {
        HabitStore.Habit h = HabitStore.find(this, id); if (h == null) return;
        if (h.quit && h.today() == 0) { new AlertDialog.Builder(this).setTitle("Log a slip?").setMessage("Honest tracking beats a perfect-looking streak. One slip only bends the chain.").setNegativeButton("Cancel", null).setPositiveButton("Log slip", (d, w) -> change(id, 1)).show(); return; }
        change(id, h.quit || h.today() >= h.target ? -1 : 1); // a tap on a finished habit takes one back, never the whole day
    }
    private View glass(HabitStore.Habit h) {
        LinearLayout c = card(SceneArt.mix(colors.card, 0xFF8EC2EA, colors.dark() ? .16f : .3f)); LinearLayout top = row(); LinearLayout names = vertical(); names.addView(serif(h.name, 25, colors.ink)); TextView count = text("", 14, colors.muted, true); names.addView(count); top.addView(names, new LinearLayout.LayoutParams(0, -2, 1)); top.addView(more(h, colors.ink), new LinearLayout.LayoutParams(dp(48), dp(48))); c.addView(top);
        WaterGlassView view = new WaterGlassView(this); c.addView(view, new LinearLayout.LayoutParams(-1, dp(250))); space(c, 12); LinearLayout line = row();
        TextView minus = text("−", 24, colors.ink, false); minus.setGravity(Gravity.CENTER); minus.setContentDescription("Take one back from " + h.name); pressable(minus, SceneArt.alpha(0xFFFFFFFF, colors.dark() ? .12f : .75f), 26); minus.setOnClickListener(v -> change(h.id, -1)); line.addView(minus, new LinearLayout.LayoutParams(dp(52), dp(52)));
        TextView pour = text("+  Pour a glass", 16, 0xFFFFFFFF, true); if (!h.unit.toLowerCase(Locale.ROOT).contains("glass")) pour.setText("+  Add one" + (h.unit.isEmpty() ? "" : " · " + h.unit)); pour.setGravity(Gravity.CENTER); pressable(pour, 0xFF2F6799, 26); pour.setOnClickListener(v -> change(h.id, 1)); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(52), 1); lp.leftMargin = dp(10); line.addView(pour, lp); c.addView(line);
        Runnable fill = () -> { HabitStore.Habit now = HabitStore.find(this, h.id); if (now == null) return; count.setText(now.today() + " of " + now.target + (now.unit.isEmpty() ? "" : " " + now.unit)); view.set(HabitCardView.level(now), colors.dark()); minus.setEnabled(now.today() > 0); minus.setAlpha(now.today() > 0 ? 1 : .4f); }; fill.run(); live.add(fill); return c;
    }
    private void feeling() {
        LinearLayout c = card(colors.card); LinearLayout top = row(); top.addView(serif("How do you feel?", 25, colors.ink), new LinearLayout.LayoutParams(0, -2, 1)); TextView said = text("", 13, colors.muted, false); top.addView(said); c.addView(top); space(c, 14);
        int[] mood = PlannerStore.mood(this, LocalDate.now()); LinearLayout faces = row(); View[] cells = new View[5]; TextView[] labels = new TextView[5]; TextView[] week = new TextView[7];
        SeekBar energy = new SeekBar(this); energy.setMax(100); energy.setProgress(mood[1] < 0 ? 50 : mood[1]); ColorStateList tint = ColorStateList.valueOf(colors.dark() ? colors.strong : SceneArt.mix(colors.strong, colors.card, .15f)); energy.setProgressTintList(tint); energy.setThumbTintList(tint); energy.setProgressBackgroundTintList(ColorStateList.valueOf(SceneArt.alpha(colors.ink, .4f))); energy.setContentDescription("Energy today"); energy.setMinimumHeight(dp(48));
        Runnable show = () -> { for (int i = 0; i < 5; i++) { boolean on = mood[0] == i; cells[i].setSelected(on); float size = on ? 1.22f : 1, a = mood[0] < 0 || on ? 1 : .45f; if (AnchorMotion.allowed(this)) cells[i].animate().scaleX(size).scaleY(size).alpha(a).setDuration(360).setInterpolator(new android.view.animation.OvershootInterpolator(3)).start(); else { cells[i].setScaleX(size); cells[i].setScaleY(size); cells[i].setAlpha(a); } labels[i].setTextColor(on ? colors.ink : colors.muted); }
            said.setText(mood[0] < 0 ? "" : "Feeling " + FEELINGS[mood[0]].toLowerCase(Locale.ROOT)); for (int i = 0; i < 7; i++) { int m = i == 6 ? mood[0] : PlannerStore.mood(this, LocalDate.now().minusDays(6 - i))[0]; week[i].setText(m < 0 ? "·" : FACES[Math.min(4, m)]); } };
        for (int i = 0; i < 5; i++) { int pick = i; LinearLayout cell = vertical(); cell.setGravity(Gravity.CENTER); TextView face = text(FACES[i], 31, colors.ink, false); cells[i] = face; face.setGravity(Gravity.CENTER); cell.addView(face); labels[i] = text(FEELINGS[i], 12, colors.muted, false); space(cell, 5); labels[i].setGravity(Gravity.CENTER); cell.addView(labels[i]); cell.setMinimumHeight(dp(72)); cell.setContentDescription("Feeling " + FEELINGS[i]);
            cell.setOnClickListener(v -> { mood[0] = pick; mood[1] = energy.getProgress(); PlannerStore.setMood(this, mood[0], mood[1]); v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); show.run(); }); faces.addView(cell, new LinearLayout.LayoutParams(0, -2, 1)); }
        c.addView(faces); space(c, 14); c.addView(text("How's your energy?", 14, colors.ink, true)); c.addView(energy, new LinearLayout.LayoutParams(-1, dp(48)));
        energy.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() { @Override public void onProgressChanged(SeekBar s, int v, boolean user) {} @Override public void onStartTrackingTouch(SeekBar s) {} @Override public void onStopTrackingTouch(SeekBar s) { mood[1] = s.getProgress(); PlannerStore.setMood(HabitsActivity.this, mood[0], mood[1]); } });
        LinearLayout last = row(); for (int i = 0; i < 7; i++) { LinearLayout day = vertical(); day.setGravity(Gravity.CENTER); week[i] = text("·", 16, colors.ink, false); week[i].setGravity(Gravity.CENTER); day.addView(week[i]); TextView letter = text(LocalDate.now().minusDays(6 - i).getDayOfWeek().getDisplayName(TextStyle.NARROW, Locale.getDefault()), 12, colors.muted, false); letter.setGravity(Gravity.CENTER); day.addView(letter); last.addView(day, new LinearLayout.LayoutParams(0, -2, 1)); }
        space(c, 6); c.addView(last); show.run(); add(c, 12);
    }
    private void progress(List<HabitStore.Habit> habits) {
        LinearLayout c = card(colors.panel); c.addView(serif("Your momentum", 25, 0xFFF4F8F3)); space(c, 10); HabitChartView trend = new HabitChartView(this); c.addView(trend, new LinearLayout.LayoutParams(-1, dp(164))); space(c, 16);
        c.addView(text("Last 18 weeks. Brighter is better.", 13, 0xFFC3D3CC, false)); space(c, 10); HabitMapView map = new HabitMapView(this); c.addView(map, new LinearLayout.LayoutParams(-1, dp(136)));
        Runnable fill = () -> { List<HabitStore.Habit> now = HabitStore.all(this); trend.set(HabitChartView.momentum(HabitStore.overallSeries(now, HabitStore.span(now, 90))), "Overall momentum"); map.set(HabitStore.map(now, null, 18), 18); }; fill.run(); live.add(fill); add(c, 16);
    }
    private void starters() {
        LinearLayout intro = card(colors.card); intro.setElevation(dp(8)); intro.addView(serif("Plant your first habit", 27, colors.ink)); space(intro, 4); intro.addView(text("Anchor it to something you already do every day. Each one becomes part of this scene and opens when you do it.", 14, colors.muted, false)); space(intro, 14);
        TextView own = text("+  New habit", 16, colors.onStrong, true); own.setGravity(Gravity.CENTER); own.setMinHeight(dp(52)); pressable(own, colors.strong, 26); own.setOnClickListener(v -> edit(null)); intro.addView(own);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.bottomMargin = dp(14); content.addView(intro, lp);
        Object[][] ideas = {
            {"💧", "Drink water", 8, "glasses", 7, false, "I wake up", "someone who takes care of my body"},
            {"📖", "Read", 10, "pages", 7, false, "I get into bed", "a reader"},
            {"🧘", "Meditate", 1, "", 7, false, "I pour my morning coffee", "calm under pressure"},
            {"🏃", "Exercise", 1, "", 3, false, "I finish work", "an athlete"},
            {"📵", "No phone in bed", 1, "", 7, true, "I turn off the light", "in control of my attention"}};
        for (int i = 0; i < ideas.length; i++) { Object[] idea = ideas[i]; TextView t = text(idea[0] + "   " + idea[1], 16, colors.ink, true); t.setPadding(dp(18), dp(16), dp(18), dp(16)); pressable(t, SceneArt.mix(colors.card, colors.fill(i), .55f), 22);
            t.setOnClickListener(v -> { HabitStore.Habit h = new HabitStore.Habit(); h.icon = (String) idea[0]; h.name = (String) idea[1]; h.target = (int) idea[2]; h.unit = (String) idea[3]; h.perWeek = (int) idea[4]; h.quit = (boolean) idea[5]; h.cue = (String) idea[6]; h.identity = (String) idea[7]; edit(h); }); add(t, 9); }
    }
    private void options(String id) {
        HabitStore.Habit h = HabitStore.find(this, id); if (h == null) return; boolean undo = !h.quit && h.today() > 0;
        List<String> names = new ArrayList<>(); List<Runnable> acts = new ArrayList<>();
        names.add("See graphs"); acts.add(() -> startActivity(new Intent(this, HabitDetailActivity.class).putExtra(HabitDetailActivity.EXTRA_ID, id)));
        if (undo) { names.add(h.target > 1 ? "Take one back" : "Undo today"); acts.add(() -> change(id, -1)); }
        names.add("Edit habit"); acts.add(() -> edit(h));
        names.add("Delete habit"); acts.add(() -> new AlertDialog.Builder(this).setTitle("Delete " + h.name + "?").setMessage("Its whole history goes with it. This cannot be undone.").setNegativeButton("Cancel", null).setPositiveButton("Delete", (x, y) -> { HabitStore.delete(this, id); render(); }).show());
        new AlertDialog.Builder(this).setTitle(h.name).setItems(names.toArray(new String[0]), (d, i) -> acts.get(i).run()).show();
    }

    private EditText field(LinearLayout box, String label, String value, String hint) {
        box.addView(text(label, 12, MINT, true));
        EditText e = new EditText(this); e.setText(value); e.setHint(hint); e.setTextColor(TEXT); e.setHintTextColor(0xFF6F8580);
        box.addView(e); space(box, 8); return e;
    }
    private void edit(HabitStore.Habit existing) {
        boolean isNew = existing == null || HabitStore.find(this, existing.id) == null;
        HabitStore.Habit h = existing == null ? new HabitStore.Habit() : existing;
        LinearLayout box = vertical(); box.setPadding(dp(22), dp(12), dp(22), 0);
        Spinner kind = new Spinner(this);
        kind.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, new String[]{"Build a habit", "Quit a habit"}));
        kind.setSelection(h.quit ? 1 : 0); box.addView(kind); space(box, 8);
        EditText name = field(box, "HABIT", h.name, "Read, Drink water, No sugar…");
        EditText icon = field(box, "ICON (ONE EMOJI)", h.icon, "◎");
        EditText cue = field(box, "ANCHOR CUE · AFTER…", h.cue, "I pour my morning coffee");
        EditText identity = field(box, "IDENTITY · I AM…", h.identity, "a reader");
        EditText target = field(box, "DAILY TARGET", String.valueOf(h.target), "1"); target.setInputType(InputType.TYPE_CLASS_NUMBER);
        EditText unit = field(box, "UNIT (OPTIONAL)", h.unit, "pages, glasses, minutes");
        box.addView(text("HOW OFTEN", 12, MINT, true));
        Spinner often = new Spinner(this);
        often.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, FREQUENCY));
        often.setSelection(7 - h.perWeek); box.addView(often);
        ScrollView scroll = new ScrollView(this); scroll.addView(box);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(isNew ? "New habit" : "Edit habit").setView(scroll)
            .setNegativeButton("Cancel", null).setPositiveButton("Save", null).create();
        dialog.setOnShowListener(x -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String n = name.getText().toString().trim();
            if (n.isEmpty()) { name.setError("Name the habit"); return; }
            int t; try { t = Integer.parseInt(target.getText().toString().trim()); } catch (NumberFormatException e) { t = 1; }
            h.name = n.length() > 60 ? n.substring(0, 60) : n;
            String ic = icon.getText().toString().trim(); h.icon = ic.isEmpty() ? "◎" : ic.substring(0, Math.min(ic.length(), 4));
            h.cue = cue.getText().toString().trim(); h.identity = identity.getText().toString().trim();
            h.quit = kind.getSelectedItemPosition() == 1; h.target = h.quit ? 1 : Math.max(1, Math.min(999, t));
            h.unit = h.quit ? "" : unit.getText().toString().trim(); h.perWeek = h.quit ? 7 : 7 - often.getSelectedItemPosition();
            HabitStore.put(this, h); dialog.dismiss(); intro = true; render();
        }));
        dialog.show();
    }
}
