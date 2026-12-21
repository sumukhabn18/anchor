package com.anchor.focus;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.RemoteViews;
import java.util.ArrayList;
import java.util.List;

/**
 * Anchor's ALL TASKS home-screen widget.
 *
 * A native ListView is backed by TaskWidgetService, so its rows scroll on the
 * home screen without an artificial four-task limit. Completion is handled by
 * WidgetActions; tapping a title opens the task editor.
 */
public final class AnchorWidget extends AppWidgetProvider {

    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) update(context, manager, id);
    }

    @Override public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager,
                                                      int id, Bundle options) {
        super.onAppWidgetOptionsChanged(context, manager, id, options);
        update(context, manager, id);
    }

    @Override public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (intent == null) return;
        String action = intent.getAction();
        if (Intent.ACTION_DATE_CHANGED.equals(action) || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) refresh(context);
    }

    public static void refresh(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, AnchorWidget.class));
        for (int id : ids) update(context, manager, id);
        java.util.ArrayList<Integer> full=new java.util.ArrayList<>();
        for(int id:ids)if(!compact(manager,id))full.add(id);
        if(!full.isEmpty()){
            int[] expanded=new int[full.size()];
            for(int i=0;i<full.size();i++)expanded[i]=full.get(i);
            manager.notifyAppWidgetViewDataChanged(expanded,R.id.task_widget_list);
        }
        FocusWidget.refresh(context);
    }

    private static boolean compact(AppWidgetManager mgr,int id){
        Bundle options=mgr.getAppWidgetOptions(id);
        return options!=null && (options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,220)<180
            || options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,245)<200);
    }
    private static void update(Context context, AppWidgetManager manager, int id) {
        if(compact(manager,id)){
            RemoteViews view=new RemoteViews(context.getPackageName(),R.layout.widget_tasks_compact);
            int remaining=0;String next="All done for today";
            for(TaskStore.Task task:TaskStore.todayTasks(context))if(!task.doneToday()){
                remaining++;if(remaining==1)next=task.title;
            }
            int totalToday=TaskStore.todayTasks(context).size();
            view.setProgressBar(R.id.task_compact_progress,Math.max(1,totalToday),totalToday-remaining,false);
            view.setTextViewText(R.id.task_compact_count,remaining+" to do");
            view.setTextViewText(R.id.task_compact_next,remaining==0?next:"Next: "+next);
            view.setOnClickPendingIntent(R.id.task_compact_open,open(context,MainActivity.EXTRA_OPEN_TASKS,id));
            view.setOnClickPendingIntent(R.id.task_compact_title,open(context,MainActivity.EXTRA_OPEN_TASKS,id));
            view.setOnClickPendingIntent(R.id.task_compact_add,open(context,MainActivity.EXTRA_ADD_TASK,id));
            manager.updateAppWidget(id,view);return;
        }
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_all_tasks);
        List<TaskStore.Task> active = new ArrayList<>();
        int done = 0;
        for (TaskStore.Task t : TaskStore.ordered(context)) {
            if (t.archived) continue;
            active.add(t);
            if (t.doneToday()) done++;
        }
        int pending = active.size() - done;
        views.setTextViewText(R.id.task_widget_count, pending + " TO DO");
        views.setTextViewText(R.id.task_widget_summary, done + " done  /  " + active.size() + " total");
        views.setProgressBar(R.id.task_widget_progress, Math.max(1, active.size()), done, false);

        Intent service = new Intent(context, TaskWidgetService.class);
        service.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        service.setData(Uri.parse("anchor://all-tasks/" + id));
        views.setRemoteAdapter(R.id.task_widget_list, service);
        views.setEmptyView(R.id.task_widget_list, R.id.task_widget_empty);

        // Collection row buttons are backed by a mutable PendingIntent template;
        // child views supply only the task ID and requested operation.
        Intent template = new Intent(context, WidgetActions.class)
                .setAction(WidgetActions.ACTION_TASK_ROW)
                .setData(Uri.parse("anchor://task-row/" + id));
        PendingIntent rowAction = PendingIntent.getBroadcast(context, id, template,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
        views.setPendingIntentTemplate(R.id.task_widget_list, rowAction);

        views.setOnClickPendingIntent(R.id.task_widget_add,
                open(context, MainActivity.EXTRA_ADD_TASK, id));
        views.setOnClickPendingIntent(R.id.task_widget_open,
                open(context, MainActivity.EXTRA_OPEN_TASKS, id));
        views.setOnClickPendingIntent(R.id.task_widget_title,
                open(context, MainActivity.EXTRA_OPEN_TASKS, id));
        manager.updateAppWidget(id, views);
    }

    private static PendingIntent open(Context context, String route, int id) {
        Intent intent = new Intent(context, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(route, true)
                .setData(Uri.parse("anchor://task-widget/open/" + id + "/" + Uri.encode(route)));
        return PendingIntent.getActivity(context, id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
