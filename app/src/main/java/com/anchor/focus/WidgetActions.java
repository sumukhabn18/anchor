package com.anchor.focus;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** User-triggered widget interactions; this receiver is not externally exported. */
public final class WidgetActions extends BroadcastReceiver {
    static final String ACTION_TASK_ROW = "com.anchor.focus.ACTION_TASK_ROW";
    static final String ACTION_TOGGLE = "com.anchor.focus.TOGGLE_TASK"; // backward compatibility
    static final String ACTION_FOCUS = "com.anchor.focus.FOCUS_CONTROL";
    static final String ACTION_FOCUS_START = "com.anchor.focus.FOCUS_START";
    static final String EXTRA_TASK_ID = "task_id";
    static final String ACTION_HABIT = "com.anchor.focus.ACTION_HABIT";
    static final String EXTRA_HABIT_ID = "habit_id";
    static final String EXTRA_ROW_OPERATION = "row_op";
    static final String EXTRA_MINUTES = "minutes";
    static final String ROW_TOGGLE = "toggle";
    static final String ROW_EDIT = "edit";
    static final String ROW_SUBTASK = "subtask";
    static final String EXTRA_SUBTASK_INDEX = "subtask_index";

    @Override public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        String action = intent.getAction();
        if (ACTION_TASK_ROW.equals(action) || ACTION_TOGGLE.equals(action)) {
            String taskId = intent.getStringExtra(EXTRA_TASK_ID);
            if (taskId == null || taskId.isEmpty()) return;
            if (ROW_EDIT.equals(intent.getStringExtra(EXTRA_ROW_OPERATION))) {
                Intent open = new Intent(context, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                                | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        .putExtra(MainActivity.EXTRA_EDIT_TASK_ID, taskId);
                context.startActivity(open);
            } else if (ROW_SUBTASK.equals(intent.getStringExtra(EXTRA_ROW_OPERATION))) {
                TaskStore.toggleSubtask(context, taskId, intent.getIntExtra(EXTRA_SUBTASK_INDEX, -1));
            } else {
                TaskStore.toggle(context, taskId);
            }
        } else if (ACTION_HABIT.equals(action)) {
            String habitId = intent.getStringExtra(EXTRA_HABIT_ID);
            if (habitId == null || habitId.isEmpty()) return;
            if (ROW_EDIT.equals(intent.getStringExtra(EXTRA_ROW_OPERATION)))
                context.startActivity(new Intent(context, HabitsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
            else HabitStore.tap(context, habitId); // saving refreshes the habit widgets
            return;
        } else if (ACTION_FOCUS_START.equals(action)) {
            int minutes = intent.getIntExtra(EXTRA_MINUTES, 25);
            if (minutes == 25 || minutes == 50 || minutes == 60) {
                if (!TaskStore.isFocusing(context)) TaskStore.startFocus(context, minutes);
                // A widget click is a direct user action. The guard must be started
                // here; MainActivity.onResume will NOT run for a home-screen widget.
                if (TaskStore.isBlocking(context)) FocusGuardService.start(context);
            }
        } else if (ACTION_FOCUS.equals(action)) {
            if (!TaskStore.isFocusing(context)) TaskStore.startFocus(context, 25);
            else if (TaskStore.isPaused(context)) TaskStore.resumeFocus(context);
            else TaskStore.pauseFocus(context);
            if (TaskStore.isBlocking(context)) FocusGuardService.start(context);
            else FocusGuardService.stop(context);
        }
        AnchorWidget.refresh(context);
    }
}
