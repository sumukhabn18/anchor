package com.anchor.focus;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Pure habit scoring, free of Android so it runs in plain JVM tests.
 *
 * - Coverage: a "3 times a week" habit is covered on any day within its allowed gap
 *   (ceil(7/3) = 3 days) of a check-in, so rest days never count as failures.
 * - Chain with "never miss twice": one uncovered day bends the chain, two in a row break it.
 * - Momentum: an exponential average (10-day half-life), so one bad day dents it instead of zeroing it.
 * A quit habit is covered on every day with no recorded slip.
 */
final class HabitMath {
    private HabitMath() {}
    static final double HALF_LIFE_DAYS = 10;

    static int allowedGap(int perWeek) { return (int) Math.ceil(7.0 / Math.max(1, Math.min(7, perWeek))); }
    static int count(Map<LocalDate, Integer> log, LocalDate d) { Integer v = log.get(d); return v == null ? 0 : v; }
    static boolean met(Map<LocalDate, Integer> log, LocalDate d, int target, boolean quit) {
        return quit ? count(log, d) == 0 : count(log, d) >= Math.max(1, target);
    }

    static boolean covered(Map<LocalDate, Integer> log, LocalDate d, LocalDate start, int target, int perWeek, boolean quit) {
        if (d.isBefore(start)) return false;
        if (quit) return count(log, d) == 0;
        int gap = allowedGap(perWeek);
        if (ChronoUnit.DAYS.between(start, d) < gap - 1 && !hasAny(log, start, d)) return true; // first window still open
        for (int k = 0; k < gap; k++) {
            LocalDate day = d.minusDays(k);
            if (day.isBefore(start)) break;
            if (met(log, day, target, false)) return true;
        }
        return false;
    }
    private static boolean hasAny(Map<LocalDate, Integer> log, LocalDate from, LocalDate to) {
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) if (count(log, d) > 0) return true;
        return false;
    }

    /** Fraction 0..1 for heatmaps: partial credit for count habits that are not yet covered. */
    static float value(Map<LocalDate, Integer> log, LocalDate d, LocalDate start, int target, int perWeek, boolean quit) {
        if (covered(log, d, start, target, perWeek, quit)) return 1f;
        return quit ? 0f : Math.min(1f, count(log, d) / (float) Math.max(1, target)) * .6f;
    }

    /** {current chain, best chain, 1 if the last finished day was a miss (chain at risk)}. Today counts only once covered. */
    static int[] chain(Map<LocalDate, Integer> log, LocalDate start, LocalDate today, int target, int perWeek, boolean quit) {
        int run = 0, best = 0, misses = 0;
        for (LocalDate d = start; !d.isAfter(today); d = d.plusDays(1)) {
            boolean ok = covered(log, d, start, target, perWeek, quit);
            if (d.equals(today) && !ok) break; // today is still pending, not a miss
            if (ok) { run++; misses = 0; }
            else if (++misses >= 2) run = 0; // never miss twice: a single miss only bends the chain
            best = Math.max(best, run);
        }
        return new int[]{run, best, misses == 1 ? 1 : 0};
    }

    /** Momentum 0..100 as of the given day (exclusive of a still-pending today). */
    static int momentum(Map<LocalDate, Integer> log, LocalDate start, LocalDate asOf, LocalDate today, int target, int perWeek, boolean quit) {
        double alpha = 1 - Math.pow(.5, 1 / HALF_LIFE_DAYS), m = 0;
        for (LocalDate d = start; !d.isAfter(asOf); d = d.plusDays(1)) {
            float v = value(log, d, start, target, perWeek, quit);
            if (d.equals(today) && v < 1f) break;
            m += alpha * (v - m);
        }
        return (int) Math.round(m * 100);
    }

    /** Median check-in minute of day, or -1 with fewer than three samples. */
    static int typicalMinute(List<Integer> minutes) {
        if (minutes == null || minutes.size() < 3) return -1;
        List<Integer> s = new ArrayList<>(minutes); Collections.sort(s);
        return s.get(s.size() / 2);
    }

    /** The weekday clearly below the habit's average over the last eight weeks, or null. */
    static DayOfWeek weakDay(Map<LocalDate, Integer> log, LocalDate start, LocalDate today, int target, int perWeek, boolean quit) {
        int[] hit = new int[7], seen = new int[7]; int allHit = 0, all = 0;
        for (int k = 1; k <= 56; k++) {
            LocalDate d = today.minusDays(k); if (d.isBefore(start)) break;
            int i = d.getDayOfWeek().getValue() - 1; seen[i]++; all++;
            if (perWeek == 7 || quit ? covered(log, d, start, target, perWeek, quit) : count(log, d) > 0) { hit[i]++; allHit++; }
        }
        if (all < 21) return null;
        double avg = allHit / (double) all; int worst = -1; double worstRate = 2;
        for (int i = 0; i < 7; i++) if (seen[i] >= 3) { double r = hit[i] / (double) seen[i]; if (r < worstRate) { worstRate = r; worst = i; } }
        return worst >= 0 && avg - worstRate >= .25 ? DayOfWeek.of(worst + 1) : null;
    }
}
