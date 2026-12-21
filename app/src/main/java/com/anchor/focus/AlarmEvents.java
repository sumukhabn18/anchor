package com.anchor.focus;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.app.NotificationManager;
import android.Manifest;
import android.content.pm.PackageManager;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Bounded local-only alarm diagnostic history: no alarm labels, QR contents or personal data. */
final class AlarmEvents {
    private static final String PREF="anchor_alarm_events", KEY="history";
    private AlarmEvents(){}
    static synchronized void add(Context context,String event){
        SharedPreferences p=context.getApplicationContext().getSharedPreferences(PREF,Context.MODE_PRIVATE);
        String time=new SimpleDateFormat("MM-dd HH:mm:ss",Locale.US).format(new Date());
        String prev=p.getString(KEY,"");
        String out=time+"  "+event.replaceAll("[^A-Za-z0-9 _-]","")+"\n"+prev;
        if(out.length()>2500)out=out.substring(0,2500);
        p.edit().putString(KEY,out).apply();
    }
    static String report(Context c){
        StringBuilder b=new StringBuilder("ALARM STATUS\n");
        b.append("Exact alarm access: ").append(WakeAlarmScheduler.canSchedule(c)?"Allowed":"BLOCKED").append('\n');
        if(Build.VERSION.SDK_INT>=33){
            b.append("Notifications: ").append(c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                ==PackageManager.PERMISSION_GRANTED?"Allowed":"BLOCKED").append('\n');
        }
        if(Build.VERSION.SDK_INT>=34){
            NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
            b.append("Full-screen intent: ").append(nm!=null&&nm.canUseFullScreenIntent()?"Allowed":"BLOCKED").append('\n');
        }
        b.append("Audio service state: ").append(WakeAlarmService.isRinging(c)?"Ringing":"Idle");
        b.append("\n\nRECENT EVENTS (newest first)\n");
        b.append(c.getSharedPreferences(PREF,Context.MODE_PRIVATE).getString(KEY,"No recorded events yet."));
        b.append("\n\nAndroid force-stop and some device restrictions can prevent third-party alarms. Use the built-in Clock app as backup.");
        return b.toString();
    }
}
