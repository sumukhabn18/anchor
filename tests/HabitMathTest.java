package com.anchor.focus;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

public final class HabitMathTest {
    private static int checks = 0;
    private static void check(boolean v, String label) { checks++; if (!v) throw new AssertionError(label); }
    private static final LocalDate START = LocalDate.of(2026, 1, 5); // a Monday

    public static void main(String[] args) {
        check(HabitMath.allowedGap(7) == 1 && HabitMath.allowedGap(3) == 3 && HabitMath.allowedGap(1) == 7, "gaps");

        // Daily habit: 5 days done, today pending -> chain 5, not at risk.
        Map<LocalDate, Integer> log = new HashMap<>();
        for (int i = 0; i < 5; i++) log.put(START.plusDays(i), 1);
        LocalDate today = START.plusDays(5);
        int[] c = HabitMath.chain(log, START, today, 1, 7, false);
        check(c[0] == 5 && c[1] == 5 && c[2] == 0, "pending today keeps chain");

        // One miss bends (kept, flagged at risk), second consecutive miss breaks.
        c = HabitMath.chain(log, START, START.plusDays(6), 1, 7, false);
        check(c[0] == 5 && c[2] == 1, "single miss bends: " + Arrays.toString(c));
        c = HabitMath.chain(log, START, START.plusDays(7), 1, 7, false);
        check(c[0] == 0 && c[1] == 5 && c[2] == 0, "two misses break: " + Arrays.toString(c));
        log.put(START.plusDays(6), 1);
        c = HabitMath.chain(log, START, START.plusDays(7), 1, 7, false);
        check(c[0] == 6 && c[2] == 0, "recovered after one miss: " + Arrays.toString(c));

        // 3x/week: Mon/Wed/Fri covers the whole week, rest days are not failures.
        Map<LocalDate, Integer> weekly = new HashMap<>();
        weekly.put(START, 1); weekly.put(START.plusDays(2), 1); weekly.put(START.plusDays(4), 1);
        for (int i = 0; i < 7; i++) check(HabitMath.covered(weekly, START.plusDays(i), START, 1, 3, false), "3x week day " + i);
        check(!HabitMath.covered(weekly, START.plusDays(7), START, 1, 3, false), "gap of 3 exceeded");
        check(HabitMath.covered(new HashMap<>(), START.plusDays(1), START, 1, 3, false), "first window grace");
        check(!HabitMath.covered(new HashMap<>(), START.plusDays(2), START, 1, 3, false), "first window closes");

        // Count habit: partial progress gives partial heat, target meets it.
        Map<LocalDate, Integer> water = new HashMap<>(); water.put(START, 4);
        check(!HabitMath.covered(water, START, START, 8, 7, false), "4/8 not met");
        check(Math.abs(HabitMath.value(water, START, START, 8, 7, false) - .3f) < 1e-6, "partial heat");
        water.put(START, 8);
        check(HabitMath.covered(water, START, START, 8, 7, false), "8/8 met");

        // Quit habit: clean unless a slip is logged.
        Map<LocalDate, Integer> slips = new HashMap<>(); slips.put(START.plusDays(3), 1);
        check(HabitMath.chain(slips, START, START.plusDays(2), 1, 7, true)[0] == 3, "clean days");
        check(HabitMath.chain(slips, START, START.plusDays(6), 1, 7, true)[0] == 6, "one slip bends the clean run");

        // Momentum: rises with consistency, a single miss dents but does not zero it, pending today ignored.
        Map<LocalDate, Integer> steady = new HashMap<>();
        for (int i = 0; i < 30; i++) steady.put(START.plusDays(i), 1);
        int m30 = HabitMath.momentum(steady, START, START.plusDays(29), START.plusDays(30), 1, 7, false);
        check(m30 > 80 && m30 < 100, "momentum after 30 days " + m30);
        int pending = HabitMath.momentum(steady, START, START.plusDays(30), START.plusDays(30), 1, 7, false);
        check(pending == m30, "pending today ignored");
        int missed = HabitMath.momentum(steady, START, START.plusDays(30), START.plusDays(31), 1, 7, false);
        check(missed < m30 && missed > m30 - 10, "one miss dents " + missed);

        check(HabitMath.typicalMinute(Arrays.asList(400, 460, 420)) == 420, "median time");
        check(HabitMath.typicalMinute(Arrays.asList(400)) == -1, "too few samples");

        // Weak day: every day for 8 weeks except Thursdays.
        Map<LocalDate, Integer> noThu = new HashMap<>();
        LocalDate t = START.plusDays(60);
        for (int k = 1; k <= 60; k++) { LocalDate d = t.minusDays(k); if (d.getDayOfWeek() != DayOfWeek.THURSDAY) noThu.put(d, 1); }
        check(HabitMath.weakDay(noThu, START, t, 1, 7, false) == DayOfWeek.THURSDAY, "weak Thursday");
        check(HabitMath.weakDay(steady, START, START.plusDays(10), 1, 7, false) == null, "too little history");

        check(HabitMath.weakDay(weekly, START, START.plusDays(40), 1, 3, false) == null, "planned rest days are not weak days");

        // Graph data must agree with the headline numbers.
        LocalDate end = START.plusDays(30);
        float[] line = HabitMath.momentumSeries(steady, START, end, 1, 7, false, 40);
        check(line.length == 40 && line[8] == -1 && line[9] > 0, "series starts with the habit");
        check(Math.round(line[39]) == m30 && line[39] == line[38], "pending today holds the line");
        for (int i = 10; i < 39; i++) check(line[i] > line[i - 1], "steady habit climbs at " + i);
        int[][] w = HabitMath.weekdays(noThu, START, t, 1, false);
        check(w[0][3] == 0 && w[1][3] == 8 && w[0][0] == 8, "weekday tallies");
        float[] mo = HabitMath.months(steady, START, LocalDate.of(2026, 2, 28), 1, 7, false, 3);
        check(mo[0] == -1 && mo[1] == 100f, "months before start are empty, January is full");
        check(Math.abs(mo[2] - 3 * 100f / 27) < 1e-3, "February counts its misses, not pending today: " + mo[2]);
        float[] hrs = HabitMath.hours(Arrays.asList(0, 59, 60, 1439));
        check(hrs[0] == 2 && hrs[1] == 1 && hrs[23] == 1, "hour buckets");
        check(HabitMath.project(50, 10, true) == 75 && HabitMath.project(50, 10, false) == 25, "ten-day half-life");

        System.out.println("PASS: " + checks + " habit scoring assertions");
    }
}
