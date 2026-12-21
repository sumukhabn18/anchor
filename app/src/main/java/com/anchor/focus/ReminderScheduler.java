package com.anchor.focus;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Local, inexact reminders. Does not require network or exact-alarm privileges. */
public final class ReminderScheduler extends BroadcastReceiver {
    private static final String CHANNEL = "anchor_task_reminders";
    private static final String EXTRA_ID = "task";
    static final String ACTION_TASK = "com.anchor.focus.REMIND_TASK";
    static final String ACTION_BOOT = "android.intent.action.BOOT_COMPLETED";

    static void cancel(Context c,String id){
        AlarmManager mgr=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        if(mgr!=null){Intent intent=new Intent(c,ReminderScheduler.class).setAction(ACTION_TASK).putExtra(EXTRA_ID,id);
            PendingIntent pi=PendingIntent.getBroadcast(c,id.hashCode(),intent,
                    PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
            mgr.cancel(pi);
        }
    }
    static void schedule(Context c, TaskStore.Task task) {
        AlarmManager mgr=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        if(mgr==null)return;
        Intent intent=new Intent(c,ReminderScheduler.class).setAction(ACTION_TASK).putExtra(EXTRA_ID,task.id);
        PendingIntent pi=PendingIntent.getBroadcast(c,task.id.hashCode(),intent,
                PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        mgr.cancel(pi);
        if(task.archived||(!task.recurring()&&task.doneToday())||task.dueTime.isEmpty())return;
        try {
            long next=nextOccurrence(task);
            if(next>0)mgr.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,pi);
        }catch(Exception ignored){ /* Due date can be changed by the user later. */ }
    }
    static void rescheduleAll(Context c){for(TaskStore.Task t:TaskStore.all(c))schedule(c,t);}
    private static long nextOccurrence(TaskStore.Task t) throws Exception {
        SimpleDateFormat date=new SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.US);date.setLenient(false);
        String today=TaskStore.today();
        SimpleDateFormat dayFormat=new SimpleDateFormat("yyyy-MM-dd",Locale.US); // one formatter, not one per day
        boolean doneToday=t.recurring()&&t.doneToday();
        Calendar cal=Calendar.getInstance();
        for(int n=0;n<370;n++){
            String day=dayFormat.format(cal.getTime());
            boolean onDay=t.recurring()?t.repeatsOn(day):day.equals(t.dueDate);
            if(onDay && !(day.equals(today)&&doneToday)){
                Date when=date.parse(day+" "+t.dueTime);
                if(when!=null&&when.getTime()>System.currentTimeMillis()+1000)return when.getTime();
            }
            if(!t.recurring()&&!t.dueDate.isEmpty()&&t.dueDate.compareTo(day)<0)return -1;
            cal.add(Calendar.DAY_OF_MONTH,1);
        }
        return -1;
    }
    private static void ensureChannel(Context c){
        NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
        if(nm==null)return;
        if(Build.VERSION.SDK_INT>=26){
            NotificationChannel channel=new NotificationChannel(CHANNEL,"Task reminders",NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription("Notifications for tasks with scheduled times");nm.createNotificationChannel(channel);
        }
    }
    @Override public void onReceive(Context c,Intent intent){
        if(intent==null)return;
        String action=intent.getAction();
        // Reboots and clock or time-zone changes invalidate wall-clock reminder times.
        if(ACTION_BOOT.equals(action)||Intent.ACTION_TIME_CHANGED.equals(action)||Intent.ACTION_TIMEZONE_CHANGED.equals(action)){
            PendingResult pending=goAsync();
            new Thread(()->{try{rescheduleAll(c);AnchorWidget.refresh(c);}finally{pending.finish();}},"AnchorReminders").start();
            return;
        }
        if(!ACTION_TASK.equals(intent.getAction()))return;
        String id=intent.getStringExtra(EXTRA_ID);if(id==null)return;
        for(TaskStore.Task task:TaskStore.all(c))if(task.id.equals(id)){
            if(!task.doneToday()&&!task.archived){
                ensureChannel(c);NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
                if(nm!=null&&(Build.VERSION.SDK_INT<33||c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED)){
                    Intent open=new Intent(c,MainActivity.class).putExtra(MainActivity.EXTRA_EDIT_TASK_ID,task.id);
                    PendingIntent pi=PendingIntent.getActivity(c,id.hashCode(),open,
                            PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
                    Notification notification=new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_anchor)
                            .setContentTitle("Anchor · "+task.title).setContentText("Your scheduled task is ready")
                            .setAutoCancel(true).setContentIntent(pi).build();
                    nm.notify(id.hashCode(),notification);
                }
            }
            // Schedule subsequent occurrence, if it repeats.
            if(task.recurring())schedule(c,task);
            break;
        }
    }
}
