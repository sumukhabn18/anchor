package com.anchor.focus;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.RemoteViews;
import java.util.List;

/** ANCHOR · HABITS widget: scrollable habits with one-tap check-in; also refreshes the Habit Map widget. */
public final class HabitWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { for (int id : ids) update(c, m, id); }
    @Override public void onReceive(Context c, Intent intent) {
        super.onReceive(c, intent);
        String a = intent == null ? null : intent.getAction();
        if (Intent.ACTION_DATE_CHANGED.equals(a) || Intent.ACTION_TIME_CHANGED.equals(a) || Intent.ACTION_TIMEZONE_CHANGED.equals(a)) refresh(c);
    }
    static void refresh(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, HabitWidget.class));
        for (int id : ids) update(c, m, id);
        if (ids.length > 0) m.notifyAppWidgetViewDataChanged(ids, R.id.habit_widget_list);
        HabitMapWidget.refresh(c);
        HabitMomentumWidget.refresh(c);
    }
    private static void update(Context c, AppWidgetManager m, int id) {
        List<HabitStore.Habit> habits = HabitStore.all(c);
        int done = HabitStore.doneToday(habits);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_habits);
        v.setTextViewText(R.id.habit_widget_count, done + " / " + habits.size() + " TODAY");
        v.setTextViewText(R.id.habit_widget_summary, "MOMENTUM " + HabitStore.overallMomentum(habits) + "  ·  TAP ○ TO CHECK IN");
        v.setProgressBar(R.id.habit_widget_progress, Math.max(1, habits.size()), done, false);
        Intent service = new Intent(c, HabitWidgetService.class).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            .setData(Uri.parse("anchor://habits/" + id));
        v.setRemoteAdapter(R.id.habit_widget_list, service);
        v.setEmptyView(R.id.habit_widget_list, R.id.habit_widget_empty);
        Intent template = new Intent(c, WidgetActions.class).setAction(WidgetActions.ACTION_HABIT).setData(Uri.parse("anchor://habit-row/" + id));
        v.setPendingIntentTemplate(R.id.habit_widget_list, PendingIntent.getBroadcast(c, 9000 + id, template,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE));
        v.setOnClickPendingIntent(R.id.habit_widget_title, open(c, id, false));
        v.setOnClickPendingIntent(R.id.habit_widget_add, open(c, id, true));
        v.setOnClickPendingIntent(R.id.habit_widget_empty, open(c, id, true));
        m.updateAppWidget(id, v);
    }
    static PendingIntent open(Context c, int id, boolean create) {
        Intent i = new Intent(c, HabitsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(HabitsActivity.EXTRA_NEW, create).setData(Uri.parse("anchor://habits/open/" + id + "/" + create));
        return PendingIntent.getActivity(c, id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
