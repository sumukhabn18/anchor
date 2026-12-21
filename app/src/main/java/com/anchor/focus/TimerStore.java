package com.anchor.focus;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.SystemClock;

/** Independent local timer; it never awards focus minutes or World Points.
 * Monotonic clock avoids changes to wall-clock time. Reboot cancels a running timer.
 */
public final class TimerStore {
    private static final String PREFS="anchor_separate_timer_v1";
    private static final String TYPE="type", RUN="running", START="start", LEFT="left", ELAPSED="elapsed";
    public static final String COUNTDOWN="countdown", STOPWATCH="stopwatch";
    private TimerStore(){}
    private static SharedPreferences p(Context c){return c.getApplicationContext().getSharedPreferences(PREFS,Context.MODE_PRIVATE);}
    private static long now(){return SystemClock.elapsedRealtime();}
    public static synchronized String type(Context c){return p(c).getString(TYPE,COUNTDOWN);}
    public static synchronized boolean running(Context c){return p(c).getBoolean(RUN,false);}
    public static synchronized long storedLeft(Context c){return Math.max(0,p(c).getLong(LEFT,25*60*1000L));}
    public static synchronized long remaining(Context c){
        long left=storedLeft(c),start=p(c).getLong(START,0);
        return TimerMath.countdown(left,start,now(),running(c)&&COUNTDOWN.equals(type(c)));
    }
    public static synchronized long elapsed(Context c){
        long base=Math.max(0,p(c).getLong(ELAPSED,0));
        return TimerMath.stopwatch(base,p(c).getLong(START,now()),now(),
            running(c)&&STOPWATCH.equals(type(c)));
    }
    public static synchronized void prepareCountdown(Context c,int minutes){
        cancelAlarm(c);
        long duration=Math.max(1,Math.min(240,minutes))*60_000L;
        p(c).edit().putString(TYPE,COUNTDOWN).putBoolean(RUN,false)
            .putLong(LEFT,duration).putLong(ELAPSED,0).putLong(START,0).apply();
        TimerWidget.refresh(c);
    }
    public static synchronized void beginCountdown(Context c,int minutes){
        cancelAlarm(c);
        long duration=Math.max(1,Math.min(240,minutes))*60_000L;
        p(c).edit().putString(TYPE,COUNTDOWN).putBoolean(RUN,true)
            .putLong(LEFT,duration).putLong(ELAPSED,0).putLong(START,now()).apply();
        schedule(c,duration);TimerWidget.refresh(c);
    }
    public static synchronized void beginStopwatch(Context c){
        cancelAlarm(c);
        p(c).edit().putString(TYPE,STOPWATCH).putBoolean(RUN,true)
            .putLong(LEFT,0).putLong(ELAPSED,0).putLong(START,now()).apply();
        TimerWidget.refresh(c);
    }
    public static synchronized void pause(Context c){
        if(!running(c))return;
        boolean count=COUNTDOWN.equals(type(c));
        long left=count?remaining(c):storedLeft(c),time=count?p(c).getLong(ELAPSED,0):elapsed(c);
        p(c).edit().putBoolean(RUN,false).putLong(LEFT,left)
            .putLong(ELAPSED,time).apply();
        cancelAlarm(c);TimerWidget.refresh(c);
    }
    public static synchronized void resume(Context c){
        if(running(c))return;
        if(COUNTDOWN.equals(type(c))&&storedLeft(c)==0)return;
        p(c).edit().putBoolean(RUN,true).putLong(START,now()).apply();
        if(COUNTDOWN.equals(type(c)))schedule(c,storedLeft(c));
        TimerWidget.refresh(c);
    }
    public static synchronized void reset(Context c){
        cancelAlarm(c);
        p(c).edit().putBoolean(RUN,false).putLong(START,0)
            .putLong(LEFT,25*60_000L).putLong(ELAPSED,0).apply();
        TimerWidget.refresh(c);
    }
    /** Idempotent completion; false for stale alarm broadcasts or paused timers. */
    public static synchronized boolean settle(Context c){
        if(!running(c)||!COUNTDOWN.equals(type(c))||remaining(c)>0)return false;
        p(c).edit().putBoolean(RUN,false).putLong(LEFT,0).apply();
        cancelAlarm(c);TimerWidget.refresh(c);return true;
    }
    public static synchronized void onBoot(Context c){
        // A monotonic elapsedRealtime timestamp cannot be trusted across a reboot.
        cancelAlarm(c);p(c).edit().putBoolean(RUN,false).putLong(START,0).apply();
        TimerWidget.refresh(c);
    }
    private static PendingIntent alarmIntent(Context c){
        Intent i=new Intent(c,TimerAlarmReceiver.class).setAction("com.anchor.focus.TIMER_COMPLETE");
        return PendingIntent.getBroadcast(c,792,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    private static void cancelAlarm(Context c){
        AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        if(am!=null)am.cancel(alarmIntent(c));
    }
    private static void schedule(Context c,long remaining){
        AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        if(am==null)return;
        long when=now()+Math.max(1000,remaining);
        try{
            if(Build.VERSION.SDK_INT<31 || am.canScheduleExactAlarms())
                am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,when,alarmIntent(c));
            else am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,when,alarmIntent(c));
        }catch(SecurityException ignored){
            // Permission can be revoked after scheduling. Request permission in UI; never crash.
            am.set(AlarmManager.ELAPSED_REALTIME_WAKEUP,when,alarmIntent(c));
        }
    }
}
