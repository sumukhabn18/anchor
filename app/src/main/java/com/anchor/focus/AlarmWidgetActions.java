package com.anchor.focus;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.widget.Toast;

/** Non-exported receiver: an actual user tap toggles the existing saved alarm. */
public final class AlarmWidgetActions extends BroadcastReceiver {
    public static final String ACTION_TOGGLE = "com.anchor.focus.ALARM_WIDGET_TOGGLE";
    public static final String EXTRA_ALARM_ID = "alarm_id";
    @Override public void onReceive(Context c, Intent i) {
        if (i == null || !ACTION_TOGGLE.equals(i.getAction())) return;
        String id = i.getStringExtra(EXTRA_ALARM_ID);
        if (id == null || id.isEmpty()) return;
        WakeAlarmStore.Alarm alarm = WakeAlarmStore.get(c, id);
        if (alarm == null) { AlarmWidget.refresh(c); return; }
        if (!alarm.enabled && !WakeAlarmScheduler.canSchedule(c)) {
            Toast.makeText(c, "Enable Alarms & reminders in Anchor first", Toast.LENGTH_LONG).show();
            AlarmWidget.refresh(c);
            return;
        }
        alarm.enabled = !alarm.enabled;
        WakeAlarmStore.put(c, alarm); // Persists AND uses the original alarm scheduler.
    }
}
