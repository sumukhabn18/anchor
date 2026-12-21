package com.anchor.focus;

import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import java.util.ArrayList;
import java.util.List;

/** Rows for the habits widget: tap ○ to check in (quit habits open the app instead, so a slip is never logged by accident). */
public final class HabitWidgetService extends RemoteViewsService {
    @Override public RemoteViewsFactory onGetViewFactory(Intent intent) { return new Factory(getApplicationContext()); }

    private static final class Factory implements RemoteViewsFactory {
        private final Context c; private List<HabitStore.Habit> items = new ArrayList<>();
        Factory(Context c) { this.c = c; }
        @Override public void onCreate() { onDataSetChanged(); }
        @Override public void onDataSetChanged() { List<HabitStore.Habit> l = HabitStore.all(c); synchronized (this) { items = l; } }
        @Override public void onDestroy() {}
        @Override public synchronized int getCount() { return items.size(); }
        @Override public synchronized RemoteViews getViewAt(int position) {
            if (position < 0 || position >= items.size()) return null;
            HabitStore.Habit h = items.get(position);
            int n = h.today(); int[] chain = h.chain();
            boolean done = h.doneToday();
            RemoteViews row = new RemoteViews(c.getPackageName(), R.layout.widget_habit_item);
            String mark = h.quit ? (n == 0 ? "✓" : "!") : done ? "✓" : n > 0 ? n + "/" + h.target : "○";
            row.setTextViewText(R.id.habit_item_check, mark);
            row.setTextViewTextSize(R.id.habit_item_check, android.util.TypedValue.COMPLEX_UNIT_SP, mark.length() > 1 ? 14 : 24);
            row.setTextColor(R.id.habit_item_check, done ? 0xFF79DFA7 : h.quit ? 0xFFF2C46D : 0xFFA6F2C5);
            row.setTextViewText(R.id.habit_item_name, h.icon + "  " + h.name);
            row.setTextColor(R.id.habit_item_name, done && !h.quit ? 0xFF91A49E : 0xFFF3FAF6);
            String meta = "🔥 " + chain[0] + (h.quit ? " CLEAN" : " CHAIN");
            if (chain[2] == 1 && !h.coveredToday()) meta += "  ·  DON'T MISS TWICE";
            else if (!h.cue.isEmpty()) meta += "  ·  AFTER " + h.cue.toUpperCase(java.util.Locale.getDefault());
            row.setTextViewText(R.id.habit_item_meta, meta);
            row.setTextViewText(R.id.habit_item_score, String.valueOf(h.momentum()));
            row.setContentDescription(R.id.habit_item_check, h.quit ? "Open " + h.name : done ? "Clear today for " + h.name : "Check in " + h.name);
            Intent fill = new Intent().putExtra(WidgetActions.EXTRA_HABIT_ID, h.id);
            row.setOnClickFillInIntent(R.id.habit_item_check, h.quit ? new Intent(fill).putExtra(WidgetActions.EXTRA_ROW_OPERATION, WidgetActions.ROW_EDIT) : fill);
            row.setOnClickFillInIntent(R.id.habit_item_body, new Intent(fill).putExtra(WidgetActions.EXTRA_ROW_OPERATION, WidgetActions.ROW_EDIT));
            return row;
        }
        @Override public RemoteViews getLoadingView() { return null; }
        @Override public int getViewTypeCount() { return 1; }
        @Override public synchronized long getItemId(int position) { return position < items.size() ? items.get(position).id.hashCode() : position; }
        @Override public boolean hasStableIds() { return true; }
    }
}
