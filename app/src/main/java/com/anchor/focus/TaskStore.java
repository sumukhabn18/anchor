package com.anchor.focus;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.HashSet;
import java.util.UUID;
import java.util.LinkedHashMap;
import java.util.Map;

/** Data remains in anchor_local_v1 for in-place updates from Anchor v1/v2. */
public final class TaskStore {
    public static final String PREFS = "anchor_local_v1";
    private static final String TASKS = "tasks", BLOCKED = "blocked_packages";
    private static final String FOCUS_END = "focus_end_wallclock", FOCUS_DURATION = "focus_duration";
    private static final String PAUSED = "v3_focus_paused_remaining", CREDIT = "v3_focus_credit_minutes";
    private static final String SEEDS = "v3_unplanted_seeds", TREES = "v3_planted_trees";
    private static final String TREE_POSITIONS="v10_tree_positions", BIOME="v10_selected_biome";
    private static final String REELS = "v3_reels_count", SHORTS = "v3_shorts_count";
    private static final String COUNTER_ENABLED = "v3_counter_enabled";
    private static final String SHORT_BLOCK = "v5_short_video_block";
    private static final String CONSENTED = "accessibility_consent";
    private static final String FOCUS_TASK = "v5_focus_task", FOCUS_LOG = "v5_focus_log";
    private static final String TASK_LOG = "v5_completion_log", TRASH = "v5_trash";
    private static final String LIMITS = "v5_daily_app_limits", OVERRIDES = "v5_app_bypass";
    public static final String[] REPEAT = {"Never", "Daily", "Weekdays", "Weekly", "Monthly"};
    public static final String[] SPECIES = {"Oak", "Pine", "Cherry", "Maple", "Birch", "Willow", "Redwood", "Bamboo", "Jacaranda", "Palm"};
    public static final String[] BIOMES = {"Woodland", "Riverbank", "Highlands"};
    private TaskStore() {}
    static SharedPreferences prefs(Context c) { return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE); }
    public static String today() { return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()); }
    public static String displayDate(String iso) {
        if (iso == null || iso.isEmpty()) return "Anytime";
        if (iso.equals(today())) return "Today";
        Calendar d = Calendar.getInstance(); d.add(Calendar.DAY_OF_MONTH, 1);
        if (iso.equals(new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(d.getTime()))) return "Tomorrow";
        try { return new SimpleDateFormat("d MMM", Locale.getDefault()).format(new SimpleDateFormat("yyyy-MM-dd",Locale.US).parse(iso)); }
        catch (Exception ex) { return iso; }
    }
    public static final class Subtask {
        public String name; public boolean done;
        public Subtask(String name, boolean done) { this.name=name; this.done=done; }
        JSONObject toJson() throws JSONException { JSONObject o=new JSONObject(); o.put("name",name); o.put("done",done); return o; }
    }
    public static final class Task {
        public String id=UUID.randomUUID().toString(),title, category="Study",dueDate="",dueTime="",notes="",lastDailyCompletion="",lastSubtaskDay="";
        public int priority=1,estimatedMinutes=25,focusMinutes=0; public boolean daily=false,completed=false,archived=false;
        public String repeat="never", myDayDate="", completedAt="", skippedOn="";
        public int repeatDaysMask=127; public boolean routine=false;
        public long createdAt=System.currentTimeMillis();
        public ArrayList<Subtask> subtasks = new ArrayList<>();
        public Task(String title) { this.title=title; }
        public boolean recurring(){return daily || !"never".equals(repeat);}
        public boolean repeatsOn(String date){
            if(!recurring() || date == null || date.equals(skippedOn))return false;
            String start=dueDate.isEmpty()
                ?new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new Date(createdAt)):dueDate;
            return CoreRules.repeatsOn(daily?"daily":repeat,repeatDaysMask,start,date);
        }
        public boolean doneToday() { return recurring() ? today().equals(lastDailyCompletion) : completed; }
        public boolean onToday(){return !archived && !(recurring() && today().equals(skippedOn))
                && (today().equals(myDayDate) || repeatsOn(today()) ||
                (today().equals(completedAt) && !recurring()) ||
                (!recurring() && !doneToday() && !dueDate.isEmpty() && dueDate.compareTo(today())<=0));}
        public boolean overdue() { return CoreRules.overdue(dueDate,today(),doneToday(),recurring()); }
        public int subtaskDone() { int n=0; for(Subtask s:subtasks)if(s.done)n++; return n; }
        JSONObject toJson() throws JSONException {
            JSONObject o=new JSONObject(); o.put("id",id);o.put("title",title);o.put("category",category);
            o.put("dueDate",dueDate);o.put("dueTime",dueTime);o.put("notes",notes);
            o.put("priority",priority);o.put("daily",daily);o.put("completed",completed);
            o.put("repeat",repeat);o.put("myDayDate",myDayDate);o.put("archived",archived);
            o.put("routine",routine);o.put("repeatDaysMask",repeatDaysMask);o.put("skippedOn",skippedOn);
            o.put("estimatedMinutes",estimatedMinutes);o.put("focusMinutes",focusMinutes);o.put("completedAt",completedAt);
            o.put("lastDailyCompletion",lastDailyCompletion);o.put("lastSubtaskDay",lastSubtaskDay);o.put("createdAt",createdAt);
            JSONArray a=new JSONArray();for(Subtask s:subtasks)a.put(s.toJson());o.put("subtasks",a); return o;
        }
        static Task fromJson(JSONObject o) {
            Task t=new Task(o.optString("title","Untitled"));
            t.id=o.optString("id",t.id);t.category=o.optString("category","Study");
            t.dueDate=o.optString("dueDate","");t.dueTime=o.optString("dueTime","");t.notes=o.optString("notes","");
            t.priority=o.optInt("priority",1);t.daily=o.optBoolean("daily",false);
            t.repeat=o.optString("repeat",t.daily?"daily":"never");t.archived=o.optBoolean("archived",false);
            t.routine=o.optBoolean("routine", !"never".equals(t.repeat) || t.daily);
            t.repeatDaysMask=o.optInt("repeatDaysMask",127);t.skippedOn=o.optString("skippedOn","");
            t.myDayDate=o.optString("myDayDate","");t.estimatedMinutes=o.optInt("estimatedMinutes",25);
            t.focusMinutes=o.optInt("focusMinutes",0);t.completedAt=o.optString("completedAt","");
            t.completed=o.optBoolean("completed",false);t.lastDailyCompletion=o.optString("lastDailyCompletion","");
            t.lastSubtaskDay=o.optString("lastSubtaskDay","");
            t.createdAt=o.optLong("createdAt",t.createdAt);
            JSONArray a=o.optJSONArray("subtasks");if(a!=null)for(int i=0;i<a.length();i++){
                JSONObject e=a.optJSONObject(i);if(e!=null)t.subtasks.add(new Subtask(e.optString("name",""),e.optBoolean("done",false)));
            }
            if(t.recurring()&&!today().equals(t.lastSubtaskDay))for(Subtask sub:t.subtasks)sub.done=false;
            return t;
        }
    }
    public static synchronized List<Task> all(Context c) {
        List<Task> out=new ArrayList<>();
        String raw=prefs(c).getString(TASKS,"[]");
        try {
            JSONArray arr=new JSONArray(raw);
            boolean damaged=false;
            for(int i=0;i<arr.length();i++){
                // One damaged record must not hide the rest of the list.
                try{out.add(Task.fromJson(arr.getJSONObject(i)));}catch(JSONException bad){damaged=true;}
            }
            if(damaged)preserveRaw(c,raw);
        } catch (JSONException unreadable) {
            // The next save() would replace the unreadable list, so keep an untouched copy for recovery first.
            preserveRaw(c,raw);
        }
        return out;
    }
    /** Keeps the first damaged copy of the task list; it is included in exported backups for manual recovery. */
    private static void preserveRaw(Context c,String raw){
        SharedPreferences p=prefs(c);
        if(!p.contains(TASKS+"_recovery_copy"))p.edit().putString(TASKS+"_recovery_copy",raw).putLong(TASKS+"_recovery_at",System.currentTimeMillis()).apply();
        android.util.Log.w("Anchor","Damaged task data preserved for recovery");
    }
    public static synchronized void save(Context c,List<Task> tasks) {
        JSONArray arr=new JSONArray();try{for(Task t:tasks)arr.put(t.toJson());}catch(JSONException ex){return;}
        prefs(c).edit().putString(TASKS,arr.toString()).apply();AnchorWidget.refresh(c);
    }
    public static synchronized void upsert(Context c,Task t) {
        List<Task> a=all(c);boolean replaced=false;
        for(int i=0;i<a.size();i++)if(a.get(i).id.equals(t.id)){a.set(i,t);replaced=true;break;}
        if(!replaced)a.add(t);save(c,a);
    }
    public static synchronized void toggle(Context c,String id) {
        List<Task> a=all(c);for(Task t:a)if(t.id.equals(id)){flip(c,t);save(c,a);ReminderScheduler.schedule(c,t);return;}
    }
    private static void flip(Context c,Task t){
        if(t.recurring())t.lastDailyCompletion=t.doneToday()?"":today();else t.completed=!t.completed;
        t.completedAt=t.doneToday()?today():"";
        if(t.doneToday())logCompletion(c,t);else unlogCompletion(c,t);
    }
    public static synchronized void delete(Context c,String id) {
        List<Task> a=all(c);for(int i=0;i<a.size();i++)if(a.get(i).id.equals(id)){
            try { prefs(c).edit().putString(TRASH,a.get(i).toJson().toString()).apply(); } catch(JSONException ignored){}
            ReminderScheduler.cancel(c,id);
            a.remove(i);save(c,a);return;
        }
    }
    /** Deletes several tasks in one save; the whole batch can be restored with undoDelete. */
    public static synchronized int deleteMany(Context c,java.util.Collection<String> ids) {
        List<Task> a=all(c);JSONArray trash=new JSONArray();int n=0;
        for(int i=a.size()-1;i>=0;i--)if(ids.contains(a.get(i).id)){
            try{trash.put(a.get(i).toJson());}catch(JSONException ignored){}
            ReminderScheduler.cancel(c,a.get(i).id);a.remove(i);n++;
        }
        if(n>0){prefs(c).edit().putString(TRASH,trash.toString()).apply();save(c,a);}
        return n;
    }
    public static synchronized boolean undoDelete(Context c){
        String raw=prefs(c).getString(TRASH,"");if(raw.isEmpty())return false;
        try {JSONArray batch=raw.trim().startsWith("[")?new JSONArray(raw):new JSONArray().put(new JSONObject(raw));
            for(int i=0;i<batch.length();i++){Task t=Task.fromJson(batch.getJSONObject(i));upsert(c,t);
                ReminderScheduler.schedule(c,t);} // Restore the task's reminder too, not just the task.
            prefs(c).edit().remove(TRASH).apply();
            return true;}
        catch(JSONException e){return false;}
    }
    public static synchronized void archive(Context c,String id,boolean archived){
        List<Task> a=all(c);for(Task t:a)if(t.id.equals(id)){t.archived=archived;save(c,a);ReminderScheduler.schedule(c,t);return;}
    }
    public static synchronized void skipRoutineToday(Context c,String id){
        List<Task> tasks=all(c);
        for(Task t:tasks)if(t.id.equals(id)&&t.recurring()){
            t.skippedOn=today().equals(t.skippedOn)?"":today();
            save(c,tasks);ReminderScheduler.schedule(c,t);return;
        }
    }
    public static List<Task> routines(Context c){
        List<Task> result=new ArrayList<>();
        for(Task t:ordered(c))if(t.recurring())result.add(t);
        return result;
    }
    public static Task sameRoutine(Context c,Task proposed){
        if(proposed==null||proposed.title==null)return null;
        for(Task t:all(c))if(t.recurring()&&!t.archived
                &&!t.id.equals(proposed.id)
                &&t.title.trim().equalsIgnoreCase(proposed.title.trim())
                &&t.repeat.equals(proposed.repeat)
                &&t.repeatDaysMask==proposed.repeatDaysMask
                &&t.dueTime.equals(proposed.dueTime))return t;
        return null;
    }
    public static synchronized void planToday(Context c,String id){
        List<Task> a=all(c);for(Task t:a)if(t.id.equals(id)){t.myDayDate=today();save(c,a);return;}
    }
    public static synchronized int shiftOverdue(Context c,String date){
        List<Task> tasks=all(c);int n=0;
        for(Task t:tasks)if(t.overdue()&&!t.archived){t.dueDate=date;n++;ReminderScheduler.schedule(c,t);}
        if(n>0)save(c,tasks);return n;
    }
    public static synchronized void reschedule(Context c,String id,String date){
        List<Task> a=all(c);for(Task t:a)if(t.id.equals(id)){t.dueDate=date;t.myDayDate="";save(c,a);ReminderScheduler.schedule(c,t);return;}
    }
    private static void logCompletion(Context c,Task t){
        try {JSONArray a=new JSONArray(prefs(c).getString(TASK_LOG,"[]"));
            for(int i=0;i<a.length();i++){JSONObject recorded=a.optJSONObject(i);
                if(recorded!=null&&today().equals(recorded.optString("day"))&&t.id.equals(recorded.optString("id")))return;}
            JSONObject row=new JSONObject();row.put("day",today());row.put("id",t.id);row.put("title",t.title);
            a.put(row);JSONArray trimmed=new JSONArray();for(int i=Math.max(0,a.length()-500);i<a.length();i++)trimmed.put(a.get(i));
            prefs(c).edit().putString(TASK_LOG,trimmed.toString()).apply();
        }catch(JSONException ignored){}
    }
    private static void unlogCompletion(Context c,Task t){
        try {JSONArray a=new JSONArray(prefs(c).getString(TASK_LOG,"[]"));
            JSONArray remain=new JSONArray();
            for(int i=0;i<a.length();i++){
                JSONObject row=a.optJSONObject(i);
                if(row==null || !(today().equals(row.optString("day"))&&t.id.equals(row.optString("id"))))
                    remain.put(a.get(i));
            }
            prefs(c).edit().putString(TASK_LOG,remain.toString()).apply();
        }catch(JSONException ignored){}
    }
    public static int completionsOn(Context c,String day){
        int n=0;try{JSONArray a=new JSONArray(prefs(c).getString(TASK_LOG,"[]"));
        for(int i=0;i<a.length();i++){JSONObject row=a.optJSONObject(i);if(row!=null&&day.equals(row.optString("day")))n++;}}
        catch(JSONException ignored){}return n;
    }
    /** Completed tasks per ISO day, read once for whole-year views. */
    public static java.util.Map<String,Integer> completionsByDay(Context c){
        java.util.Map<String,Integer> out=new java.util.HashMap<>();try{JSONArray a=new JSONArray(prefs(c).getString(TASK_LOG,"[]"));
        for(int i=0;i<a.length();i++){JSONObject row=a.optJSONObject(i);if(row!=null)out.merge(row.optString("day"),1,Integer::sum);}}
        catch(JSONException ignored){}return out;
    }
    public static List<String> history(Context c){
        List<String> items=new ArrayList<>();try{JSONArray a=new JSONArray(prefs(c).getString(TASK_LOG,"[]"));
        for(int i=a.length()-1;i>=Math.max(0,a.length()-80);i--){JSONObject row=a.optJSONObject(i);if(row!=null)items.add(row.optString("day")+" · "+row.optString("title"));}}
        catch(JSONException ignored){}return items;
    }
    /** Ticks a step; ticking the last open step completes the task, unticking one reopens it. Returns true if the task just completed. */
    public static synchronized boolean toggleSubtask(Context c,String id,int index) {
        List<Task> a=all(c);for(Task t:a)if(t.id.equals(id)&&index>=0&&index<t.subtasks.size()){
            t.lastSubtaskDay=today();t.subtasks.get(index).done=!t.subtasks.get(index).done;
            boolean allDone=t.subtaskDone()==t.subtasks.size(),changed=allDone!=t.doneToday();
            if(changed)flip(c,t);
            save(c,a);if(changed)ReminderScheduler.schedule(c,t);return changed&&allDone;
        }
        return false;
    }
    public static List<Task> todayTasks(Context c){
        List<Task> result=new ArrayList<>();for(Task t:ordered(c))if(t.onToday())result.add(t);
        return result;
    }
    public static List<Task> ordered(Context c) {
        List<Task> a=all(c);Collections.sort(a,(x,y)->{
            if(x.doneToday()!=y.doneToday())return x.doneToday()?1:-1;
            String dx=x.dueDate.isEmpty()?"9999-12-31":x.dueDate;
            String dy=y.dueDate.isEmpty()?"9999-12-31":y.dueDate;
            int date=dx.compareTo(dy);if(date!=0)return date;
            if(x.priority!=y.priority)return Integer.compare(y.priority,x.priority);
            return Long.compare(x.createdAt,y.createdAt);
        });return a;
    }
    public static int limitFor(Context c,String pkg){
        try{return Math.max(0,new JSONObject(prefs(c).getString(LIMITS,"{}")).optInt(pkg,0));}
        catch(JSONException ex){return 0;}
    }
    public static synchronized void setLimit(Context c,String pkg,int minutes){
        try{JSONObject limits=new JSONObject(prefs(c).getString(LIMITS,"{}"));
            if(minutes<=0)limits.remove(pkg);else limits.put(pkg,Math.min(1440,minutes));
            prefs(c).edit().putString(LIMITS,limits.toString()).apply();
        }catch(JSONException ignored){}
    }
    public static void allowAppBriefly(Context c,String pkg,int minutes){
        try{JSONObject overrides=new JSONObject(prefs(c).getString(OVERRIDES,"{}"));
            overrides.put(pkg,System.currentTimeMillis()+minutes*60_000L);
            prefs(c).edit().putString(OVERRIDES,overrides.toString()).apply();
        }catch(JSONException ignored){}
    }
    public static boolean appTemporarilyAllowed(Context c,String pkg){
        try{return System.currentTimeMillis()<new JSONObject(prefs(c).getString(OVERRIDES,"{}"))
                .optLong(pkg,0);}
        catch(JSONException ex){return false;}
    }
    public static Set<String> blocked(Context c) {return new HashSet<>(prefs(c).getStringSet(BLOCKED,Collections.emptySet()));}
    public static void setBlocked(Context c,Set<String> set) {prefs(c).edit().putStringSet(BLOCKED,new HashSet<>(set)).apply();}

    // A completed session credits its full *productive* minutes. Paused time does not count.
    public static synchronized void settleFocus(Context c) {
        SharedPreferences p=prefs(c);
        long end=p.getLong(FOCUS_END,0);long paused=p.getLong(PAUSED,0);
        if(end<=0||paused>0||System.currentTimeMillis()<end)return;
        int minutes=p.getInt(FOCUS_DURATION,25);long credited=p.getLong(CREDIT,0)+minutes;
        String taskId=p.getString(FOCUS_TASK,"");
        long newSeeds=CoreRules.earnedSeeds(p.getLong(CREDIT,0),credited);
        // Commit the completion before any widget refresh: refresh itself queries focus state.
        p.edit().putLong(FOCUS_END,0).remove(FOCUS_TASK).putLong(CREDIT,credited)
                .putInt(SEEDS,p.getInt(SEEDS,0)+(int)newSeeds).commit();
        FocusAlarmReceiver.cancel(c);
        FocusCompletionNotifier.done(c, minutes);
        if(!taskId.isEmpty()){
            List<Task> tasks=all(c);for(Task t:tasks)if(t.id.equals(taskId)){t.focusMinutes+=minutes;save(c,tasks);break;}
        }
        try{JSONArray log=new JSONArray(p.getString(FOCUS_LOG,"[]"));JSONObject e=new JSONObject();
            e.put("day",today());e.put("minutes",minutes);e.put("task",taskId);log.put(e);
            JSONArray limited=new JSONArray();for(int i=Math.max(0,log.length()-500);i<log.length();i++)limited.put(log.get(i));
            p.edit().putString(FOCUS_LOG,limited.toString()).apply();
        }catch(JSONException ignored){}
        AnchorWidget.refresh(c);
    }
    public static synchronized void startFocus(Context c,int minutes) { startFocus(c,minutes,""); }
    public static synchronized void startFocus(Context c,int minutes,String taskId) {
        settleFocus(c);if(minutes<1||minutes>240||isFocusing(c))return;
        prefs(c).edit().putString(FOCUS_TASK,taskId).putInt(FOCUS_DURATION,minutes)
            .putLong(FOCUS_END,System.currentTimeMillis()+minutes*60_000L)
            .putLong(PAUSED,0).apply();FocusAlarmReceiver.schedule(c);AnchorWidget.refresh(c);
    }
    public static void stopFocus(Context c) {FocusAlarmReceiver.cancel(c);prefs(c).edit().putLong(FOCUS_END,0).putLong(PAUSED,0).remove(FOCUS_TASK).apply();AnchorWidget.refresh(c);}
    public static String focusedTask(Context c){return prefs(c).getString(FOCUS_TASK,"");}
    public static int minutesOn(Context c,String day){
        settleFocus(c);int total=0;try{JSONArray a=new JSONArray(prefs(c).getString(FOCUS_LOG,"[]"));
        for(int i=0;i<a.length();i++){JSONObject e=a.optJSONObject(i);if(e!=null&&day.equals(e.optString("day")))total+=e.optInt("minutes");}}
        catch(JSONException ignored){}return total;
    }
    public static String exportData(Context c){
        JSONObject result=new JSONObject();try{SharedPreferences p=prefs(c);
            result.put("schema",5);result.put("tasks",new JSONArray(p.getString(TASKS,"[]")));
            result.put("completed",new JSONArray(p.getString(TASK_LOG,"[]")));
            result.put("focusLog",new JSONArray(p.getString(FOCUS_LOG,"[]")));
            result.put("trees",new JSONArray(p.getString(TREES,"[]")));
            result.put("treePositions",new JSONArray(p.getString(TREE_POSITIONS,"[]")));
            result.put("biome",p.getInt(BIOME,0));
            result.put("worldPlacements",WorldGameStore.backupPlacements(c));
            result.put("worldSpent",WorldGameStore.spent(c));
            result.put("worldRegion",WorldGameStore.region(c));
            // Keep the old eight-realm save in backups while exporting the new twelve-realm campaign.
            result.put("realmLevels",p.getString(RealmGameStore.LEGACY_LEVELS,RealmGameStore.LEGACY_EMPTY));
            result.put("realmDecorations",p.getString("v22_realm_decor_masks","0,0,0,0,0,0,0,0"));
            result.put("realmLevelsV23",RealmGameStore.backupLevels(c));
            result.put("realmDecorationsV23",RealmDecorStore.backup(c));
            result.put("seeds",p.getInt(SEEDS,0));result.put("credit",p.getLong(CREDIT,0));
            JSONArray blocked=new JSONArray();for(String pkg:blocked(c))blocked.put(pkg);
            result.put("blocked",blocked);
            result.put("wakeAlarms",WakeAlarmStore.backupArray(c));
            result.put("habits",new JSONArray(p.getString(HabitStore.KEY,"[]")));
            result.put("goals",new JSONArray(p.getString(PlannerStore.GOALS,"[]")));
            result.put("moods",new JSONObject(p.getString(PlannerStore.MOODS,"{}")));
            result.put("limits",new JSONObject(p.getString(LIMITS,"{}")));
            result.put("reelHistory",new JSONObject(p.getString(REELS+"_history","{}")));
            result.put("shortsHistory",new JSONObject(p.getString(SHORTS+"_history","{}")));
        }catch(JSONException ignored){}return result.toString();
    }
    public static synchronized boolean importData(Context c,String raw){
        try{JSONObject root=new JSONObject(raw);if(root.optInt("schema")!=5)return false;
            JSONArray tasks=root.getJSONArray("tasks"), completed=root.getJSONArray("completed"),focus=root.getJSONArray("focusLog"),trees=root.getJSONArray("trees");
            // Validate objects before replacing any data, including alarms in newer backups.
            JSONArray alarms = root.optJSONArray("wakeAlarms");
            if (alarms != null) for (int i = 0; i < alarms.length(); i++) {
                JSONObject a = alarms.optJSONObject(i);
                if (a == null || !a.has("id") || !a.has("hour") || !a.has("minute")) return false;
            }
            for(int i=0;i<tasks.length();i++)if(!(tasks.get(i) instanceof JSONObject))return false;
            JSONArray worldPurchases=root.optJSONArray("worldPlacements");
            if(worldPurchases==null)worldPurchases=new JSONArray();
            int worldSpent=root.optInt("worldSpent",0),worldRegion=root.optInt("worldRegion",0);
            long incomingCredit=Math.max(0,root.optLong("credit"));
            if(!WorldGameStore.validBackup(worldPurchases,worldSpent,worldRegion,incomingCredit))return false;
            String legacyRealm=root.optString("realmLevels",RealmGameStore.LEGACY_EMPTY);
            if(!RealmGameStore.validLegacyBackup(legacyRealm,incomingCredit))return false;
            String legacyDecor=root.optString("realmDecorations","0,0,0,0,0,0,0,0");
            if(!RealmDecorStore.validLegacyBackup(legacyDecor))return false;
            String realmBackup=root.optString("realmLevelsV23",RealmGameStore.EMPTY);
            if(!RealmGameStore.validBackup(realmBackup,incomingCredit))return false;
            String decorBackup=root.optString("realmDecorationsV23",RealmDecorStore.EMPTY);
            if(!RealmDecorStore.validBackup(decorBackup))return false;
            JSONArray habits=root.optJSONArray("habits"); // older backups have none: keep current habits
            if(habits!=null){prefs(c).edit().putString(HabitStore.KEY,habits.toString()).apply();HabitWidget.refresh(c);}
            JSONArray goals=root.optJSONArray("goals");if(goals!=null)prefs(c).edit().putString(PlannerStore.GOALS,goals.toString()).apply();
            JSONObject moods=root.optJSONObject("moods");if(moods!=null)prefs(c).edit().putString(PlannerStore.MOODS,moods.toString()).apply();
            prefs(c).edit().putString(TASKS,tasks.toString()).putString(TASK_LOG,completed.toString())
                .putString(FOCUS_LOG,focus.toString()).putString(TREES,trees.toString())
                .putString(TREE_POSITIONS,root.optJSONArray("treePositions")==null?"[]":root.optJSONArray("treePositions").toString())
                .putInt(BIOME,Math.max(0,Math.min(2,root.optInt("biome",0))))
                .putInt(SEEDS,Math.max(0,root.optInt("seeds"))).putLong(CREDIT,incomingCredit)
                .putString(WorldGameStore.ITEMS,worldPurchases.toString())
                .putInt(WorldGameStore.SPENT,worldSpent).putInt(WorldGameStore.REGION,worldRegion)
                .putString(RealmGameStore.LEGACY_LEVELS,legacyRealm)
                .putString("v22_realm_decor_masks",legacyDecor)
                .putString(RealmGameStore.LEVELS,realmBackup)
                .putString(RealmDecorStore.KEY,decorBackup)
                .putString(LIMITS,root.optJSONObject("limits")==null?"{}":root.optJSONObject("limits").toString())
                .putString(REELS+"_history",root.optJSONObject("reelHistory")==null?"{}":root.optJSONObject("reelHistory").toString())
                .putString(SHORTS+"_history",root.optJSONObject("shortsHistory")==null?"{}":root.optJSONObject("shortsHistory").toString())
                .putStringSet(BLOCKED,parseBlocked(root.optJSONArray("blocked"))).commit();
            if (alarms != null) WakeAlarmStore.restoreArray(c, alarms);
            AnchorWidget.refresh(c);ReminderScheduler.rescheduleAll(c);return true;
        }catch(Exception ex){return false;}
    }
    private static Set<String> parseBlocked(JSONArray arr){
        Set<String> out=new HashSet<>();if(arr!=null)for(int i=0;i<arr.length();i++){
            String pkg=arr.optString(i,"");if(!pkg.isEmpty())out.add(pkg);}
        return out;
    }
    public static boolean isPaused(Context c){return prefs(c).getLong(PAUSED,0)>0&&prefs(c).getLong(FOCUS_END,0)>0;}
    public static boolean isFocusing(Context c){settleFocus(c);return prefs(c).getLong(FOCUS_END,0)>0;}
    public static boolean isBlocking(Context c){return isFocusing(c)&&!isPaused(c);}
    public static long remainingMs(Context c){
        settleFocus(c);SharedPreferences p=prefs(c);if(p.getLong(FOCUS_END,0)==0)return 0;
        long paused=p.getLong(PAUSED,0);return paused>0?paused:Math.max(0,p.getLong(FOCUS_END,0)-System.currentTimeMillis());
    }
    public static void pauseFocus(Context c){
        if(!isFocusing(c)||isPaused(c))return;long remaining=remainingMs(c);
        prefs(c).edit().putLong(PAUSED,Math.max(1,remaining)).apply();FocusAlarmReceiver.cancel(c);AnchorWidget.refresh(c);
    }
    public static void resumeFocus(Context c){
        if(!isPaused(c))return;long remaining=prefs(c).getLong(PAUSED,0);
        prefs(c).edit().putLong(PAUSED,0).putLong(FOCUS_END,System.currentTimeMillis()+remaining).apply();FocusAlarmReceiver.schedule(c);AnchorWidget.refresh(c);
    }
    public static int focusDuration(Context c){return prefs(c).getInt(FOCUS_DURATION,25);}
    public static long creditedMinutes(Context c){settleFocus(c);return prefs(c).getLong(CREDIT,0);}
    public static int seeds(Context c){settleFocus(c);return prefs(c).getInt(SEEDS,0);}
    public static List<Integer> planted(Context c){
        List<Integer> out=new ArrayList<>();try{JSONArray arr=new JSONArray(prefs(c).getString(TREES,"[]"));
        for(int i=0;i<arr.length();i++)out.add(arr.optInt(i,0));}catch(JSONException ignored){}return out;
    }
    /** Save an actual position for each new tree. Older v9 integer-only tree lists still load. */
    public static synchronized boolean plantAt(Context c,int species,float x,float y){
        if(species<0||species>=SPECIES.length)return false;
        int available=seeds(c);if(available<=0)return false;
        List<Integer> planted=planted(c);planted.add(species);
        JSONArray all=new JSONArray();for(int item:planted)all.put(item);
        JSONArray positions;
        try {positions=new JSONArray(prefs(c).getString(TREE_POSITIONS,"[]"));}
        catch(JSONException ex){positions=new JSONArray();}
        // JSONArray.put(double) can throw JSONException on Android. Do not consume a seed
        // if we fail to serialize the tree placement.
        try {
            while(positions.length()<planted.size()-1){
                int i=positions.length();JSONArray fallback=new JSONArray();
                fallback.put(0.10f+(i%8)*0.11f).put(0.65f+(i/8%5)*0.055f);
                positions.put(fallback);
            }
            positions.put(new JSONArray().put(Math.max(.06f,Math.min(.94f,x)))
                .put(Math.max(.63f,Math.min(.91f,y))));
        } catch(JSONException invalidPosition) { return false; }
        boolean ok=prefs(c).edit().putString(TREES,all.toString())
            .putString(TREE_POSITIONS,positions.toString()).putInt(SEEDS,available-1).commit();
        if(ok)AnchorWidget.refresh(c);return ok;
    }
    public static boolean plant(Context c,int species){return plantAt(c,species,.5f,.78f);}
    public static List<float[]> treePositions(Context c){
        List<float[]> positions=new ArrayList<>();
        try{JSONArray raw=new JSONArray(prefs(c).getString(TREE_POSITIONS,"[]"));
            for(int i=0;i<raw.length();i++){
                JSONArray entry=raw.optJSONArray(i);if(entry!=null&&entry.length()>=2){
                    positions.add(new float[]{(float)entry.optDouble(0,.5),(float)entry.optDouble(1,.78)});
                }
            }
        }catch(JSONException ignored){}
        return positions;
    }
    public static int biome(Context c){return Math.max(0,Math.min(2,prefs(c).getInt(BIOME,0)));}
    public static int biomeUnlockAt(int biome){return biome==0?0:biome==1?5:15;}
    public static boolean setBiome(Context c,int biome){
        if(biome<0||biome>=BIOMES.length||planted(c).size()<biomeUnlockAt(biome))return false;
        prefs(c).edit().putInt(BIOME,biome).apply();return true;
    }
    public static boolean shortBlockingEnabled(Context c){return prefs(c).getBoolean(SHORT_BLOCK,false);}
    public static void setShortBlockingEnabled(Context c,boolean on){prefs(c).edit().putBoolean(SHORT_BLOCK,on).apply();}
    public static boolean counterEnabled(Context c){return prefs(c).getBoolean(COUNTER_ENABLED,false);}
    public static void setCounterEnabled(Context c,boolean enabled){prefs(c).edit().putBoolean(COUNTER_ENABLED,enabled).apply();}
    private static String countKey(String pkg){return pkg.equals("com.instagram.android")?REELS:SHORTS;}
    public static synchronized void countShortVideo(Context c,String pkg){
        if(!counterEnabled(c))return;String key=countKey(pkg);
        String day=today(),dayKey=key+"_date";SharedPreferences p=prefs(c);
        int current=day.equals(p.getString(dayKey,""))?p.getInt(key,0):0;
        p.edit().putInt(key,current+1).putString(dayKey,day).apply();
        String historyKey=key+"_history";
        try {JSONObject h=new JSONObject(p.getString(historyKey,"{}"));h.put(day,current+1);
            // Keep only recent dates rather than retaining an indefinite sensitive activity history.
            java.util.Iterator<String> keys=h.keys();List<String> remove=new ArrayList<>();
            Calendar cal=Calendar.getInstance();cal.add(Calendar.DAY_OF_MONTH,-30);
            String oldest=new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(cal.getTime());
            while(keys.hasNext()){String d=keys.next();if(d.compareTo(oldest)<0)remove.add(d);}
            for(String d:remove)h.remove(d);p.edit().putString(historyKey,h.toString()).apply();
        }catch(JSONException ignored){}
    }
    public static int shortCount(Context c,boolean instagram){
        String key=instagram?REELS:SHORTS;
        return today().equals(prefs(c).getString(key+"_date",""))?prefs(c).getInt(key,0):0;
    }
    public static int shortCountOn(Context c,String day,boolean instagram){
        String key=instagram?REELS:SHORTS;
        try{return new JSONObject(prefs(c).getString(key+"_history","{}")).optInt(day,0);}
        catch(JSONException ex){return 0;}
    }
    public static void setConsented(Context c){prefs(c).edit().putBoolean(CONSENTED,true).apply();}
    public static boolean consented(Context c){return prefs(c).getBoolean(CONSENTED,false);}
}
