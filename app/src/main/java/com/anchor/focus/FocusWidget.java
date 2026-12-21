package com.anchor.focus;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.SystemClock;
import android.view.View;
import android.widget.RemoteViews;
import java.util.Locale;

/** An independent focus widget with timer, quick starts and pause/resume. */
public final class FocusWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) update(context, manager, id);
    }

    public static void refresh(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, FocusWidget.class));
        for (int id : ids) update(context, manager, id);
    }

    private static void update(Context context, AppWidgetManager manager, int id) {
        RemoteViews v = new RemoteViews(context.getPackageName(), R.layout.widget_focus_timer);
        boolean active = TaskStore.isFocusing(context);
        boolean paused = active && TaskStore.isPaused(context);
        int seeds = TaskStore.seeds(context);
        v.setTextViewText(R.id.focus_widget_seed_count, seeds + " SEEDS");
        v.setOnClickPendingIntent(R.id.focus_widget_open, open(context, id));
        v.setOnClickPendingIntent(R.id.focus_widget_title, open(context, id));
        v.setOnClickPendingIntent(R.id.focus_widget_button25, start(context, id, 25));
        v.setOnClickPendingIntent(R.id.focus_widget_button50, start(context, id, 50));
        v.setOnClickPendingIntent(R.id.focus_widget_button60, start(context, id, 60));
        v.setOnClickPendingIntent(R.id.focus_widget_toggle, toggle(context, id));

        v.setViewVisibility(R.id.focus_widget_presets, active ? View.GONE : View.VISIBLE);
        v.setViewVisibility(R.id.focus_widget_running_controls, active ? View.VISIBLE : View.GONE);
        v.setViewVisibility(R.id.focus_widget_chronometer,
                active && !paused ? View.VISIBLE : View.GONE);
        v.setViewVisibility(R.id.focus_widget_time,
                active && !paused ? View.GONE : View.VISIBLE);

        if (active) {
            long remaining = TaskStore.remainingMs(context);
            int totalSec=Math.max(60,TaskStore.focusDuration(context)*60);
            int doneSec=(int)Math.max(0,Math.min(totalSec,totalSec-(remaining+999L)/1000L));
            // Android launcher-hosted motion: animate the running progress bar without
            // sending hundreds of background widget updates. A paused session keeps
            // an accurate determinate value. Exact appearance varies by launcher.
            v.setProgressBar(R.id.focus_widget_progress,totalSec,doneSec,!paused);
            long seconds = (remaining + 999L) / 1000L;
            String text = String.format(Locale.US, "%02d:%02d",
                    seconds / 60L, seconds % 60L);
            v.setTextViewText(R.id.focus_widget_time, text);
            if (!paused) {
                v.setChronometer(R.id.focus_widget_chronometer,
                        SystemClock.elapsedRealtime() + remaining, null, true);
                v.setChronometerCountDown(R.id.focus_widget_chronometer, true);
            }
            v.setTextViewText(R.id.focus_widget_status, paused ? "PAUSED" :
                (FocusGuardService.guardHealthy(context) ? "FOCUS · BLOCKER ACTIVE" :
                FocusGuardService.ready(context) ? "FOCUS · CHECK BLOCKER" :
                "FOCUS TIMER · BLOCKER OFF"));
            v.setTextViewText(R.id.focus_widget_toggle, paused ? "▶  RESUME" : "Ⅱ  PAUSE");
            String taskName = "Stay focused. Grow your forest.";
            String taskId = TaskStore.focusedTask(context);
            if (!taskId.isEmpty()) {
                for (TaskStore.Task task : TaskStore.all(context)) {
                    if (taskId.equals(task.id)) { taskName = task.title; break; }
                }
            }
            v.setTextViewText(R.id.focus_widget_hint, taskName);
        } else {
            v.setProgressBar(R.id.focus_widget_progress,100,0,false);
            v.setTextViewText(R.id.focus_widget_status, "READY TO FOCUS");
            v.setTextViewText(R.id.focus_widget_time, "25:00");
            v.setTextViewText(R.id.focus_widget_hint, "Choose a session. Earn a seed every 60 completed minutes.");
        }
        manager.updateAppWidget(id, v);
    }

    private static PendingIntent start(Context context, int id, int minutes) {
        Intent intent = new Intent(context, WidgetActions.class)
                .setAction(WidgetActions.ACTION_FOCUS_START)
                .putExtra(WidgetActions.EXTRA_MINUTES, minutes)
                .setData(Uri.parse("anchor://focus/start/" + id + "/" + minutes));
        return PendingIntent.getBroadcast(context, id * 10 + minutes, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
    private static PendingIntent toggle(Context context, int id) {
        Intent intent = new Intent(context, WidgetActions.class)
                .setAction(WidgetActions.ACTION_FOCUS)
                .setData(Uri.parse("anchor://focus/pause/" + id));
        return PendingIntent.getBroadcast(context, id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
    private static PendingIntent open(Context context, int id) {
        Intent intent = new Intent(context, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(MainActivity.EXTRA_OPEN_FOCUS, true)
                .setData(Uri.parse("anchor://focus/open/" + id));
        return PendingIntent.getActivity(context, id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
