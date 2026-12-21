package com.anchor.focus;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Preview one animation at a time, avoiding many offscreen renderers draining the battery. */
public final class AnchorThemeChooserActivity extends Activity {
    private static final int BG=0xFF07151B,FG=0xFFE8FAF2,MINT=0xFF9BEFBC,SOFT=0xFF9DB7B7;
    private static final String[] SUB={"Growing liquid veins","Glowing snow and drifting flakes", "Soft metallic reflections", "Pulsing pixel grid", "Kinetic polygon motion", "Layered ocean waves", "Neon circuits and energy trails", "Rotating concentric energy rings", "Folding paper sculptures", "Moving corona and orbiting lights", "Breathing, luminous shapes"};
    private int selectedTheme;
    private TextView state,apply;
    private AnchorThemeView preview;
    private int d(float x){return (int)(x*getResources().getDisplayMetrics().density+.5f);}
    private TextView text(String s,int sp,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(color);return t;}
    private GradientDrawable panel(){GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xFF1D3941,0xFF0C252D});g.setCornerRadius(d(18));g.setStroke(d(1),0xFF365761);return g;}
    @Override public void onCreate(Bundle saved){super.onCreate(saved);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        selectedTheme=AnchorThemeView.current(this);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);
        LinearLayout content=new LinearLayout(this);content.setOrientation(1);content.setPadding(d(18),d(16),d(18),d(40));scroll.addView(content);
        TextView home=text("◉ ANCHOR",14,MINT);home.setGravity(Gravity.CENTER_VERTICAL);
        home.setBackground(panel());home.setPadding(d(16),0,d(16),0);home.setMinHeight(d(48));content.addView(home);
        home.setOnClickListener(v->home());gap(content,18);
        TextView title=text("Animated themes",28,FG);title.setTypeface(null,Typeface.BOLD);content.addView(title);
        gap(content,5);content.addView(text("Tap any theme to preview. Apply only when you are happy with it.",13,SOFT));gap(content,18);
        FrameLayout hero=new FrameLayout(this);hero.setBackground(panel());hero.setClipToOutline(true);
        preview=new AnchorThemeView(this);preview.setPreviewMode(selectedTheme);
        hero.addView(preview,new FrameLayout.LayoutParams(-1,-1));
        TextView live=text("  LIVE ANIMATED PREVIEW",12,MINT);live.setGravity(Gravity.BOTTOM|Gravity.START);
        FrameLayout.LayoutParams lb=new FrameLayout.LayoutParams(-1,d(34),Gravity.BOTTOM);lb.leftMargin=d(12);lb.bottomMargin=d(13);
        hero.addView(live,lb);content.addView(hero,new LinearLayout.LayoutParams(-1,d(220)));gap(content,14);
        state=text("",13,MINT);content.addView(state);gap(content,10);
        apply=text("Apply selected theme",16,BG);apply.setTypeface(null,Typeface.BOLD);apply.setGravity(Gravity.CENTER);apply.setMinHeight(d(52));
        GradientDrawable mint=new GradientDrawable();mint.setColor(MINT);mint.setCornerRadius(d(16));apply.setBackground(mint);
        content.addView(apply);apply.setOnClickListener(v->{
            if(selectedTheme>=3&&Commerce.restricted(this)){startActivity(new Intent(this,AnchorProActivity.class));return;}
            AnchorThemeView.choose(this,selectedTheme);finish();
        });gap(content,15);
        TextView library=text("THEME LIBRARY",12,SOFT);library.setLetterSpacing(.16f);content.addView(library);gap(content,6);
        String[] names=new String[AnchorThemeView.NAMES.length+1];names[0]="None · original theme";
        System.arraycopy(AnchorThemeView.NAMES,0,names,1,AnchorThemeView.NAMES.length);
        for(int i=0;i<names.length;i++){
            final int mode=i-1;
            LinearLayout choice=new LinearLayout(this);choice.setOrientation(1);choice.setPadding(d(16),d(10),d(16),d(10));choice.setBackground(panel());
            String label=names[i]+(Commerce.restricted(this)&&mode>=3?"  · Pro":"");
            TextView name=text(label,16,FG);name.setTypeface(null,Typeface.BOLD);choice.addView(name);
            TextView sub=text(mode<0?"Default Anchor atmosphere":SUB[mode],12,SOFT);choice.addView(sub);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,d(67));lp.topMargin=d(8);content.addView(choice,lp);
            choice.setOnClickListener(v->{selectedTheme=mode;preview.setPreviewMode(mode);
                state.setText("Previewing: "+names[mode+1]);apply.setText(mode>=3&&Commerce.restricted(this)?"Unlock theme with Pro":"Apply selected theme");
                preview.setAlpha(.5f);preview.animate().alpha(1f).setDuration(200).start();});
        }
        state.setText("Previewing: "+names[Math.max(0,Math.min(names.length-1,selectedTheme+1))]);
        setContentView(scroll);
    }
    private void gap(LinearLayout root,int height){root.addView(new android.view.View(this),new LinearLayout.LayoutParams(1,d(height)));}
    private void home(){Intent i=new Intent(this,MainActivity.class);i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        i.putExtra(MainActivity.EXTRA_OPEN_HOME,true);startActivity(i);finish();}
}
