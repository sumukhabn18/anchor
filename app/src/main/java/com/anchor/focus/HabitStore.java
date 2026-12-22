package com.anchor.focus;

import android.content.Context;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Habits live beside tasks in Anchor's main preferences, so backups and restores carry them. */
final class HabitStore {
    private HabitStore() {}
    static final String KEY = "v47_habits";

    static final class Habit {
        String id = UUID.randomUUID().toString(), name = "", icon = "◎", cue = "", identity = "", unit = "";
        boolean quit = false; int target = 1, perWeek = 7;
        LocalDate start = LocalDate.now();
        final Map<LocalDate, Integer> log = new HashMap<>();
        final ArrayList<Integer> minutes = new ArrayList<>(); // check-in times of day, newest last

        int today() { return HabitMath.count(log, LocalDate.now()); }
        boolean coveredToday() { return HabitMath.covered(log, LocalDate.now(), start, target, perWeek, quit); }
        /** True when today has been actively handled (checked in, or a quit habit is clean so far). */
        boolean doneToday() { return quit ? today() == 0 : today() >= target; }
        int[] chain() { return HabitMath.chain(log, start, LocalDate.now(), target, perWeek, quit); }
        int momentum() { LocalDate t = LocalDate.now(); return HabitMath.momentum(log, start, t, t, target, perWeek, quit); }
        int momentumWeekAgo() { LocalDate t = LocalDate.now(); return HabitMath.momentum(log, start, t.minusDays(7), t, target, perWeek, quit); }
        /** Days tracked, today included. */
        int age() { return (int) Math.max(1, java.time.temporal.ChronoUnit.DAYS.between(start, LocalDate.now()) + 1); }
        float[] series(int n) { return HabitMath.momentumSeries(log, start, LocalDate.now(), target, perWeek, quit, n); }
        /** Identity votes: every check-in (or clean day for a quit habit) is a vote for who you are becoming. */
        int votes() {
            int v = 0; LocalDate t = LocalDate.now();
            if (quit) { for (LocalDate d = start; !d.isAfter(t); d = d.plusDays(1)) if (HabitMath.count(log, d) == 0) v++; }
            else for (int n : log.values()) v += n;
            return v;
        }

        JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject().put("id", id).put("name", name).put("icon", icon).put("cue", cue)
                .put("identity", identity).put("unit", unit).put("quit", quit).put("target", target)
                .put("perWeek", perWeek).put("start", start.toString());
            JSONObject l = new JSONObject(); for (Map.Entry<LocalDate, Integer> e : log.entrySet()) if (e.getValue() > 0) l.put(e.getKey().toString(), e.getValue());
            JSONArray m = new JSONArray(); for (int x : minutes) m.put(x);
            return o.put("log", l).put("minutes", m);
        }
        static Habit fromJson(JSONObject o) {
            Habit h = new Habit();
            h.id = o.optString("id", h.id); h.name = o.optString("name", "Habit"); h.icon = o.optString("icon", "◎");
            h.cue = o.optString("cue", ""); h.identity = o.optString("identity", ""); h.unit = o.optString("unit", "");
            h.quit = o.optBoolean("quit", false); h.target = Math.max(1, o.optInt("target", 1));
            h.perWeek = Math.max(1, Math.min(7, o.optInt("perWeek", 7)));
            try { h.start = LocalDate.parse(o.optString("start")); } catch (RuntimeException ignored) {}
            JSONObject l = o.optJSONObject("log");
            if (l != null) for (java.util.Iterator<String> it = l.keys(); it.hasNext(); ) {
                String k = it.next(); try { h.log.put(LocalDate.parse(k), l.optInt(k)); } catch (RuntimeException ignored) {}
            }
            JSONArray m = o.optJSONArray("minutes"); if (m != null) for (int i = 0; i < m.length(); i++) h.minutes.add(m.optInt(i));
            return h;
        }
    }

    static synchronized List<Habit> all(Context c) {
        List<Habit> out = new ArrayList<>();
        try { JSONArray a = new JSONArray(TaskStore.prefs(c).getString(KEY, "[]"));
            for (int i = 0; i < a.length(); i++) { JSONObject o = a.optJSONObject(i); if (o != null) out.add(Habit.fromJson(o)); }
        } catch (JSONException ignored) {}
        return out;
    }
    static synchronized void save(Context c, List<Habit> habits) {
        JSONArray a = new JSONArray();
        try { for (Habit h : habits) a.put(h.toJson()); } catch (JSONException e) { return; } // never overwrite good data with a partial list
        TaskStore.prefs(c).edit().putString(KEY, a.toString()).apply();
        HabitWidget.refresh(c);
    }
    static synchronized Habit find(Context c, String id) { for (Habit h : all(c)) if (h.id.equals(id)) return h; return null; }
    static synchronized void put(Context c, Habit habit) {
        List<Habit> a = all(c); boolean replaced = false;
        for (int i = 0; i < a.size(); i++) if (a.get(i).id.equals(habit.id)) { a.set(i, habit); replaced = true; }
        if (!replaced) a.add(habit); save(c, a);
    }
    static synchronized void delete(Context c, String id) {
        List<Habit> a = all(c); a.removeIf(h -> h.id.equals(id)); save(c, a);
    }
    /** Changes today's count by delta (a slip for quit habits) and records the time of a check-in. */
    static synchronized void adjust(Context c, String id, int delta) {
        List<Habit> a = all(c); LocalDate t = LocalDate.now();
        for (Habit h : a) if (h.id.equals(id)) {
            int n = Math.max(0, Math.min(999, h.today() + delta));
            if (n == 0) h.log.remove(t); else h.log.put(t, n);
            if (delta > 0 && !h.quit) { LocalTime now = LocalTime.now(); h.minutes.add(now.getHour() * 60 + now.getMinute());
                while (h.minutes.size() > 90) h.minutes.remove(0); }
            // Today's check-ins are the newest times, so an undo takes them back out.
            for (int k = delta; k < 0 && !h.quit && !h.minutes.isEmpty(); k++) h.minutes.remove(h.minutes.size() - 1);
        }
        save(c, a);
    }
    /** One-tap widget action: counts up to the target, then a further tap clears today (an undo). */
    static synchronized void tap(Context c, String id) {
        Habit h = find(c, id); if (h == null || h.quit) return;
        adjust(c, id, h.today() >= h.target ? -h.today() : 1);
    }

    /** Consistency map: weeks*7 values, Monday-first columns ending with this week; -1 marks no data. */
    static float[] map(List<Habit> habits, Habit only, int weeks) {
        LocalDate today = LocalDate.now();
        LocalDate first = today.plusDays(7 - today.getDayOfWeek().getValue()).minusDays(weeks * 7L - 1);
        float[] v = new float[weeks * 7];
        for (int i = 0; i < v.length; i++) {
            LocalDate d = first.plusDays(i); float sum = 0; int n = 0;
            if (!d.isAfter(today)) for (Habit h : habits) {
                if ((only != null && h != only) || d.isBefore(h.start)) continue;
                sum += HabitMath.value(h.log, d, h.start, h.target, h.perWeek, h.quit); n++;
            }
            v[i] = n == 0 ? -1 : sum / n;
        }
        return v;
    }
    /** Average momentum per day. A habit's weight grows over its first 30 days, so adding one does not look like a slump. */
    static float[] overallSeries(List<Habit> habits, int n) {
        float[] sum = new float[n], weight = new float[n];
        for (Habit h : habits) {
            float[] v = h.series(n); int age = h.age();
            for (int i = 0; i < n; i++) if (v[i] >= 0) { float w = Math.min(30, age - (n - 1 - i)); sum[i] += v[i] * w; weight[i] += w; }
        }
        for (int i = 0; i < n; i++) sum[i] = weight[i] == 0 ? -1 : sum[i] / weight[i];
        return sum;
    }
    static int overallMomentum(List<Habit> habits) { return Math.max(0, Math.round(overallSeries(habits, 1)[0])); }
    /** Days to plot: up to max, but never before the oldest habit began. */
    static int span(List<Habit> habits, int max) { int n = 1; for (Habit h : habits) n = Math.max(n, h.age()); return Math.min(max, n); }
    static int doneToday(List<Habit> habits) { int n = 0; for (Habit h : habits) if (h.doneToday()) n++; return n; }
    static String time(int minute) {
        int h = minute / 60, m = minute % 60;
        return String.format(java.util.Locale.US, "%d:%02d %s", h % 12 == 0 ? 12 : h % 12, m, h < 12 ? "AM" : "PM");
    }
}
