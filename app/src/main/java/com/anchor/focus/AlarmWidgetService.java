package com.anchor.focus;

import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.text.format.DateFormat;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Widget's scrollable collection of saved alarms (no artificial row limit). */
public final class AlarmWidgetService extends RemoteViewsService {
    @Override public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new Factory(getApplicationContext());
    }
    private static final class Factory implements RemoteViewsFactory {
        private final Context context;
        private List<WakeAlarmStore.Alarm> alarms = new ArrayList<>();
        Factory(Context c) { context = c; }
        @Override public void onCreate() { onDataSetChanged(); }
        @Override public void onDataSetChanged() {
            alarms = new ArrayList<>(WakeAlarmStore.all(context));
            Collections.sort(alarms, new Comparator<WakeAlarmStore.Alarm>() {
                @Override public int compare(WakeAlarmStore.Alarm a, WakeAlarmStore.Alarm b) {
                    if (a.enabled != b.enabled) return a.enabled ? -1 : 1;
                    if (a.enabled) return Long.compare(WakeAlarmScheduler.nextAt(a),
                            WakeAlarmScheduler.nextAt(b));
                    return Integer.compare(a.hour * 60 + a.minute, b.hour * 60 + b.minute);
                }
            });
        }
        @Override public void onDestroy() { alarms.clear(); }
        @Override public int getCount() { return alarms.size(); }
        @Override public RemoteViews getViewAt(int position) {
            if (position < 0 || position >= alarms.size()) return null;
            WakeAlarmStore.Alarm a = alarms.get(position);
            RemoteViews row = new RemoteViews(context.getPackageName(), R.layout.widget_alarm_item);
            boolean h24 = DateFormat.is24HourFormat(context);
            java.util.Calendar cal = java.util.Calendar.getInstance();
            cal.set(java.util.Calendar.HOUR_OF_DAY, a.hour);
            cal.set(java.util.Calendar.MINUTE, a.minute);
            row.setTextViewText(R.id.alarm_item_time,
                    DateFormat.format(h24 ? "HH:mm" : "h:mm a", cal));
            row.setTextViewText(R.id.alarm_item_name, a.label + "  ·  " + repeat(a.days));
            row.setTextViewText(R.id.alarm_item_toggle, a.enabled ? "ON" : "OFF");
            row.setTextColor(R.id.alarm_item_time, a.enabled ? 0xFFF0FFF6 : 0xFF82938B);
            row.setTextColor(R.id.alarm_item_toggle, a.enabled ? 0xFFB3F2CC : 0xFFA3AFA9);
            Intent click = new Intent().putExtra(AlarmWidgetActions.EXTRA_ALARM_ID, a.id);
            row.setOnClickFillInIntent(R.id.alarm_item_root, click);
            row.setOnClickFillInIntent(R.id.alarm_item_toggle, click);
            return row;
        }
        private String repeat(int days) {
            if (days == 0) return "Once";
            if (days == 127) return "Every day";
            if (days == 62) return "Weekdays";
            String[] dayNames = {"Su", "Mo", "Tu", "We", "Th", "Fr", "Sa"};
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < 7; i++) if ((days & (1 << i)) != 0) {
                if (s.length() > 0) s.append(" ");
                s.append(dayNames[i]);
            }
            return s.toString();
        }
        @Override public RemoteViews getLoadingView() { return null; }
        @Override public int getViewTypeCount() { return 1; }
        @Override public long getItemId(int position) {
            return position < 0 || position >= alarms.size() ? position : alarms.get(position).id.hashCode();
        }
        @Override public boolean hasStableIds() { return true; }
    }
}
