package com.anchor.focus;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The year on one page: today's score, the top three, a week to plan, goals, habits and every day so far. */
public final class PlannerActivity extends Activity {
    private static final int TEXT = PlannerChartView.TEXT, MUTED = PlannerChartView.MUTED, LIT = PlannerChartView.LIT;
    private LivingSceneView sky; private ScrollView scroller; private LinearLayout root, topList, agenda, strip, goalList, habitList; private TextView scoreNote, weekTitle, dayTitle, yearNote;
    private PlannerChartView score, week, year; private final List<LinearLayout> cards = new ArrayList<>(); private LocalDate day = LocalDate.now(); private boolean intro = true;

    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private TextView text(String value, float size, int color, boolean bold) { TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color); t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL)); return t; }
    private LinearLayout vertical() { LinearLayout b = new LinearLayout(this); b.setOrientation(LinearLayout.VERTICAL); return b; }
    private LinearLayout row() { LinearLayout b = new LinearLayout(this); b.setGravity(Gravity.CENTER_VERTICAL); return b; }
    private void space(LinearLayout box, int h) { box.addView(new View(this), new LinearLayout.LayoutParams(1, dp(h))); }
    /** Frosted glass: a translucent gradient with one bright edge, so the aurora stays visible behind the words. */
    private LinearLayout glass(String title) {
        LinearLayout c = vertical(); GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xB0335D78, 0xC41A3A57, 0xCC142C48}); g.setCornerRadius(dp(24)); g.setStroke(dp(1), 0x4DDDF3FF); c.setBackground(g); c.setPadding(dp(16), dp(15), dp(16), dp(16));
        if (!title.isEmpty()) { c.addView(text(title, 16, TEXT, true)); space(c, 10); } cards.add(c); return c;
    }
    private TextView link(String value) { TextView t = text(value, 14, PlannerChartView.PALE, true); t.setGravity(Gravity.CENTER); t.setMinHeight(dp(48)); t.setMinWidth(dp(48)); t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), null, null)); AnchorMotion.touch(t); return t; }
    private void add(View v) { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.bottomMargin = dp(12); root.addView(v, lp); }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state); if (state != null) { intro = false; day = LocalDate.parse(state.getString("day", day.toString())); }
        getWindow().setStatusBarColor(Color.TRANSPARENT); getWindow().setNavigationBarColor(Color.TRANSPARENT); getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        FrameLayout frame = new FrameLayout(this); frame.setBackgroundColor(0xFF0A1F38); sky = new LivingSceneView(this, true); frame.addView(sky, new FrameLayout.LayoutParams(-1, -1));
        scroller = new ScrollView(this); scroller.setVerticalScrollBarEnabled(false); scroller.setVerticalFadingEdgeEnabled(true); scroller.setFadingEdgeLength(dp(22)); root = vertical(); root.setClipChildren(false); scroller.addView(root); frame.addView(scroller, new FrameLayout.LayoutParams(-1, -1));
        frame.setOnApplyWindowInsetsListener((v, in) -> { ((FrameLayout.LayoutParams) scroller.getLayoutParams()).topMargin = in.getSystemWindowInsetTop(); scroller.requestLayout(); root.setPadding(dp(16), dp(8), dp(16), in.getSystemWindowInsetBottom() + dp(26)); return in; });
        scroller.setOnScrollChangeListener((v, x, y, ox, oy) -> reveal(root)); root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> v.post(() -> reveal(root))); setContentView(frame); build(); // charts also come into view when the page above them shrinks
    }
    @Override protected void onSaveInstanceState(Bundle out) { super.onSaveInstanceState(out); out.putString("day", day.toString()); }
    @Override protected void onResume() { super.onResume(); refresh(); enter(); }
    private void reveal(View v) { if (v instanceof PlannerChartView) ((PlannerChartView) v).reveal(); else if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) reveal(((ViewGroup) v).getChildAt(i)); }

    private void build() {
        TextView back = text("‹  Home", 15, TEXT, true); back.setGravity(Gravity.CENTER_VERTICAL); back.setMinHeight(dp(48)); back.setPadding(0, 0, dp(20), 0); back.setOnClickListener(v -> finish()); root.addView(back, new LinearLayout.LayoutParams(-2, -2));
        TextView title = text("My " + LocalDate.now().getYear() + " planner", 36, 0xFFFFFFFF, false); ScenePalette.serif(title); root.addView(title);
        root.addView(text(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault())), 14, 0xFFDCECF2, true)); space(root, 18);
        LinearLayout pair = row(); pair.setGravity(Gravity.FILL_VERTICAL); pair.setClipChildren(false); LinearLayout today = glass("Today"); score = new PlannerChartView(this, PlannerChartView.SCORE); today.addView(score, new LinearLayout.LayoutParams(-1, dp(128))); space(today, 8); scoreNote = text("", 12, PlannerChartView.PALE, false); scoreNote.setGravity(Gravity.CENTER); today.addView(scoreNote);
        LinearLayout top = glass("Top 3 today"); topList = vertical(); top.addView(topList); LinearLayout.LayoutParams left = new LinearLayout.LayoutParams(0, -1, 1), right = new LinearLayout.LayoutParams(0, -1, 1.12f); right.leftMargin = dp(12); pair.addView(today, left); pair.addView(top, right); add(pair);

        LinearLayout plan = glass(""); LinearLayout head = row(); weekTitle = text("", 16, TEXT, true); head.addView(weekTitle, new LinearLayout.LayoutParams(0, -2, 1));
        TextView before = link("‹"), now = link("Today"), after = link("›"); before.setTextSize(22); after.setTextSize(22); before.setContentDescription("Previous week"); after.setContentDescription("Next week"); before.setOnClickListener(v -> pick(day.minusWeeks(1))); now.setOnClickListener(v -> pick(LocalDate.now())); after.setOnClickListener(v -> pick(day.plusWeeks(1))); head.addView(before); head.addView(now); head.addView(after); plan.addView(head);
        strip = row(); plan.addView(strip); space(plan, 14); LinearLayout line = row(); dayTitle = text("", 15, TEXT, true); line.addView(dayTitle, new LinearLayout.LayoutParams(0, -2, 1)); TextView add = link("+  Add"); add.setContentDescription("Add a task to this day"); add.setOnClickListener(v -> addTask()); line.addView(add); plan.addView(line); agenda = vertical(); plan.addView(agenda); add(plan);

        LinearLayout goals = glass(""); LinearLayout gh = row(); gh.addView(text(LocalDate.now().getYear() + " goals", 16, TEXT, true), new LinearLayout.LayoutParams(0, -2, 1)); TextView plus = link("+  Goal"); plus.setOnClickListener(v -> editGoal(null)); gh.addView(plus); goals.addView(gh); goalList = vertical(); goals.addView(goalList); add(goals);
        LinearLayout habits = glass("Habits this week"); habitList = vertical(); habits.addView(habitList); habits.setOnClickListener(v -> startActivity(new Intent(this, HabitsActivity.class))); add(habits);
        LinearLayout bars = glass("Wins this week"); week = new PlannerChartView(this, PlannerChartView.BARS); bars.addView(week, new LinearLayout.LayoutParams(-1, dp(150))); add(bars);
        LinearLayout all = glass(String.valueOf(LocalDate.now().getYear())); year = new PlannerChartView(this, PlannerChartView.YEAR); int cell = Math.round((getResources().getDisplayMetrics().widthPixels - dp(64)) / 54f); all.addView(year, new LinearLayout.LayoutParams(-1, cell * 7 + dp(22))); space(all, 6); yearNote = text("", 13, MUTED, false); all.addView(yearNote); add(all);
    }
    /** Cards swing in from depth, one after the other. */
    private void enter() {
        if (!intro) return; intro = false; if (!AnchorMotion.allowed(this)) return;
        for (int i = 0; i < cards.size(); i++) { View c = cards.get(i); c.setCameraDistance(9000 * getResources().getDisplayMetrics().density / 2.6f); c.setAlpha(0); c.setTranslationY(dp(150)); c.setRotationX(-26); c.setRotationY(i % 2 == 0 ? 15 : -15); c.setScaleX(.9f); c.setScaleY(.9f);
            c.animate().alpha(1).translationY(0).rotationX(0).rotationY(0).scaleX(1).scaleY(1).setStartDelay(120 + i * 95).setDuration(820).setInterpolator(new OvershootInterpolator(.9f)).start(); }
    }

    // ---- data ----
    private static boolean on(TaskStore.Task t, LocalDate d) {
        if (d.equals(LocalDate.now())) return t.onToday(); if (t.archived) return false;
        return t.recurring() ? !d.isBefore(LocalDate.now()) && t.repeatsOn(d.toString()) : t.completed && !t.completedAt.isEmpty() ? t.completedAt.equals(d.toString()) : t.dueDate.equals(d.toString());
    }
    private static int habitsMet(List<HabitStore.Habit> habits, LocalDate d) { int n = 0; for (HabitStore.Habit h : habits) if (!d.isBefore(h.start) && HabitMath.met(h.log, d, h.target, h.quit)) n++; return n; }
    private void refresh() {
        LocalDate today = LocalDate.now(); List<TaskStore.Task> tasks = TaskStore.all(this), due = new ArrayList<>(); for (TaskStore.Task t : tasks) if (t.onToday()) due.add(t);
        List<TaskStore.Task> top = PlannerMath.top(due, t -> t.priority, t -> t.dueTime, t -> t.createdAt); List<HabitStore.Habit> habits = HabitStore.all(this);
        int topDone = 0; for (TaskStore.Task t : top) if (t.doneToday()) topDone++; int habitsDone = HabitStore.doneToday(habits), points = PlannerMath.score(topDone, top.size(), habitsDone, habits.size());
        String note = top.isEmpty() && habits.isEmpty() ? "Add a task or a habit" : (top.isEmpty() ? "" : "Top 3: " + topDone + " of " + top.size()) + (top.isEmpty() || habits.isEmpty() ? "" : "\n") + (habits.isEmpty() ? "" : "Habits: " + habitsDone + " of " + habits.size());
        scoreNote.setText(note); score.set(new float[]{points / 100f}, new int[]{points}, today, "Today's score: " + points + " out of 100. " + note);
        float[] lanterns = new float[Math.min(14, topDone + habitsDone)]; java.util.Arrays.fill(lanterns, 1); sky.set(SceneArt.NIGHT, lanterns);

        topList.removeAllViews(); if (top.isEmpty()) { TextView none = text("Nothing planned for today yet.", 14, MUTED, false); topList.addView(none); TextView add = link("+  Add a task"); add.setGravity(Gravity.CENTER_VERTICAL); add.setOnClickListener(v -> { day = LocalDate.now(); addTask(); }); topList.addView(add); }
        for (TaskStore.Task t : top) topList.addView(task(t, true, true)); week(tasks); goals(); habits(habits, today);

        Map<String, Integer> done = TaskStore.completionsByDay(this); LocalDate monday = PlannerMath.monday(today), jan = today.withDayOfYear(1); int n = today.lengthOfYear(), best = 0, lit = 0, sum = 0; int[] wins = new int[n];
        for (int i = 0; i < n; i++) { LocalDate d = jan.plusDays(i); wins[i] = PlannerMath.wins(d, today, done, d.isAfter(today) ? 0 : habitsMet(habits, d)); best = Math.max(best, wins[i]); if (wins[i] > 0) { lit++; sum += wins[i]; } }
        float[] glow = new float[n]; for (int i = 0; i < n; i++) glow[i] = wins[i] < 0 ? -1 : PlannerMath.glow(wins[i], best); String about = lit == 0 ? "Finish a task or a habit and today lights up." : lit + (lit == 1 ? " day" : " days") + " lit, " + sum + (sum == 1 ? " win" : " wins") + ". Touch a day to read it."; yearNote.setText(about); year.set(glow, wins, jan, today.getYear() + ": " + about);
        int[] w = new int[7]; int most = 1; StringBuilder said = new StringBuilder("Wins this week. "); for (int i = 0; i < 7; i++) { LocalDate d = monday.plusDays(i); w[i] = PlannerMath.wins(d, today, done, d.isAfter(today) ? 0 : habitsMet(habits, d)); most = Math.max(most, w[i]); if (w[i] >= 0) said.append(d.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.getDefault())).append(" ").append(w[i]).append(". "); }
        float[] b = new float[7]; for (int i = 0; i < 7; i++) b[i] = w[i] < 0 ? -1 : w[i] / (float) most; week.set(b, w, monday, said.toString());
    }
    /** One task line. Ticking redraws only what changed, so the score climbs from where it was. */
    private View task(TaskStore.Task t, boolean canTick, boolean small) {
        LinearLayout line = row(); line.setMinimumHeight(dp(48)); boolean done = canTick && t.doneToday(); Tick tick = new Tick(this, done, canTick);
        line.addView(tick, new LinearLayout.LayoutParams(dp(48), dp(48))); TextView name = text(t.title, small ? 14 : 15, done ? MUTED : TEXT, true); name.setMaxLines(small ? 2 : 3); name.setEllipsize(android.text.TextUtils.TruncateAt.END); if (done) name.setPaintFlags(name.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        LinearLayout words = vertical(); words.addView(name); String meta = (t.dueTime.isEmpty() ? "" : t.dueTime) + (canTick ? "" : (t.dueTime.isEmpty() ? "" : "  ·  ") + "repeats") + (canTick && t.overdue() ? (t.dueTime.isEmpty() ? "" : "  ·  ") + "overdue" : ""); if (!small && !meta.isEmpty()) words.addView(text(meta, 12, t.overdue() ? 0xFFFFC09A : MUTED, false)); words.setPadding(dp(4), dp(6), 0, dp(6)); words.setMinimumHeight(dp(48)); words.setGravity(Gravity.CENTER_VERTICAL); line.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        words.setContentDescription("Edit " + t.title); words.setOnClickListener(v -> startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra(MainActivity.EXTRA_EDIT_TASK_ID, t.id)));
        if (canTick) { tick.setContentDescription((done ? "Reopen " : "Complete ") + t.title); tick.setOnClickListener(v -> { v.setClickable(false); v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); TaskStore.toggle(this, t.id); tick.play(!done, this::refresh); }); } else tick.setContentDescription("Repeats. Tick it on the day");
        return line;
    }
    private static final class Tick extends View {
        private final SceneArt art = new SceneArt(); private float v; private final boolean open;
        Tick(Activity a, boolean done, boolean open) { super(a); v = done ? 1 : 0; this.open = open; setFocusable(true); }
        void play(boolean done, Runnable then) { if (!AnchorMotion.allowed(getContext())) { then.run(); return; } android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(v, done ? 1 : 0).setDuration(done ? 380 : 160); a.addUpdateListener(x -> { v = (float) x.getAnimatedValue(); invalidate(); }); a.addListener(new android.animation.AnimatorListenerAdapter() { @Override public void onAnimationEnd(android.animation.Animator x) { if (isAttachedToWindow()) then.run(); } }); a.start(); }
        @Override protected void onDraw(Canvas c) { float x = getWidth() / 2f, y = getHeight() / 2f, r = getWidth() * .235f; if (!open) { c.drawCircle(x, y, r * .3f, art.fill(PlannerChartView.REST)); return; } c.drawCircle(x, y, r, art.line(SceneArt.mix(0xCCDCEEFF, LIT, v), r * .15f));
            if (v > 0) { if (v < 1) c.drawCircle(x, y, r * (1 + v * .9f), art.line(SceneArt.alpha(LIT, 1 - v), r * .14f)); c.drawCircle(x, y, r * (v < 1 ? v * (1 + .3f * (float) Math.sin(Math.PI * v)) : 1), art.fill(LIT)); art.check(c, x, y, r * 1.6f, 0xFF3A1D05, v); } }
    }
    private void pick(LocalDate d) { boolean moved = !PlannerMath.monday(d).equals(PlannerMath.monday(day)); float way = d.isAfter(day) ? 1 : -1; day = d; week(TaskStore.all(this)); if (AnchorMotion.allowed(this)) for (View v : moved ? new View[]{strip, agenda} : new View[]{agenda}) { v.setAlpha(0); v.setTranslationX(way * dp(38)); v.animate().alpha(1).translationX(0).setDuration(300).start(); } }
    private void week(List<TaskStore.Task> tasks) {
        LocalDate monday = PlannerMath.monday(day), today = LocalDate.now(); DateTimeFormatter f = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()); weekTitle.setText(monday.format(f) + " – " + monday.plusDays(6).format(f)); strip.removeAllViews();
        for (int i = 0; i < 7; i++) { LocalDate d = monday.plusDays(i); boolean on = d.equals(day), now = d.equals(today); int n = 0, open = 0; for (TaskStore.Task t : tasks) if (on(t, d)) { n++; if (!(t.recurring() ? now && t.doneToday() : t.completed)) open++; }
            LinearLayout cell = vertical(); cell.setGravity(Gravity.CENTER); cell.setPadding(0, dp(9), 0, dp(9)); GradientDrawable g = new GradientDrawable(); g.setCornerRadius(dp(20)); g.setColor(on ? 0xFFF4F9FB : 0x00000000); if (now && !on) g.setStroke(dp(1.5f), PlannerChartView.PALE); cell.setBackground(g); int ink = on ? 0xFF14304B : TEXT;
            TextView letter = text(d.getDayOfWeek().getDisplayName(TextStyle.NARROW, Locale.getDefault()), 12, on ? 0xFF476278 : MUTED, false), number = text(String.valueOf(d.getDayOfMonth()), 18, ink, true); letter.setGravity(Gravity.CENTER); number.setGravity(Gravity.CENTER); cell.addView(letter); cell.addView(number); cell.addView(dots(n, open, on), new LinearLayout.LayoutParams(dp(30), dp(6))); cell.setSelected(on); cell.setContentDescription(d.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault())) + ", " + n + (n == 1 ? " task" : " tasks")); cell.setOnClickListener(v -> pick(d)); AnchorMotion.touch(cell); strip.addView(cell, new LinearLayout.LayoutParams(0, -2, 1)); }
        List<TaskStore.Task> list = new ArrayList<>(); for (TaskStore.Task t : TaskStore.ordered(this)) if (on(t, day)) list.add(t); dayTitle.setText(day.equals(today) ? "Today" : day.equals(today.plusDays(1)) ? "Tomorrow" : day.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault()))); agenda.removeAllViews();
        if (list.isEmpty()) agenda.addView(text(day.isBefore(today) ? "Nothing was finished or left here." : "A free day. Add something you want to do.", 14, MUTED, false)); for (TaskStore.Task t : list) agenda.addView(task(t, !t.recurring() || day.equals(today), false));
    }
    private View dots(int all, int left, boolean on) { return new View(this) { final SceneArt art = new SceneArt(); @Override protected void onDraw(Canvas c) { int k = Math.min(3, all); float gap = getHeight() * 1.5f; for (int j = 0; j < k; j++) c.drawCircle(getWidth() / 2f + (j - (k - 1) / 2f) * gap, getHeight() / 2f, getHeight() * .42f, art.fill(j < left ? (on ? 0xFFC8631A : LIT) : on ? 0x6614304B : 0x66DCEEFF)); } }; }
    private void habits(List<HabitStore.Habit> habits, LocalDate today) {
        if (habitList.getChildCount() == 0 || habitList.getTag() == null || (int) habitList.getTag() != habits.size()) { habitList.removeAllViews(); habitList.setTag(habits.size());
            if (habits.isEmpty()) habitList.addView(text("Your habits will fill this in. Tap to add one.", 14, MUTED, false));
            for (int i = 0; i < habits.size(); i++) { LinearLayout line = row(); line.setPadding(0, dp(5), 0, dp(5)); TextView name = text("", 14, TEXT, false); name.setSingleLine(true); name.setEllipsize(android.text.TextUtils.TruncateAt.END); line.addView(name, new LinearLayout.LayoutParams(0, -2, 1)); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(18), 1.15f); lp.leftMargin = dp(10); line.addView(new PlannerChartView(this, PlannerChartView.DOTS), lp); habitList.addView(line); } }
        LocalDate monday = PlannerMath.monday(today); for (int i = 0; i < habits.size(); i++) { HabitStore.Habit h = habits.get(i); LinearLayout line = (LinearLayout) habitList.getChildAt(i); ((TextView) line.getChildAt(0)).setText(h.icon + "  " + h.name); float[] v = new float[7]; int met = 0;
            for (int k = 0; k < 7; k++) { LocalDate d = monday.plusDays(k); boolean counted = !d.isAfter(today) && !d.isBefore(h.start); v[k] = !counted ? -1 : h.quit ? (HabitMath.met(h.log, d, h.target, true) ? 1 : 0) : Math.min(1, HabitMath.count(h.log, d) / (float) h.target); if (v[k] >= 1) met++; } ((PlannerChartView) line.getChildAt(1)).set(v, new int[7], monday, h.name + ", " + met + " days this week"); }
    }
    private void goals() {
        List<PlannerStore.Goal> goals = PlannerStore.goals(this); StringBuilder ids = new StringBuilder("goals"); for (PlannerStore.Goal g : goals) ids.append(g.id);
        if (!ids.toString().equals(goalList.getTag())) { goalList.removeAllViews(); goalList.setTag(ids.toString()); if (goals.isEmpty()) goalList.addView(text("What do you want from this year? Add a goal with a number, like 12 books or 6 months of savings.", 14, MUTED, false));
            for (PlannerStore.Goal g : goals) { LinearLayout line = row(), words = vertical(); words.setPadding(0, dp(9), 0, dp(9)); words.addView(text("", 15, TEXT, true)); space(words, 7); words.addView(new PlannerChartView(this, PlannerChartView.GOAL), new LinearLayout.LayoutParams(-1, dp(9))); space(words, 5); words.addView(text("", 12, PlannerChartView.PALE, false)); line.addView(words, new LinearLayout.LayoutParams(0, -2, 1)); TextView one = link("+1"); one.setOnClickListener(v -> bump(g.id)); line.addView(one); goalList.addView(line); } }
        for (int i = 0; i < goals.size(); i++) { PlannerStore.Goal g = goals.get(i); LinearLayout line = (LinearLayout) goalList.getChildAt(i), words = (LinearLayout) line.getChildAt(0); float p = PlannerMath.progress(g.now, g.target); ((TextView) words.getChildAt(0)).setText(g.name); String note = PlannerMath.number(g.now) + " of " + PlannerMath.number(g.target) + (g.unit.isEmpty() ? "" : " " + g.unit) + (p >= 1 ? "  ·  reached" : ""); ((TextView) words.getChildAt(4)).setText(note);
            ((PlannerChartView) words.getChildAt(2)).set(new float[]{p}, new int[]{0}, LocalDate.now(), g.name + ", " + note); words.setContentDescription(g.name + ", " + note + ". Tap to edit"); words.setOnClickListener(v -> editGoal(g)); line.getChildAt(1).setContentDescription("Add one to " + g.name); }
    }
    private void bump(String id) { for (PlannerStore.Goal g : PlannerStore.goals(this)) if (g.id.equals(id)) { g.now += 1; PlannerStore.put(this, g); goalList.performHapticFeedback(g.now >= g.target ? HapticFeedbackConstants.LONG_PRESS : HapticFeedbackConstants.KEYBOARD_TAP); } goals(); }

    // ---- editors ----
    private EditText field(LinearLayout box, String label, String value, String hint, boolean number) { box.addView(text(label, 13, 0xFF9BEFBC, true)); EditText e = new EditText(this); e.setText(value); e.setHint(hint); e.setTextColor(TEXT); e.setHintTextColor(0xFF8FA5A0); e.setInputType(number ? InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES); box.addView(e); space(box, 8); return e; }
    private void addTask() {
        LinearLayout box = vertical(); box.setPadding(dp(22), dp(12), dp(22), 0); EditText name = field(box, "What needs doing?", "", "Send the offer", false); LocalDate on = day; android.widget.CheckBox high = new android.widget.CheckBox(this); high.setText("High priority"); high.setTextColor(TEXT); high.setMinHeight(dp(48)); box.addView(high);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Add to " + on.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault()))).setView(box).setNegativeButton("Cancel", null).setPositiveButton("Add", null).create();
        dialog.setOnShowListener(x -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> { String s = name.getText().toString().trim(); if (s.isEmpty()) { name.setError("Name the task"); return; } TaskStore.Task t = new TaskStore.Task(s); t.dueDate = on.toString(); t.priority = high.isChecked() ? 2 : 1; TaskStore.upsert(this, t); dialog.dismiss(); refresh(); })); show(dialog, name);
    }
    private void editGoal(PlannerStore.Goal existing) {
        PlannerStore.Goal g = existing == null ? new PlannerStore.Goal() : existing; LinearLayout box = vertical(); box.setPadding(dp(22), dp(12), dp(22), 0);
        EditText name = field(box, "Goal", g.name, "Read more books", false), now = field(box, "So far", PlannerMath.number(g.now), "0", true), target = field(box, "Target", existing == null ? "" : PlannerMath.number(g.target), "12", true), unit = field(box, "Unit (optional)", g.unit, "books", false); ScrollView scroll = new ScrollView(this); scroll.addView(box);
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle(existing == null ? "New goal" : "Edit goal").setView(scroll).setNegativeButton("Cancel", null).setPositiveButton("Save", null); if (existing != null) b.setNeutralButton("Delete", (d, w) -> new AlertDialog.Builder(this).setTitle("Delete " + g.name + "?").setMessage("Its progress is removed. This cannot be undone.").setNegativeButton("Cancel", null).setPositiveButton("Delete", (x, y) -> { PlannerStore.delete(this, g.id); goals(); }).show());
        AlertDialog dialog = b.create(); dialog.setOnShowListener(x -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> { String s = name.getText().toString().trim(); if (s.isEmpty()) { name.setError("Name the goal"); return; } double want = number(target), have = number(now); if (!(want > 0)) { target.setError("Use a number above 0"); return; }
            g.name = s.length() > 80 ? s.substring(0, 80) : s; g.target = want; g.now = Math.max(0, have); g.unit = unit.getText().toString().trim(); PlannerStore.put(this, g); dialog.dismiss(); goals(); })); show(dialog, name);
    }
    private static double number(EditText e) { try { double v = Double.parseDouble(e.getText().toString().trim()); return v < 1e12 ? v : 0; } catch (NumberFormatException x) { return 0; } }
    private void show(AlertDialog dialog, EditText focus) { dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE | android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE); dialog.show(); focus.requestFocus(); }
}
