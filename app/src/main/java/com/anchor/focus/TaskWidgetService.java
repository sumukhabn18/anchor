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
        /** One list row: a task (sub == -1) or one of its subtasks, shown as a checkbox under it. */
        private static final class Row { final TaskStore.Task task; final int sub; Row(TaskStore.Task t, int s) { task = t; sub = s; } }
        private List<Row> items = new ArrayList<>();

        TaskFactory(Context context) { this.context = context; }
        @Override public void onCreate() { onDataSetChanged(); }
        @Override public void onDataSetChanged() {
            List<Row> loaded = new ArrayList<>();
            for (TaskStore.Task task : TaskStore.ordered(context)) {
                if (task.archived || task.doneToday()) continue; // completed rows leave the widget
                loaded.add(new Row(task, -1));
                for (int i = 0; i < task.subtasks.size(); i++) loaded.add(new Row(task, i));
            }
            synchronized (this) { items = loaded; }
        }
        @Override public void onDestroy() { synchronized (this) { items.clear(); } }
        @Override public synchronized int getCount() { return items.size(); }
        @Override public synchronized RemoteViews getViewAt(int position) {
            if (position < 0 || position >= items.size()) return null;
            Row r = items.get(position);
            TaskStore.Task task = r.task;
            if (r.sub >= 0) return subtaskRow(task, r.sub);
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
        private RemoteViews subtaskRow(TaskStore.Task task, int index) {
            TaskStore.Subtask s = task.subtasks.get(index);
            RemoteViews row = new RemoteViews(context.getPackageName(), R.layout.widget_subtask_item);
            row.setTextViewText(R.id.widget_sub_check, s.done ? "☑" : "☐");
            row.setTextViewText(R.id.widget_sub_name, s.name);
            row.setTextColor(R.id.widget_sub_name, s.done ? 0xFF7F938C : 0xFFDCEBE4);
            row.setContentDescription(R.id.widget_sub_row, (s.done ? "Untick step: " : "Tick step: ") + s.name);
            row.setOnClickFillInIntent(R.id.widget_sub_row, new Intent()
                    .putExtra(WidgetActions.EXTRA_TASK_ID, task.id)
                    .putExtra(WidgetActions.EXTRA_ROW_OPERATION, WidgetActions.ROW_SUBTASK)
                    .putExtra(WidgetActions.EXTRA_SUBTASK_INDEX, index));
            return row;
        }
        private static String metadata(TaskStore.Task task) {
            String status = task.doneToday() ? "COMPLETED" : task.overdue() ? "OVERDUE" :
                    task.recurring() ? "REPEATING" : task.dueDate.isEmpty() ? "NO DEADLINE" :
                    TaskStore.displayDate(task.dueDate).toUpperCase(Locale.US);
            if (!task.dueTime.isEmpty()) status += "  ·  " + task.dueTime;
            if (!task.subtasks.isEmpty()) status += "  ·  " + task.subtaskDone() + "/" + task.subtasks.size() + " STEPS";
            if (task.priority == 2) status += "  ·  HIGH";
            if (task.category != null && !task.category.trim().isEmpty()) status += "  ·  " + task.category;
            return status;
        }
        @Override public RemoteViews getLoadingView() { return null; }
        @Override public int getViewTypeCount() { return 2; }
        @Override public synchronized long getItemId(int position) {
            if (position < 0 || position >= items.size()) return position;
            Row r = items.get(position);
            return (r.task.id + "#" + r.sub).hashCode();
        }
        @Override public boolean hasStableIds() { return true; } // ids are task-id hashes
    }
}
