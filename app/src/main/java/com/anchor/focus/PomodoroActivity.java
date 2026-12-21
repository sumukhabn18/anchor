package com.anchor.focus;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Locale;

/** Structured work/break sequences; productive work reuses the existing Focus timer and earned-credit path. */
public final class PomodoroActivity extends Activity {
    private static final String PREF="anchor_pomodoro_v32";
    private static final int IDLE=0,WORK=1,BREAK_READY=2,BREAK=3,WORK_READY=4;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private LinearLayout page;private TextView timerLabel,status;
    private SharedPreferences prefs(){return getSharedPreferences(PREF,MODE_PRIVATE);}
    private int dp(int x){return (int)(x*getResources().getDisplayMetrics().density+.5f);}
    private GradientDrawable bg(int color){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(15));return d;}
    private TextView txt(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);return t;}
    private Button btn(String s){Button b=new Button(this);b.setAllCaps(false);b.setText(s);b.setBackground(bg(0xFF9BEFBC));b.setTextColor(0xFF102824);return b;}
    private void space(int v){View x=new View(this);page.addView(x,new LinearLayout.LayoutParams(1,dp(v)));}
    private int value(String name,int def){return prefs().getInt(name,def);}
    private int stage(){return value("stage",IDLE);}
    private PomodoroPlan plan(){PomodoroPlan p=PomodoroPlan.preset(value("preset",0));
        return new PomodoroPlan(p.name,value("work",p.focus),value("short",p.shortBreak),value("long",p.longBreak),value("cycle",p.cycles));}
    @Override protected void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(0xFF0A141B);getWindow().setNavigationBarColor(0xFF0A141B);show();}
    @Override protected void onResume(){super.onResume();handler.post(tick);}
    @Override protected void onPause(){handler.removeCallbacks(tick);super.onPause();}
    private final Runnable tick=new Runnable(){@Override public void run(){
        int st=stage();long now=System.currentTimeMillis();
        if(st==WORK){
            boolean working=TaskStore.isFocusing(PomodoroActivity.this);
            if(!working){
                long before=prefs().getLong("creditBefore",-1);
                PomodoroPlan p=plan();
                // Credit is posted only when a session actually completes.
                if(before>=0 && TaskStore.creditedMinutes(PomodoroActivity.this)-before>=p.focus){
                    int completed=value("done",0)+1;
                    prefs().edit().putInt("done",completed).putInt("stage",BREAK_READY).apply();
                }else prefs().edit().putInt("stage",IDLE).apply();
                show();
            } else if(timerLabel!=null){
                long left=TaskStore.remainingMs(PomodoroActivity.this);
                timerLabel.setText(TaskStore.isPaused(PomodoroActivity.this)?"Paused":format(left));
            }
        }else if(st==BREAK){
            long left=prefs().getLong("breakUntil",0)-now;
            if(left<=0){PomodoroBreakReceiver.cancel(PomodoroActivity.this);prefs().edit().putInt("stage",WORK_READY).apply();show();}
            else if(timerLabel!=null)timerLabel.setText(format(left));
        }
        handler.postDelayed(this,500);
    }};
    private static String format(long ms){long t=Math.max(0,(ms+999)/1000);return String.format(Locale.US,"%02d:%02d",t/60,t%60);}
    private void show(){
        ScrollView sc=new ScrollView(this);sc.setBackgroundColor(0xFF0A141B);
        page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);page.setPadding(dp(20),dp(20),dp(20),dp(30));sc.addView(page);
        TextView back=txt("‹  Back to Focus",14,0xFF9BEFBC);page.addView(back);back.setOnClickListener(v->finish());space(17);
        TextView heading=txt("Pomodoro Studio",29,0xFFE8F8F0);heading.setTypeface(Typeface.DEFAULT,Typeface.BOLD);page.addView(heading);
        space(5);page.addView(txt("Work deliberately. Recover fully. Repeat.",13,0xFFA7C4B9));space(18);
        LinearLayout presets=new LinearLayout(this);presets.setOrientation(LinearLayout.VERTICAL);page.addView(presets);
        String[] names={"Classic 25 / 5","Deep 50 / 10","Ultradian 90 / 20","Custom"};
        int st=stage();int sel=value("preset",0);
        for(int row=0;row<2;row++){
            LinearLayout r=new LinearLayout(this);presets.addView(r);
            for(int idx=row*2;idx<Math.min(row*2+2,names.length);idx++){
                final int k=idx;Button b=btn(names[idx]);
                b.setBackground(bg(sel==idx?0xFF9BEFBC:0xFF1D3439));b.setTextColor(sel==idx?0xFF11302B:0xFFB6D9CB);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(49),1);lp.setMargins(0,0,dp(7),dp(7));r.addView(b,lp);
                b.setEnabled(st==IDLE||st==WORK_READY||st==BREAK_READY);
                b.setOnClickListener(v->{
                    SharedPreferences.Editor e=prefs().edit().putInt("preset",k);
                    if(k!=3){PomodoroPlan p=PomodoroPlan.preset(k);e.putInt("work",p.focus).putInt("short",p.shortBreak)
                        .putInt("long",p.longBreak).putInt("cycle",p.cycles);}
                    e.apply();show();
                });
            }
        }
        space(9);PomodoroPlan p=plan();
        Button customize=btn("Adjust work / short break / long break / cycle");
        customize.setBackground(bg(0xFF20373D));customize.setTextColor(0xFFE8F8F0);page.addView(customize);
        customize.setEnabled(st==IDLE||st==WORK_READY||st==BREAK_READY);
        customize.setOnClickListener(v->editPlan());space(20);
        TextView cycle=txt("Completed work rounds: "+value("done",0)+"    ·    Long break every "+p.cycles,13,0xFF9BEFBC);page.addView(cycle);space(8);
        String current=st==WORK?"FOCUS IN PROGRESS":st==BREAK?"REST IN PROGRESS":st==BREAK_READY?"WORK COMPLETE":st==WORK_READY?"BREAK COMPLETE":"READY";
        status=txt(current,13,0xFFB3CCC4);status.setGravity(Gravity.CENTER);page.addView(status);space(9);
        timerLabel=txt(st==WORK?format(TaskStore.remainingMs(this)):st==BREAK?format(prefs().getLong("breakUntil",0)-System.currentTimeMillis()):String.format(Locale.US,"%02d:00",p.focus),52,0xFF9BEFBC);
        timerLabel.setGravity(Gravity.CENTER);timerLabel.setTypeface(Typeface.DEFAULT,Typeface.BOLD);page.addView(timerLabel);space(8);
        String detail="Work "+p.focus+"m  ·  Short rest "+p.shortBreak+"m  ·  Long rest "+p.longBreak+"m";
        TextView d=txt(detail,12,0xFF99B1AA);d.setGravity(Gravity.CENTER);page.addView(d);space(20);
        if(st==IDLE||st==WORK_READY){Button start=btn("▶ Start focused work");page.addView(start);start.setOnClickListener(v->startWork());}
        else if(st==WORK){
            Button pause=btn(TaskStore.isPaused(this)?"Resume work":"Pause work");page.addView(pause);
            pause.setOnClickListener(v->{if(TaskStore.isPaused(this)){TaskStore.resumeFocus(this);FocusGuardService.start(this);}
                else{TaskStore.pauseFocus(this);FocusGuardService.stop(this);}show();});space(8);
            Button stop=btn("End round without points");stop.setBackground(bg(0xFF20373D));stop.setTextColor(0xFFE8F8F0);page.addView(stop);
            stop.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("End the round?")
                .setMessage("Only completed Focus rounds earn Essence.").setNegativeButton("Keep going",null)
                .setPositiveButton("End",(a,b)->{TaskStore.stopFocus(this);FocusGuardService.stop(this);prefs().edit().putInt("stage",IDLE).apply();show();}).show());
        }else if(st==BREAK_READY){
            int rest=p.breakMinutes(value("done",0));Button start=btn("Start "+rest+" minute "+(p.isLongBreak(value("done",0))?"long":"short")+" break");page.addView(start);
            start.setOnClickListener(v->{long due=System.currentTimeMillis()+rest*60000L;
                prefs().edit().putLong("breakUntil",due).putInt("stage",BREAK).apply();
                PomodoroBreakReceiver.schedule(this,due);show();});
            space(8);Button skip=btn("Skip break");skip.setBackground(bg(0xFF20373D));skip.setTextColor(0xFFE8F8F0);page.addView(skip);
            skip.setOnClickListener(v->{PomodoroBreakReceiver.cancel(this);prefs().edit().putInt("stage",WORK_READY).apply();show();});
        }else if(st==BREAK){Button skip=btn("Finish break early");page.addView(skip);skip.setOnClickListener(v->{PomodoroBreakReceiver.cancel(this);prefs().edit().putInt("stage",WORK_READY).apply();show();});}
        space(18);page.addView(txt("Work sessions use Anchor's normal Focus timer and Essence rewards. Breaks never earn Essence. Android may delay notifications when the device is sleeping.",12,0xFF829C95));
        setContentView(sc);
    }
    private void startWork(){
        if(!FocusGuardService.ready(this)){
            new AlertDialog.Builder(this).setTitle("App blocking not available")
                .setMessage("This Pomodoro round can still earn points, but selected apps won't be blocked until you enable Usage Access and Display over other apps in Anchor Focus settings. Payment apps may reject overlay permissions on some phones.")
                .setPositiveButton("Start timer only",(d,w)->startWorkTimer())
                .setNegativeButton("Cancel",null).show();
            return;
        }
        startWorkTimer();
    }
    private void startWorkTimer(){
        if(TaskStore.isFocusing(this)){new AlertDialog.Builder(this).setMessage("A Focus session is already running. End or complete it before starting another Pomodoro round.")
                .setPositiveButton("OK",null).show();return;}
        PomodoroPlan p=plan();
        long before=TaskStore.creditedMinutes(this);
        prefs().edit().putLong("creditBefore",before).putInt("stage",WORK).apply();
        TaskStore.startFocus(this,p.focus);
        FocusGuardService.start(this);show();
    }
    private void editPlan(){
        String[] names={"Focus (minutes)","Short break (minutes)","Long break (minutes)","Rounds per long break"};
        PomodoroPlan p=plan();int[] current={p.focus,p.shortBreak,p.longBreak,p.cycles};int[] max={240,60,90,8};
        LinearLayout fields=new LinearLayout(this);fields.setOrientation(LinearLayout.VERTICAL);fields.setPadding(dp(22),dp(4),dp(22),0);
        NumberPicker[] controls=new NumberPicker[4];
        for(int i=0;i<4;i++){fields.addView(txt(names[i],13,0xFF1C3734));NumberPicker picker=new NumberPicker(this);
            picker.setMinValue(i==3?2:1);picker.setMaxValue(max[i]);picker.setValue(current[i]);picker.setWrapSelectorWheel(false);fields.addView(picker);controls[i]=picker;}
        new AlertDialog.Builder(this).setTitle("Custom Pomodoro").setView(fields)
            .setNegativeButton("Cancel",null).setPositiveButton("Save",(a,b)->{
                prefs().edit().putInt("preset",3).putInt("work",controls[0].getValue()).putInt("short",controls[1].getValue())
                    .putInt("long",controls[2].getValue()).putInt("cycle",controls[3].getValue()).apply();show();
            }).show();
    }
}
