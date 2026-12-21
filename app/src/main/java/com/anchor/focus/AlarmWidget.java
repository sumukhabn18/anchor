package com.anchor.focus;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.SystemClock;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.RemoteViews;
import java.util.List;

/** Independent, scrollable alarm widget backed by v7's existing wake-alarm data. */
public final class AlarmWidget extends AppWidgetProvider {
    @Override public void onReceive(Context c, Intent intent){
        super.onReceive(c,intent);
        if(intent==null)return;
        String action=intent.getAction();
        if(Intent.ACTION_TIME_CHANGED.equals(action)||Intent.ACTION_TIMEZONE_CHANGED.equals(action)
            ||Intent.ACTION_DATE_CHANGED.equals(action))refresh(c);
    }
    @Override public void onUpdate(Context c, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) update(c, mgr, id);
    }

    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager mgr,
                                                      int id, Bundle options) {
        super.onAppWidgetOptionsChanged(c, mgr, id, options);
        update(c, mgr, id);
    }

    public static void refresh(Context c) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(c);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(c, AlarmWidget.class));
        for (int id : ids) update(c, mgr, id);
        if (ids.length > 0) mgr.notifyAppWidgetViewDataChanged(ids, R.id.alarm_widget_list);
    }

    private static void update(Context c, AppWidgetManager mgr, int id) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_alarms);
        List<WakeAlarmStore.Alarm> alarms = WakeAlarmStore.all(c);
        WakeAlarmStore.Alarm upcoming = null;
        long nextTime = Long.MAX_VALUE;
        int enabled = 0;
        for (WakeAlarmStore.Alarm a : alarms) {
            if (!a.enabled) continue;
            enabled++;
            long at = WakeAlarmScheduler.nextAt(a);
            if (at > 0 && at < nextTime) { upcoming = a; nextTime = at; }
        }
        final boolean permission = WakeAlarmScheduler.canSchedule(c);
        v.setViewVisibility(R.id.alarm_widget_countdown,View.GONE);
        v.setTextViewText(R.id.alarm_widget_count, enabled + " ACTIVE");
        v.setOnClickPendingIntent(R.id.alarm_widget_title, open(c, id, false));
        v.setOnClickPendingIntent(R.id.alarm_widget_manage, open(c, id, false));
        v.setOnClickPendingIntent(R.id.alarm_widget_add, open(c, id, true));

        if(WakeAlarmService.isRinging(c)){
            v.setTextViewText(R.id.alarm_widget_next_time,"ALARM RINGING");
            v.setTextViewText(R.id.alarm_widget_next_detail,"Open full-screen wake-up challenge");
            v.setTextViewText(R.id.alarm_widget_next_action,"SOLVE →");
            v.setOnClickPendingIntent(R.id.alarm_widget_next_action,ringing(c,id));
        } else if (!permission && enabled > 0) {
            v.setTextViewText(R.id.alarm_widget_next_time, "ACCESS NEEDED");
            v.setTextViewText(R.id.alarm_widget_next_detail, "Enable Alarms & reminders in Anchor");
            v.setTextViewText(R.id.alarm_widget_next_action, "SET UP");
            v.setOnClickPendingIntent(R.id.alarm_widget_next_action, open(c, id, false));
        } else if (upcoming == null) {
            v.setTextViewText(R.id.alarm_widget_next_time, "No active alarm");
            v.setTextViewText(R.id.alarm_widget_next_detail, "Set an alarm and solve 3 questions to dismiss");
            v.setTextViewText(R.id.alarm_widget_next_action, "+ ADD");
            v.setOnClickPendingIntent(R.id.alarm_widget_next_action, open(c, id, true));
        } else {
            String pattern = DateFormat.is24HourFormat(c) ? "HH:mm" : "h:mm a";
            v.setTextViewText(R.id.alarm_widget_next_time,
                    DateFormat.format(pattern, nextTime));
            v.setTextViewText(R.id.alarm_widget_next_detail,
                    DateFormat.format("EEE, d MMM", nextTime) + "  ·  " + upcoming.label);
            long remaining=Math.max(0,nextTime-System.currentTimeMillis());
            v.setChronometer(R.id.alarm_widget_countdown,SystemClock.elapsedRealtime()+remaining,null,true);
            v.setChronometerCountDown(R.id.alarm_widget_countdown,true);
            v.setViewVisibility(R.id.alarm_widget_countdown,View.VISIBLE);
            v.setTextViewText(R.id.alarm_widget_next_action, "TURN OFF");
            v.setOnClickPendingIntent(R.id.alarm_widget_next_action,
                    toggle(c, id, upcoming.id));
        }

        Intent adapter = new Intent(c, AlarmWidgetService.class)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .setData(Uri.parse("anchor://alarms/widget/" + id));
        v.setRemoteAdapter(R.id.alarm_widget_list, adapter);
        v.setEmptyView(R.id.alarm_widget_list, R.id.alarm_widget_empty);

        Intent template = new Intent(c, AlarmWidgetActions.class)
                .setAction(AlarmWidgetActions.ACTION_TOGGLE)
                .setData(Uri.parse("anchor://alarms/row/" + id));
        v.setPendingIntentTemplate(R.id.alarm_widget_list,
                PendingIntent.getBroadcast(c, id, template,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE));
        v.setTextViewText(R.id.alarm_widget_footer,
                WakeAlarmService.isRinging(c)?"TAP SOLVE TO OPEN YOUR CHALLENGE":
                permission ? "TAP A ROW TO SWITCH IT ON / OFF" : "ALARM ACCESS NEEDED · OPEN MANAGE");
        mgr.updateAppWidget(id, v);
    }

    private static PendingIntent ringing(Context c,int widgetId){
        Intent i=WakeAlarmService.challengeIntent(c);
        if(i==null)return open(c,widgetId,false);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        i.setData(Uri.parse("anchor://alarms/challenge/"+widgetId));
        return PendingIntent.getActivity(c,widgetId+50000,i,
            PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    private static PendingIntent open(Context c, int widgetId, boolean create) {
        Intent i = new Intent(c, WakeAlarmsActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .setData(Uri.parse("anchor://alarms/open/" + widgetId + "/" + (create ? "new" : "manage")));
        if (create) i.putExtra(WakeAlarmsActivity.EXTRA_CREATE_FROM_WIDGET, true);
        return PendingIntent.getActivity(c, widgetId * 2 + (create ? 1 : 0), i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent toggle(Context c, int widgetId, String alarmId) {
        Intent i = new Intent(c, AlarmWidgetActions.class)
                .setAction(AlarmWidgetActions.ACTION_TOGGLE)
                .putExtra(AlarmWidgetActions.EXTRA_ALARM_ID, alarmId)
                .setData(Uri.parse("anchor://alarms/next/" + widgetId + "/" + Uri.encode(alarmId)));
        return PendingIntent.getBroadcast(c, widgetId, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
