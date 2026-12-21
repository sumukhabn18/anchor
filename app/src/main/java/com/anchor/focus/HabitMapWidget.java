package com.anchor.focus;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.os.Bundle;
import android.widget.RemoteViews;
import java.util.List;

/** HABIT MAP widget: a consistency heatmap of every habit, sized to the widget. */
public final class HabitMapWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { for (int id : ids) update(c, m, id); }
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { update(c, m, id); }
    static void refresh(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (int id : m.getAppWidgetIds(new ComponentName(c, HabitMapWidget.class))) update(c, m, id);
    }
    private static void update(Context c, AppWidgetManager m, int id) {
        Bundle o = m.getAppWidgetOptions(id);
        float density = c.getResources().getDisplayMetrics().density;
        int wDp = Math.max(150, o == null ? 250 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250));
        int hDp = Math.max(100, o == null ? 110 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 110));
        int imgW = wDp - 28, imgH = Math.max(50, hDp - 28 - 30 - 24); // padding, header, caption
        int weeks = Math.max(8, Math.min(26, imgW / Math.max(14, imgH / 7 + 3)));
        List<HabitStore.Habit> habits = HabitStore.all(c);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_habit_map);
        v.setImageViewBitmap(R.id.habit_map_image, HabitMapView.bitmap(HabitStore.map(habits, null, weeks), weeks,
            Math.round(imgW * density), Math.round(imgH * density), density));
        v.setTextViewText(R.id.habit_map_score, "MOMENTUM " + HabitStore.overallMomentum(habits));
        int best = 0; for (HabitStore.Habit h : habits) best = Math.max(best, h.chain()[0]);
        v.setTextViewText(R.id.habit_map_caption, habits.isEmpty() ? "Add a habit to start your map"
            : HabitStore.doneToday(habits) + " / " + habits.size() + " today  ·  longest chain " + best + " days  ·  " + weeks + " weeks");
        v.setOnClickPendingIntent(R.id.habit_map_root, HabitWidget.open(c, id + 50000, false));
        m.updateAppWidget(id, v);
    }
}
