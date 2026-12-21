package com.anchor.focus;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Collections;
import java.util.Locale;

/** Twelve-realm campaign. A completed realm automatically opens the next.
 * Previous island data remains stored for update and backup compatibility, but is not rendered.
 */
public final class LivingWorldActivity extends Activity {
    private static final int ICE=0xFFF0F8F3,MINT=0xFF9FF1D2,GOLD=0xFFF6D49E,
        SECONDARY=0xFFB7D2D1,INK=0xFF10262B;
    private LivingWorldView world;
    private RealmFilamentView realmScene;
    private RealmParticlesView particles;
    private WorldAmbientAudio ambience;
    private int selectedRealm;
    private boolean reducedMotion=false;
    private boolean evening=false;
    private int lightMode=0;
    private boolean wantNight(){return lightMode==0?RealmFilamentView.clockNight():lightMode==2;}
    private static final String[] LIGHT_NAMES={"Follow local time","Daylight","Moonlight"};
    private boolean bakedLighting=true;
    private TextView realmName,subtitle,realmCounter,pointsLabel,goalLabel,buildButton,completion,economyLabel;
    private ProgressBar progress;
    private FrameLayout root;
    private View topShadeView,bottomShadeView;
    private LinearLayout bottomUi;
    private TextView worldInstructions,viewModeButton;
    private boolean immersiveWorld=false;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().setNavigationBarColor(0xFF09151F);
        reducedMotion=getPreferences(0).getBoolean("reducedMotion",false)||!AnchorMotion.allowed(this);
        // Lighting: 0 follows local time (default), 1 daylight, 2 moonlight. Migrates the old boolean.
        lightMode=getPreferences(0).getInt("lightMode",getPreferences(0).getBoolean("evening",false)?2:0);
        evening=wantNight();
        bakedLighting=getPreferences(0).getBoolean("bakedLightingV36",true);
        selectedRealm=RealmGameStore.current(this);
        int[] levels=RealmGameStore.levels(this);
        world=new LivingWorldView(this,selectedRealm,levels[selectedRealm],RealmDecorStore.get(this,selectedRealm));
        world.reduceMotion(reducedMotion);if(evening&&!world.isEvening())world.toggleEvening();
        world.setRenderErrorListener(message->{
            if(isFinishing()||isDestroyed())return;
            new AlertDialog.Builder(this).setTitle("3D graphics unavailable")
                .setMessage("Your realm progress and focus points are safe. The graphics driver rejected this scene.\n\n"+message)
                .setPositiveButton("Return to Anchor",(d,w)->finish()).show();
        });
        ambience=new WorldAmbientAudio(this);
        root=new FrameLayout(this);
        root.addView(world,new FrameLayout.LayoutParams(-1,-1));
        View topShade=new View(this);topShade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xE907171F,0xB30B2230,0x00132231}));
        root.addView(topShade,new FrameLayout.LayoutParams(-1,dp(166),Gravity.TOP));
        topShadeView=topShade;
        View bottomShade=new View(this);bottomShade.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
            new int[]{0xFA07141B,0xE8081B27,0x00132231}));
        root.addView(bottomShade,new FrameLayout.LayoutParams(-1,dp(244),Gravity.BOTTOM));
        bottomShadeView=bottomShade;

        LinearLayout top=column();top.setPadding(dp(15),dp(10),dp(15),0);
        LinearLayout bar=row();
        TextView back=button("‹",24,true);
        bar.addView(back,new LinearLayout.LayoutParams(dp(46),dp(45)));
        back.setOnClickListener(v->openAnchorHome());
        TextView word=text("A N C H O R   /   R E A L M S",11,MINT,true);
        word.setGravity(Gravity.CENTER);
        word.setContentDescription("Return to Anchor Home");
        word.setClickable(true);
        word.setOnClickListener(v->openAnchorHome());
        bar.addView(word,new LinearLayout.LayoutParams(0,dp(45),1));
        viewModeButton=button("VIEW",11,true);
        bar.addView(viewModeButton,new LinearLayout.LayoutParams(dp(54),dp(45)));
        viewModeButton.setOnClickListener(v->toggleImmersiveWorld());
        TextView settings=button("⚙",18,true);
        LinearLayout.LayoutParams settingsLp=new LinearLayout.LayoutParams(dp(46),dp(45));
        settingsLp.leftMargin=dp(5);
        bar.addView(settings,settingsLp);
        settings.setOnClickListener(v->settings());
        top.addView(bar);
        realmCounter=text("",12,GOLD,true);realmCounter.setLetterSpacing(.13f);
        top.addView(realmCounter);spacer(top,5);
        realmName=text("Sakura Sanctuary",27,ICE,true);top.addView(realmName);
        subtitle=text("Japanese gardens and lantern-lit shrines",13,SECONDARY,false);
        top.addView(subtitle);spacer(top,13);
        worldInstructions=text("DRAG TO ORBIT  ·  PINCH TO ZOOM",11,MINT,true);
        top.addView(worldInstructions);
        root.addView(top,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));
        if(!reducedMotion){top.setAlpha(0);top.setTranslationY(-dp(25));
        top.animate().alpha(1).translationY(0).setDuration(580).start();}

        LinearLayout bottom=column();bottom.setPadding(dp(15),0,dp(15),dp(10));
        bottomUi=bottom;
        LinearLayout wallets=row();
        pointsLabel=text("✦ 0 ESSENCE",17,GOLD,true);
        wallets.addView(pointsLabel,new LinearLayout.LayoutParams(0,-2,1));
        completion=text("",12,MINT,true);wallets.addView(completion);
        bottom.addView(wallets);spacer(bottom,8);
        economyLabel=text("10 Essence per eligible focus minute",11,SECONDARY,false);
        bottom.addView(economyLabel);spacer(bottom,8);
        goalLabel=text("Prepare the land",15,ICE,true);bottom.addView(goalLabel);spacer(bottom,9);
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        progress.setMax(RealmCatalog.STAGES);
        progress.setProgressTintList(ColorStateList.valueOf(MINT));
        progress.setProgressBackgroundTintList(ColorStateList.valueOf(0x77517D83));
        bottom.addView(progress,new LinearLayout.LayoutParams(-1,dp(7)));spacer(bottom,8);
        buildButton=button("BUILD NEXT UPGRADE",16,false);
        bottom.addView(buildButton,new LinearLayout.LayoutParams(-1,dp(50)));
        AnchorMotion.touch(buildButton);buildButton.setOnClickListener(v->tryUpgrade());
        spacer(bottom,8);
        LinearLayout controls=row();
        TextView gallery=button("YOUR REALMS",12,true);
        controls.addView(gallery,new LinearLayout.LayoutParams(0,dp(45),1));
        gallery.setOnClickListener(v->realmList());
        TextView focus=button("EARN IN FOCUS →",12,true);
        LinearLayout.LayoutParams fp=new LinearLayout.LayoutParams(0,dp(45),1);fp.leftMargin=dp(9);
        controls.addView(focus,fp);focus.setOnClickListener(v->openFocus());
        bottom.addView(controls);spacer(bottom,6);
        TextView caption=text("Finish all 12 districts to open the next world. No paid shortcuts.",11,SECONDARY,false);
        caption.setGravity(Gravity.CENTER);bottom.addView(caption);
        root.addView(bottom,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
        if(!reducedMotion){bottom.setAlpha(0);bottom.setTranslationY(dp(28));
        bottom.animate().alpha(1).translationY(0).setDuration(580).start();}
        setContentView(root);
        showRealmScene(selectedRealm,levels[selectedRealm]);
        refresh();
    }
    private void openAnchorHome(){
        Intent home=new Intent(this,MainActivity.class);
        home.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        home.putExtra(MainActivity.EXTRA_OPEN_HOME,true);
        startActivity(home);finish();
    }
    private void refresh(){
        int[] levels=RealmGameStore.levels(this);
        int level=levels[selectedRealm];int active=RealmGameStore.current(this);
        realmCounter.setText(String.format(Locale.US,"REALM %02d / %02d",selectedRealm+1,RealmCatalog.COUNT));
        realmName.setText(RealmCatalog.NAMES[selectedRealm]);
        subtitle.setText(RealmCatalog.SUBTITLES[selectedRealm]);
        pointsLabel.setText("✦ "+String.format(Locale.US,"%,d",RealmGameStore.balance(this))+" ESSENCE");
        completion.setText(RealmGameStore.completed(this)+" / "+RealmCatalog.COUNT+" WORLDS");
        progress.setProgress(level);
        if(level==RealmCatalog.STAGES){
            goalLabel.setText("✓ ALL "+RealmCatalog.STAGES+" DISTRICTS COMPLETE");
            buildButton.setText(selectedRealm==active && RealmGameStore.completed(this)==RealmCatalog.COUNT?
                "ALL REALMS COMPLETED":"RETURN TO CURRENT REALM");
        }else{
            int cost=RealmCatalog.cost(selectedRealm,level);
            goalLabel.setText(String.format(Locale.US,"DISTRICT %d / %d  ·  %s",level+1,RealmCatalog.STAGES,RealmCatalog.stageName(selectedRealm,level)));
            buildButton.setText(String.format(Locale.US,"✦  BUILD UPGRADE  ·  %,d",cost));
        }
        int squareMeters=RealmCatalog.developedArea(level);
        String areaInfo=String.format(Locale.US,"%,d m² developed",squareMeters);
        if(level<RealmCatalog.STAGES){
            int cost=RealmCatalog.cost(selectedRealm,level);
            int minutes=(int)Math.ceil(Math.max(0,cost-RealmGameStore.balance(this))/(double)RealmCatalog.POINTS_PER_MINUTE);
            areaInfo+=String.format(Locale.US,"  ·  +%,d m² next  ·  %d min to afford",RealmCatalog.areaGain(level),minutes);
        }
        economyLabel.setText("10 Essence/min = 600/hour  ·  "+areaInfo);
        if(ambience!=null)ambience.update(Collections.<String>emptySet(),Math.min(3,selectedRealm/2),
            WorldGameStore.musicEnabled(this)&&!AnchorSoundMixService.isActive());
    }
    private void tryUpgrade(){
        int[] before=RealmGameStore.levels(this);
        int active=RealmGameStore.current(this);
        if(selectedRealm>active){Toast.makeText(this,"This realm is still locked",Toast.LENGTH_LONG).show();return;}
        if(before[selectedRealm]==RealmCatalog.STAGES){
            selectedRealm=active;showRealmScene(selectedRealm,before[selectedRealm]);refresh();return;
        }
        if(selectedRealm!=active){Toast.makeText(this,"Finish your current realm first",Toast.LENGTH_SHORT).show();return;}
        int stage=before[selectedRealm],cost=RealmCatalog.cost(selectedRealm,stage);
        int balance=RealmGameStore.balance(this);
        if(balance<cost){
            new AlertDialog.Builder(this).setTitle("Keep focusing")
                .setMessage("You need "+(cost-balance)+" more Essence, or "+
                    ((cost-balance+RealmCatalog.POINTS_PER_MINUTE-1)/RealmCatalog.POINTS_PER_MINUTE)+" eligible focus minutes, to build this upgrade.")
                .setPositiveButton("Open Focus",(d,w)->openFocus()).setNegativeButton("Later",null).show();
            return;
        }
        new AlertDialog.Builder(this).setTitle("Build: "+RealmCatalog.stageName(selectedRealm,stage)+"?")
            .setMessage("Spend "+String.format(Locale.US,"%,d",cost)+" earned Essence?\n\n"+
                RealmCatalog.NAMES[selectedRealm]+" — district "+(stage+1)+" of "+RealmCatalog.STAGES+".\n"+
                "+"+String.format(Locale.US,"%,d",RealmCatalog.areaGain(stage))+" m² of built city area.\n"+
                "Cost = land, architecture and district complexity.\n"+
                "This permanent upgrade cannot be reversed.")
            .setPositiveButton("Build",(d,w)->{
                RealmGameStore.Result result=RealmGameStore.upgrade(this,selectedRealm);
                if(result!=RealmGameStore.Result.SUCCESS){Toast.makeText(this,"Build failed: "+result,Toast.LENGTH_LONG).show();refresh();return;}
                int previousRealm=selectedRealm;
                int[] after=RealmGameStore.levels(this);
                boolean worldCompleted=after[selectedRealm]==RealmCatalog.STAGES;
                if(worldCompleted && selectedRealm<RealmCatalog.COUNT-1){selectedRealm++;
                    showRealmScene(selectedRealm,after[selectedRealm]);
                    celebration("A NEW WORLD AWAKENS",RealmCatalog.NAMES[previousRealm]+" is complete.\n\nWelcome to "+RealmCatalog.NAMES[selectedRealm]+"! Your next adventure begins.");
                }else{
                    showRealmScene(selectedRealm,after[selectedRealm]);
                    celebration(worldCompleted?"THE AETHER CAMPAIGN IS COMPLETE":"THE WORLD IS GROWING",
                        worldCompleted?"You have completed all " +(RealmCatalog.COUNT*RealmCatalog.STAGES)+ " city upgrades. Your worlds are forever yours to revisit.":
                            "Built: "+RealmCatalog.stageName(selectedRealm,stage)+".\nYour focus made this possible.");
                }
                refresh();
            }).setNegativeButton("Not yet",null).show();
    }
    private void celebration(String title,String body){
        if(!reducedMotion && AnchorMotion.allowed(this)){
            WorldBurstView burst=new WorldBurstView(this);
            root.addView(burst,new FrameLayout.LayoutParams(-1,-1));
            burst.postDelayed(()->{if(burst.getParent()==root)root.removeView(burst);},2600);
        }
        pointsLabel.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        new AlertDialog.Builder(this).setTitle(title).setMessage(body).setPositiveButton("Explore",null).show();
    }
    private void realmList(){
        int[] levels=RealmGameStore.levels(this);
        int active=RealmGameStore.current(this);
        String[] names=new String[RealmCatalog.COUNT];
        for(int i=0;i<names.length;i++){
            names[i]=RealmProgress.canVisit(i,active)
                ?String.format(Locale.US,"%02d  %s  %s (%d/%d)",i+1,RealmCatalog.NAMES[i],levels[i]==RealmCatalog.STAGES?"✓ COMPLETE":"• CURRENT",levels[i],RealmCatalog.STAGES)
                :String.format(Locale.US,"%02d  ? ? ?  ·  LOCKED",i+1);
        }
        new AlertDialog.Builder(this).setTitle("Your journey · discover realms in order")
            .setItems(names,(dialog,index)->{
                if(!RealmProgress.canVisit(index,RealmGameStore.current(this))){
                    Toast.makeText(this,"Finish earlier realms to discover this world",Toast.LENGTH_SHORT).show();return;
                }
                selectedRealm=index;showRealmScene(index,levels[index]);refresh();
            }).setNegativeButton("Close",null).show();
    }
    private void applyLighting(){evening=wantNight();
        if(realmScene!=null&&realmScene.isEvening()!=evening)realmScene.toggleEvening();if(particles!=null)particles.setRealm(RealmAtmosphere.of(selectedRealm).particles,evening);if(world.isEvening()!=evening)world.toggleEvening();}
    private void settings(){
        String[] options={"Reset orbit / camera","Lighting: "+LIGHT_NAMES[lightMode],
            reducedMotion?"Enable world animations":"Reduce animations / battery use",
            WorldGameStore.musicEnabled(this)?"Turn off ambience":"Turn on ambience",
            "Customize / remove decorations", "How focus points and worlds work",
            "Graphics diagnostics", "Retry high-detail 3D renderer", "Campaign journal & focus forecast", bakedLighting?"Try experimental live PBR lighting":"Use reliable baked colors (recommended)"};
        new AlertDialog.Builder(this).setTitle("Realm settings").setItems(options,(dialog,index)->{
            if(index==0){if(realmScene!=null && realmScene.isReady())realmScene.resetCamera();else world.resetCamera();}
            if(index==1){new AlertDialog.Builder(this).setTitle("Lighting").setSingleChoiceItems(LIGHT_NAMES,lightMode,(d,which)->{
                    lightMode=which;getPreferences(0).edit().putInt("lightMode",lightMode).apply();d.dismiss();applyLighting();}).show();}
            if(index==2){reducedMotion=!reducedMotion;getPreferences(0).edit().putBoolean("reducedMotion",reducedMotion).apply();world.reduceMotion(reducedMotion);if(realmScene!=null)realmScene.setReducedMotion(reducedMotion);if(particles!=null)particles.setMotionEnabled(!reducedMotion);}
            if(index==3){WorldGameStore.setMusicEnabled(this,!WorldGameStore.musicEnabled(this));refresh();}
            if(index==4)decorate();
            if(index==8)campaignJournal();
            if(index==9){
                bakedLighting=!bakedLighting;
                getPreferences(0).edit().putBoolean("bakedLightingV36",bakedLighting).apply();
                if(realmScene!=null)realmScene.setBakedLighting(bakedLighting);
                Toast.makeText(this,bakedLighting?"Baked surface colors enabled":"Experimental PBR lighting enabled",Toast.LENGTH_SHORT).show();
            }
            if(index==7){
                if(realmScene!=null){realmScene.retryGraphics();
                    Toast.makeText(this,"Retrying high-detail world",Toast.LENGTH_SHORT).show();}
            }
            if(index==6){
                String status=realmScene==null?"Not initialized":realmScene.isReady()?"Filament model loaded":"Native fallback active";
                String diagnostic=realmScene==null?"No graphics error reported":realmScene.lastGraphicsError();
                String info="World: "+RealmCatalog.NAMES[selectedRealm]+"\nRenderer: "+status+
                    "\nSurface mode: "+(realmScene==null?"Not initialized":realmScene.renderStyle())+
                    "\nDisplayed district: "+visualStage(selectedRealm,RealmGameStore.levels(this)[selectedRealm])+" / "+RealmCatalog.STAGES+
                    "\nLast problem: "+(diagnostic.isEmpty()?"None recorded":diagnostic)+
                    "\n\nFor full error details, connect your phone to a PC and run: "+
                    "adb logcat -d -s AnchorRealm3D:* AndroidRuntime:E";
                new AlertDialog.Builder(this).setTitle("World graphics diagnostics")
                    .setMessage(info)
                    .setPositiveButton("Copy details",(di,which)->{
                        android.content.ClipboardManager clipboard=(android.content.ClipboardManager)
                            getSystemService(CLIPBOARD_SERVICE);
                        if(clipboard!=null)clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Anchor graphics",info));
                    }).setNegativeButton("Close",null).show();
            }
            if(index==5){new AlertDialog.Builder(this).setTitle("Focus-funded city campaign")
                .setMessage("One fully completed, eligible focus minute earns exactly 10 Essence; one hour = 600. " +
                    "Build 12 districts in order for each of "+RealmCatalog.COUNT+" worlds ("+(RealmCatalog.COUNT*RealmCatalog.STAGES)+" upgrades total).\n\n"+
                    "Every upgrade has a published land-area gain and a price based on area, architectural complexity, and world tier. " +
                    "The campaign costs "+String.format(Locale.US,"%,d",RealmCatalog.totalCost())+
                    " Essence = approximately "+RealmCatalog.hoursToComplete()+" credited focus hours. At 2 hours daily, about "+RealmProgress.daysFor(RealmProgress.minutesFor(RealmCatalog.totalCost()),120)+" days. " +
                    "There is no time gate; you may finish faster.\n\n"+
                    "Version 22 world stages and decorations are archived in local data; all historically credited focus minutes " +
                    "remain in your wallet. New city building starts at district zero. Export a backup before changing phones.\n\n"+
                    "An undiscovered final realm unlocks after the original twelve. All realms have staged Filament 3D environments and animations.")
                .setPositiveButton("OK",null).show();}
        }).show();
    }
    private void decorate(){
        if(!RealmProgress.canVisit(selectedRealm,RealmGameStore.current(this)))return;
        if(RealmGameStore.levels(this)[selectedRealm]<4){
            Toast.makeText(this,"Build the living gardens district first to unlock decoration editing",Toast.LENGTH_LONG).show();return;
        }
        final int mask=RealmDecorStore.get(this,selectedRealm);
        final String[] options=new String[RealmDecorStore.DECORATIONS.length];
        for(int i=0;i<options.length;i++)options[i]=((mask&(1<<i))!=0?"✓ REMOVE  ":"＋ ADD  ")+RealmDecorStore.DECORATIONS[i];
        new AlertDialog.Builder(this).setTitle("Customize (free) · "+RealmCatalog.NAMES[selectedRealm])
            .setItems(options,(dialog,index)->{
                if(RealmDecorStore.toggle(this,selectedRealm,index)){
                    showRealmScene(selectedRealm,RealmGameStore.levels(this)[selectedRealm]);
                    decorate();
                }else Toast.makeText(this,"Could not save decoration",Toast.LENGTH_SHORT).show();
            }).setNegativeButton("Done",null).show();
    }
    /** All realms now use asset-backed Filament graphics, with native fallback.
     * The stage is read only from the existing RealmGameStore ledger.
     * Locked realms and future districts must never reach either renderer.
     */
    private void showRealmScene(int realm,int storedStage){
        int active=RealmGameStore.current(this);
        if(!RealmProgress.canVisit(realm,active))return;
        // Use only the purchased district, even if a stale caller supplies another value.
        storedStage=RealmGameStore.levels(this)[realm];
        if(realmScene==null){
            realmScene=new RealmFilamentView(this);
            realmScene.setBakedLighting(bakedLighting);
            realmScene.setAlpha(0f);realmScene.setReducedMotion(reducedMotion);if(realmScene.isEvening()!=evening)realmScene.toggleEvening();
            realmScene.setReadyListener(()->{
                if(isFinishing() || isDestroyed() || realmScene==null)return;
                realmScene.setVisibility(View.VISIBLE);
                realmScene.setAlpha(1f);
                world.setVisibility(View.GONE);
                realmScene.resume();
            });
            realmScene.setFailureListener(message->{
                world.setVisibility(View.VISIBLE);
                int[] levels=RealmGameStore.levels(this);
                world.updateRealm(selectedRealm,visualStage(selectedRealm,levels[selectedRealm]),RealmDecorStore.get(this,selectedRealm));
                android.util.Log.w("AnchorWorld","Native renderer retained: "+message);
            });
            root.addView(realmScene,1,new FrameLayout.LayoutParams(-1,-1));
            particles=new RealmParticlesView(this);
            particles.setMotionEnabled(!reducedMotion);
            root.addView(particles,2,new FrameLayout.LayoutParams(-1,-1));
        }
        particles.setRealm(RealmAtmosphere.of(realm).particles,evening);
        int visualStage=visualStage(realm,storedStage);
        realmScene.setRealm(realm,visualStage,RealmDecorStore.get(this,realm));
        if(!realmScene.isReady()){
            world.setVisibility(View.VISIBLE);
            world.updateRealm(realm,visualStage,RealmDecorStore.get(this,realm));
            return;
        }
        realmScene.setVisibility(View.VISIBLE);
        realmScene.setAlpha(1f);
        world.setVisibility(View.GONE);
        realmScene.resume();
    }
    private int visualStage(int realm,int stored){return RealmProgress.visualStage(realm,RealmGameStore.current(this),stored);}
    private void campaignJournal(){int[] levels=RealmGameStore.levels(this);int wallet=RealmGameStore.balance(this);
        int remaining=RealmProgress.remainingEssence(levels,wallet),minutes=RealmProgress.minutesFor(remaining);
        StringBuilder report=new StringBuilder();report.append(RealmProgress.districts(levels)).append(" / ").append(RealmCatalog.COUNT*RealmCatalog.STAGES).append(" districts built\n")
            .append(String.format(Locale.US,"%,d earned · %,d invested · %,d available Essence\n\n",RealmGameStore.earned(this),RealmGameStore.spent(this),wallet))
            .append("Remaining eligible focus: ").append(RealmProgress.duration(minutes)).append("\n")
            .append("At 1h/day: ").append(RealmProgress.daysFor(minutes,60)).append(" days\n")
            .append("At 2h/day: ").append(RealmProgress.daysFor(minutes,120)).append(" days\n")
            .append("At 3h/day: ").append(RealmProgress.daysFor(minutes,180)).append(" days\n\n");
        for(int i=0;i<levels.length;i++)report.append(RealmProgress.canVisit(i,RealmGameStore.current(this))?RealmCatalog.NAMES[i]:String.format(Locale.US,"Realm %02d · undiscovered",i+1)).append("  ·  ").append(levels[i]).append("/"+RealmCatalog.STAGES+"\n");
        report.append("\nEstimates assume all earned Essence is invested in the campaign. No deadline or penalty for breaks.");
        new AlertDialog.Builder(this).setTitle("Your realm journey").setMessage(report).setPositiveButton("Done",null).show();}
    /** The cinematic VIEW toggle only changes the HUD, never gameplay state. */
    private void toggleImmersiveWorld(){
        immersiveWorld=!immersiveWorld;
        int details=immersiveWorld?View.GONE:View.VISIBLE;
        for(View v:new View[]{realmCounter,realmName,subtitle,worldInstructions,bottomUi,bottomShadeView}){
            if(v!=null)v.setVisibility(details);
        }
        if(topShadeView!=null)topShadeView.setAlpha(immersiveWorld?.38f:1f);
        if(viewModeButton!=null)viewModeButton.setText(immersiveWorld?"EXIT VIEW":"VIEW");
    }
    private void openFocus(){
        Intent home=new Intent(this,MainActivity.class);
        home.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        home.putExtra(MainActivity.EXTRA_OPEN_FOCUS,true);
        startActivity(home);finish();
    }
    @Override protected void onPause(){if(ambience!=null)ambience.stop();if(world!=null)world.onPause();if(realmScene!=null)realmScene.pause();if(particles!=null)particles.stop();super.onPause();}
    @Override protected void onResume(){super.onResume();if(lightMode==0&&world!=null)applyLighting();if(world!=null)world.onResume();if(realmScene!=null && realmScene.getVisibility()==View.VISIBLE)realmScene.resume();if(particles!=null)particles.start();if(pointsLabel!=null)refresh();}
    @Override protected void onDestroy(){if(ambience!=null)ambience.release();super.onDestroy();}
    private int dp(int value){return (int)(value*getResources().getDisplayMetrics().density+.5f);}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void spacer(LinearLayout l,int h){l.addView(new View(this),new LinearLayout.LayoutParams(1,dp(h)));}
    private TextView text(String label,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(label);t.setTextColor(color);t.setTextSize(size);
        t.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));return t;
    }
    private TextView button(String label,int size,boolean dark){
        TextView t=text(label,size,dark?ICE:INK,true);t.setGravity(Gravity.CENTER);
        GradientDrawable shape=new GradientDrawable();shape.setCornerRadius(dp(15));
        if(dark){shape.setColor(0xDC15333E);shape.setStroke(dp(1),0x70589AA3);}else shape.setColors(new int[]{0xFF8BDDBB,0xFFBBF4DB});
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x3AFFFFFF),shape,null));return t;
    }
}
