package com.anchor.focus;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** User-opted-in check after an alarm was successfully dismissed. */
public final class WakeCheckReceiver extends BroadcastReceiver {
    private static final String CHANNEL="anchor_wake_check_v1";
    static void schedule(Context c,String alarmId,int minutes) {
        if(minutes<=0||alarmId==null)return;
        AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        if(am==null)return;
        Intent i=new Intent(c,WakeCheckReceiver.class).putExtra("id",alarmId);
        PendingIntent pi=PendingIntent.getBroadcast(c,alarmId.hashCode(),i,
            PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        long when=System.currentTimeMillis()+minutes*60_000L;
        try {if(Build.VERSION.SDK_INT>=31&&!am.canScheduleExactAlarms())am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,pi);
            else am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,pi);}
        catch(SecurityException ex){am.set(AlarmManager.RTC_WAKEUP,when,pi);}
    }
    @Override public void onReceive(Context c,Intent i) {
        NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
        if(nm==null)return;
        if(Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Wake-up follow-up",NotificationManager.IMPORTANCE_HIGH));
        Intent target=new Intent(c,WakeAlarmsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent go=PendingIntent.getActivity(c,411,target,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(c,CHANNEL):new Notification.Builder(c);
        b.setSmallIcon(R.drawable.ic_anchor).setContentTitle("Still awake?")
            .setContentText("You dismissed your alarm. Check in with your morning plan.")
            .setCategory(Notification.CATEGORY_REMINDER).setContentIntent(go).setAutoCancel(true);
        try{nm.notify(5041,b.build());}catch(SecurityException ignored){}
    }
}
