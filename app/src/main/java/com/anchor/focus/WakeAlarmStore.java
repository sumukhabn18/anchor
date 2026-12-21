package com.anchor.focus;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Independent alarm database: never modifies the task/focus storage schema. */
public final class WakeAlarmStore {
    private static final String NAME = "anchor_wake_alarms_v1", KEY = "wake_alarms";
    private WakeAlarmStore() {}

    public static final class Alarm {
        public String id = UUID.randomUUID().toString();
        public String label = "Wake up";
        public int hour = 7, minute = 0;
        /** Calendar.SUNDAY is 1 -> bit 0, ... Calendar.SATURDAY -> bit 6; zero means once. */
        public int days = 127;
        public int snoozeMinutes = 5;
        /** Mission types: math, colors, memory, typing, shake, steps, squats, barcode, photo. */
        public String mission = "math";
        /** Number of correct challenges before normal dismissal. */
        public int questionCount = 3;
        /** 0 easy, 1 medium, 2 hard, 3 expert. */
        public int difficulty = 1;
        /** Hashed reference for the optional QR/barcode or photo match challenge. Raw photos/codes are never retained. */
        public String missionReference = "";
        /** 0 disables the optional post-dismiss wake-up check. */
        public int wakeCheckMinutes = 0;
        /** Maximum number of snoozes for this alarm firing. */
        public int maxSnoozes = 2;
        public boolean enabled = true;
        public boolean gentle = false;
        /** Empty means the phone default alarm ringtone. */
        public String soundUri = "";
        public JSONObject toJson() {
            JSONObject j = new JSONObject();
            try {
                j.put("id", id); j.put("label", label); j.put("hour", hour);
                j.put("minute", minute); j.put("days", days);
                j.put("snoozeMinutes", snoozeMinutes); j.put("enabled", enabled);
                j.put("gentle", gentle); j.put("soundUri", soundUri);
                j.put("mission", mission); j.put("questionCount", questionCount);
                j.put("difficulty", difficulty);
                j.put("missionReference", missionReference);
                j.put("wakeCheckMinutes", wakeCheckMinutes);
                j.put("maxSnoozes", maxSnoozes);
            } catch (Exception ignored) {}
            return j;
        }
        static Alarm fromJson(JSONObject j) {
            Alarm a = new Alarm();
            a.id = j.optString("id", a.id);
            a.label = j.optString("label", "Wake up");
            a.hour = Math.max(0, Math.min(23, j.optInt("hour", 7)));
            a.minute = Math.max(0, Math.min(59, j.optInt("minute", 0)));
            a.days = Math.max(0, Math.min(127, j.optInt("days", 127)));
            int sn = j.optInt("snoozeMinutes", 5);
            a.snoozeMinutes = sn == 0 || sn == 5 || sn == 10 || sn == 15 ? sn : 5;
            String mode = j.optString("mission", "math");
            a.mission = java.util.Arrays.asList("math","colors","memory","typing","shake","steps","squats","barcode","photo").contains(mode) ? mode : "math";
            a.questionCount = Math.max(1, Math.min(20, j.optInt("questionCount", 3)));
            a.difficulty = Math.max(0, Math.min(3, j.optInt("difficulty", 1)));
            a.missionReference = j.optString("missionReference", "");
            a.wakeCheckMinutes = Math.max(0, Math.min(30, j.optInt("wakeCheckMinutes", 0)));
            a.maxSnoozes = Math.max(0, Math.min(10, j.optInt("maxSnoozes", 2)));
            a.enabled = j.optBoolean("enabled", true);
            a.gentle = j.optBoolean("gentle", false);
            a.soundUri = j.optString("soundUri", "");
            return a;
        }
    }
    /** Per-alarm snooze counter resets after a four-hour inactivity period. */
    public static synchronized boolean maySnooze(Context c, Alarm a) {
        if (a == null || a.snoozeMinutes == 0 || a.maxSnoozes == 0) return false;
        long last = p(c).getLong("snooze_at_" + a.id, 0L);
        int used = (android.os.SystemClock.elapsedRealtime() < last || android.os.SystemClock.elapsedRealtime() - last > 4 * 3600_000L) ? 0
            : p(c).getInt("snooze_count_" + a.id, 0);
        return used < a.maxSnoozes;
    }
    public static synchronized boolean consumeSnooze(Context c, Alarm a) {
        if (!maySnooze(c, a)) return false;
        long last = p(c).getLong("snooze_at_" + a.id, 0L);
        int used = (android.os.SystemClock.elapsedRealtime() < last || android.os.SystemClock.elapsedRealtime() - last > 4 * 3600_000L) ? 0
            : p(c).getInt("snooze_count_" + a.id, 0);
        return p(c).edit().putInt("snooze_count_" + a.id, used + 1)
            .putLong("snooze_at_" + a.id, android.os.SystemClock.elapsedRealtime()).commit();
    }
    public static synchronized void clearSnoozes(Context c, String id) {
        p(c).edit().remove("snooze_count_" + id).remove("snooze_at_" + id).apply();
    }
    private static SharedPreferences p(Context c) {
        return c.getApplicationContext().getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }
    public static synchronized List<Alarm> all(Context c) {
        List<Alarm> list = new ArrayList<>();
        String raw = p(c).getString(KEY, "[]");
        try {
            JSONArray a = new JSONArray(raw);
            for (int i = 0; i < a.length(); i++) {
                JSONObject j = a.optJSONObject(i);
                if (j != null) list.add(Alarm.fromJson(j)); else DataGuard.preserve(p(c), KEY, raw, "alarms");
            }
        } catch (Exception unreadable) {
            // Saving an alarm would otherwise replace every unreadable alarm with the new list.
            DataGuard.preserve(p(c), KEY, raw, "alarms");
        }
        return list;
    }
    public static synchronized Alarm get(Context c, String id) {
        for (Alarm a : all(c)) if (a.id.equals(id)) return a;
        return null;
    }
    /** Persist first, then return whether Android accepted scheduling. Callers may surface failure. */
    public static synchronized boolean put(Context c, Alarm alarm) {
        List<Alarm> all = all(c); boolean found = false;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id.equals(alarm.id)) { all.set(i, alarm); found = true; break; }
        }
        if (!found) all.add(alarm);
        save(c, all);
        return WakeAlarmScheduler.schedule(c, alarm);
    }
    public static synchronized void delete(Context c, String id) {
        WakeAlarmScheduler.cancel(c, id); clearSnoozes(c, id);
        List<Alarm> all = all(c);
        for (int i = all.size() - 1; i >= 0; i--) if (id.equals(all.get(i).id)) all.remove(i);
        save(c, all);
    }
    /** The same manual JSON backup now includes wake-up alarms. */
    public static synchronized JSONArray backupArray(Context c) {
        JSONArray out = new JSONArray();
        for (Alarm alarm : all(c)) out.put(alarm.toJson());
        return out;
    }
    /** Caller validates before replacing task data; schedule alarms after restoring. */
    public static synchronized boolean restoreArray(Context c, JSONArray incoming) {
        if (incoming == null) return false;
        List<Alarm> restored = new ArrayList<>();
        for (int i = 0; i < incoming.length(); i++) {
            JSONObject item = incoming.optJSONObject(i);
            if (item == null || !item.has("id") || !item.has("hour") || !item.has("minute")) return false;
            restored.add(Alarm.fromJson(item));
        }
        for (Alarm old : all(c)) WakeAlarmScheduler.cancel(c, old.id);
        save(c, restored);
        WakeAlarmScheduler.rescheduleAll(c);
        return true;
    }
    private static void save(Context c, List<Alarm> list) {
        JSONArray a = new JSONArray(); for (Alarm e : list) a.put(e.toJson());
        p(c).edit().putString(KEY, a.toString()).commit();
        AlarmWidget.refresh(c);
    }
}
