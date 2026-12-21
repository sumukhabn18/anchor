package com.anchor.focus;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Inexact, permission-free refresh when a session should finish.
 * Android may delay delivery during Doze; TaskStore still settles a completed
 * session whenever the app or widgets next read its state.
 */
public final class FocusAlarmReceiver extends BroadcastReceiver {
    private static PendingIntent pending(Context context) {
        Intent intent = new Intent(context, FocusAlarmReceiver.class)
                .setAction("com.anchor.focus.FOCUS_COMPLETION_REFRESH");
        return PendingIntent.getBroadcast(context, 619, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void schedule(Context context) {
        if (!TaskStore.isFocusing(context) || TaskStore.isPaused(context)) return;
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager == null) return;
        long trigger = System.currentTimeMillis() + Math.max(1000, TaskStore.remainingMs(context));
        if (android.os.Build.VERSION.SDK_INT < 31 || manager.canScheduleExactAlarms()) {
            try {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending(context));
                return;
            } catch (SecurityException ignored) { /* Fall back to an inexact alarm. */ }
        }
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending(context));
    }

    static void cancel(Context context) {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager != null) manager.cancel(pending(context));
    }

    @Override public void onReceive(Context context, Intent intent) {
        TaskStore.settleFocus(context);
        AnchorWidget.refresh(context);
    }
}
