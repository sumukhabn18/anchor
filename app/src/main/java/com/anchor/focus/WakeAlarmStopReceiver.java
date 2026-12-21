package com.anchor.focus;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Explicit non-exported emergency stop receiver.
 * Can be triggered from an alarm notification even when its Activity is not visible.
 * Never creates a new foreground service just to stop the existing one.
 */
public final class WakeAlarmStopReceiver extends BroadcastReceiver {
    public static final String ACTION_STOP="com.anchor.focus.ACTION_STOP_RINGING";
    @Override public void onReceive(Context context,Intent intent){
        if(intent==null || !ACTION_STOP.equals(intent.getAction()))return;
        String id=intent.getStringExtra("alarm_id");
        WakeAlarmService.requestStop(context,id);
    }
}
