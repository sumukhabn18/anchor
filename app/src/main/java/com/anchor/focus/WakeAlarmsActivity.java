package com.anchor.focus;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.app.TimePickerDialog;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.widget.FrameLayout;
import android.view.View;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Independent wake-up alarm screen, deliberately kept outside task storage. */
public final class WakeAlarmsActivity extends Activity {
    /** A widget's + action opens this activity directly in the alarm editor. */
    public static final String EXTRA_CREATE_FROM_WIDGET = "create_from_widget";

    private static final int BG=0xFF0A1014, PANEL=0xFF17252A, MINT=0xFF9BEFBC, TEXT=0xFFEAF6EF, SUB=0xFF93AAA5;
    private LinearLayout list;
    private FrameLayout alarmStage;
    private View nextAlarmBanner;
    private final android.os.Handler bannerHandler=new android.os.Handler(android.os.Looper.getMainLooper());
    private AmbientMotionView atmosphere;
    private static final int REQUEST_RINGTONE=880, REQUEST_REFERENCE_PHOTO=881;
    private String[] pendingPhotoProof;
    private Button pendingPhotoButton;
    private String[] pendingSound;
    private Button pendingSoundButton;
    private Ringtone preview;
    private android.media.MediaPlayer previewLocal;
    private int d(int px) { return Math.round(px * getResources().getDisplayMetrics().density); }
    private TextView label(String s, int size, int color) {
        TextView t=new TextView(this); t.setText(s); t.setTextColor(color); t.setTextSize(size);
        t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL)); return t;
    }
    private void space(LinearLayout l,int h) { l.addView(new android.view.View(this),new LinearLayout.LayoutParams(1,d(h))); }
    private Button button(String name) {
        Button b=new Button(this);b.setAllCaps(false);b.setText(name);b.setTextSize(14);
        b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        b.setTextColor(TEXT);b.setMinHeight(d(50));b.setStateListAnimator(null);
        GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{0xFF273E46,0xFF14262C});bg.setCornerRadius(d(16));bg.setStroke(d(1),0xFF315047);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x339BEFBC),bg,null));return b;
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state); getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(d(20),d(35),d(20),d(40));root.setBackgroundColor(Color.TRANSPARENT);
        scroll.addView(root);
        TextView back=label("◉ ANCHOR",16,MINT);back.setPadding(0,d(10),0,d(10));back.setOnClickListener(v->{
            android.content.Intent home=new android.content.Intent(this,MainActivity.class);
            home.addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP|android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP);
            home.putExtra(MainActivity.EXTRA_OPEN_HOME,true);startActivity(home);finish();
        });root.addView(back);
        space(root,20);
        root.addView(label("WAKE / YOUR WAY",12,MINT));space(root,9);
        root.addView(label("Wake-up studio",34,TEXT));space(root,7);
        root.addView(label("Create an alarm in seconds. Advanced choices stay out of your way.",14,SUB));
        space(root,20);
        Button add=button("＋  CREATE WAKE-UP ALARM");root.addView(add);
        GradientDrawable primary=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
            new int[]{0xFF91EAC1,0xFFBAF6D4});primary.setCornerRadius(d(17));
        add.setBackground(primary);add.setTextColor(0xFF11281F);add.setElevation(d(3));
        AnchorMotion.touch(add);add.setOnClickListener(v->edit(null));
        space(root,8);
        if(WakeAlarmService.isRinging(this)){
            space(root,12);Button solve=button("↗  OPEN RINGING CHALLENGE");root.addView(solve);
            solve.setOnClickListener(v->{Intent challenge=WakeAlarmService.challengeIntent(this);
                if(challenge!=null)startActivity(challenge);});
        }
        space(root,16);
        Button extras=button("⋯  Test alarm / Permissions / Diagnostics");root.addView(extras);
        extras.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Alarm tools")
            .setItems(new String[]{"Test alarm and dismissal","Check alarm permissions",
                    "View event log","Open active challenge"},(dialog,which)->{
                if(which==0)testAlarm();else if(which==1)permissions();
                else if(which==2)new AlertDialog.Builder(this).setTitle("Alarm diagnostics")
                    .setMessage(AlarmEvents.report(this)).setPositiveButton("Close",null).show();
                else {Intent challenge=WakeAlarmService.challengeIntent(this);
                    if(challenge!=null)startActivity(challenge);
                    else android.widget.Toast.makeText(this,"No alarm is ringing",android.widget.Toast.LENGTH_SHORT).show();}
            }).show());
        space(root,20);
        list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);root.addView(list);
        space(root,25);
        root.addView(label("Tip: Keep your phone's system Clock alarm as a backup until this build passes your locked-screen test.",12,SUB));
        FrameLayout stage=new FrameLayout(this);
        alarmStage=stage;
        atmosphere=new AmbientMotionView(this);atmosphere.setMode(4);
        stage.addView(atmosphere,new FrameLayout.LayoutParams(-1,-1));
        stage.addView(scroll,new FrameLayout.LayoutParams(-1,-1));
        setContentView(stage);
        if(AnchorMotion.allowed(this)){
            root.setAlpha(0f);root.setTranslationY(d(22));
            root.animate().alpha(1).translationY(0).setDuration(440).start();
        }
        if (getIntent().getBooleanExtra(EXTRA_CREATE_FROM_WIDGET, false)) edit(null);
    }
    @Override protected void onResume(){super.onResume();if(list!=null)render();if(atmosphere!=null)atmosphere.resume();}
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent.getBooleanExtra(EXTRA_CREATE_FROM_WIDGET, false)) edit(null);
        else if (list != null) render();
    }

    private String repeatText(int days) {
        if(days==0)return "Once";
        if(days==127)return "Every day";
        StringBuilder s=new StringBuilder();
        String[] shortNames={"Su","Mo","Tu","We","Th","Fr","Sa"};
        for(int i=0;i<7;i++)if((days&(1<<i))!=0){if(s.length()>0)s.append(" · ");s.append(shortNames[i]);}
        return s.toString();
    }
    private void render() {
        list.removeAllViews();List<WakeAlarmStore.Alarm> alarms=WakeAlarmStore.all(this);
        if(alarms.isEmpty())list.addView(label("No alarms yet. Create one to start.",16,SUB));
        for(WakeAlarmStore.Alarm alarm:alarms){
            LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(d(16),d(12),d(16),d(10));
            GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF1B3034,0xFF122027});bg.setCornerRadius(d(22));
            bg.setStroke(d(1),0xFF344F48);card.setBackground(bg);
            LinearLayout heading=new LinearLayout(this);heading.setGravity(Gravity.CENTER_VERTICAL);
            String at=String.format(Locale.getDefault(),"%02d:%02d",alarm.hour,alarm.minute);
            TextView time=label(at,35,TEXT);heading.addView(time,new LinearLayout.LayoutParams(0,-2,1));
            Switch enabled=new Switch(this);enabled.setChecked(alarm.enabled);heading.addView(enabled);card.addView(heading);
            card.addView(label(alarm.label+"  ·  "+repeatText(alarm.days)+"  ·  "+alarm.mission.toUpperCase(Locale.US)+"  ·  "+alarm.questionCount+" missions · "+(alarm.soundUri.isEmpty()?"Default sound":"Custom sound"),13,SUB));
            LinearLayout actions=new LinearLayout(this);space(card,10);
            Button edit=button("Edit");Button del=button("Delete");
            actions.addView(edit,new LinearLayout.LayoutParams(0,d(45),1));actions.addView(del,new LinearLayout.LayoutParams(0,d(45),1));card.addView(actions);
            edit.setOnClickListener(v->edit(alarm));del.setOnClickListener(v->new AlertDialog.Builder(this)
                .setTitle("Delete alarm?").setNegativeButton("Cancel",null)
                .setPositiveButton("Delete",(dialog,which)->{WakeAlarmStore.delete(this,alarm.id);render();}).show());
            enabled.setOnCheckedChangeListener((view,checked)->{
                alarm.enabled=checked;
                boolean scheduled=WakeAlarmStore.put(this,alarm);
                if(checked){
                    showNextAlarmBanner(scheduled?nextAlarmText(alarm):
                        "Alarm saved, but scheduling needs permission");
                }
                if(checked&&!WakeAlarmScheduler.canSchedule(this))askExactAlarm();
            });
            list.addView(card);space(list,12);
            if(android.animation.ValueAnimator.areAnimatorsEnabled()){
                card.setAlpha(0f);card.setTranslationY(d(10));
                card.animate().alpha(1f).translationY(0f).setDuration(350)
                    .setStartDelay(Math.min(180,list.getChildCount()*30L)).start();
            }
        }
    }
    private void edit(WakeAlarmStore.Alarm existing) {
        WakeAlarmStore.Alarm value=existing==null?new WakeAlarmStore.Alarm():existing;
        TimePickerDialog picker=new TimePickerDialog(this,(p,h,m)->editDetails(value,h,m),value.hour,value.minute,false);
        picker.setTitle("Choose wake-up time");picker.show();
    }
    /** Compact edit flow: the essentials first; every optional detail behind Advanced. */
    private void editDetails(WakeAlarmStore.Alarm value,int hour,int minute) {
        LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(d(18),d(7),d(18),d(18));
        content.addView(label("ALARM NAME",12,MINT));
        EditText labelInput=new EditText(this);labelInput.setSingleLine(true);
        labelInput.setHint("Wake up");labelInput.setText(value.label);content.addView(labelInput);
        space(content,15);
        final String[] missions={"Mathematics","Colour challenge","Memory sequence","Typing accuracy",
            "Shake phone","Walk steps","Squat movement (experimental)",
            "Scan saved QR / barcode","Retake saved photo (experimental)"};
        final String[] ids={"math","colors","memory","typing","shake","steps","squats","barcode","photo"};
        int selectedMode=0;for(int i=0;i<ids.length;i++)if(ids[i].equals(value.mission))selectedMode=i;
        final int[] mission={selectedMode};
        challengePicker(content,missions,mission);
        final String[] counts={"1","2","3","5","8","10","15","20"};
        int selectedCount=2;for(int i=0;i<counts.length;i++)if(Integer.parseInt(counts[i])==value.questionCount)selectedCount=i;
        final int[] count={selectedCount};option(content,"Questions required",counts,count);
        final int[] difficulty={Math.max(0,Math.min(3,value.difficulty))};
        option(content,"Difficulty",new String[]{"Easy","Medium","Hard","Expert"},difficulty);
        content.addView(label("REPEAT",12,MINT));space(content,7);
        String[] labels={"S","M","T","W","T","F","S"};
        ArrayList<CheckBox> checks=new ArrayList<>();
        LinearLayout weekdays=new LinearLayout(this);weekdays.setOrientation(LinearLayout.HORIZONTAL);
        for(int i=0;i<7;i++){
            CheckBox cb=new CheckBox(this);cb.setText(labels[i]);cb.setTextColor(TEXT);
            cb.setTextSize(11);cb.setPadding(0,0,0,0);cb.setChecked((value.days&(1<<i))!=0);
            cb.setButtonTintList(ColorStateList.valueOf(MINT));checks.add(cb);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,d(45),1);
            weekdays.addView(cb,lp);
        }
        content.addView(weekdays);space(content,6);
        Button everyday=button("Every day");Button once=button("One time");
        LinearLayout repeats=new LinearLayout(this);repeats.setOrientation(0);
        repeats.addView(everyday,new LinearLayout.LayoutParams(0,d(42),1));
        repeats.addView(once,new LinearLayout.LayoutParams(0,d(42),1));
        everyday.setOnClickListener(v->{for(CheckBox cb:checks)cb.setChecked(true);});
        once.setOnClickListener(v->{for(CheckBox cb:checks)cb.setChecked(false);});
        content.addView(repeats);space(content,13);
        content.addView(label("ALARM SOUND",12,MINT));space(content,6);
        final String[] sound={value.soundUri};
        Button chooseSound=button(soundLabel(sound[0]));content.addView(chooseSound);
        chooseSound.setOnClickListener(v->{
            String[] options=new String[AnchorTones.TITLES.length+1];
            System.arraycopy(AnchorTones.TITLES,0,options,0,AnchorTones.TITLES.length);
            options[options.length-1]="Browse system alarm tones…";
            new AlertDialog.Builder(this).setTitle("Choose your sound").setItems(options,(dialog,choice)->{
                if(choice<AnchorTones.TITLES.length){
                    sound[0]=AnchorTones.value(choice);chooseSound.setText(soundLabel(sound[0]));
                    previewSound(sound[0]);
                }else openSystemSoundPicker(sound,chooseSound);
            }).show();
        });
        space(content,6);
        Button previewSoundButton=button("▶  Listen to this sound");content.addView(previewSoundButton);
        previewSoundButton.setOnClickListener(v->previewSound(sound[0]));
        space(content,16);
        Button advancedToggle=button("＋  Advanced options");content.addView(advancedToggle);
        LinearLayout advanced=new LinearLayout(this);advanced.setOrientation(LinearLayout.VERTICAL);
        advanced.setVisibility(View.GONE);content.addView(advanced);
        advancedToggle.setOnClickListener(v->{boolean show=advanced.getVisibility()!=View.VISIBLE;
            advanced.setVisibility(show?View.VISIBLE:View.GONE);
            advancedToggle.setText(show?"−  Hide advanced options":"＋  Advanced options");
        });
        space(advanced,16);
        // Wake-up challenges cannot be bypassed using a snooze shortcut.
        // Existing snooze fields are retained for data migration but are cleared on save.
        final int[] wakeCheck={0};int[] checkValues={0,3,5,10};
        for(int i=0;i<checkValues.length;i++)if(checkValues[i]==value.wakeCheckMinutes)wakeCheck[0]=i;
        option(advanced,"Check I'm still awake",new String[]{"Off","After 3 minutes","After 5 minutes","After 10 minutes"},wakeCheck);
        Switch fade=new Switch(this);fade.setText("Gradually increase volume");fade.setTextColor(TEXT);
        fade.setChecked(value.gentle);advanced.addView(fade);
        space(advanced,12);
        final String[] proof={value.missionReference};
        Button setReference=button(proof[0].isEmpty()?"Save QR / photo reference":"Reference saved · Change");
        advanced.addView(setReference);
        setReference.setOnClickListener(v->{
            String selected=ids[mission[0]];
            if("barcode".equals(selected)){
                AnchorBarcodeScanner.scan(this,new AnchorBarcodeScanner.Callback(){
                    public void scanned(String code){proof[0]=MissionProof.sha256(code);
                        setReference.setText("QR reference saved ✓");}
                    public void unavailable(String reason){new AlertDialog.Builder(WakeAlarmsActivity.this)
                        .setMessage(reason).setPositiveButton("OK",null).show();}
                });
            }else if("photo".equals(selected)){
                pendingPhotoProof=proof;pendingPhotoButton=setReference;
                try{startActivityForResult(new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE),REQUEST_REFERENCE_PHOTO);}
                catch(Exception ex){new AlertDialog.Builder(this).setMessage("No camera is available.")
                    .setPositiveButton("OK",null).show();}
            }else new AlertDialog.Builder(this).setMessage("This option applies only to QR or Photo challenges.")
                .setPositiveButton("OK",null).show();
        });
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);scroll.addView(content);
        AlertDialog dialog=new AlertDialog.Builder(this)
            .setTitle(String.format(Locale.getDefault(),"Wake at %02d:%02d",hour,minute))
            .setView(scroll).setNegativeButton("Cancel",null).setPositiveButton("Save alarm",null).create();
        dialog.setOnShowListener(w->{
            if(AnchorMotion.allowed(this)){
                content.setAlpha(0f);content.setTranslationY(d(20));
                content.animate().alpha(1f).translationY(0f).setDuration(430)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String selected=ids[mission[0]];
            if(("barcode".equals(selected)||"photo".equals(selected))&&proof[0].isEmpty()){
                new AlertDialog.Builder(this).setMessage("Save a matching reference in Advanced options first.")
                    .setPositiveButton("OK",null).show();return;
            }
            if("steps".equals(selected)&&Build.VERSION.SDK_INT>=29&&
                checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION)!=PackageManager.PERMISSION_GRANTED){
                requestPermissions(new String[]{Manifest.permission.ACTIVITY_RECOGNITION},882);
                android.widget.Toast.makeText(this,"Grant Physical activity permission, then save again",android.widget.Toast.LENGTH_LONG).show();return;
            }
            int days=0;for(int i=0;i<7;i++)if(checks.get(i).isChecked())days|=1<<i;
            value.hour=hour;value.minute=minute;value.days=days;value.gentle=fade.isChecked();
            value.soundUri=sound[0];value.mission=selected;value.missionReference=proof[0];
            value.questionCount=Integer.parseInt(counts[count[0]]);value.difficulty=difficulty[0];
            value.snoozeMinutes=0;
            value.maxSnoozes=0;
            value.wakeCheckMinutes=checkValues[wakeCheck[0]];
            String name=labelInput.getText().toString().trim();value.label=name.isEmpty()?"Wake up":name;
            value.enabled=true;
            boolean scheduled=WakeAlarmStore.put(this,value);
            render();dialog.dismiss();
            long time=WakeAlarmScheduler.nextAt(value);
            long remaining=Math.max(0,time-System.currentTimeMillis());
            long leftMinutes=(remaining+59_999L)/60_000L;
            long h=leftMinutes/60L,m=leftMinutes%60L;
            String message=scheduled?
                "Alarm scheduled · rings in "+h+"h "+m+"m":
                "Alarm saved but NOT scheduled · check alarm permissions";
            showNextAlarmBanner(message);
            if(!WakeAlarmScheduler.canSchedule(this))askExactAlarm();
            else if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},730);
            else if(Build.VERSION.SDK_INT>=34){
                NotificationManager manager=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
                if(manager!=null&&!manager.canUseFullScreenIntent())permissions();
            }
        });
        });
        dialog.show();
    }
    /** Real in-app banner: displayed for five seconds even when Android suppresses Toasts. */
    private void showNextAlarmBanner(String message){
        if(alarmStage==null || isFinishing()){
            android.widget.Toast.makeText(this,message,android.widget.Toast.LENGTH_LONG).show();return;
        }
        if(nextAlarmBanner!=null){alarmStage.removeView(nextAlarmBanner);nextAlarmBanner=null;}
        TextView banner=label("⏰  "+message,14,TEXT);
        banner.setGravity(Gravity.CENTER);
        banner.setPadding(d(16),d(15),d(16),d(15));
        GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
            new int[]{0xFA24464D,0xFC102D32});
        bg.setCornerRadius(d(16));bg.setStroke(d(1),MINT);
        banner.setBackground(bg);banner.setElevation(d(12));
        FrameLayout.LayoutParams params=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);
        params.setMargins(d(14),0,d(14),d(24));
        alarmStage.addView(banner,params);nextAlarmBanner=banner;
        banner.setAlpha(0f);banner.setTranslationY(d(16));
        banner.animate().alpha(1f).translationY(0).setDuration(220).start();
        bannerHandler.postDelayed(()->{
            if(nextAlarmBanner!=banner)return;
            banner.animate().alpha(0f).translationY(d(12)).setDuration(230)
                .withEndAction(()->{
                    if(nextAlarmBanner==banner){alarmStage.removeView(banner);nextAlarmBanner=null;}
                }).start();
        },5000);
    }
    private String nextAlarmText(WakeAlarmStore.Alarm alarm){
        long remaining=Math.max(0L,WakeAlarmScheduler.nextAt(alarm)-System.currentTimeMillis());
        long min=(remaining+59999L)/60000L;
        return "Alarm rings in "+(min/60L)+"h "+(min%60L)+"m";
    }
    /** Challenge types are visible as cards, not buried in a giant Spinner list. */
    private void challengePicker(LinearLayout parent,String[] choices,int[] selection){
        parent.addView(label("WAKE-UP CHALLENGE",12,MINT));space(parent,7);
        LinearLayout tileRows=new LinearLayout(this);tileRows.setOrientation(LinearLayout.VERTICAL);
        String[] shortNames={"01  Maths","02  Colour","03  Memory","04  Typing"};
        Button[] buttons=new Button[4];
        for(int r=0;r<2;r++){
            LinearLayout line=new LinearLayout(this);line.setOrientation(LinearLayout.HORIZONTAL);
            for(int c=0;c<2;c++){
                int choice=r*2+c;
                Button b=button(shortNames[choice]);buttons[choice]=b;
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,d(54),1);
                if(c==1)lp.leftMargin=d(8);line.addView(b,lp);
            }
            tileRows.addView(line);space(tileRows,8);
        }
        parent.addView(tileRows);
        Button extra=button("More wake challenges  ·  Steps, QR, Photo…");parent.addView(extra);space(parent,11);
        Runnable repaint=()->{
            for(int i=0;i<4;i++){
                Button b=buttons[i];boolean selected=selection[0]==i;
                b.setText(selected?shortNames[i]+"   ✓":shortNames[i]);
                b.setTextColor(selected?0xFF0E2423:TEXT);
                GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    selected?new int[]{0xFF91EDC3,0xFFC4F9DA}:
                    new int[]{0xFF253D43,0xFF1B3138});
                bg.setCornerRadius(d(16));bg.setStroke(d(1),selected?0xFFBAF5D6:0xFF426464);
                b.setBackground(bg);
            }
            extra.setText(selection[0]<4?"⋯  Other challenges (5 more)  ›":
                "Selected: "+choices[selection[0]]+"  ·  Change ›");
        };
        for(int i=0;i<4;i++){
            final int index=i;
            buttons[i].setOnClickListener(v->{selection[0]=index;repaint.run();});
        }
        extra.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Other challenges")
            .setSingleChoiceItems(choices,selection[0],(dialog,index)->{
                selection[0]=index;repaint.run();dialog.dismiss();
            }).setNegativeButton("Cancel",null).show());
        repaint.run();
    }
    private Button option(LinearLayout parent,String title,String[] choices,int[] index){
        Button b=button(title+"  ·  "+choices[index[0]]+"  ›");
        parent.addView(b);space(parent,8);
        b.setOnClickListener(v->new AlertDialog.Builder(this).setTitle(title)
            .setSingleChoiceItems(choices,index[0],(dialog,selection)->{
                index[0]=selection;b.setText(title+"  ·  "+choices[selection]+"  ›");dialog.dismiss();
            }).setNegativeButton("Cancel",null).show());
        return b;
    }
    private void openSystemSoundPicker(String[] sound,Button chooseSound){
        pendingSound=sound;pendingSoundButton=chooseSound;
        Intent picker=new Intent(RingtoneManager.ACTION_RINGTONE_PICKER);
        picker.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE,RingtoneManager.TYPE_ALARM);
        picker.putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE,"Choose Anchor alarm sound");
        picker.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT,false);
        picker.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT,true);
        Uri current=sound[0].isEmpty()||AnchorTones.resource(sound[0])!=0?
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM):Uri.parse(sound[0]);
        picker.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,current);
        try{startActivityForResult(picker,REQUEST_RINGTONE);}
        catch(Exception ex){new AlertDialog.Builder(this).setMessage("System sound picker unavailable.")
            .setPositiveButton("OK",null).show();}
    }
    private String soundLabel(String value){
        if(value==null || value.isEmpty())return "Sound: System default alarm  ›";
        String builtIn=AnchorTones.title(value);
        if(builtIn!=null)return "Sound: "+builtIn+"  ›";
        try{
            Ringtone sound=RingtoneManager.getRingtone(this,Uri.parse(value));
            if(sound!=null)return "Sound: "+sound.getTitle(this)+"  ›";
        }catch(Exception ignored){}
        return "Sound: Custom alarm tone  ›";
    }
    private void previewSound(String uri){
        try{
            if(preview!=null){preview.stop();preview=null;}
            if(previewLocal!=null){previewLocal.release();previewLocal=null;}
            int local=AnchorTones.resource(uri);
            if(local!=0){
                previewLocal=new android.media.MediaPlayer();
                previewLocal.setAudioAttributes(new android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_ALARM).build());
                Uri localUri=AnchorTones.uri(this,uri);
                previewLocal.setDataSource(this,localUri);
                previewLocal.prepare();
                previewLocal.start();
                new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(()->{
                    if(previewLocal!=null){previewLocal.stop();previewLocal.release();previewLocal=null;}
                },3500);
                return;
            }
            Uri at=uri==null||uri.isEmpty()?RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM):Uri.parse(uri);
            if(at==null)throw new IllegalStateException("No default alarm sound found");
            preview=RingtoneManager.getRingtone(this,at);
            if(preview==null)throw new IllegalStateException("Sound unavailable");
            if(Build.VERSION.SDK_INT>=28)preview.setAudioAttributes(new android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_ALARM).build());
            preview.play();
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(()->{
                if(preview!=null){preview.stop();preview=null;}
            },2800);
        }catch(Exception ex){new AlertDialog.Builder(this)
            .setMessage("Cannot play this ringtone: "+ex.getMessage()+". Choose a different alarm sound.")
            .setPositiveButton("OK",null).show();}
    }
    @Override protected void onPause(){
        if(preview!=null){preview.stop();preview=null;}
        if(previewLocal!=null){previewLocal.release();previewLocal=null;}
        if(atmosphere!=null)atmosphere.pause();super.onPause();
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
        super.onActivityResult(requestCode,resultCode,data);
        if(requestCode==REQUEST_REFERENCE_PHOTO){
            if(resultCode==RESULT_OK&&data!=null&&pendingPhotoProof!=null){
                Object image=data.getExtras()==null?null:data.getExtras().get("data");
                if(image instanceof android.graphics.Bitmap){
                    pendingPhotoProof[0]=MissionProof.averageHash((android.graphics.Bitmap)image);
                    if(pendingPhotoButton!=null)pendingPhotoButton.setText("Photo fingerprint saved ✓");
                }
            }
            pendingPhotoProof=null;pendingPhotoButton=null;
        }
        if(requestCode==REQUEST_RINGTONE){
            if(resultCode==RESULT_OK && data!=null && pendingSound!=null){
                Uri chosen=data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
                // Ringtone picker may return null for "Silent". Never store a silent wake alarm.
                if(chosen==null)chosen=RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
                pendingSound[0]=chosen==null?"":chosen.toString();
                if(pendingSoundButton!=null)pendingSoundButton.setText(soundLabel(pendingSound[0]));
            }
            pendingSound=null;pendingSoundButton=null;
        }
    }
    private void testAlarm(){
        new AlertDialog.Builder(this).setTitle("Which challenge should we test?")
            .setItems(new String[]{"Mathematics","Colour matching","Memory sequence","Typing"},
                (d,index)->testAlarmMode(new String[]{"math","colors","memory","typing"}[index]))
            .setNegativeButton("Cancel",null).show();
    }
    private void testAlarmMode(String mode){
        String testId="test";
        AlarmEvents.add(this,"MANUAL TEST STARTED "+mode);
        Intent i=new Intent(this,WakeAlarmService.class).setAction(WakeAlarmService.ACTION_TEST)
            .putExtra("alarm_id",testId).putExtra("label","Anchor alarm test").putExtra("gentle",false);
        try {
            if(Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);
            startActivity(new Intent(this,WakeRingingActivity.class).putExtra("alarm_id",testId)
                .putExtra("label","Anchor alarm test").putExtra("test_mission",mode));
        }catch(RuntimeException e){new AlertDialog.Builder(this).setMessage("Unable to start alarm test: "+e.getMessage()).setPositiveButton("OK",null).show();}
    }
    private void askExactAlarm() {
        new AlertDialog.Builder(this).setTitle("Allow Alarms & reminders")
            .setMessage("Exact alarm access is necessary for a reliable wake-up time. The alarm is saved but cannot be scheduled exactly until this is enabled.")
            .setPositiveButton("Open settings",(dialog,which)->{
                if(Build.VERSION.SDK_INT>=31){
                    try{startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:"+getPackageName())));}catch(Exception e){startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:"+getPackageName())));}
                }
            }).setNegativeButton("Later",null).show();
    }
    private void permissions() {
        if(!WakeAlarmScheduler.canSchedule(this)){askExactAlarm();return;}
        NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
        if(nm!=null&&!nm.areNotificationsEnabled()){
            new AlertDialog.Builder(this).setTitle("Allow alarm notifications")
                .setMessage("Your alarm may sound, but Android will not display the challenge if Anchor notifications are blocked.")
                .setPositiveButton("Open settings",(dialog,which)->{
                    try{startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));}
                    catch(Exception ex){startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:"+getPackageName())));}
                }).setNegativeButton("Later",null).show();return;
        }
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},730);return;
        }
        if(Build.VERSION.SDK_INT>=34){
            NotificationManager manager=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
            if(manager!=null&&!manager.canUseFullScreenIntent()){
                new AlertDialog.Builder(this).setTitle("Allow full-screen alarms")
                    .setMessage("Allow full-screen notifications so the wake screen can appear over your lock screen.")
                    .setPositiveButton("Open settings",(dialog,which)->{
                        try{startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                            Uri.parse("package:"+getPackageName())));}catch(Exception ignored){}
                    }).setNegativeButton("Later",null).show();return;
            }
        }
        new AlertDialog.Builder(this).setMessage("Alarm scheduling and current notification permissions look ready. Test your alarm with the screen locked before trusting it for mornings.")
            .setPositiveButton("OK",null).show();
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
        super.onRequestPermissionsResult(code,permissions,results);
        NotificationAccess.onResult(this,code,permissions,results);
    }
}
