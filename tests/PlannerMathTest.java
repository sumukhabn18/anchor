package com.anchor.focus;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public final class PlannerMathTest {
    private static int checks;
    private static void same(Object want, Object got) { checks++; if (!want.equals(got)) throw new AssertionError("wanted " + want + ", got " + got); }
    public static void main(String[] a) {
        same(71, PlannerMath.score(2, 3, 3, 4)); same(0, PlannerMath.score(0, 0, 0, 0)); same(100, PlannerMath.score(3, 3, 4, 4)); same(50, PlannerMath.score(0, 0, 1, 2));
        LocalDate thu = LocalDate.of(2026, 12, 24); Map<String, Integer> log = Collections.singletonMap("2026-12-24", 3);
        same(5, PlannerMath.wins(thu, thu, log, 2)); same(1, PlannerMath.wins(thu.minusDays(1), thu, log, 1)); same(-1, PlannerMath.wins(thu.plusDays(1), thu, log, 2));
        same(0f, PlannerMath.glow(0, 9)); same(1f, PlannerMath.glow(9, 9)); same(.25f, PlannerMath.glow(1, 1)); same(.25f, PlannerMath.glow(1, 40)); same(.5f, PlannerMath.glow(2, 2));
        same(.5f, PlannerMath.progress(6, 12)); same(1f, PlannerMath.progress(20, 12)); same(0f, PlannerMath.progress(5, 0)); same(0f, PlannerMath.progress(-5, 10));
        same(LocalDate.of(2026, 12, 21), PlannerMath.monday(thu)); same(LocalDate.of(2026, 12, 21), PlannerMath.monday(LocalDate.of(2026, 12, 27))); same(LocalDate.of(2026, 12, 28), PlannerMath.monday(LocalDate.of(2027, 1, 1)));
        same("18", PlannerMath.number(18)); same("13.1", PlannerMath.number(13.1)); same("0.3", PlannerMath.number(.1 + .2)); same("0", PlannerMath.number(0));
        // {name, priority, time, created}: high priority, then a set time, then the oldest
        List<Object[]> in = Arrays.asList(new Object[]{"old", 1, "", 1L}, new Object[]{"late", 1, "18:00", 2L}, new Object[]{"early", 1, "08:30", 3L}, new Object[]{"high", 2, "", 4L});
        StringBuilder order = new StringBuilder(); for (Object[] t : PlannerMath.top(in, t -> (int) t[1], t -> (String) t[2], t -> (long) t[3])) order.append(t[0]).append(' ');
        same("high early late ", order.toString()); same(1, PlannerMath.top(in.subList(0, 1), t -> (int) t[1], t -> (String) t[2], t -> (long) t[3]).size());
        System.out.println("Planner math OK: " + checks + " checks");
    }
}
