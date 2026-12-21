# Android Gradle Plugin automatically retains manifest-declared Android components.
# These explicit keep rules add extra protection for the widget/receiver entry points.
-keep class com.anchor.focus.AnchorWidget { *; }
-keep class com.anchor.focus.TaskWidgetService { *; }
-keep class com.anchor.focus.FocusWidget { *; }
-keep class com.anchor.focus.AlarmWidget { *; }
-keep class com.anchor.focus.AlarmWidgetService { *; }
-keep class com.anchor.focus.WidgetActions { *; }
-keep class com.anchor.focus.AlarmWidgetActions { *; }
-keep class com.anchor.focus.WakeAlarmService { *; }
-keep class com.anchor.focus.WakeAlarmReceiver { *; }
-keep class com.anchor.focus.WakeAlarmSystemReceiver { *; }
-keep class com.anchor.focus.FocusAlarmReceiver { *; }
-keep class com.anchor.focus.FocusAccessibilityService { *; }
-keep class com.anchor.focus.ReminderScheduler { *; }

# Timer widget/receiver and independent timer entry point.
-keep class com.anchor.focus.TimerWidget { *; }
-keep class com.anchor.focus.TimerAlarmReceiver { *; }
-keep class com.anchor.focus.TimerActivity { *; }

# New receiver is triggered by AlarmManager after dismiss; keep its entry point.
-keep class com.anchor.focus.WakeCheckReceiver { *; }
