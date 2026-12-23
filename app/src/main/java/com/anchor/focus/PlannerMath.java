package com.anchor.focus;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Pure planner arithmetic, kept free of Android so it can be tested on a desktop JVM. */
final class PlannerMath {
    private PlannerMath() {}
    /** Today's score: the share of today's top tasks and habits that are handled, 0 to 100. Nothing planned scores 0. */
    static int score(int topDone, int topTotal, int habitsDone, int habitsTotal) {
        int total = topTotal + habitsTotal; return total <= 0 ? 0 : Math.round(100f * (topDone + habitsDone) / total);
    }
    /** Wins on a day: tasks finished plus habits met; -1 for days that have not happened. */
    static int wins(LocalDate day, LocalDate today, Map<String, Integer> tasksByDay, int habitsMet) {
        if (day.isAfter(today)) return -1; Integer n = tasksByDay.get(day.toString()); return (n == null ? 0 : n) + habitsMet;
    }
    /** Brightness 0 to 1 against the best day, so a quiet beginner's year still lights up. At least four wins make a full cell. */
    static float glow(int wins, int best) { return wins <= 0 ? 0 : Math.max(.25f, Math.min(1, wins / (float) Math.max(4, best))); }
    static float progress(double now, double target) { return target <= 0 ? 0 : (float) Math.max(0, Math.min(1, now / target)); }
    static LocalDate monday(LocalDate d) { return d.minusDays(d.getDayOfWeek().getValue() - 1); }
    /** 18 rather than 18.0, and 13.1 as it is. */
    static String number(double v) { return v == Math.rint(v) && Math.abs(v) < 1e12 ? String.valueOf((long) v) : String.valueOf(Math.round(v * 100) / 100.0); }

    /** The three that matter most: high priority first, then earliest time, then oldest. Finishing one never reshuffles them. */
    static <T> List<T> top(List<T> items, java.util.function.ToIntFunction<T> priority, java.util.function.Function<T, String> time, java.util.function.ToLongFunction<T> created) {
        List<T> a = new ArrayList<>(items);
        Collections.sort(a, (x, y) -> {
            int p = Integer.compare(priority.applyAsInt(y), priority.applyAsInt(x)); if (p != 0) return p;
            String tx = time.apply(x), ty = time.apply(y); if (tx.isEmpty() != ty.isEmpty()) return tx.isEmpty() ? 1 : -1;
            int t = tx.compareTo(ty); return t != 0 ? t : Long.compare(created.applyAsLong(x), created.applyAsLong(y));
        });
        return a.subList(0, Math.min(3, a.size()));
    }
}
