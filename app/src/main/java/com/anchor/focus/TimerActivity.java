package com.anchor.focus;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.text.InputType;
import android.graphics.drawable.GradientDrawable;
import java.util.Locale;

/** Stopwatch + independent countdown; deliberately separate from Focus Points economy. */
public final class TimerActivity extends Activity {
    private static final int BG=0xFF0C1419,PANEL=0xFF17262D,MINT=0xFF9BEFBC,TXT=0xFFE9F6EF,MUTED=0xFF94AAA5;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private TextView clock,status,primary,mode;
    private Dial dial;
    private AmbientMotionView atmosphere;
    private int chosen=25;
    private boolean alive=false;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
    private TextView label(String v,int sp,int color){TextView t=new TextView(this);t.setText(v);t.setTextSize(sp);t.setTextColor(color);t.setGravity(Gravity.CENTER);return t;}
    private GradientDrawable bg(int c,int r){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(r));return d;}
    private TextView button(String text,boolean light){TextView t=label(text,15,light?BG:TXT);
        t.setBackground(bg(light?MINT:PANEL,18));t.setMinHeight(dp(54));t.setPadding(dp(12),dp(8),dp(12),dp(8));
        AnchorMotion.touch(t);return t;}
    private final Runnable tick=new Runnable(){@Override public void run(){
        if(!alive)return;
        if(TimerStore.settle(TimerActivity.this)){
            // If the app is open and an inexact alarm is late, still complete once.
            TimerAlarmReceiver.postCompletion(TimerActivity.this);
        }
        update();handler.postDelayed(this,300);
    }};
    @Override public void onCreate(Bundle b){super.onCreate(b);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        LinearLayout root=col();root.setPadding(dp(20),dp(22),dp(20),dp(30));root.setBackgroundColor(Color.TRANSPARENT);
        TextView back=label("‹  BACK TO ANCHOR",14,MINT);back.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);
        root.addView(back,new LinearLayout.LayoutParams(-1,dp(45)));back.setOnClickListener(v->finish());
        TextView title=label("Your time, in your hands.",26,TXT);title.setGravity(Gravity.LEFT);
        root.addView(title);root.addView(label("Count down or track time without earning game points.",13,MUTED));
        // Timer is intentionally minimal. Animation lives in the responsive dial.
        View space=new View(this);root.addView(space,new LinearLayout.LayoutParams(-1,dp(26)));
        mode=button("COUNTDOWN  ·  TAP TO SWITCH TO STOPWATCH",false);root.addView(mode);
        mode.setOnClickListener(v->{
            if(TimerStore.COUNTDOWN.equals(TimerStore.type(this))){TimerStore.beginStopwatch(this);TimerStore.pause(this);}
            else TimerStore.prepareCountdown(this,chosen);
            update();
        });
        dial=new Dial();root.addView(dial,new LinearLayout.LayoutParams(-1,dp(300)));
        clock=label("25:00",58,TXT);root.addView(clock);
        status=label("READY",13,MUTED);root.addView(status);
        LinearLayout presets=new LinearLayout(this);presets.setOrientation(0);presets.setPadding(0,dp(22),0,dp(10));
        for(int m:new int[]{5,15,25,45,60,90}){
            TextView chip=label(m+"m",12,TXT);chip.setBackground(bg(PANEL,12));
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(43),1);p.setMargins(dp(2),0,dp(2),0);
            presets.addView(chip,p);chip.setOnClickListener(v->{chosen=m;TimerStore.prepareCountdown(this,m);update();});
        }
        root.addView(presets);
        TextView custom=button("CUSTOM COUNTDOWN",false);root.addView(custom);
        custom.setOnClickListener(v->{EditText field=new EditText(this);field.setHint("Minutes (1–240)");field.setInputType(InputType.TYPE_CLASS_NUMBER);
            new android.app.AlertDialog.Builder(this).setTitle("Custom timer").setView(field)
              .setPositiveButton("Set",(d,w)->{
                  try{chosen=Math.max(1,Math.min(240,Integer.parseInt(field.getText().toString().trim())));
                      TimerStore.prepareCountdown(this,chosen);update();
                  }catch(NumberFormatException e){Toast.makeText(this,"Enter a number of minutes",Toast.LENGTH_SHORT).show();}
              }).setNegativeButton("Cancel",null).show();});
        View spacer=new View(this);root.addView(spacer,new LinearLayout.LayoutParams(-1,0,1));
        primary=button("▶  START",true);root.addView(primary);
        primary.setOnClickListener(v->{
            if(TimerStore.running(this))TimerStore.pause(this);
            else if(TimerStore.COUNTDOWN.equals(TimerStore.type(this))){
                if(TimerStore.remaining(this)==0)
                    TimerStore.beginCountdown(this,chosen);
                else TimerStore.resume(this);
            }else TimerStore.resume(this);
            if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},901);
            update();
        });
        TextView reset=button("↺  RESET",false);LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,dp(54));
        params.topMargin=dp(10);root.addView(reset,params);
        reset.setOnClickListener(v->{if(TimerStore.STOPWATCH.equals(TimerStore.type(this))){TimerStore.beginStopwatch(this);TimerStore.pause(this);}
            else TimerStore.prepareCountdown(this,chosen);update();});
        root.addView(label("System battery settings may delay background alerts. Test before relying on a timer.",12,MUTED));
        android.widget.ScrollView scroll=new android.widget.ScrollView(this);
        scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(root);
        android.widget.FrameLayout frame=new android.widget.FrameLayout(this);
        atmosphere=new AmbientMotionView(this);atmosphere.setMode(4);
        frame.addView(atmosphere,new android.widget.FrameLayout.LayoutParams(-1,-1));
        frame.addView(scroll,new android.widget.FrameLayout.LayoutParams(-1,-1));
        setContentView(frame);AnchorMotion.enter(dial,25);update();
    }
    @Override protected void onResume(){super.onResume();alive=true;
        if(atmosphere!=null)atmosphere.resume();handler.post(tick);}
    @Override protected void onPause(){alive=false;handler.removeCallbacks(tick);
        if(atmosphere!=null)atmosphere.pause();super.onPause();}
    private void update(){
        if(clock==null)return;
        boolean stopwatch=TimerStore.STOPWATCH.equals(TimerStore.type(this));
        boolean running=TimerStore.running(this);
        long ms=stopwatch?TimerStore.elapsed(this):TimerStore.remaining(this);
        
        long seconds=(ms+(!stopwatch?999:0))/1000;
        clock.setText(String.format(Locale.US,"%02d:%02d:%02d",seconds/3600,(seconds/60)%60,seconds%60));
        status.setText(running?"IN PROGRESS":stopwatch||ms>0?"PAUSED / READY":"COMPLETE");
        mode.setText(stopwatch?"STOPWATCH  ·  TAP TO SWITCH TO COUNTDOWN":"COUNTDOWN  ·  TAP TO SWITCH TO STOPWATCH");
        primary.setText(running?"Ⅱ  PAUSE":stopwatch?"▶  RESUME STOPWATCH":"▶  START / RESUME");
        if(dial!=null)dial.invalidate();
    }
    private final class Dial extends View{
        private final Paint p=new Paint(3);
        Dial(){super(TimerActivity.this);}
        @Override protected void onDraw(Canvas c){super.onDraw(c);
            float cx=getWidth()/2f,cy=getHeight()/2f,r=Math.min(getWidth(),getHeight())*.37f;
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(13));p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(0xFF2A3F44);c.drawCircle(cx,cy,r,p);
            float fraction=TimerStore.STOPWATCH.equals(TimerStore.type(TimerActivity.this))?
                (TimerStore.elapsed(TimerActivity.this)%60_000L)/60000f:
                (TimerStore.remaining(TimerActivity.this)/(float)Math.max(60_000L,chosen*60_000L));
            p.setColor(MINT);RectF oval=new RectF(cx-r,cy-r,cx+r,cy+r);
            c.drawArc(oval,-90,Math.min(360,Math.max(0,360*fraction)),false,p);
            p.setStyle(Paint.Style.FILL);
        }
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
        super.onRequestPermissionsResult(code,permissions,results);
        NotificationAccess.onResult(this,code,permissions,results);
    }
}
