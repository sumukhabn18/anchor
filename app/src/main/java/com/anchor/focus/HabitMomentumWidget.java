package com.anchor.focus;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.os.Bundle;
import android.widget.RemoteViews;
import java.util.List;

/** MOMENTUM widget: the overall momentum line for the last 60 days, sized to the widget. */
public final class HabitMomentumWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { for (int id : ids) update(c, m, id); }
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { update(c, m, id); }
    static void refresh(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (int id : m.getAppWidgetIds(new ComponentName(c, HabitMomentumWidget.class))) update(c, m, id);
    }
    private static void update(Context c, AppWidgetManager m, int id) {
        Bundle o = m.getAppWidgetOptions(id); float density = c.getResources().getDisplayMetrics().density;
        int w = Math.max(150, o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)) - 28;
        int h = Math.max(70, o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 150) - 28 - 30 - 24); // padding, header, caption
        List<HabitStore.Habit> habits = HabitStore.all(c); int n = HabitStore.span(habits, 60);
        float[] series = HabitStore.overallSeries(habits, n); int now = HabitStore.overallMomentum(habits);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_habit_momentum);
        v.setImageViewBitmap(R.id.habit_momentum_image, HabitChartView.bitmap(HabitChartView.momentum(series), Math.round(w * density), Math.round(h * density), density));
        v.setTextViewText(R.id.habit_momentum_score, String.valueOf(now));
        String change = "";
        if (n > 7 && series[n - 8] >= 0) { int d = now - Math.round(series[n - 8]); change = "  ·  " + (d > 0 ? "up " + d : d < 0 ? "down " + -d : "steady") + " this week"; }
        v.setTextViewText(R.id.habit_momentum_caption, habits.isEmpty() ? "Add a habit to start your line" : HabitStore.doneToday(habits) + " / " + habits.size() + " today" + change);
        v.setContentDescription(R.id.habit_momentum_image, "Overall momentum " + now + change);
        v.setOnClickPendingIntent(R.id.habit_momentum_root, HabitWidget.open(c, id + 60000, false));
        m.updateAppWidget(id, v);
    }
}
