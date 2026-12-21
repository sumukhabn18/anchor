package com.anchor.focus;

import android.app.Service;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;

/**
 * Sound Studio playback. White, pink and brown noise are generated live by {@link NoiseEngine} (no loop seam);
 * rain, ocean, river, fan and fire are the bundled original loops. Timer, fades and audio focus belong to the
 * service, not the screen, so they keep working with the screen closed.
 */
public final class AnchorSoundMixService extends Service {
    /** Order is persisted in saved mixes (s0..s7): never reorder, only append. */
    public static final String[] IDS={"white","pink","brown","rain","ocean","river","fan","fire"};
    public static final String[] LABELS={"White noise","Pink noise","Brown noise","Rainfall","Ocean surf","Flowing river","Quiet fan","Fireplace"};
    /** The first three channels are generated live; the rest are bundled loops. */
    static final int GENERATED=3;
    public static final String ACTION_MIX="com.anchor.focus.SOUND_MIX",ACTION_STOP="com.anchor.focus.SOUND_STOP";
    private static final String ACTION_TIMER="com.anchor.focus.SOUND_TIMER",ACTION_PAUSE="com.anchor.focus.SOUND_PAUSE",CHANNEL="anchor_sound_studio";
    private static final String TIMER="sleep_minutes",SCENE="scene";
    private static final int RATE=32000,FADE_IN_MS=2500,NOTIFICATION=9061;
    private static volatile boolean active=false,audible=false,userPaused=false;
    private static volatile long deadline=0;
    private static volatile String scene="";
    private final MediaPlayer[] players=new MediaPlayer[IDS.length];
    private final int[] amounts=new int[IDS.length];
    private final Handler handler=new Handler(Looper.getMainLooper());
    private AudioManager audio;private AudioFocusRequest focusRequest;private AudioAttributes attributes;
    private boolean hasFocus=false,focusPaused=false;private float duck=1f;private long fadeStart=0;
    private NoiseEngine engine;private Thread noiseThread;private volatile boolean noiseStop=false;
    private PowerManager.WakeLock noiseLock;

    static boolean isActive(){return active;}
    static boolean isAudible(){return audible;}
    static boolean isPaused(){return active&&userPaused;}
    static String scene(){return scene;}
    static long remainingMs(){return deadline==0?-1:Math.max(0,deadline-SystemClock.elapsedRealtime());}
    private int[] resources(){return new int[]{0,0,0,R.raw.anchor_rain,R.raw.anchor_ocean,R.raw.anchor_river,R.raw.anchor_fan,R.raw.anchor_fire};}

    public static void mix(Context c,int[] amounts){mix(c,amounts,0,"");}
    public static void mix(Context c,int[] amounts,int timerMinutes){mix(c,amounts,timerMinutes,"");}
    public static void mix(Context c,int[] amounts,int timerMinutes,String sceneName){Intent in=new Intent(c,AnchorSoundMixService.class);in.setAction(ACTION_MIX);
        for(int i=0;i<IDS.length;i++)in.putExtra(IDS[i],Math.max(0,Math.min(100,amounts[i])));
        in.putExtra(TIMER,timerMinutes);in.putExtra(SCENE,sceneName==null?"":sceneName);c.startForegroundService(in);}
    public static void timer(Context c,int minutes){if(!active)return;Intent i=new Intent(c,AnchorSoundMixService.class);i.setAction(ACTION_TIMER);i.putExtra(TIMER,minutes);c.startService(i);}
    /** Pauses or resumes without losing the mix or the timer position. */
    public static void togglePause(Context c){if(!active)return;c.startService(new Intent(c,AnchorSoundMixService.class).setAction(ACTION_PAUSE));}
    public static void stop(Context c){c.stopService(new Intent(c,AnchorSoundMixService.class));}

    @Override public void onCreate(){super.onCreate();audio=(AudioManager)getSystemService(AUDIO_SERVICE);
        attributes=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
        focusRequest=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener(this::focusChanged,handler).setWillPauseWhenDucked(false).build();
        NotificationChannel ch=new NotificationChannel(CHANNEL,"Sound Studio",NotificationManager.IMPORTANCE_LOW);
        ch.setDescription("Ambient audio playing in the background");
        NotificationManager manager=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);manager.createNotificationChannel(ch);
    }
    private void focusChanged(int change){if(!active)return;
        if(change==AudioManager.AUDIOFOCUS_LOSS){stopSelf();return;}
        if(change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT){focusPaused=true;duck=1f;}
        else if(change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK){duck=.18f;}
        else if(change==AudioManager.AUDIOFOCUS_GAIN){if(focusPaused)fadeStart=SystemClock.elapsedRealtime();focusPaused=false;duck=1f;}
        updatePlayback();scheduleTick();
    }
    private PendingIntent self(String action,int code){
        return PendingIntent.getService(this,code,new Intent(this,AnchorSoundMixService.class).setAction(action),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);}
    private Notification notification(){Intent open=new Intent(this,AnchorSoundStudioActivity.class);
        PendingIntent pi=PendingIntent.getActivity(this,410,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        String title=scene.isEmpty()?"Sound Studio":scene;
        String status=userPaused?"Paused":deadline==0?"Playing · tap to change the mix":"Playing · sleep timer on";
        return new Notification.Builder(this,CHANNEL).setSmallIcon(userPaused?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play)
            .setContentTitle(title).setContentText(status).setContentIntent(pi).setOngoing(true).setShowWhen(false)
            .addAction(userPaused?android.R.drawable.ic_media_play:android.R.drawable.ic_media_pause,userPaused?"Resume":"Pause",self(ACTION_PAUSE,412))
            .addAction(android.R.drawable.ic_menu_close_clear_cancel,"Stop",self(ACTION_STOP,411)).build();}
    private void renotify(){((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(NOTIFICATION,notification());}
    private final Runnable tick=new Runnable(){@Override public void run(){
        if(!active)return;if(deadline!=0&&SystemClock.elapsedRealtime()>=deadline){stopSelf();return;}
        updatePlayback();scheduleTick();
    }};
    private boolean fadingIn(){return SystemClock.elapsedRealtime()-fadeStart<FADE_IN_MS;}
    private void scheduleTick(){handler.removeCallbacks(tick);if(!active)return;
        if(fadingIn()&&!userPaused){handler.postDelayed(tick,100);return;}
        if(deadline!=0){long left=deadline-SystemClock.elapsedRealtime();handler.postDelayed(tick,Math.max(1L,left>5000?left-5000:Math.min(250L,left)));}}
    private void updatePlayback(){
        long now=SystemClock.elapsedRealtime();
        float fadeIn=Math.min(1f,Math.max(0f,(now-fadeStart)/(float)FADE_IN_MS));
        float fade=SoundMixRules.fade(now,deadline)*duck*fadeIn*fadeIn; // eased fade-in, linear sleep fade-out
        boolean halted=userPaused||focusPaused,playing=false;
        double[] noise=new double[GENERATED];
        for(int i=0;i<GENERATED;i++){noise[i]=halted?0:SoundMixRules.gain(amounts,i)*fade;playing|=!halted&&amounts[i]>0;}
        if(playing)startNoise();
        if(engine!=null)engine.setLevels(noise[0],noise[1],noise[2]);
        if(!playing)noiseStop=true; // the thread exits once the glide reaches silence (no click)
        for(int i=GENERATED;i<players.length;i++){MediaPlayer p=players[i];if(p==null)continue;
            try{float gain=SoundMixRules.gain(amounts,i)*fade;p.setVolume(gain,gain);
                if(!halted&&amounts[i]>0){if(!p.isPlaying())p.start();playing=true;}else if(p.isPlaying())p.pause();
            }catch(RuntimeException ex){Log.e("AnchorSounds","Audio playback failed",ex);release(i);}}
        audible=playing;
    }
    private void startNoise(){
        noiseStop=false;
        if(noiseThread!=null&&noiseThread.isAlive())return;
        if(engine==null)engine=new NoiseEngine(RATE,System.nanoTime());
        if(noiseLock==null){PowerManager pm=(PowerManager)getSystemService(POWER_SERVICE);
            if(pm!=null){noiseLock=pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Anchor:SoundStudioNoise");noiseLock.setReferenceCounted(false);}}
        if(noiseLock!=null)noiseLock.acquire(4*3600_000L); // bounded; released when the noise stops
        noiseThread=new Thread(this::noiseLoop,"AnchorNoise");noiseThread.start();
    }
    private void noiseLoop(){
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
        AudioTrack track=null;
        try{
            int min=AudioTrack.getMinBufferSize(RATE,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_16BIT);
            track=new AudioTrack.Builder().setAudioAttributes(attributes)
                .setAudioFormat(new AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                .setBufferSizeInBytes(Math.max(min*2,RATE)).setTransferMode(AudioTrack.MODE_STREAM).build();
            short[] buffer=new short[1024*2];
            track.play();
            NoiseEngine e=engine;
            while(!(noiseStop&&e.silent())){e.render(buffer,1024);if(track.write(buffer,0,buffer.length)<0)break;}
        }catch(RuntimeException ex){Log.e("AnchorSounds","Generated noise unavailable",ex);}
        finally{
            if(track!=null){try{track.pause();track.flush();track.release();}catch(RuntimeException ignored){}}
            if(noiseLock!=null&&noiseLock.isHeld()){try{noiseLock.release();}catch(RuntimeException ignored){}}
        }
    }
    private void stopNoiseNow(){noiseStop=true;if(engine!=null)engine.setLevels(0,0,0);Thread t=noiseThread;noiseThread=null;
        if(t!=null){try{t.join(400);}catch(InterruptedException ignored){Thread.currentThread().interrupt();}}}
    private void release(int i){MediaPlayer p=players[i];players[i]=null;if(p!=null){try{p.release();}catch(RuntimeException ignored){}}}
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent==null||ACTION_STOP.equals(intent.getAction())){stopSelf();return START_NOT_STICKY;}
        if(ACTION_TIMER.equals(intent.getAction())){if(active){deadline=SoundMixRules.deadline(SystemClock.elapsedRealtime(),intent.getIntExtra(TIMER,0));
            updatePlayback();scheduleTick();renotify();}else stopSelf();return START_NOT_STICKY;}
        if(ACTION_PAUSE.equals(intent.getAction())){if(!active){stopSelf();return START_NOT_STICKY;}
            userPaused=!userPaused;if(!userPaused)fadeStart=SystemClock.elapsedRealtime();
            updatePlayback();scheduleTick();renotify();return START_NOT_STICKY;}
        if(!ACTION_MIX.equals(intent.getAction())){stopSelf();return START_NOT_STICKY;}
        boolean any=false;for(int i=0;i<IDS.length;i++){amounts[i]=Math.max(0,Math.min(100,intent.getIntExtra(IDS[i],0)));any|=amounts[i]>0;}
        String requested=intent.getStringExtra(SCENE);scene=requested==null?"":requested;
        // A startForegroundService request must be answered even for an empty mix.
        boolean starting=!active;
        if(!active)deadline=SoundMixRules.deadline(SystemClock.elapsedRealtime(),intent.getIntExtra(TIMER,0));
        if(starting||userPaused){userPaused=false;fadeStart=SystemClock.elapsedRealtime();}
        Notification n=notification();if(Build.VERSION.SDK_INT>=29)startForeground(NOTIFICATION,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);else startForeground(NOTIFICATION,n);
        if(!any){stopSelf();return START_NOT_STICKY;}
        if(!hasFocus){hasFocus=audio!=null&&audio.requestAudioFocus(focusRequest)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
            if(!hasFocus){stopSelf();return START_NOT_STICKY;}}
        int[] ids=resources();boolean loaded=false;
        for(int i=0;i<GENERATED;i++)loaded|=amounts[i]>0;
        for(int i=GENERATED;i<IDS.length;i++){if(amounts[i]==0){release(i);continue;}
            try{if(players[i]==null){players[i]=MediaPlayer.create(this,ids[i]);if(players[i]==null)throw new IllegalStateException("Audio track could not load");
                players[i].setLooping(true);players[i].setWakeMode(this,PowerManager.PARTIAL_WAKE_LOCK);}loaded=true;
            }catch(RuntimeException ex){Log.e("AnchorSounds","Sound setup failed: "+IDS[i],ex);release(i);}}
        if(!loaded){stopSelf();return START_NOT_STICKY;}
        active=true;updatePlayback();scheduleTick();if(!starting)renotify();return START_NOT_STICKY;
    }
    @Override public void onDestroy(){active=false;audible=false;userPaused=false;deadline=0;scene="";handler.removeCallbacksAndMessages(null);
        stopNoiseNow();
        for(int i=0;i<players.length;i++)release(i);if(audio!=null&&hasFocus)audio.abandonAudioFocusRequest(focusRequest);
        stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
    @Override public IBinder onBind(Intent i){return null;}
}
