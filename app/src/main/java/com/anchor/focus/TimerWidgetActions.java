package com.anchor.focus;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Timer widget buttons. Not exported, so only Anchor's own widget PendingIntents can start or pause
 * the timer. The widget provider itself must stay exported for the launcher's APPWIDGET_UPDATE.
 */
public final class TimerWidgetActions extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent intent) {
        if (intent == null) return;
        if (TimerWidget.ACTION_START.equals(intent.getAction())) TimerStore.beginCountdown(c, 25);
        if (TimerWidget.ACTION_TOGGLE.equals(intent.getAction())) {
            if (TimerStore.running(c)) TimerStore.pause(c);
            else if (TimerStore.COUNTDOWN.equals(TimerStore.type(c)) && TimerStore.remaining(c) == 0) TimerStore.beginCountdown(c, 25);
            else TimerStore.resume(c);
        }
    }
}
