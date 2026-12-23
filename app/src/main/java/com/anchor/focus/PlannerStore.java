package com.anchor.focus;

import android.content.Context;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Goals and daily check-ins, kept beside tasks in Anchor's main preferences so backups carry them. */
final class PlannerStore {
    private PlannerStore() {}
    static final String GOALS = "v47_goals", MOODS = "v47_moods", SCENE = "v47_scene";

    static final class Goal { String id = UUID.randomUUID().toString(), name = "", unit = ""; double now = 0, target = 1; }

    static synchronized List<Goal> goals(Context c) {
        List<Goal> out = new ArrayList<>();
        try { JSONArray a = new JSONArray(TaskStore.prefs(c).getString(GOALS, "[]"));
            for (int i = 0; i < a.length(); i++) { JSONObject o = a.optJSONObject(i); if (o == null) continue; Goal g = new Goal(); g.id = o.optString("id", g.id); g.name = o.optString("name", "Goal"); g.unit = o.optString("unit", ""); g.now = o.optDouble("now", 0); g.target = o.optDouble("target", 1); out.add(g); }
        } catch (JSONException ignored) {}
        return out;
    }
    private static void save(Context c, List<Goal> goals) {
        JSONArray a = new JSONArray();
        try { for (Goal g : goals) a.put(new JSONObject().put("id", g.id).put("name", g.name).put("unit", g.unit).put("now", g.now).put("target", g.target)); } catch (JSONException e) { return; } // never overwrite good data with a partial list
        TaskStore.prefs(c).edit().putString(GOALS, a.toString()).apply();
    }
    static synchronized void put(Context c, Goal goal) {
        List<Goal> a = goals(c); boolean replaced = false; for (int i = 0; i < a.size(); i++) if (a.get(i).id.equals(goal.id)) { a.set(i, goal); replaced = true; }
        if (!replaced) a.add(goal); save(c, a);
    }
    static synchronized void delete(Context c, String id) { List<Goal> a = goals(c); a.removeIf(g -> g.id.equals(id)); save(c, a); }

    private static JSONObject moods(Context c) { try { return new JSONObject(TaskStore.prefs(c).getString(MOODS, "{}")); } catch (JSONException e) { return new JSONObject(); } }
    /** {feeling 0..4, energy 0..100}; -1 where nothing was recorded. */
    static int[] mood(Context c, LocalDate day) { JSONArray a = moods(c).optJSONArray(day.toString()); return a == null ? new int[]{-1, -1} : new int[]{a.optInt(0, -1), a.optInt(1, -1)}; }
    static synchronized void setMood(Context c, int feeling, int energy) {
        JSONObject o = moods(c); try { o.put(LocalDate.now().toString(), new JSONArray().put(feeling).put(energy)); } catch (JSONException e) { return; }
        TaskStore.prefs(c).edit().putString(MOODS, o.toString()).apply();
    }
    /** The scene pinned by the user, or -1 to follow the clock. */
    static int pinnedScene(Context c) { return Math.max(-1, Math.min(SceneArt.NIGHT, TaskStore.prefs(c).getInt(SCENE, -1))); }
    static void pinScene(Context c, int scene) { TaskStore.prefs(c).edit().putInt(SCENE, scene).apply(); }
}
