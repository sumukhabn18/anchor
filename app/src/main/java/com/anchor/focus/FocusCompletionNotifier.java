package com.anchor.focus;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.os.Build;

/** Audible completion channel. Notification settings stay under the user's control. */
public final class FocusCompletionNotifier {
    static final String CHANNEL="anchor_focus_complete_v10";
    private FocusCompletionNotifier() {}
    static void ensureChannel(Context c){
        NotificationManager manager=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
        if(manager==null)return;
        NotificationChannel channel=new NotificationChannel(CHANNEL,"Focus session completed",NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription("Alert when a planned focus session has finished");
        channel.enableVibration(true);
        channel.setVibrationPattern(new long[]{0,180,100,200});
        channel.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
            new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT).build());
        manager.createNotificationChannel(channel);
    }
    public static void done(Context c,int minutes){notify(c,false,minutes);}
    public static void test(Context c){notify(c,true,0);}
    private static void notify(Context c,boolean test,int minutes){
        ensureChannel(c);
        NotificationManager manager=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
        if(manager==null)return;
        if(Build.VERSION.SDK_INT>=33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return;
        Intent focus=new Intent(c,MainActivity.class).putExtra(MainActivity.EXTRA_OPEN_FOCUS,true)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent open=PendingIntent.getActivity(c,673,focus,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String heading=test?"Anchor focus alert test":"Focus session complete ✓";
        String message=test?"This is how your completed study sessions will notify you.":
            minutes+" minutes complete · forest progress updated. Take a break!";
        Notification notification=new Notification.Builder(c,CHANNEL)
            .setSmallIcon(R.drawable.ic_anchor)
            .setContentTitle(heading)
            .setContentText(message)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setAutoCancel(true).setContentIntent(open)
            .build();
        manager.notify(test?674:673,notification);
    }
}
