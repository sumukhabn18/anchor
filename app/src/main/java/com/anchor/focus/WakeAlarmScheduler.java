package com.anchor.focus;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import java.util.Calendar;

/** True clock alarms, not delayed jobs or a timer that only runs in the app. */
public final class WakeAlarmScheduler {
    private static final String FIRE = "com.anchor.focus.WAKE_FIRE";
    private WakeAlarmScheduler() {}

    static boolean canSchedule(Context c) {
        AlarmManager m = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        return m != null && (Build.VERSION.SDK_INT < 31 || m.canScheduleExactAlarms());
    }
    private static PendingIntent pending(Context c, String id, boolean snooze) {
        Intent i = new Intent(c, WakeAlarmReceiver.class).setAction(FIRE)
            .setData(Uri.parse("anchor://wake/" + id + (snooze ? "/snooze" : "/regular")))
            .putExtra("alarm_id", id).putExtra("snooze", snooze);
        return PendingIntent.getBroadcast(c, 0, i,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
    private static PendingIntent showIntent(Context c, String id) {
        Intent i = new Intent(c, WakeAlarmsActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(c, 711, i,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
    public static long nextAt(WakeAlarmStore.Alarm a) {
        return AlarmTimeMath.nextAt(a.hour,a.minute,a.days,System.currentTimeMillis(),
            java.util.TimeZone.getDefault());
    }
    static boolean schedule(Context c, WakeAlarmStore.Alarm a) {
        cancel(c, a.id);
        if (!a.enabled) return true;
        if (!canSchedule(c)) {
            // Without exact-alarm access, never leave an alarm unscheduled. Android may deliver an inexact
            // alarm up to about ten minutes late, so the Alarms screen keeps asking for exact access.
            AlarmEvents.add(c,"EXACT ALARM PERMISSION MISSING - APPROXIMATE FALLBACK");
            try {
                long time = nextAt(a);
                AlarmManager m = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
                if (time > 0 && m != null) m.setWindow(AlarmManager.RTC_WAKEUP, time, 10 * 60 * 1000L, pending(c, a.id, false));
            } catch (RuntimeException e) { AlarmEvents.add(c,"APPROXIMATE FALLBACK REJECTED"); }
            return false;
        }
        try {
            long time = nextAt(a);
            if (time <= 0) return false;
            AlarmManager m = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            m.setAlarmClock(new AlarmManager.AlarmClockInfo(time, showIntent(c, a.id)), pending(c, a.id, false));
            AlarmEvents.add(c,"SCHEDULED EXACT ALARM");return true;
        } catch (SecurityException e) {AlarmEvents.add(c,"SCHEDULING REJECTED BY ANDROID");return false; }
    }
    static void cancel(Context c, String id) {
        AlarmManager m = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (m == null) return;
        m.cancel(pending(c, id, false));
        m.cancel(pending(c, id, true));
    }
    static void cancelSnooze(Context c, String id) {
        AlarmManager m = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (m != null) m.cancel(pending(c, id, true));
    }
    static boolean snooze(Context c, String id, int minutes) {
        if (!canSchedule(c)) return false;
        try {
            AlarmManager m = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            m.setAlarmClock(new AlarmManager.AlarmClockInfo(System.currentTimeMillis() + minutes * 60000L,
                showIntent(c, id)), pending(c, id, true));
            return true;
        } catch (SecurityException e) { return false; }
    }
    static void rescheduleAll(Context c) {
        for (WakeAlarmStore.Alarm a : WakeAlarmStore.all(c)) schedule(c, a);
    }
    /** Called at ring-time; schedules the next repeat while keeping a one-off disabled. */
    static void afterFire(Context c, String id) {
        WakeAlarmStore.Alarm a = WakeAlarmStore.get(c, id);
        if (a == null) return;
        if (a.days == 0) { a.enabled = false; WakeAlarmStore.put(c, a); }
        else schedule(c, a);
        AlarmWidget.refresh(c);
    }
}
