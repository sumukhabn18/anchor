package com.anchor.focus;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public final class WakeAlarmReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent intent) {
        if (intent == null) return;
        String id = intent.getStringExtra("alarm_id");
        if (id == null || id.isEmpty()) return;
        WakeAlarmStore.Alarm alarm = WakeAlarmStore.get(c, id);
        if (alarm == null) return;
        if(!alarm.enabled && !intent.getBooleanExtra("snooze",false))return;
        AlarmEvents.add(c,intent.getBooleanExtra("snooze",false)?"SNOOZE FIRED":"ALARM FIRED");
        if (!intent.getBooleanExtra("snooze", false)) WakeAlarmScheduler.afterFire(c, id);
        Intent play = new Intent(c, WakeAlarmService.class)
            .setAction(WakeAlarmService.ACTION_RING).putExtra("alarm_id", id)
            .putExtra("label", alarm.label).putExtra("gentle", alarm.gentle);
        try {
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(play);
            else c.startService(play);
        } catch (Exception e) {
            // Android/OEM may deny foreground-service starts; retain a notification fallback.
            AlarmEvents.add(c,"FOREGROUND SERVICE START BLOCKED");
            WakeAlarmService.fallbackNotification(c, id, alarm.label);
        }
    }
}
