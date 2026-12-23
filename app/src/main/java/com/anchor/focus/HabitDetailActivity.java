package com.anchor.focus;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.Collections;
import java.util.Locale;

/** Graphs for one habit: momentum, weekdays, months, time of day and its consistency map. */
public final class HabitDetailActivity extends Activity {
    static final String EXTRA_ID = "com.anchor.focus.HABIT_ID";
    private static final int BG = 0xFF0A1014, MINT = 0xFF9BEFBC, TEXT = 0xFFEAF6EF, MUTED = 0xFFABBDB7;
    private static final int[] RANGES = {30, 90, 365};
    private static final String[] RANGE_NAMES = {"30 days", "90 days", "1 year"};
    private LinearLayout root; private int range = 1;

    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        t.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL)); return t;
    }
    private void space(LinearLayout box, int h) { box.addView(new View(this), new LinearLayout.LayoutParams(1, dp(h))); }
    private GradientDrawable shape(int fill, int radius, int border) {
        GradientDrawable g = new GradientDrawable(); g.setColor(fill); g.setCornerRadius(dp(radius)); if (border != 0) g.setStroke(dp(1), border); return g;
    }
    private LinearLayout card(String title, String note) {
        LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(shape(0xFF1A3037, 22, 0xFF3E5F5B)); c.setPadding(dp(16), dp(16), dp(16), dp(14));
        c.addView(text(title, 17, TEXT, true)); if (!note.isEmpty()) { space(c, 3); c.addView(text(note, 13, MUTED, false)); }
        space(c, 12); root.addView(c); space(root, 14); return c;
    }
    private void chart(LinearLayout card, HabitChartView.Data d, String title) {
        HabitChartView v = new HabitChartView(this); v.set(d, title); card.addView(v, new LinearLayout.LayoutParams(-1, dp(176)));
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
        if (state != null) range = state.getInt("range", 1);
        ScrollView scroll = new ScrollView(this); scroll.setBackgroundColor(BG); scroll.setFillViewport(true);
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(dp(20), dp(24), dp(20), dp(34));
        scroll.addView(root); setContentView(scroll);
    }
    @Override protected void onSaveInstanceState(Bundle out) { super.onSaveInstanceState(out); out.putInt("range", range); }
    @Override protected void onResume() { super.onResume(); render(); }

    private void render() {
        HabitStore.Habit h = HabitStore.find(this, getIntent().getStringExtra(EXTRA_ID));
        if (h == null) { finish(); return; }
        LocalDate today = LocalDate.now(); int momentum = h.momentum(); int[] chain = h.chain();
        root.removeAllViews();
        TextView back = text("‹  Habits", 16, MINT, false); back.setPadding(0, dp(10), dp(20), dp(10));
        back.setOnClickListener(v -> finish()); root.addView(back, new LinearLayout.LayoutParams(-2, -2)); space(root, 14);
        root.addView(text(h.icon + "  " + h.name, 28, TEXT, true)); space(root, 16);

        LinearLayout stats = new LinearLayout(this);
        String[][] tiles = {{String.valueOf(momentum), "Momentum"}, {String.valueOf(chain[0]), h.quit ? "Clean days" : "Day chain"}, {String.valueOf(chain[1]), "Best"}, {String.valueOf(h.age()), "Days tracked"}};
        for (String[] t : tiles) { LinearLayout tile = new LinearLayout(this); tile.setOrientation(LinearLayout.VERTICAL);
            tile.addView(text(t[0], 24, TEXT, true)); tile.addView(text(t[1], 12, MUTED, false));
            stats.addView(tile, new LinearLayout.LayoutParams(0, -2, 1)); }
        root.addView(stats); space(root, 18);
        if (!h.cue.isEmpty()) { root.addView(text("After " + h.cue + ", " + h.name.toLowerCase(Locale.getDefault()) + ".", 16, TEXT, true)); space(root, 5); }
        root.addView(text(h.votes() + (h.identity.isEmpty() ? (h.quit ? " clean days so far." : " check-ins so far.") : " votes for: I am " + h.identity + "."), 14, MUTED, false)); space(root, 18);

        String next = "Keep it up for 7 days to reach " + HabitMath.project(momentum, 7, true) + ".";
        if (!h.quit && h.perWeek == 7) next += " Stop for 7 days and it falls to " + HabitMath.project(momentum, 7, false) + ".";
        LinearLayout trend = card("Momentum", next);
        LinearLayout chips = new LinearLayout(this);
        for (int i = 0; i < RANGES.length; i++) { int pick = i; boolean on = i == range;
            TextView chip = text(RANGE_NAMES[i], 13, on ? 0xFF0B1A17 : TEXT, on); chip.setGravity(Gravity.CENTER); chip.setMinHeight(dp(48)); chip.setPadding(dp(14), 0, dp(14), 0);
            chip.setBackground(shape(on ? MINT : 0x00000000, 24, on ? 0 : 0xFF3E5F5B)); chip.setSelected(on);
            chip.setOnClickListener(v -> { range = pick; render(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.rightMargin = dp(8); chips.addView(chip, lp); }
        trend.addView(chips); space(trend, 12);
        chart(trend, HabitChartView.momentum(h.series(HabitStore.span(Collections.singletonList(h), RANGES[range]))), "Momentum");

        int[][] w = HabitMath.weekdays(h.log, h.start, today, h.target, h.quit);
        float[] rate = new float[7]; String[] days = new String[7], dayTips = new String[7]; int seen = 0;
        for (int i = 0; i < 7; i++) { DayOfWeek d = DayOfWeek.of(i + 1); seen += w[1][i];
            rate[i] = w[1][i] == 0 ? -1 : w[0][i] * 100f / w[1][i]; days[i] = d.getDisplayName(TextStyle.SHORT, Locale.getDefault());
            dayTips[i] = days[i] + "  ·  " + w[0][i] + " of " + w[1][i]; }
        DayOfWeek weak = HabitMath.weakDay(h.log, h.start, today, h.target, h.perWeek, h.quit);
        LinearLayout week = card("By weekday", seen == 0 ? "Fills in from tomorrow." : (weak == null ? "" : weak.getDisplayName(TextStyle.FULL, Locale.getDefault()) + " is your weak spot. ")
            + "Percent of days " + (h.quit ? "clean" : "done") + ", last 8 weeks.");
        if (seen > 0) { HabitChartView.Data d = new HabitChartView.Data(HabitChartView.BARS, rate, 100, days, dayTips, "%");
            if (weak != null) d.warn = weak.getValue() - 1; chart(week, d, "By weekday"); }

        float[] all = HabitMath.months(h.log, h.start, today, h.target, h.perWeek, h.quit, 6); int from = 0;
        while (from < 6 && all[from] < 0) from++;
        LinearLayout month = card("By month", from == 6 ? "Fills in after your first day." : "Percent of days " + (h.quit ? "clean" : "on track") + ". This month is so far.");
        if (from < 6) { int n = 6 - from; String[] names = new String[n], tips = new String[n];
            for (int i = 0; i < n; i++) { names[i] = today.withDayOfMonth(1).minusMonths(n - 1L - i).getMonth().getDisplayName(TextStyle.SHORT, Locale.getDefault());
                tips[i] = names[i] + "  ·  " + Math.round(Math.max(0, all[from + i])) + "%"; }
            chart(month, new HabitChartView.Data(HabitChartView.BARS, java.util.Arrays.copyOfRange(all, from, 6), 100, names, tips, "%"), "By month"); }

        if (!h.quit) {
            int count = h.minutes.size(), typical = HabitMath.typicalMinute(h.minutes);
            LinearLayout clock = card("Time of day", count == 0 ? "Fills in as you check in." : (typical < 0 ? "" : "Usually around " + HabitStore.time(typical) + ". ") + "Your last " + (count == 1 ? "check-in." : count + " check-ins."));
            if (count > 0) { float[] hours = HabitMath.hours(h.minutes); float max = 2; String[] axis = new String[24], tips = new String[24];
                for (int i = 0; i < 24; i++) { max = Math.max(max, hours[i]); if (i % 6 == 0) axis[i] = hour(i); tips[i] = hour(i) + "  ·  " + Math.round(hours[i]); }
                chart(clock, new HabitChartView.Data(HabitChartView.BARS, hours, max, axis, tips, ""), "Time of day"); }
        }
        LinearLayout map = card("Consistency", "Last 18 weeks. Brighter is better."); HabitMapView grid = new HabitMapView(this);
        grid.set(HabitStore.map(Collections.singletonList(h), h, 18), 18); map.addView(grid, new LinearLayout.LayoutParams(-1, dp(130)));
        root.addView(text("Touch or drag across a graph to read exact values.", 13, MUTED, false));
    }
    private static String hour(int h) { return (h % 12 == 0 ? 12 : h % 12) + (h < 12 ? " AM" : " PM"); }
}
