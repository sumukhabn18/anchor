package com.anchor.focus;

import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.FrameLayout;
import android.graphics.PixelFormat;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.Button;

/** Local-only usage monitoring while a user-enabled Focus or Mindful Pause mode runs.
 * No Accessibility service, screen text interception or app-content inspection.
 * Mindful Pause is opt-in and can monitor selected apps outside Focus while its
 * foreground-service notification is visible. Known payment apps are protected.
 * Bank/UPI compatibility is ultimately controlled by the payment provider. */
public final class FocusGuardService extends Service {
    private static final String ACTION_PAUSE_FOR_PAYMENT = "com.anchor.focus.PAUSE_FOR_PAYMENT";
    private static final int ID = 7314;
    private static final String CHANNEL = "anchor_focus_guard_v28";
    private final Handler main = new Handler(Looper.getMainLooper());
    private WindowManager windowManager;
    private View overlay;
    private String visibleFor = "", lastForeground = "", lastLimitPkg = "";
    private long lastLimitRead = 0;
    private boolean exceededLimit = false;
    private boolean started = false;
    private Runnable scheduledReturnHome;
    private Runnable scheduledRetry;
    private String lastBlockedLabel = "";
    private TextView shieldMessage;
    private static final long NOTICE_DURATION_MS = 12000L; // Longer Focus warning
    private boolean mindfulOverlay=false;
    private Runnable mindfulTick;
    private final MindfulGate mindfulGate=new MindfulGate();
    private long lastEventTime=0L, lastQueryWall=0L;
    private final java.util.HashSet<String> eventKeys=new java.util.HashSet<>();
    private BreathHourglassView hourglass;
    private View homeNotice;
    private Runnable noticeTimeout;

    private static volatile long lastHeartbeatElapsed;
    static boolean guardHealthy(Context context) {
        return TaskStore.isBlocking(context) && healthy(context);
    }
    private static boolean healthy(Context c){return ready(c)&&lastHeartbeatElapsed>0&&android.os.SystemClock.elapsedRealtime()-lastHeartbeatElapsed<4500L;}
    static boolean mindfulHealthy(Context c){return MindfulPause.enabled(c)&&healthy(c);
    }

    public static boolean ready(Context c) {
        return UsageReader.permitted(c) && Build.VERSION.SDK_INT >= 26 && Settings.canDrawOverlays(c);
    }
    public static void start(Context c) {
        if (!ready(c) || !(TaskStore.isBlocking(c) || MindfulPause.enabled(c))) return;
        try { c.startForegroundService(new Intent(c, FocusGuardService.class)); }
        catch (RuntimeException ex) { android.util.Log.w("AnchorGuard", "Focus guard cannot start", ex); }
    }
    public static void stop(Context c) {
        // Outside-Focus Mindful Pause stays active only if the user explicitly enabled it.
        if ((MindfulPause.enabled(c) || TaskStore.isBlocking(c)) && ready(c)) { start(c); return; }
        try { c.stopService(new Intent(c, FocusGuardService.class)); } catch (RuntimeException ignored) {}
    }
    @Override public IBinder onBind(Intent intent) { return null; }
    @Override public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager)getSystemService(WINDOW_SERVICE);
    }
    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        // Android requires startForeground() soon after startForegroundService(), even when the service
        // immediately decides to stop (e.g. Usage Access was revoked in between). Promote first, on every path.
        if (!promote()) { stopSelf(); return START_NOT_STICKY; }
        if (intent != null && ACTION_PAUSE_FOR_PAYMENT.equals(intent.getAction())) {
            TaskStore.pauseFocus(this);
            hide();
            if (!MindfulPause.enabled(this)) { finishService(); return START_NOT_STICKY; }
            // Keep opt-in Mindful Pause, but never cover payment apps.
            return START_STICKY;
        }
        if (!ready(this) || !(TaskStore.isBlocking(this) || MindfulPause.enabled(this))) { finishService(); return START_NOT_STICKY; }
        if (!started) {
            started = true;
            // Widgets must not claim enforcement before the service starts.
            main.post(()->{
                lastHeartbeatElapsed=android.os.SystemClock.elapsedRealtime();
                FocusWidget.refresh(this);
                check.run();
            });
        }
        return START_STICKY;
    }
    private void finishService() {
        started = false; main.removeCallbacksAndMessages(null); hide();
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE); else stopForeground(true);
        stopSelf();
    }
    /** Shows the ongoing notification as a foreground service. False if Android refuses (e.g. a background restart). */
    private boolean promote() {
        NotificationManager manager = (NotificationManager)getSystemService(NOTIFICATION_SERVICE);
        if (manager != null && Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL,
                    "Anchor active Focus", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Visible while the user enables Focus guard or Mindful Pause");
            manager.createNotificationChannel(channel);
        }
        Intent open = new Intent(this, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        open.putExtra(MainActivity.EXTRA_OPEN_FOCUS, true);
        PendingIntent tap = PendingIntent.getActivity(this, 99, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Intent pauseIntent = new Intent(this, FocusGuardService.class).setAction(ACTION_PAUSE_FOR_PAYMENT);
        PendingIntent pause = PendingIntent.getService(this,100,pauseIntent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(this, CHANNEL)
                .addAction(new Notification.Action.Builder(android.R.drawable.ic_media_pause,
                        "Pause for payment", pause).build())
                .setSmallIcon(android.R.drawable.ic_lock_lock)
                .setContentTitle("Anchor attention guard")
                .setContentText("Focus and Mindful Pause for selected apps · Payment apps exempt")
                .setContentIntent(tap).setOngoing(true).build();
        try {
            if (Build.VERSION.SDK_INT >= 34) startForeground(ID, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            else startForeground(ID, n);
            return true;
        } catch (RuntimeException refused) {
            // ForegroundServiceStartNotAllowedException (Android 12+) or a missing type permission.
            android.util.Log.w("AnchorGuard", "Foreground start refused", refused);
            return false;
        }
    }
    private final Runnable check = new Runnable() {
        @Override public void run() {
            try { inspect(); lastHeartbeatElapsed = android.os.SystemClock.elapsedRealtime(); }
            catch (RuntimeException e) { lastHeartbeatElapsed=0L; hide(); android.util.Log.w("AnchorGuard", "Guard paused safely", e); }
            // Usage Access is event-based, not a pre-launch app hook. Poll relatively
            // promptly while focusing to minimize the time a blocked activity is exposed.
            if (started) main.postDelayed(this, TaskStore.isBlocking(FocusGuardService.this)
                    ? (overlay != null ? 150L : 350L)
                    : (overlay != null ? 200L : 300L));
        }
    };
    private void inspect() {
        boolean blocking=TaskStore.isBlocking(this);
        boolean mindful=MindfulPause.enabled(this);
        if ((!blocking && !mindful) || !ready(this)) { hide(); stopSelf(); return; }
        PowerManager power = (PowerManager)getSystemService(POWER_SERVICE);
        KeyguardManager keyguard = (KeyguardManager)getSystemService(KEYGUARD_SERVICE);
        if ((power != null && !power.isInteractive()) ||
            (keyguard != null && keyguard.isKeyguardLocked())) { hide(); clearHomeNotice(); mindfulGate.reset();lastForeground="";lastQueryWall=0L;lastEventTime=0L;eventKeys.clear(); return; }
        String pkg = foreground();
        // A Mindful Pause is re-armed after leaving the chosen app, even if it was
        // allowed once following the completed sand timer.
        if (mindfulGate.transition(pkg)) { if(mindfulOverlay)hide(); }
        // Remove any home-only warning immediately before a payment or other app opens.
        if (pkg != null && !isHomeLauncher(pkg)) clearHomeNotice();
        if (pkg == null || FocusGuardPolicy.protectedPackage(pkg) || isHomeLauncher(pkg)) {
            // No Anchor overlay over payments, dialer, settings or system UI.
            // The launcher's appearance means our redirect worked; use a
            // standard Android Toast rather than leave an overlay on Home.
            boolean home = pkg != null && isHomeLauncher(pkg);
            boolean wasBlocking = overlay != null && !mindfulOverlay;
            hide();
            if (home && wasBlocking && TaskStore.isBlocking(this)) showHomeNotice();
            return;
        }
        // Mindful Pause also applies when Focus has been paused (no active block).
        if (!blocking) {
            if (!MindfulPause.shouldPause(pkg,mindful,false,MindfulPause.selected(this)) || mindfulGate.allowed(pkg)){
                hide();return;
            }
            if (!pkg.equals(visibleFor) || !mindfulOverlay) showMindful(pkg);
            return;
        }
        if (mindfulOverlay) hide();
        mindfulGate.reset();
        long now = android.os.SystemClock.elapsedRealtime();
        if (!pkg.equals(lastLimitPkg) || now-lastLimitRead > 15000L) {
            lastLimitPkg = pkg; lastLimitRead = now;
            int cap = TaskStore.limitFor(this, pkg);
            exceededLimit = cap > 0 && UsageReader.todayForPackage(this, pkg) >= cap * 60000L;
        }
        boolean interrupt = FocusGuardPolicy.shouldInterrupt(pkg, true,
                TaskStore.blocked(this), exceededLimit, TaskStore.appTemporarilyAllowed(this, pkg));
        if (!interrupt) { hide(); return; }
        if (!pkg.equals(visibleFor)) show(pkg);
    }
    /** Only reads package foreground events, never screen contents or touch events. */
    private String foreground() {
        UsageStatsManager manager = (UsageStatsManager)getSystemService(USAGE_STATS_SERVICE);
        if (manager == null) return null;
        long now=System.currentTimeMillis();
        if(lastQueryWall>now){lastQueryWall=0;lastEventTime=0;eventKeys.clear();lastForeground="";mindfulGate.reset();}
        // Overlap recent reads to catch delayed delivery. Process each new resume in order,
        // including a Home -> same app visit that happens between two polling ticks.
        long from=lastQueryWall==0?now-120000L:Math.max(now-120000L,lastQueryWall-3000L);
        UsageEvents events=manager.queryEvents(from,now);lastQueryWall=now;
        if(events==null)return null;
        UsageEvents.Event e=new UsageEvents.Event();
        while(events.hasNextEvent()){
            events.getNextEvent(e);int type=e.getEventType();long t=e.getTimeStamp();
            if(type!=UsageEvents.Event.MOVE_TO_FOREGROUND)continue;
            if(t<lastEventTime)continue;
            if(t>lastEventTime){lastEventTime=t;eventKeys.clear();}
            String pkg=e.getPackageName();if(pkg==null)continue;
            String key=pkg+"/"+e.getClassName();if(!eventKeys.add(key))continue;
            if(mindfulGate.transition(pkg)&&mindfulOverlay)hide();
            lastForeground=pkg;
        }
        return lastForeground.isEmpty()?null:lastForeground;
    }
    private GradientDrawable background(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(getResources().getDisplayMetrics().density * radius);
        return g;
    }
    private int dp(int value) { return (int)(value * getResources().getDisplayMetrics().density + .5f); }
    private TextView label(String s,int size,int color,boolean bold) {
        TextView text = new TextView(this); text.setText(s); text.setTextSize(size);
        text.setTextColor(color); text.setGravity(Gravity.CENTER);
        if (bold) text.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        return text;
    }
    /** A best-effort return to Home, not an Android-level app launch block.
     * Android 10+ restricts background activity starts; never claim that this
     * redirect is guaranteed. The opaque touch shield remains if Home is denied.
     */
    private void requestHome() {
        try {
            Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(home);
        } catch (RuntimeException ex) {
            android.util.Log.w("AnchorGuard", "Background Home redirect restricted", ex);
        }
    }

    /** Intercept the Back key on our own distraction overlay. Users may still use
     * system Home, emergency calls and protected payment apps; this is not kiosk mode.
     * Some OEMs deny focusable overlays, so retain the legacy touch-shield fallback.
     */
    private void attachAttentionShield(FrameLayout shield, WindowManager.LayoutParams params) {
        shield.setFocusable(true);
        shield.setFocusableInTouchMode(true);
        shield.setOnKeyListener((view, keyCode, event) -> {
            if (keyCode == KeyEvent.KEYCODE_BACK) {
                if (event.getAction()==KeyEvent.ACTION_UP) requestHome();
                return true;
            }
            return false;
        });
        try {
            windowManager.addView(shield, params);
            shield.requestFocus();
        } catch (RuntimeException notFocusable) {
            params.flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
            windowManager.addView(shield, params);
            android.util.Log.w("AnchorGuard", "Used nonfocusable shield fallback", notFocusable);
        }
    }

    private boolean isHomeLauncher(String pkg) {
        if (pkg == null) return false;
        if (pkg.equals("com.google.android.apps.nexuslauncher") ||
            pkg.equals("com.sec.android.app.launcher") ||
            pkg.equals("com.miui.home") || pkg.equals("com.oppo.launcher") ||
            pkg.equals("com.oneplus.launcher") ||
            pkg.equals("com.android.launcher3")) return true;
        try {
            Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            android.content.pm.ResolveInfo info = getPackageManager()
                    .resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
            return info != null && info.activityInfo != null && pkg.equals(info.activityInfo.packageName);
        } catch (RuntimeException ignored) { return false; }
    }

    /** Small bottom warning, with a FULL opaque touch-intercepting surface.
     * An ordinary toast by itself would leave Instagram usable underneath.
     * Attempt Home IMMEDIATELY rather than waiting five seconds; Android may
     * refuse background navigation on some phones. Never cover protected apps.
     */
    private void show(String pkg) {
        hide();
        if (windowManager == null || !Settings.canDrawOverlays(this)) return;
        String appName = "This app";
        try { appName = getPackageManager().getApplicationLabel(
                getPackageManager().getApplicationInfo(pkg, 0)).toString(); }
        catch (PackageManager.NameNotFoundException ignored) {}
        lastBlockedLabel = appName;

        FrameLayout shield = new FrameLayout(this);
        // Opaque: no Instagram frames or stories should remain visible behind
        // the warning once the Usage Access event has been observed.
        shield.setBackgroundColor(0xFF07141C);
        shield.setClickable(true);
        shield.setOnTouchListener((view, event) -> true);

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER);
        panel.setPadding(dp(20), dp(14), dp(20), dp(14));
        GradientDrawable card = background(0xFF152B32, 16);
        card.setStroke(dp(1), 0xFF78C9AC);
        panel.setBackground(card);

        TextView heading = label("You're in Focus mode", 15, 0xFF9BEFBC, true);
        panel.addView(heading);
        shieldMessage = label(appName + " is paused · returning Home", 12, 0xFFE3F5EF, false);
        LinearLayout.LayoutParams messageParams = new LinearLayout.LayoutParams(-1,-2);
        messageParams.topMargin = dp(5);
        panel.addView(shieldMessage, messageParams);

        FrameLayout.LayoutParams bottom = new FrameLayout.LayoutParams(
                Math.min(dp(330), getResources().getDisplayMetrics().widthPixels - dp(36)),
                FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        bottom.bottomMargin = dp(64);
        shield.addView(panel, bottom);

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        try {
            attachAttentionShield(shield, params);
            overlay = shield;
            visibleFor = pkg;
            mindfulOverlay=false;
            // Do not wait for the message timeout. Send Home straight away.
            requestHome();
            scheduledRetry = () -> {
                scheduledRetry = null;
                if (overlay == shield && pkg.equals(visibleFor)) requestHome();
            };
            main.postDelayed(scheduledRetry, 1200L);
            scheduledReturnHome = () -> {
                scheduledReturnHome = null;
                if (overlay != shield || !pkg.equals(visibleFor)) return;
                heading.setText("Focus is still active");
                shieldMessage.setText("Swipe Home to leave this blocked app");
            };
            main.postDelayed(scheduledReturnHome, NOTICE_DURATION_MS);
        } catch (RuntimeException ex) {
            android.util.Log.e("AnchorGuard", "Cannot attach Focus shield", ex);
            overlay = null;
            visibleFor = "";
            shieldMessage = null;
        }
    }
    /** Voluntary pause outside Focus: real wait before Continue is offered. */
    private void showMindful(String pkg) {
        hide();
        if(windowManager==null || !Settings.canDrawOverlays(this))return;
        final int seconds=MindfulPause.seconds(this);
        String name=pkg;
        try{name=getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg,0)).toString();}
        catch(PackageManager.NameNotFoundException ignored){}
        final String label=name;
        FrameLayout shield=new FrameLayout(this);
        shield.setBackgroundColor(0xFF07151C);
        shield.setClickable(true);
        shield.setOnTouchListener((v,event)->true);
        LinearLayout column=new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER);
        column.setPadding(dp(22),dp(24),dp(22),dp(24));
        shield.addView(column,new FrameLayout.LayoutParams(-1,-1));
        TextView intro=label("Before opening "+label,18,0xFFE4F5ED,true);
        column.addView(intro);
        TextView subtitle=label("This is a deliberate interruption. Watch the sand, then decide.",13,0xFFAECBC0,false);
        LinearLayout.LayoutParams sub=new LinearLayout.LayoutParams(-1,-2);sub.topMargin=dp(10);column.addView(subtitle,sub);
        BreathHourglassView glass=new BreathHourglassView(this);
        hourglass=glass;
        int glassSize=Math.max(dp(112),Math.min(dp(250),getResources().getDisplayMetrics().heightPixels/3));
        LinearLayout.LayoutParams glp=new LinearLayout.LayoutParams(glassSize,glassSize);glp.gravity=Gravity.CENTER;glp.topMargin=dp(18);
        column.addView(glass,glp);
        TextView encouragement=label("Breathe in slowly. Breathe out. You have a choice.",16,0xFFB3EFCA,true);
        column.addView(encouragement);
        TextView secondsLeft=label(seconds+"s to decide",13,0xFFABC8BE,false);
        LinearLayout.LayoutParams cl=new LinearLayout.LayoutParams(-1,-2);cl.topMargin=dp(10);column.addView(secondsLeft,cl);
        Button leave=new Button(this);
        leave.setAllCaps(false);leave.setText("Go back to what matters");leave.setTextColor(0xFF102A25);
        leave.setBackground(background(0xFF9BEFBC,16));
        LinearLayout.LayoutParams ll=new LinearLayout.LayoutParams(-1,dp(54));ll.topMargin=dp(26);column.addView(leave,ll);
        Button continueApp=new Button(this);
        continueApp.setAllCaps(false);continueApp.setText("Continue after the pause");continueApp.setTextColor(0xFFAAC1BB);
        continueApp.setBackground(background(0xFF20393F,16));continueApp.setEnabled(false);continueApp.setAlpha(.40f);
        LinearLayout.LayoutParams cc=new LinearLayout.LayoutParams(-1,dp(51));cc.topMargin=dp(10);column.addView(continueApp,cc);
        TextView info=label("No app contents are read. Known UPI apps are excluded.",11,0xFF8BA8A1,false);
        LinearLayout.LayoutParams il=new LinearLayout.LayoutParams(-1,-2);il.topMargin=dp(20);column.addView(info,il);
        WindowManager.LayoutParams params=new WindowManager.LayoutParams(-1,-1,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        try{
            attachAttentionShield(shield,params);overlay=shield;visibleFor=pkg;mindfulOverlay=true;
            final long attachedAt=android.os.SystemClock.elapsedRealtime();
            mindfulGate.begin(pkg,attachedAt,seconds);
            leave.setOnClickListener(v->{continueApp.setEnabled(false);requestHome();});
            continueApp.setOnClickListener(v->{
                if(overlay!=shield||!mindfulOverlay||TaskStore.isBlocking(this)||!MindfulPause.enabled(this)||!MindfulPause.selected(this).contains(pkg))return;
                if(!pkg.equals(foreground())||overlay!=shield)return;
                if(!mindfulGate.grant(pkg,android.os.SystemClock.elapsedRealtime()))return;
                hide();
            });
            mindfulTick=new Runnable(){@Override public void run(){
                if(overlay!=shield)return;
                long elapsed=android.os.SystemClock.elapsedRealtime()-attachedAt;
                float fraction=Math.min(1f,elapsed/(seconds*1000f));
                glass.setProgress(fraction);
                encouragingText(encouragement,fraction);
                int left=Math.max(0,(int)Math.ceil((seconds*1000L-elapsed)/1000d));
                secondsLeft.setText(left==0?"Pause complete. Choose intentionally.":left+" seconds · Breathe gently");
                if(left==0){continueApp.setEnabled(true);continueApp.setAlpha(1f);continueApp.setText("Continue to "+label);return;}
                main.postDelayed(this,170L);
            }};
            main.post(mindfulTick);
        }catch(RuntimeException e){android.util.Log.w("AnchorMindful","Could not show Mindful Pause",e);hide();throw e;}
    }
    /** Long-lived small reminder on the launcher; does not intercept touches. */
    private void showHomeNotice(){
        clearHomeNotice();
        if(windowManager==null || !Settings.canDrawOverlays(this))return;
        TextView text=label("Focus is active · Return to what matters",14,0xFFB5F9D1,true);
        text.setPadding(dp(18),dp(14),dp(18),dp(14));
        GradientDrawable bg=background(0xFF122B30,18);bg.setStroke(dp(1),0xFF75BFA8);
        text.setBackground(bg);
        WindowManager.LayoutParams params=new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT);
        params.gravity=Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL;
        params.y=dp(88);
        try{
            windowManager.addView(text,params);
            homeNotice=text;
            noticeTimeout=()->{clearHomeNotice();};
            main.postDelayed(noticeTimeout,NOTICE_DURATION_MS);
        }catch(RuntimeException ex){android.util.Log.w("AnchorGuard","Home notice unavailable",ex);}
    }
    private void encouragingText(TextView view,float fraction){
        String text=fraction<.25f?"Breathe in slowly...":fraction<.50f?"Relax your shoulders...":
            fraction<.75f?"Breathe out. What's important today?":"You're in control of this moment.";
        if(!text.contentEquals(view.getText()))view.setText(text);
    }
    private void clearHomeNotice(){
        if(noticeTimeout!=null){main.removeCallbacks(noticeTimeout);noticeTimeout=null;}
        if(homeNotice!=null){try{windowManager.removeView(homeNotice);}catch(RuntimeException ignored){}homeNotice=null;}
    }
    private void hide() {
        if (hourglass != null) { hourglass.stop();hourglass=null; }
        if (mindfulTick != null) { main.removeCallbacks(mindfulTick);mindfulTick=null; }
        mindfulOverlay=false;
        if (scheduledReturnHome != null) {
            main.removeCallbacks(scheduledReturnHome);
            scheduledReturnHome = null;
        }
        if (scheduledRetry != null) {
            main.removeCallbacks(scheduledRetry);
            scheduledRetry = null;
        }
        shieldMessage = null;
        if (overlay != null && windowManager != null) {
            try { windowManager.removeView(overlay); } catch (RuntimeException ignored) {}
        }
        overlay=null; visibleFor="";
    }
    @Override public void onDestroy() {
        started=false; lastHeartbeatElapsed=0L; mindfulGate.reset();
        main.removeCallbacks(check); hide();clearHomeNotice();
        FocusWidget.refresh(this);
        super.onDestroy();
    }
}
