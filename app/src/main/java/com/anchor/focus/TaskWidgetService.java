package com.anchor.focus;

import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Streams the entire active task list into the scrollable home-screen ListView. */
public final class TaskWidgetService extends RemoteViewsService {
    @Override public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new TaskFactory(getApplicationContext());
    }

    private static final class TaskFactory implements RemoteViewsFactory {
        private final Context context;
        private List<TaskStore.Task> items = new ArrayList<>();

        TaskFactory(Context context) { this.context = context; }
        @Override public void onCreate() { onDataSetChanged(); }
        @Override public void onDataSetChanged() {
            List<TaskStore.Task> loaded = new ArrayList<>();
            for (TaskStore.Task task : TaskStore.ordered(context)) {
                if (!task.archived && !task.doneToday()) loaded.add(task); // completed rows leave the widget
            }
            synchronized (this) { items = loaded; }
        }
        @Override public void onDestroy() { synchronized (this) { items.clear(); } }
        @Override public synchronized int getCount() { return items.size(); }
        @Override public synchronized RemoteViews getViewAt(int position) {
            if (position < 0 || position >= items.size()) return null;
            TaskStore.Task task = items.get(position);
            boolean done = task.doneToday();
            RemoteViews row = new RemoteViews(context.getPackageName(), R.layout.widget_task_item);
            row.setTextViewText(R.id.widget_item_check, done ? "✓" : "○");
            row.setTextColor(R.id.widget_item_check, done ? 0xFF79DFA7 : 0xFFA6F2C5);
            row.setTextViewText(R.id.widget_item_title, task.title);
            row.setTextColor(R.id.widget_item_title, done ? 0xFF91A49E : 0xFFF3FAF6);
            row.setTextViewText(R.id.widget_item_meta, metadata(task));

            Intent toggle = new Intent()
                    .putExtra(WidgetActions.EXTRA_TASK_ID, task.id)
                    .putExtra(WidgetActions.EXTRA_ROW_OPERATION, WidgetActions.ROW_TOGGLE);
            Intent edit = new Intent()
                    .putExtra(WidgetActions.EXTRA_TASK_ID, task.id)
                    .putExtra(WidgetActions.EXTRA_ROW_OPERATION, WidgetActions.ROW_EDIT);
            row.setOnClickFillInIntent(R.id.widget_item_check, toggle);
            row.setOnClickFillInIntent(R.id.widget_item_body, edit);
            return row;
        }
        private static String metadata(TaskStore.Task task) {
            String status = task.doneToday() ? "COMPLETED" : task.overdue() ? "OVERDUE" :
                    task.recurring() ? "REPEATING" : task.dueDate.isEmpty() ? "NO DEADLINE" :
                    TaskStore.displayDate(task.dueDate).toUpperCase(Locale.US);
            if (!task.dueTime.isEmpty()) status += "  ·  " + task.dueTime;
            if (task.priority == 2) status += "  ·  HIGH";
            if (task.category != null && !task.category.trim().isEmpty()) status += "  ·  " + task.category;
            return status;
        }
        @Override public RemoteViews getLoadingView() { return null; }
        @Override public int getViewTypeCount() { return 1; }
        @Override public synchronized long getItemId(int position) {
            return position >= 0 && position < items.size() ? items.get(position).id.hashCode() : position;
        }
        @Override public boolean hasStableIds() { return true; } // ids are task-id hashes
    }
}
