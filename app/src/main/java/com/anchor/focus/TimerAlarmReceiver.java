package com.anchor.focus;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.os.Build;

/** Plays an independent completion alert. Notification channel may be silenced by user. */
public final class TimerAlarmReceiver extends BroadcastReceiver {
    public static final String CHANNEL="anchor_timer_completed_v1";
    @Override public void onReceive(Context c,Intent intent){
        if(intent!=null&&Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())){
            TimerStore.onBoot(c);return;
        }
        if(!TimerStore.settle(c))return;
        postCompletion(c);
    }
    public static void postCompletion(Context c){
        NotificationManager manager=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
        if(manager==null)return;
        NotificationChannel channel=new NotificationChannel(CHANNEL,"Timer completed",NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription("Alerts when a separate countdown timer finishes");
        channel.enableVibration(true);
        channel.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
            new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT).build());
        manager.createNotificationChannel(channel);
        if(Build.VERSION.SDK_INT>=33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return;
        Intent open=new Intent(c,TimerActivity.class);
        PendingIntent click=PendingIntent.getActivity(c,793,open,
            PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification n=new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_anchor)
            .setContentTitle("Anchor timer complete")
            .setContentText("Your countdown is finished. Ready for the next step?")
            .setCategory(Notification.CATEGORY_REMINDER).setContentIntent(click).setAutoCancel(true).build();
        manager.notify(793,n);
    }
}
