package com.anchor.focus;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.*;

/** White/pink/brown noise with non-licensed original ambient textures.
 * Sliders set persistent local mixes; one tap to stop all playback.
 */
public final class AnchorSoundStudioActivity extends Activity {
    private static final int BG=0xFF08151D,WHITE=0xFFE6F4EE,GREEN=0xFF91EDBB;
    private final SeekBar[] sliders=new SeekBar[AnchorSoundMixService.IDS.length];
    private TextView status,timerButton;
    private int sleepMinutes=0;
    private final android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable clock=new Runnable(){public void run(){updateStatus();handler.postDelayed(this,1000);}};
    private final int[] values=new int[AnchorSoundMixService.IDS.length];
    private int d(float x){return (int)(x*getResources().getDisplayMetrics().density+.5f);}
    private TextView label(String s,int sp,int col){TextView x=new TextView(this);x.setText(s);x.setTextSize(sp);x.setTextColor(col);return x;}
    private TextView button(String txt){TextView b=label(txt,14,BG);b.setGravity(Gravity.CENTER);b.setTypeface(null,Typeface.BOLD);
        GradientDrawable gd=new GradientDrawable();gd.setColor(GREEN);gd.setCornerRadius(d(14));b.setBackground(gd);b.setMinHeight(d(49));return b;}
    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(d(20),d(25),d(20),d(36));scroll.addView(root);setContentView(scroll);
        TextView h=label("Sound Studio",29,WHITE);h.setTypeface(null,Typeface.BOLD);root.addView(h);
        TextView desc=label("Clean noise for concentration and sleep. Original sound loops, no ads, no uploads.",13,0xFF94AFA9);
        LinearLayout.LayoutParams dl=new LinearLayout.LayoutParams(-1,-2);dl.topMargin=d(9);dl.bottomMargin=d(19);root.addView(desc,dl);
        sleepMinutes=getPreferences(0).getInt("sleepMinutes",0);
        status=label("Ready to play",14,GREEN);root.addView(status);
        LinearLayout controls=new LinearLayout(this);controls.setOrientation(0);
        TextView play=button("PLAY MIX");controls.addView(play,new LinearLayout.LayoutParams(0,d(49),1));play.setOnClickListener(v->send());
        timerButton=button("Sleep timer");LinearLayout.LayoutParams tl=new LinearLayout.LayoutParams(0,d(49),1);tl.leftMargin=d(8);controls.addView(timerButton,tl);
        timerButton.setOnClickListener(v->chooseTimer());root.addView(controls);updateStatus();
        TextView presets=label("QUICK PRESETS",12,GREEN);root.addView(presets);
        String[] names={"White noise · study","Deep Study","Reading","Calm Rain","Sleep","Ocean","Saved mix"};
        int[][] mix={{42,0,0,0,0,0,0,0},{0,55,10,0,0,0,0,0},{0,37,0,0,0,25,0,0},{0,0,15,52,0,0,0,0},
                     {0,0,35,22,0,0,0,0},{0,0,16,0,65,0,0,0},{0,0,0,0,0,0,0,0}};
        for(int i=0;i<names.length;i++){
            int j=i;TextView btn=button(names[i]+(Commerce.restricted(this)&&i>=2&&i<=5?" · Plus":""));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,d(46));lp.topMargin=d(8);root.addView(btn,lp);
            btn.setOnClickListener(v->{if(j>=2&&j<=5&&Commerce.restricted(this)){startActivity(new Intent(this,AnchorProActivity.class));return;}if(j<6){System.arraycopy(mix[j],0,values,0,values.length);refresh();}
                else for(int k=0;k<values.length;k++)values[k]=getPreferences(0).getInt("s"+k,0);
                refresh();send();});
        }
        TextView mixing=label("MIX YOUR OWN · VOLUME",12,GREEN);LinearLayout.LayoutParams ml=new LinearLayout.LayoutParams(-1,-2);
        ml.topMargin=d(28);root.addView(mixing,ml);
        for(int i=0;i<sliders.length;i++){
            int idx=i;values[i]=getPreferences(0).getInt("s"+i,0);
            TextView title=label(AnchorSoundMixService.LABELS[i],15,WHITE);
            LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.topMargin=d(16);root.addView(title,rp);
            SeekBar seek=new SeekBar(this);seek.setMax(100);seek.setProgress(values[i]);
            seek.setProgressTintList(android.content.res.ColorStateList.valueOf(GREEN));root.addView(seek);sliders[i]=seek;
            seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                @Override public void onProgressChanged(SeekBar sb,int value,boolean user){if(user)values[idx]=value;}
                @Override public void onStartTrackingTouch(SeekBar sb){}
                @Override public void onStopTrackingTouch(SeekBar sb){send();}
            });
        }
        TextView stop=button("STOP ALL SOUNDS");LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,d(49));sp.topMargin=d(22);root.addView(stop,sp);
        stop.setOnClickListener(v->{AnchorSoundMixService.stop(this);updateStatus();});
        TextView foot=label("Best with headphones at low volume. These are generated noise textures, not real field recordings.",12,0xFF8DA3A3);
        LinearLayout.LayoutParams fp=new LinearLayout.LayoutParams(-1,-2);fp.topMargin=d(16);root.addView(foot,fp);
    }
    private void refresh(){for(int i=0;i<values.length;i++)if(sliders[i]!=null)sliders[i].setProgress(values[i]);}
    private void send(){boolean active=false;android.content.SharedPreferences.Editor e=getPreferences(0).edit();
        for(int i=0;i<values.length;i++){e.putInt("s"+i,values[i]);if(values[i]>0)active=true;}e.apply();
        if(active)AnchorSoundMixService.mix(this,values,sleepMinutes);else AnchorSoundMixService.stop(this);updateStatus();}
    private void chooseTimer(){String[] labels={"Off","15 minutes","30 minutes","45 minutes","60 minutes","90 minutes","120 minutes"};int[] durations={0,15,30,45,60,90,120};
        int selected=0;for(int i=0;i<durations.length;i++)if(durations[i]==sleepMinutes)selected=i;
        new android.app.AlertDialog.Builder(this).setTitle("Stop sound after").setSingleChoiceItems(labels,selected,(dialog,index)->{
            sleepMinutes=durations[index];getPreferences(0).edit().putInt("sleepMinutes",sleepMinutes).apply();
            AnchorSoundMixService.timer(this,sleepMinutes);updateStatus();dialog.dismiss();}).setNegativeButton("Cancel",null).show();}
    private void updateStatus(){if(status==null)return;long left=AnchorSoundMixService.remainingMs();
        String play=AnchorSoundMixService.isActive()?(AnchorSoundMixService.isAudible()?"Playing":"Audio paused by system"):"Stopped · mix saved";
        if(AnchorSoundMixService.isActive()&&left>=0)play+=String.format(java.util.Locale.US," · %d:%02d left",(left+999)/60000,((left+999)/1000)%60);
        status.setText(play);if(timerButton!=null)timerButton.setText(sleepMinutes==0?"Timer off":"Timer · "+sleepMinutes+"m");}
    @Override protected void onResume(){super.onResume();handler.removeCallbacks(clock);handler.post(clock);}
    @Override protected void onPause(){handler.removeCallbacks(clock);super.onPause();}
}
