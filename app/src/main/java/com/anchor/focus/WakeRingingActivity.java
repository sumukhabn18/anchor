package com.anchor.focus;

import android.app.Activity;
import android.app.AlertDialog;
import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.hardware.SensorEvent;
import android.content.Intent;
import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Random;

/** Full-screen wake challenge. Intent must be delivered using an Android alarm FSI;
 * Android may show a heads-up alert instead while the user is actively using the phone.
 * An audio safety timeout remains in the service for failures outside this activity.
 */
public final class WakeRingingActivity extends Activity implements SensorEventListener {
    private static final int BG=0xFF091316, MINT=0xFF9BEFBC;
    private static final String[] COLORS={"RED","BLUE","GREEN","YELLOW","PURPLE","ORANGE"};
    private static final int[] INKS={0xFFFF6969,0xFF74ADFF,0xFF83E3A0,0xFFFFD86B,0xFFC9A4FE,0xFFFFA567};
    private final Random random=new Random();
    private final WakeChallengeDeck deck=new WakeChallengeDeck(random);
    private static final String LAST_PROMPTS="anchor_wake_question_history_v1";
    private final Handler handler=new Handler(Looper.getMainLooper());
    private String id, mission="math",expected="";
    private int correct=0,target=3,difficulty=1,shakes=0;
    private final int REQUEST_PHOTO=410;
    private WakeAlarmStore.Alarm alarm;
    private String reference="";
    private Sensor stepDetector;
    private int motionSteps=0;
    private boolean movementPeak=false;
    private long lastMovement=0;
    private AmbientMotionView atmosphere;
    private long lastShake=0;
    private SensorManager sensorManager;
    private Sensor accelerometer;
    private Button check;
    private LinearLayout colorAnswers;
    private final Runnable monitor = new Runnable(){public void run(){
        // Android may terminate or the safety timeout may silence the alarm.
        if(!isFinishing() && android.os.SystemClock.elapsedRealtime()-createdAt>4000L
                && !WakeAlarmService.isRinging(WakeRingingActivity.this)){
            finish();return;
        }
        if(!isFinishing())handler.postDelayed(this,1500);
    }};
    private long createdAt;
    private TextView prompt,progress,feedback,instruction,alternative;
    private EditText input;
    private boolean canAnswer=true;
    private boolean advancing=false;
    private Runnable memoryReveal;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView text(String s,int size,int color){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        t.setGravity(Gravity.CENTER);t.setPadding(0,dp(8),0,dp(8));
        t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return t;
    }
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        createdAt=android.os.SystemClock.elapsedRealtime();
        AlarmEvents.add(this,"RINGING SCREEN OPENED");
        if(Build.VERSION.SDK_INT>=27){setShowWhenLocked(true);setTurnScreenOn(true);}
        else getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED|WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        // A focused full-screen challenge when opened via Android's authorized full-screen intent.
        // The operating system decides whether to launch it or show a heads-up alert.
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
            WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        if(Build.VERSION.SDK_INT>=33){
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                ()->android.widget.Toast.makeText(this,
                    "Finish your wake-up challenges to dismiss",android.widget.Toast.LENGTH_SHORT).show());
        }
        id=getIntent().getStringExtra("alarm_id");
        if(id==null||id.trim().isEmpty()){finish();return;}
        WakeAlarmStore.Alarm a=WakeAlarmStore.get(this,id);alarm=a;
        if(a!=null){mission=a.mission;target=Math.max(1,Math.min(20,a.questionCount));
            difficulty=Math.max(0,Math.min(3,a.difficulty));reference=a.missionReference;}
        if("test".equals(id)){
            String preview=getIntent().getStringExtra("test_mission");
            if("math".equals(preview)||"colors".equals(preview)
                    ||"memory".equals(preview)||"typing".equals(preview))mission=preview;
        }
        if(("photo".equals(mission)||"barcode".equals(mission)) && reference.isEmpty()) mission="math";
        if("shake".equals(mission)||"squats".equals(mission)||"steps".equals(mission)) {
            sensorManager=(SensorManager)getSystemService(Context.SENSOR_SERVICE);
            accelerometer=sensorManager==null?null:sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            if("steps".equals(mission)) {
                stepDetector=sensorManager==null?null:sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR);
                if(stepDetector==null||(Build.VERSION.SDK_INT>=29&&
                    checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION)!=PackageManager.PERMISSION_GRANTED))mission="math";
            } else if(accelerometer==null) mission="math";
        }
        String title=getIntent().getStringExtra("label");if(title==null||title.isEmpty())title="Wake up";
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);root.setPadding(dp(25),dp(24),dp(25),dp(18));root.setBackgroundColor(Color.TRANSPARENT);
        LinearLayout topBar=new LinearLayout(this);topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        TextView identity=text("✦  ANCHOR / WAKE",17,MINT);
        topBar.addView(identity,new LinearLayout.LayoutParams(0,dp(54),1));
        root.addView(topBar);
        // No decorative hero needed while ringing: use space for essential alarm controls.
        root.addView(text(new SimpleDateFormat("h:mm a",Locale.getDefault()).format(new Date()),43,Color.WHITE));
        root.addView(text(title,23,Color.WHITE));
        root.addView(text("One intentional action at a time.",14,0xFF94AAA5));
        root.addView(new android.view.View(this),new LinearLayout.LayoutParams(1,0,1));
        progress=text("",13,MINT);root.addView(progress);
        instruction=text("",14,0xFFACC3B9);root.addView(instruction);
        prompt=text("",37,Color.WHITE);root.addView(prompt);
        input=new EditText(this);input.setSingleLine(true);input.setTextSize(23);input.setTextColor(Color.WHITE);
        input.setHint("Your answer");input.setHintTextColor(0xFF78928C);input.setGravity(Gravity.CENTER);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);root.addView(input,new LinearLayout.LayoutParams(-1,dp(68)));
        colorAnswers=new LinearLayout(this);colorAnswers.setOrientation(LinearLayout.VERTICAL);
        colorAnswers.setVisibility(View.GONE);root.addView(colorAnswers,new LinearLayout.LayoutParams(-1,-2));
        feedback=text("",13,0xFFFFD39D);root.addView(feedback);
        check=new Button(this);check.setAllCaps(false);check.setText("CHECK ANSWER");check.setTextSize(17);
        root.addView(check,new LinearLayout.LayoutParams(-1,dp(64)));
        alternative=text("CAN'T USE THIS MISSION? SWITCH TO MATH",12,0xFFE9C58B);
        alternative.setMinHeight(dp(48));alternative.setVisibility(View.GONE);
        root.addView(alternative);alternative.setOnClickListener(v->fallbackToMath("Alternative chosen"));
        GradientDrawable checkShape=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
            new int[]{0xFF8FF0C6,0xFFBCEADB});checkShape.setCornerRadius(dp(20));
        check.setBackground(checkShape);check.setTextColor(BG);
        check.setOnClickListener(v->submit());
        input.setOnEditorActionListener((v,action,event)->{submit();return true;});
        root.addView(new android.view.View(this),new LinearLayout.LayoutParams(1,0,1));
        // Challenge is the only in-app dismissal path while the alarm rings.
        // Android system-level controls and service safety timeout remain available
        // if an accessibility/sensor failure prevents someone from completing it.
        root.addView(text("Questions unlock dismissal. If a camera or sensor fails, switch to Math. Android system alarm controls remain available.",11,0xFF9DBDB2));
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.addView(root);
        FrameLayout stage=new FrameLayout(this);atmosphere=new AmbientMotionView(this);atmosphere.setMode(4);
        stage.addView(atmosphere,new FrameLayout.LayoutParams(-1,-1));
        stage.addView(scroll,new FrameLayout.LayoutParams(-1,-1));
        setContentView(stage);nextQuestion();handler.postDelayed(monitor,1800);
    }
    private void nextQuestion(){
        if(correct>=target){dismissAlarm();return;}
        if(memoryReveal!=null){handler.removeCallbacks(memoryReveal);memoryReveal=null;}
        advancing=false;canAnswer=true;progress.setText("CHALLENGE "+(correct+1)+" / "+target);
        input.setVisibility(View.VISIBLE);check.setVisibility(View.VISIBLE);
        colorAnswers.setVisibility(View.GONE);colorAnswers.removeAllViews();
        check.setText("CHECK ANSWER");
        // Accessibility fallback: even colour, memory and typing tasks can be impossible
        // for some users. Switch to mathematics without granting instant dismissal.
        if(alternative!=null)alternative.setVisibility(
            "math".equals(mission)?View.GONE:View.VISIBLE);
        if(android.animation.ValueAnimator.areAnimatorsEnabled()) {
            prompt.setAlpha(.25f);prompt.setScaleX(.93f);prompt.setScaleY(.93f);
            prompt.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(340).start();
        }
        feedback.setText("");input.setText("");prompt.setTextColor(Color.WHITE);
        input.setInputType(mission.equals("math")||mission.equals("memory")?
            (InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_SIGNED):
            (InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS));
        if("shake".equals(mission)){
            canAnswer=false;input.setVisibility(android.view.View.GONE);check.setVisibility(android.view.View.GONE);
            instruction.setText("Shake deliberately. Set the phone down if you feel dizzy.");
            prompt.setText("0 / "+Math.max(8,target*4)+" SHAKES");
        }else if("steps".equals(mission)){
            canAnswer=false;input.setVisibility(View.GONE);check.setVisibility(View.GONE);
            instruction.setText("Walk safely with your phone. This uses the step detector sensor.");
            prompt.setText(""+motionSteps+" / "+Math.max(4,target*3)+" STEPS");
        }else if("squats".equals(mission)){
            canAnswer=false;input.setVisibility(View.GONE);check.setVisibility(View.GONE);
            instruction.setText("Optional approximate movement counting. Stop if uncomfortable.");
            prompt.setText(""+motionSteps+" / "+Math.max(2,target*2)+" MOVEMENTS");
        }else if("barcode".equals(mission)){
            canAnswer=false;input.setVisibility(View.GONE);check.setVisibility(View.VISIBLE);
            check.setText("SCAN YOUR SAVED CODE");prompt.setText("▦");
            instruction.setText("Scan the same QR/barcode used when you created this alarm.");
            check.setOnClickListener(v->AnchorBarcodeScanner.scan(this,new AnchorBarcodeScanner.Callback(){
                public void scanned(String raw){
                    if(MissionProof.sha256(raw).equals(reference))accepted();
                    else feedback.setText("Wrong code. Find your saved reference.");
                }
                public void unavailable(String reason){fallbackToMath(reason);}
            }));
        }else if("photo".equals(mission)){
            canAnswer=false;input.setVisibility(View.GONE);check.setVisibility(View.VISIBLE);
            check.setText("TAKE MATCHING PHOTO");prompt.setText("◎");
            instruction.setText("Photograph your reference scene. Local image matching is approximate.");
            check.setOnClickListener(v->{try{
                startActivityForResult(new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE),REQUEST_PHOTO);
            }catch(Exception ex){fallbackToMath("Camera unavailable");}});
        }else if("colors".equals(mission)){
            WakeChallengeDeck.Question question=deck.color();
            expected=question.answer;
            prompt.setText(question.prompt);
            prompt.setTextColor(INKS[question.b]);
            instruction.setText(question.instruction);
            input.setVisibility(View.GONE);check.setVisibility(View.GONE);
            buildColorChoices();
        }else if("memory".equals(mission)){
            int n=3+difficulty;
            StringBuilder v=new StringBuilder();for(int i=0;i<n;i++)v.append(random.nextInt(10));
            expected=v.toString();canAnswer=false;
            instruction.setText("Memorise the digits before they disappear.");prompt.setText(expected);
            input.setEnabled(false);
            final int q=correct;
            memoryReveal=()->{
                if(isFinishing()||correct!=q)return;
                canAnswer=true;prompt.setText("? ? ?");instruction.setText("Type the digits you remember in order.");
                input.setEnabled(true);input.requestFocus();
            };
            handler.postDelayed(memoryReveal,Math.max(1900,3600-difficulty*350));
        }else if("typing".equals(mission)){
            String previous=getSharedPreferences(LAST_PROMPTS,MODE_PRIVATE).getString("typing","");
            WakeChallengeDeck.Question question=deck.typing(difficulty,previous);
            expected=question.answer;prompt.setText(question.prompt);instruction.setText(question.instruction);
            getSharedPreferences(LAST_PROMPTS,MODE_PRIVATE).edit().putString("typing",expected).apply();
        }else{
            WakeChallengeDeck.Question question=deck.math(difficulty);
            expected=question.answer;prompt.setText(question.prompt);
            instruction.setText(question.instruction);
        }
        if(!"memory".equals(mission))input.setEnabled(true);
        if(!"barcode".equals(mission)&&!"photo".equals(mission))check.setOnClickListener(v->submit());
    }
    /** Real touch-based Stroop challenge, rather than typing a colour name into a text field. */
    private void buildColorChoices(){
        colorAnswers.setVisibility(View.VISIBLE);colorAnswers.removeAllViews();
        java.util.ArrayList<Integer> positions=new java.util.ArrayList<>();
        for(int i=0;i<COLORS.length;i++)positions.add(i);
        java.util.Collections.shuffle(positions,random);
        for(int r=0;r<2;r++){
            LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);
            for(int col=0;col<3;col++){
                final int k=positions.get(r*3+col);
                TextView tile=text(COLORS[k],12,(k==3?0xFF172629:0xFF152326));
                tile.setGravity(Gravity.CENTER);tile.setMinHeight(dp(60));
                tile.setContentDescription("Choose ink colour "+COLORS[k]);
                GradientDrawable shape=new GradientDrawable();shape.setColor(INKS[k]);shape.setCornerRadius(dp(17));
                tile.setBackground(shape);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(60),1);
                lp.setMargins(dp(4),dp(4),dp(4),dp(4));row.addView(tile,lp);
                tile.setOnClickListener(v->{
                    if(!canAnswer)return;
                    if(COLORS[k].equals(expected))accepted();
                    else {feedback.setText("Not quite. Check whether the task asks for INK or WORD.");
                        v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);}
                });
            }
            colorAnswers.addView(row);
        }
    }
    private void submit(){
        if(!canAnswer){feedback.setText("Memorise first. Your question will appear shortly.");return;}
        String supplied=input.getText().toString().trim();
        if(supplied.isEmpty()){feedback.setText("Enter an answer first.");return;}
        if(AlarmChallengeRules.correct(mission,expected,supplied)){
            accepted();
        }else{feedback.setText("Not quite. Try again.");input.selectAll();}
    }
    private void accepted(){
        // Camera and barcode callbacks are valid successes even with the text field hidden.
        if(advancing)return;
        advancing=true;
        canAnswer=false;
        correct++;
        prompt.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
        if(correct>=target){dismissAlarm();return;}
        feedback.setText("✓  Correct — next challenge!");
        if(AnchorMotion.allowed(this)){
            prompt.animate().cancel();
            prompt.animate().alpha(.15f).scaleX(.88f).scaleY(.88f).setDuration(190)
                .withEndAction(()->{if(!isFinishing())nextQuestion();}).start();
        }else nextQuestion();
    }
    private void fallbackToMath(String reason){
        mission="math";correct=0;motionSteps=0;
        feedback.setText(reason+". Switching to Math so you can dismiss safely.");
        nextQuestion();
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==REQUEST_PHOTO){
            if(result==RESULT_OK&&data!=null&&data.getExtras()!=null){
                Object raw=data.getExtras().get("data");
                if(raw instanceof Bitmap){
                    int distance=MissionProof.hamming(reference,MissionProof.averageHash((Bitmap)raw));
                    if(distance<=20){accepted();return;}
                    feedback.setText("Scene didn't match closely enough ("+distance+"/64). Try another angle.");
                    return;
                }
            }
            feedback.setText("Photo wasn't captured. Switch to Math if the camera is unavailable.");
        }
    }
    private void dismissAlarm(){dismissAlarm(true);}
    private void dismissAlarm(boolean completed){
        AlarmEvents.add(this,completed?"CHALLENGES COMPLETED":"ALARM DISMISSED");
        if(completed&&alarm!=null&&alarm.wakeCheckMinutes>0)
            WakeCheckReceiver.schedule(this,id,alarm.wakeCheckMinutes);
        if(memoryReveal!=null)handler.removeCallbacks(memoryReveal);
        WakeAlarmService.requestStop(this);
        finish();
    }
    @Override protected void onResume(){super.onResume();if(sensorManager!=null){
            if(accelerometer!=null)sensorManager.registerListener(this,accelerometer,SensorManager.SENSOR_DELAY_UI);
            if(stepDetector!=null)sensorManager.registerListener(this,stepDetector,SensorManager.SENSOR_DELAY_NORMAL);
        }
        if(atmosphere!=null)atmosphere.resume();}
    @Override protected void onPause(){if(sensorManager!=null)sensorManager.unregisterListener(this);
        if(atmosphere!=null)atmosphere.pause();super.onPause();}
    @Override public void onSensorChanged(SensorEvent e){
        if(isFinishing())return;
        if("steps".equals(mission)&&e.sensor.getType()==Sensor.TYPE_STEP_DETECTOR){
            motionSteps++;prompt.setText(motionSteps+" / "+Math.max(4,target*3)+" STEPS");
            if(motionSteps>=Math.max(4,target*3))dismissAlarm();return;
        }
        if((!"shake".equals(mission)&&!"squats".equals(mission))||
            e.sensor.getType()!=Sensor.TYPE_ACCELEROMETER)return;
        float x=e.values[0],y=e.values[1],z=e.values[2];
        double force=Math.sqrt(x*x+y*y+z*z);
        long elapsed=android.os.SystemClock.elapsedRealtime();
        if("squats".equals(mission)){
            // Deliberately conservative, approximate motion cycles. Not a medically accurate squat detector.
            float deviation=(float)Math.abs(force-9.81);
            if(deviation>3.1f && elapsed-lastMovement>550)movementPeak=true;
            if(movementPeak&&deviation<1.2f&&elapsed-lastMovement>550){
                movementPeak=false;lastMovement=elapsed;motionSteps++;
                prompt.setText(motionSteps+" / "+Math.max(2,target*2)+" MOVEMENTS");
                if(motionSteps>=Math.max(2,target*2))dismissAlarm();
            }
        }else if(force>18 && elapsed-lastShake>450){
            lastShake=elapsed;shakes++;
            int goal=Math.max(8,target*4);
            prompt.setText(shakes+" / "+goal+" SHAKES");
            if(shakes>=goal)dismissAlarm();
        }
    }
    @Override public void onAccuracyChanged(Sensor sensor,int accuracy){}
    @Override protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);setIntent(intent);
        // singleTop activities must not show stale questions when a different alarm fires.
        String next=intent.getStringExtra("alarm_id");
        if(next!=null&&!next.equals(id)){recreate();}
    }
    @Override protected void onDestroy(){
        handler.removeCallbacks(monitor);
        if(memoryReveal!=null)handler.removeCallbacks(memoryReveal);
        super.onDestroy();
    }
    @Override public void onBackPressed(){
        // The requested wake-up experience cannot be dismissed via Back.
        // If a mission is unavailable, the challenge screen offers Switch to Math.
        android.widget.Toast.makeText(this,"Finish your wake-up challenges to dismiss",android.widget.Toast.LENGTH_SHORT).show();
    }
}
