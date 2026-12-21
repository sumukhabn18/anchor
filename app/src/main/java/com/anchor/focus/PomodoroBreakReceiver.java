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

/** Inexact reminder only; persistent break deadlines provide the source of truth. */
public final class PomodoroBreakReceiver extends BroadcastReceiver {
    private static PendingIntent alarm(Context c){
        return PendingIntent.getBroadcast(c,941,new Intent(c,PomodoroBreakReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    public static void schedule(Context c,long deadline){
        AlarmManager manager=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        if(manager==null)return;
        try{manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,deadline,alarm(c));}
        catch(SecurityException ignored){}
    }
    public static void cancel(Context c){
        AlarmManager manager=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        if(manager!=null)manager.cancel(alarm(c));
    }
    @Override public void onReceive(Context c,Intent intent){
        android.content.SharedPreferences p=c.getSharedPreferences("anchor_pomodoro_v32",Context.MODE_PRIVATE);
        if(p.getInt("stage",0)!=3 || System.currentTimeMillis()+2000<p.getLong("breakUntil",0))return;
        p.edit().putInt("stage",4).apply();
        if(!NotificationAccess.granted(c))return; // Posting without permission is silently dropped on Android 13+.
        try{
            NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
            if(nm==null)return;
            String channel="anchor_pomodoro_v32";
            nm.createNotificationChannel(new NotificationChannel(channel,"Anchor Pomodoro",NotificationManager.IMPORTANCE_DEFAULT));
            PendingIntent open=PendingIntent.getActivity(c,942,new Intent(c,PomodoroActivity.class),
                    PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
            Notification n=new Notification.Builder(c,channel).setSmallIcon(android.R.drawable.ic_popup_reminder)
                    .setContentTitle("Your Pomodoro break is complete")
                    .setContentText("Ready for your next focused round?")
                    .setAutoCancel(true).setContentIntent(open).build();
            nm.notify(942,n);
        }catch(RuntimeException ex){android.util.Log.i("AnchorPomodoro","Break reminder unavailable",ex);}
    }
}
