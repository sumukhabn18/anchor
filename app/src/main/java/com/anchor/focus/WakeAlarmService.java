package com.anchor.focus;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;

/** A foreground alarm player: loops actual alarm audio and vibration until dismissed/snoozed. */
public final class WakeAlarmService extends Service {
    static final String ACTION_RING = "com.anchor.focus.RING_WAKE";
    static final String ACTION_TEST = "com.anchor.focus.TEST_WAKE";
    static final String ACTION_DISMISS = "com.anchor.focus.DISMISS_WAKE";
    static final String ACTION_SNOOZE = "com.anchor.focus.SNOOZE_WAKE";
    private static final String CHANNEL = "anchor_wake_alerts_v17";
    // Preserve v16 state namespace so older alarm state is not stranded by an update.
    private static final String STATE = "anchor_alarm_player_state_v16";
    private static final int NOTIFICATION = 8271;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private MediaPlayer player;
    private Vibrator vibrator;
    private android.os.PowerManager.WakeLock cpuLock;
    private boolean gentle;
    private float volume;
    private String activeId = "";
    static boolean isRinging(Context c){return c.getSharedPreferences(STATE,Context.MODE_PRIVATE).getBoolean("ringing",false);}
    /** Track the active alarm so any Anchor entrypoint can reopen the challenge. */
    private void markRinging(boolean enabled){
        android.content.SharedPreferences.Editor edit=getSharedPreferences(STATE,MODE_PRIVATE).edit()
            .putBoolean("ringing",enabled);
        if(enabled){edit.putString("active_id",activeId).putString("active_label",activeLabel);}
        else{edit.remove("active_id").remove("active_label");}
        edit.commit();
    }
    private String activeLabel="Wake up";
    static Intent challengeIntent(Context c){
        android.content.SharedPreferences state=c.getSharedPreferences(STATE,Context.MODE_PRIVATE);
        if(!state.getBoolean("ringing",false))return null;
        String id=state.getString("active_id","");
        if(id.isEmpty())return null;
        return new Intent(c,WakeRingingActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra("alarm_id",id)
            .putExtra("label",state.getString("active_label","Wake up"));
    }
    /** Stop immediately without starting a new service in a background-restricted process. */
    static void requestStop(Context c){
        requestStop(c, null);
    }
    static void requestStop(Context c, String alarmId){
        AlarmEvents.add(c,"USER REQUESTED STOP");
        if(alarmId!=null&&!alarmId.isEmpty()){
            WakeAlarmScheduler.cancelSnooze(c,alarmId);
            WakeAlarmStore.clearSnoozes(c,alarmId);
        }
        // stopService invokes onDestroy of the active service and releases player,
        // vibrator, handlers and wakelock without requiring another service launch.
        try {c.stopService(new Intent(c,WakeAlarmService.class));}
        catch (RuntimeException ex){AlarmEvents.add(c,"STOP SERVICE REQUEST FAILED");}
        c.getSharedPreferences(STATE,Context.MODE_PRIVATE).edit()
            .putBoolean("ringing",false).remove("active_id").remove("active_label").commit();
        NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
        if(nm!=null)nm.cancel(NOTIFICATION);
        AlarmWidget.refresh(c);
    }
    private final Runnable ramp = new Runnable() {
        @Override public void run() {
            if (player != null && gentle) {
                volume = Math.min(1f, volume + 0.075f);
                player.setVolume(volume, volume);
                if (volume < 1f) handler.postDelayed(this, 2000);
            }
        }
    };
    private final Runnable timeout = () -> stopRinging();

    static void createChannel(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null && Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Wake-up alarms", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("Full screen, vibrating morning alarms");
            ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            ch.setSound(null, null); // media player rings; avoid doubled notification sounds
            nm.createNotificationChannel(ch);
        }
    }
    /** True only when Android has granted the visible wake-up notification pathway.
     * A foreground audio service may still work without this, causing "ringing but no screen".
     */
    static boolean canShowWakeScreen(Context c){
        NotificationManager manager=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
        if(manager==null || !manager.areNotificationsEnabled())return false;
        NotificationChannel channel=manager.getNotificationChannel(CHANNEL);
        if(channel!=null && channel.getImportance()<NotificationManager.IMPORTANCE_HIGH)return false;
        return Build.VERSION.SDK_INT<34 || manager.canUseFullScreenIntent();
    }
    private static PendingIntent open(Context c, String id, String label) {
        Intent i = new Intent(c, WakeRingingActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra("alarm_id", id).putExtra("label", label)
            .setData(Uri.parse("anchor://wake/open/" + id));
        return PendingIntent.getActivity(c, 822, i,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
    private static Notification notification(Context c, String id, String label, boolean fullScreen) {
        createChannel(c);
        PendingIntent p = open(c, id, label);
        Notification.Builder builder = new Notification.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_anchor)
            .setContentTitle("⏰ " + label)
            .setContentText("Alarm ringing · Tap to open full-screen wake-up challenges")
            .setCategory(Notification.CATEGORY_ALARM)
            .setPriority(Notification.PRIORITY_MAX)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(p)
            .addAction(android.R.drawable.ic_menu_edit,"OPEN CHALLENGE",p)
            ;
        boolean allowed=fullScreen;
        if(Build.VERSION.SDK_INT>=34){
            NotificationManager manager=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
            allowed=fullScreen&&manager!=null&&manager.canUseFullScreenIntent();
        }
        if (allowed) builder.setFullScreenIntent(p, true);
        else AlarmEvents.add(c,"FULL-SCREEN ACCESS NOT AVAILABLE; USE NOTIFICATION ACTION");
        // Android 13+ intentionally shows persistent heads-up UI while unlocked.
        // Make tapping any part of that notification open the same challenge.
        builder.setStyle(new Notification.BigTextStyle().bigText(
            "Your wake-up challenge is ready. Tap OPEN CHALLENGE to answer the questions."));
        return builder.build();
    }
    static void fallbackNotification(Context c, String id, String label) {
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NOTIFICATION, notification(c, id, label, true));
        } catch (Exception ignored) {}
    }
    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) return START_NOT_STICKY;
        String action = intent.getAction();
        if (ACTION_DISMISS.equals(action)) {
            String dismissedId = intent.getStringExtra("alarm_id");
            if(dismissedId==null||dismissedId.isEmpty())dismissedId=activeId;
            if(dismissedId!=null&&!dismissedId.isEmpty()){
                WakeAlarmScheduler.cancelSnooze(this, dismissedId);
                WakeAlarmStore.clearSnoozes(this, dismissedId);
            }
            stopRinging(); return START_NOT_STICKY;
        }
        if (ACTION_SNOOZE.equals(action)) {
            String id = intent.getStringExtra("alarm_id");
            WakeAlarmStore.Alarm a = WakeAlarmStore.get(this, id);
            if (a != null && WakeAlarmStore.maySnooze(this, a) &&
                WakeAlarmScheduler.snooze(this, id, a.snoozeMinutes)) {
                AlarmEvents.add(this,"SNOOZE SCHEDULED");
                WakeAlarmStore.consumeSnooze(this, a);
                stopRinging();
            } else {
                // Never let a failed snooze leave an invisible, endless ringing alarm.
                AlarmEvents.add(this,"SNOOZE FAILED AND STOPPED");
                stopRinging();
            }
            return START_NOT_STICKY;
        }
        if (!ACTION_RING.equals(action) && !ACTION_TEST.equals(action)) return START_NOT_STICKY;
        stopSound();
        markRinging(false);
        activeId = ACTION_TEST.equals(action) ? "test" : intent.getStringExtra("alarm_id");
        String label = ACTION_TEST.equals(action) ? "Anchor alarm test" : intent.getStringExtra("label");
        if (activeId == null || activeId.isEmpty()) return START_NOT_STICKY;
        if (label == null || label.isEmpty()) label = "Wake up";
        activeLabel=label;
        gentle = intent.getBooleanExtra("gentle", true);
        try {
            Notification n = notification(this, activeId, label, true);
            if (Build.VERSION.SDK_INT >= 29) startForeground(NOTIFICATION, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            else startForeground(NOTIFICATION, n);
        } catch (RuntimeException e) {
            AlarmEvents.add(this,"FOREGROUND START FAILED");
            markRinging(false);
            stopSelf();return START_NOT_STICKY;
        }
        markRinging(true);
        AlarmEvents.add(this,"RINGING SERVICE STARTED");
        try{
            android.os.PowerManager pm=(android.os.PowerManager)getSystemService(POWER_SERVICE);
            if(pm!=null){cpuLock=pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK,
                getPackageName()+":WakeAlarmAudio");cpuLock.acquire(6L*60L*1000L);}
        }catch(Exception e){AlarmEvents.add(this,"WAKE LOCK UNAVAILABLE");}
        AlarmWidget.refresh(this);
        try {
            player = new MediaPlayer();
            player.setWakeMode(this, android.os.PowerManager.PARTIAL_WAKE_LOCK);
            Uri sound = null;
            String saved = intent.getStringExtra("sound_uri");
            if ((saved == null || saved.isEmpty()) && !"test".equals(activeId)) {
                WakeAlarmStore.Alarm scheduled = WakeAlarmStore.get(this, activeId);
                if (scheduled != null) saved = scheduled.soundUri;
            }
            if (saved != null && !saved.isEmpty()) {
                sound = AnchorTones.uri(this,saved);
                if(sound==null)sound=Uri.parse(saved);
            }
            if (sound == null) sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (sound == null) sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            player.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            player.setDataSource(this, sound);
            player.setLooping(true);
            player.prepare();
            volume = gentle ? .22f : 1f;
            player.setVolume(volume, volume);
            player.start();
            AlarmEvents.add(this,"ALARM SOUND PLAYING");
            if (gentle) handler.postDelayed(ramp, 2000);
        } catch (Exception ex) {
            AlarmEvents.add(this,"SELECTED SOUND FAILED TRY FALLBACK");
            if (player != null) { player.release(); player = null; }
            // Fallback to the device default notification tone, if no alarm tone resolves.
            try {
                player = new MediaPlayer();
                player.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
                player.setDataSource(this, AnchorTones.uri(this,"anchor-tone:beacon"));
                player.setLooping(true); player.prepare(); player.start();
            } catch (Exception ignored) { if (player != null) {player.release();player = null;}
                AlarmEvents.add(this,"ALL ALARM AUDIO FAILED"); }
        }
        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        if (vibrator != null && vibrator.hasVibrator()) {
            VibrationEffect pattern = VibrationEffect.createWaveform(new long[]{0,800,500,800,1300},0);
            // Alarm usage lets the vibration pass Do Not Disturb and background vibration limits, like the alarm sound.
            if (Build.VERSION.SDK_INT >= 33) {
                vibrator.vibrate(pattern, android.os.VibrationAttributes.createForUsage(android.os.VibrationAttributes.USAGE_ALARM));
            } else {
                vibrator.vibrate(pattern, new android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_ALARM)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            }
        }
        handler.removeCallbacks(timeout);
        // Safety cap: never leave a hidden or permission-blocked alarm sounding indefinitely.
        handler.postDelayed(timeout, 5L * 60L * 1000L);
        return START_NOT_STICKY;
    }
    private void stopSound() {
        handler.removeCallbacks(ramp); handler.removeCallbacks(timeout);
        if (player != null) {
            try { player.stop(); } catch (Exception ignored) {}
            player.release(); player = null;
        }
        if (vibrator != null) { vibrator.cancel(); vibrator = null; }
        if(cpuLock!=null){try{if(cpuLock.isHeld())cpuLock.release();}catch(Exception ignored){}cpuLock=null;}
    }
    private void stopRinging() {
        AlarmEvents.add(this,"ALARM SILENCED");
        stopSound(); activeId = "";markRinging(false);
        AlarmWidget.refresh(this);
        stopForeground(true);
        NotificationManager nm=(NotificationManager)getSystemService(Context.NOTIFICATION_SERVICE);
        if(nm!=null)nm.cancel(NOTIFICATION);
        stopSelf();
    }
    @Override public void onDestroy() {
        stopSound();activeId="";markRinging(false);
        AlarmWidget.refresh(this);
        NotificationManager nm=(NotificationManager)getSystemService(Context.NOTIFICATION_SERVICE);
        if(nm!=null)nm.cancel(NOTIFICATION);
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent i) { return null; }
}
