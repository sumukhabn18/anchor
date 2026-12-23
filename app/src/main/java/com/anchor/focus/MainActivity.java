package com.anchor.focus;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.net.Uri;
import android.content.ActivityNotFoundException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.animation.DecelerateInterpolator;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Anchor: local-first productivity companion with a dedicated OpenGL living world. */
public final class MainActivity extends Activity {
    // Intent routes used by home-screen widget shortcuts.
    public static final String EXTRA_ADD_TASK = "com.anchor.focus.widget.ADD_TASK";
    public static final String EXTRA_OPEN_TASKS = "com.anchor.focus.widget.OPEN_TASKS";
    public static final String EXTRA_OPEN_FOCUS = "com.anchor.focus.widget.OPEN_FOCUS";
    public static final String EXTRA_OPEN_HOME = "com.anchor.focus.widget.OPEN_HOME";
    public static final String EXTRA_SAFE_WORLD = "com.anchor.focus.world.SAFE_2D";
    public static final String EXTRA_EDIT_TASK_ID = "com.anchor.focus.widget.EDIT_TASK_ID";
    private static final int BG=0xFF0A1014, PANEL=0xFF152027, RAISED=0xFF1C2A30;
    private static final int TEXT=0xFFEAF6EF, MUTED=0xFF94AAA5, SOFT=0xFF718B88;
    private static final int MINT=0xFF9BEFBC, GREEN=0xFF427A64, LINE=0xFF293C42;
    private static final int GOLD=0xFFF8CE88, RED=0xFFF4A29E, BLUE=0xFFA8D5F5;
    private static final String[] NAV={"Home","Tasks","Focus","World","Alarms"};
    private final Handler handler=new Handler(Looper.getMainLooper());
    private LinearLayout shell,body,nav,taskResults;
    private AmbientMotionView atmosphere;
    private ScrollView pageScroll;
    private TextView countdown,focusHint,earnedLabel;
    private RingView ring;
    private ForestScene scene;
    private int tab=0,filter=0,duration=60;
    private boolean showFocusInsights=false;
    private boolean selecting=false;private final java.util.LinkedHashSet<String> selected=new java.util.LinkedHashSet<>();
    private int trendMetric=0,trendDay=6;
    private String selectedFocusTask="";
    private static final int EXPORT_REQUEST=621,IMPORT_REQUEST=622;
    private String search="";
    private boolean lastActive=false;
    private boolean firstResume=true;
    private String welcome=HomeLines.next(null);
    private AnchorThemeView selectedTheme;
    private final Runnable ticker=new Runnable(){@Override public void run(){
        boolean active=TaskStore.isFocusing(MainActivity.this);
        if(countdown!=null){long s=active?(TaskStore.remainingMs(MainActivity.this)+999)/1000:duration*60;
            countdown.setText(String.format(Locale.US,"%02d:%02d",s/60,s%60));}
        if(ring!=null)ring.invalidate();
        if(focusHint!=null){focusHint.setText(focusStatus());focusHint.setTextColor(FocusGuardService.guardHealthy(MainActivity.this)?MINT:GOLD);}
        if(lastActive&&!active){if(!MindfulPause.enabled(MainActivity.this))FocusGuardService.stop(MainActivity.this);toast("Session complete. Your forest is growing.");render(false);}
        lastActive=active;
        handler.postDelayed(this,active||tab==2?1000:15000);
    }};

    @Override public void onCreate(Bundle saved){super.onCreate(saved);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        if(Build.VERSION.SDK_INT>=29)getWindow().getDecorView().setSystemUiVisibility(0);
        duration=TaskStore.focusDuration(this);
        lastActive=TaskStore.isFocusing(this);
        shell=column();shell.setBackgroundColor(Color.TRANSPARENT);
        atmosphere=new AmbientMotionView(this);
        pageScroll=new ScrollView(this);pageScroll.setFillViewport(true);pageScroll.setVerticalScrollBarEnabled(false);
        pageScroll.setClipToPadding(false);
        body=column();body.setPadding(d(20),d(20),d(20),d(44));pageScroll.addView(body);
        shell.addView(pageScroll,new LinearLayout.LayoutParams(-1,0,1));
        nav=row();shell.addView(nav,new LinearLayout.LayoutParams(-1,d(75)));
        if(Build.VERSION.SDK_INT>=30){getWindow().setDecorFitsSystemWindows(false);
            shell.setOnApplyWindowInsetsListener((v,in)->{android.graphics.Insets bars=in.getInsets(WindowInsets.Type.systemBars());
                shell.setPadding(0,bars.top,0,bars.bottom);return in;});}
        else shell.setFitsSystemWindows(true);
        FrameLayout stage=new FrameLayout(this);
        stage.addView(atmosphere,new FrameLayout.LayoutParams(-1,-1));
        selectedTheme=new AnchorThemeView(this);
        stage.addView(selectedTheme,new FrameLayout.LayoutParams(-1,-1));
        stage.addView(shell,new FrameLayout.LayoutParams(-1,-1));
        setContentView(stage);render(false);
        // v47 engineering: up to 370 days are scanned per timed task, so keep that off the UI thread.
        final android.content.Context app=getApplicationContext();
        new Thread(()->ReminderScheduler.rescheduleAll(app),"AnchorReminders").start();
        handleWidgetIntent(getIntent());
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleWidgetIntent(intent);
    }
    private void handleWidgetIntent(Intent intent) {
        if (intent == null) return;
        if(intent.getBooleanExtra(EXTRA_OPEN_HOME,false)){
            intent.removeExtra(EXTRA_OPEN_HOME);tab=0;welcome=HomeLines.next(welcome);render(true);return;
        }
        if(intent.getBooleanExtra(EXTRA_SAFE_WORLD,false)){
            intent.removeExtra(EXTRA_SAFE_WORLD);
            tab=3;render(false);return;
        }
        String editId = intent.getStringExtra(EXTRA_EDIT_TASK_ID);
        if (editId != null) {
            intent.removeExtra(EXTRA_EDIT_TASK_ID);
            tab = 1;
            render(false);
            for (TaskStore.Task task : TaskStore.all(this)) {
                if (editId.equals(task.id)) { editTask(task, false); return; }
            }
            return;
        }
        if (intent.getBooleanExtra(EXTRA_ADD_TASK, false)) {
            intent.removeExtra(EXTRA_ADD_TASK);
            tab = 1;
            render(false);
            editTask(null, false);
        } else if (intent.getBooleanExtra(EXTRA_OPEN_TASKS, false)) {
            intent.removeExtra(EXTRA_OPEN_TASKS);
            tab = 1;
            render(false);
        } else if (intent.getBooleanExtra(EXTRA_OPEN_FOCUS, false)) {
            intent.removeExtra(EXTRA_OPEN_FOCUS);
            tab = 2;
            render(false);
        }
    }
    @Override public void onResume(){super.onResume();welcome=HomeLines.next(welcome);render(firstResume);firstResume=false;
        if(selectedTheme!=null)selectedTheme.invalidate();
        Commerce.refreshIfDue(this);
        if(atmosphere!=null){if(AnchorThemeView.current(this)<0)atmosphere.resume();else {atmosphere.pause();atmosphere.invalidate();}}
        if(TaskStore.isBlocking(this) || (MindfulPause.enabled(this) && FocusGuardService.ready(this))) FocusGuardService.start(this);
        handler.removeCallbacks(ticker);handler.post(ticker);}
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
        super.onRequestPermissionsResult(code,permissions,results);
        if(NotificationAccess.onResult(this,code,permissions,results))render(false);
    }
    @Override public void onPause(){handler.removeCallbacks(ticker);if(atmosphere!=null)atmosphere.pause();super.onPause();}
    private int d(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(0);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private GradientDrawable shape(int fill,int radius,int border){GradientDrawable gd=new GradientDrawable();
        if(fill==PANEL)gd.setColors(new int[]{0xFF1A3038,0xFF111E28});
        else if(fill==RAISED)gd.setColors(new int[]{0xFF274048,0xFF1B3037});
        else gd.setColor(fill);gd.setCornerRadius(d(radius));if(border!=0)gd.setStroke(d(1),border);return gd;}
    private void surface(View v,int fill,int radius,int border){v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x1AFFFFFF),shape(fill,radius,border),null));}
    private TextView text(String s,int size,int color,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);
        v.setGravity(Gravity.CENTER_VERTICAL);v.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));return v;}
    private TextView pill(String title, boolean active){TextView v=text(title,12,active?BG:TEXT,true);v.setGravity(Gravity.CENTER);
        v.setPadding(d(15),0,d(15),0);surface(v,active?MINT:RAISED,17,active?0:LINE);v.setMinHeight(d(36));AnchorMotion.touch(v);return v;}
    private TextView action(String title,boolean primary){TextView v=text(title,14,primary?BG:TEXT,true);v.setGravity(Gravity.CENTER);
        v.setPadding(d(18),d(4),d(18),d(4));v.setMinHeight(d(50));surface(v,primary?MINT:RAISED,16,primary?0:LINE);
        AnchorMotion.touch(v);return v;}
    private LinearLayout card(int fill){LinearLayout v=column();v.setPadding(d(18),d(18),d(18),d(18));surface(v,fill,24,LINE);return v;}
    private void gap(LinearLayout p,int h){View v=new View(this);p.addView(v,new LinearLayout.LayoutParams(1,d(h)));}
    private void horizontalSpace(LinearLayout p,int w){View v=new View(this);p.addView(v,new LinearLayout.LayoutParams(d(w),1));}
    private void animated(View v,int delay){AnchorMotion.enter(v,delay);}
    private void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();}
    private void navTo(int n){
        if(n==3){startActivity(new Intent(this,LivingWorldActivity.class));return;}
        if(tab==n)return;tab=n;selecting=false;selected.clear();if(n==0)welcome=HomeLines.next(welcome);if(atmosphere!=null)atmosphere.setMode(n);render(true);handler.removeCallbacks(ticker);handler.post(ticker);
    }
    private void render(boolean animate){
        body.removeAllViews();countdown=null;focusHint=null;ring=null;scene=null;taskResults=null;
        if(tab==0)today();else if(tab==1)tasks();else if(tab==2)focus();else if(tab==4)alarms();else if(tab==5)settings();else forest();
        navigation();if(animate){pageScroll.scrollTo(0,0);for(int i=0;i<Math.min(body.getChildCount(),10);i++)animated(body.getChildAt(i),Math.min(i*40,220));}
    }
    private void navigation(){nav.removeAllViews();
        nav.setVisibility(tab==0?View.GONE:View.VISIBLE);
        if(tab==0)return;
        nav.setPadding(d(12),d(7),d(12),d(6));
        // Glass bar: translucent gradient with a light top edge, after the "glassy tabs" reference.
        GradientDrawable glass=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0xE6203238,0xF20E171C});
        glass.setCornerRadii(new float[]{d(24),d(24),d(24),d(24),0,0,0,0});glass.setStroke(d(1),0x26FFFFFF);
        nav.setBackground(glass);
        for(int i=0;i<NAV.length;i++){int index=i;boolean selected=i==tab;
            LinearLayout cell=column();cell.setGravity(Gravity.CENTER);
            surface(cell,selected?0x2E9BEFBC:0x00000000,17,selected?0x999BEFBC:0);
            if(selected&&android.os.Build.VERSION.SDK_INT>=28){ // mint glow under the active tab
                cell.setElevation(d(8));cell.setOutlineAmbientShadowColor(MINT);cell.setOutlineSpotShadowColor(MINT);}
            NavGlyph icon=new NavGlyph(i,selected);
            cell.addView(icon,new LinearLayout.LayoutParams(d(29),d(29)));
            TextView caption=text(NAV[i],12,selected?MINT:MUTED,selected);caption.setGravity(Gravity.CENTER);cell.addView(caption);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);lp.setMargins(d(2),0,d(2),0);
            nav.addView(cell,lp);cell.setContentDescription(NAV[i]+" tab");
            AnchorMotion.touch(cell);
            if(selected&&AnchorMotion.allowed(this)){
                cell.setScaleX(.92f);cell.setScaleY(.92f);
                cell.animate().scaleX(1f).scaleY(1f).setDuration(260)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(.7f)).start();
            }
            cell.setOnClickListener(v->{v.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);navTo(index);});
        }
    }
    private void header(String eyebrow,String title,String sub){
        LinearLayout bar=row();TextView home=text("‹   ◉ ANCHOR  ·  Home",14,MINT,true);
        home.setGravity(Gravity.CENTER_VERTICAL);
        home.setPadding(d(12),0,d(8),0);
        home.setContentDescription("Return to Anchor Home screen");
        home.setMinHeight(d(52));home.setClickable(true);home.setFocusable(true);
        surface(home,RAISED,16,LINE);
        bar.addView(home,new LinearLayout.LayoutParams(0,d(52),1));
        home.setOnClickListener(v->{navTo(0);pageScroll.smoothScrollTo(0,0);});
        TextView cog=text("⚙",23,MINT,true);cog.setGravity(Gravity.CENTER);
        cog.setContentDescription("Settings");cog.setMinWidth(d(48));cog.setMinHeight(d(48));
        bar.addView(cog);cog.setOnClickListener(v->navTo(5));
        body.addView(bar);gap(body,18);
        TextView over=text(eyebrow.toUpperCase(Locale.US),11,GOLD,true);over.setLetterSpacing(.14f);body.addView(over);gap(body,6);
        TextView main=text(title,34,TEXT,true);main.setLetterSpacing(-.045f);body.addView(main);gap(body,6);
        if(!sub.isEmpty())body.addView(text(sub,14,MUTED,false));gap(body,23);
    }
    private void section(String title,String aside,Runnable click){
        LinearLayout head=row();head.addView(text(title,19,TEXT,true),new LinearLayout.LayoutParams(0,d(35),1));
        if(!aside.isEmpty()){TextView a=text(aside,12,MINT,true);head.addView(a);if(click!=null)a.setOnClickListener(v->click.run());}
        body.addView(head);gap(body,10);
    }
    /** A purpose-built launchpad: no dashboard scroll, no duplicated alarm/focus panels. */
    private void today(){
        header("Your private space",Commerce.homeLine(this,welcome),"Choose what matters right now.");
        List<TaskStore.Task> today=TaskStore.todayTasks(this);
        int open=0;for(TaskStore.Task task:today)if(!task.doneToday())open++;
        int mins=TaskStore.minutesOn(this,TaskStore.today());
        int essence=RealmGameStore.balance(this);int active=0;
        for(WakeAlarmStore.Alarm alarm:WakeAlarmStore.all(this))if(alarm.enabled)active++;
        int[] icons={1,2,3,4};
        String[] titles={"Tasks","Focus","World","Alarms"};
        String[] captions={open+" still to do",mins+" min today",essence+" Essence available",active+" active"};
        for(int row=0;row<2;row++){
            LinearLayout line=row();
            for(int col=0;col<2;col++){
                final int i=row*2+col;final int target=icons[i];
                LinearLayout tile=new MotionTileView(this,target);tile.setGravity(Gravity.CENTER_VERTICAL);
                tile.setPadding(d(18),d(18),d(14),d(18));
                GradientDrawable gradient=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    new int[]{0xFF213E42,0xFF102029});gradient.setCornerRadius(d(24));
                gradient.setStroke(d(1),0xFF355359);
                tile.setBackground(new RippleDrawable(ColorStateList.valueOf(0x339BEFBC),gradient,null));
                FrameLayout iconSlot=new FrameLayout(this);
                iconSlot.setBackground(shape(0xFF2E4C4D,17,0));
                PortalIconView glyph=new PortalIconView(this,target);
                iconSlot.addView(glyph,new FrameLayout.LayoutParams(d(58),d(58),Gravity.CENTER));
                tile.addView(iconSlot,new LinearLayout.LayoutParams(d(72),d(72)));
                gap(tile,22);
                TextView name=text(titles[i],22,TEXT,true);tile.addView(name);
                gap(tile,7);tile.addView(text(captions[i],12,MUTED,false));
                LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,d(196),1);
                params.setMargins(d(3),d(3),d(7),d(7));line.addView(tile,params);
                tile.setContentDescription("Open "+titles[i]+": "+captions[i]);
                tile.setOnClickListener(v->navTo(target));AnchorMotion.touch(tile);
                animated(tile,row*85+col*45);
            }
            body.addView(line);
        }
        List<HabitStore.Habit> habits=HabitStore.all(this);
        LinearLayout habitTile=row();habitTile.setPadding(d(13),d(14),d(8),d(14));
        GradientDrawable habitBg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xFF213E42,0xFF102029});
        habitBg.setCornerRadius(d(24));habitBg.setStroke(d(1),0xFF355359);
        habitTile.setBackground(new RippleDrawable(ColorStateList.valueOf(0x339BEFBC),habitBg,null));
        TextView habitIcon=text("◎",30,MINT,true);habitIcon.setGravity(Gravity.CENTER);habitIcon.setBackground(shape(0xFF2E4C4D,17,0));
        habitTile.addView(habitIcon,new LinearLayout.LayoutParams(d(56),d(56)));
        LinearLayout habitText=new LinearLayout(this);habitText.setOrientation(LinearLayout.VERTICAL);habitText.setPadding(d(11),0,0,0);
        habitText.addView(text("Habits",20,TEXT,true));
        String habitCaption=habits.isEmpty()?"Start your first":HabitStore.doneToday(habits)+" of "+habits.size()+" today";
        habitText.addView(text(habitCaption,12,MUTED,false));
        habitTile.addView(habitText,new LinearLayout.LayoutParams(0,-2,1));
        habitTile.setContentDescription("Open Habits: "+habitCaption);
        habitTile.setOnClickListener(v->startActivity(new Intent(this,HabitsActivity.class)));AnchorMotion.touch(habitTile);
        LinearLayout planTile=row();planTile.setPadding(d(13),d(14),d(8),d(14));
        GradientDrawable planBg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xFF213E42,0xFF102029});
        planBg.setCornerRadius(d(24));planBg.setStroke(d(1),0xFF355359);
        planTile.setBackground(new RippleDrawable(ColorStateList.valueOf(0x339BEFBC),planBg,null));
        TextView planIcon=text("▦",28,GOLD,true);planIcon.setGravity(Gravity.CENTER);planIcon.setBackground(shape(0xFF2E4C4D,17,0));
        planTile.addView(planIcon,new LinearLayout.LayoutParams(d(56),d(56)));
        LinearLayout planText=column();planText.setPadding(d(11),0,0,0);planText.addView(text("Planner",20,TEXT,true));
        planText.addView(text("Week & goals",12,MUTED,false));planTile.addView(planText,new LinearLayout.LayoutParams(0,-2,1));
        planTile.setContentDescription("Open Planner: week, goals and year");
        planTile.setOnClickListener(v->startActivity(new Intent(this,PlannerActivity.class)));AnchorMotion.touch(planTile);
        LinearLayout pairLine=row();
        for(View tile:new View[]{habitTile,planTile}){LinearLayout.LayoutParams half=new LinearLayout.LayoutParams(0,-2,1);
            half.setMargins(d(3),d(3),d(7),d(3));pairLine.addView(tile,half);animated(tile,260);}
        body.addView(pairLine);
        gap(body,13);
        TextView footer=text("One task. One session. One growing world.",12,MUTED,false);
        footer.setGravity(Gravity.CENTER);body.addView(footer);
    }
    // Open the Android system file picker; no storage permission is needed.
    private void chooseBackup(boolean export) {
        Intent intent = new Intent(export ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        if (export) intent.putExtra(Intent.EXTRA_TITLE, "anchor-backup-" + TaskStore.today() + ".json");
        try {
            startActivityForResult(intent, export ? EXPORT_REQUEST : IMPORT_REQUEST);
        } catch (ActivityNotFoundException ex) {
            toast("No compatible file picker found.");
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri selected = data.getData();
        if (requestCode == EXPORT_REQUEST) {
            try (OutputStream stream = getContentResolver().openOutputStream(selected)) {
                if (stream == null) throw new java.io.IOException("Cannot open output file");
                stream.write(TaskStore.exportData(this).getBytes(StandardCharsets.UTF_8));
                stream.flush();
                toast("Anchor backup saved.");
            } catch (Exception ex) {
                toast("Backup export failed: " + ex.getMessage());
            }
        } else if (requestCode == IMPORT_REQUEST) {
            try (InputStream stream = getContentResolver().openInputStream(selected)) {
                if (stream == null) throw new java.io.IOException("Cannot read backup file");
                java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();
                byte[] block = new byte[8192];
                int n;
                while ((n = stream.read(block)) != -1) {
                    if (buffer.size() + n > 4 * 1024 * 1024)
                        throw new java.io.IOException("Backup exceeds 4 MB limit");
                    buffer.write(block, 0, n);
                }
                final String json = new String(buffer.toByteArray(), StandardCharsets.UTF_8);
                new AlertDialog.Builder(this)
                    .setTitle("Restore Anchor backup?")
                    .setMessage("This replaces current tasks, focus history, forest and (when included in the backup) alarms. Export your current data first.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Restore", (dialog, which) -> {
                        if (TaskStore.importData(this, json)) {
                            toast("Anchor backup restored.");
                            render(false);
                        } else {
                            toast("Invalid or incompatible Anchor v5 backup.");
                        }
                    }).show();
            } catch (Exception ex) {
                toast("Backup import failed: " + ex.getMessage());
            }
        }
    }

    private void shortVideoMini(){
        LinearLayout tile=card(PANEL);tile.addView(text("SHORT-VIDEO ACTIVITY",11,GOLD,true));gap(tile,12);
        tile.addView(text("Individual Reels / Shorts views: unavailable",15,TEXT,true));gap(tile,7);
        tile.addView(text("Android Usage Access can measure time spent in Instagram and YouTube, but it cannot identify or count individual Reels or Shorts. Anchor does not use Accessibility because it can interfere with UPI payments.",11,MUTED,false));
        body.addView(tile);
    }
    private void tasks(){header("Your command center","Get it done.","Search, plan, edit and finish without friction.");
        TextView create=action("+  Create a task",true);body.addView(create);create.setOnClickListener(v->editTask(null,false));gap(body,12);
        TextView notebook=action("✎  Open Notes · multiline notebook",false);
        body.addView(notebook);notebook.setOnClickListener(v->startActivity(new Intent(this,NotesActivity.class)));
        gap(body,12);
        int overdue=0;for(TaskStore.Task t:TaskStore.all(this))if(t.overdue()&&!t.archived)overdue++;
        if(overdue>0){TextView organize=action("Move "+overdue+" overdue tasks to tomorrow",false);
            body.addView(organize);organize.setOnClickListener(v->new AlertDialog.Builder(this)
                .setTitle("Reschedule overdue tasks?")
                .setMessage("This changes their due dates, not their completion history.")
                .setNegativeButton("Cancel",null)
                .setPositiveButton("Reschedule",(a,b)->{Calendar c=Calendar.getInstance();c.add(Calendar.DAY_OF_MONTH,1);
                    String date=new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(c.getTime());
                    int moved=TaskStore.shiftOverdue(this,date);toast(moved+" tasks rescheduled");render(false);}).show());gap(body,12);}
        gap(body,5);
        EditText finder=input("Search tasks or notes…",false);finder.setSingleLine(true);finder.setText(search);
        body.addView(finder);gap(body,14);
        HorizontalScrollView hsv=new HorizontalScrollView(this);hsv.setHorizontalScrollBarEnabled(false);LinearLayout tabs=row();
        String[] filters={"All","Today","Upcoming","Overdue","Done","Archive","History"};
        for(int i=0;i<filters.length;i++){final int k=i;TextView chip=pill(filters[i],filter==i);
            tabs.addView(chip);horizontalSpace(tabs,8);chip.setOnClickListener(v->{filter=k;selecting=false;selected.clear();search=finder.getText().toString();render(false);});}
        hsv.addView(tabs);body.addView(hsv);gap(body,20);
        taskResults=column();body.addView(taskResults);refreshTaskList();
        finder.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int n,int x){}
            public void onTextChanged(CharSequence s,int a,int before,int count){search=s.toString();refreshTaskList();}
            public void afterTextChanged(Editable e){} });
    }
    private void refreshTaskList(){if(taskResults==null)return;taskResults.removeAllViews();int n=0;
        if(filter==6){for(String event:TaskStore.history(this)){
            TextView row=text("✓  "+event,13,MUTED,false);row.setPadding(d(8),d(11),d(8),d(11));taskResults.addView(row);n++;
        }
        if(n==0)taskResults.addView(text("Your completed task history will appear here.",13,MUTED,false));return;}
        List<TaskStore.Task> shown=new ArrayList<>();
        for(TaskStore.Task t:TaskStore.ordered(this))if(matches(t))shown.add(t);
        selected.retainAll(ids(shown)); // never act on tasks the current filter hides
        if(!shown.isEmpty())selectionBar(shown);
        for(TaskStore.Task t:shown){showTask(t,taskResults);gap(taskResults,9);n++;}
        if(n==0){LinearLayout empty=card(PANEL);empty.addView(text("No matching tasks. Try another filter or add one.",14,MUTED,false));taskResults.addView(empty);}
        else {TextView count=text(n+" TASK"+(n==1?"":"S"),11,SOFT,true);taskResults.addView(count);}
    }
    private static java.util.Set<String> ids(List<TaskStore.Task> tasks){java.util.Set<String> s=new java.util.HashSet<>();for(TaskStore.Task t:tasks)s.add(t.id);return s;}
    /** "Select" button, or while selecting: count, Select all, Complete, Delete and Cancel. */
    private void selectionBar(List<TaskStore.Task> shown){
        LinearLayout bar=row();
        if(!selecting){
            TextView start=pill("☐  Select",false);bar.addView(start);
            start.setContentDescription("Select several tasks");
            start.setOnClickListener(v->{selecting=true;selected.clear();refreshTaskList();});
        } else {
            TextView count=text(selected.size()+" selected",13,MINT,true);bar.addView(count,new LinearLayout.LayoutParams(0,-2,1));
            boolean all=selected.size()==shown.size();
            TextView pickAll=pill(all?"None":"All",false);bar.addView(pickAll);horizontalSpace(bar,6);
            pickAll.setOnClickListener(v->{if(all)selected.clear();else selected.addAll(ids(shown));refreshTaskList();});
            if(filter!=4){TextView done=pill("✓ Complete",false);bar.addView(done);horizontalSpace(bar,6);
                done.setOnClickListener(v->{if(selected.isEmpty())return;int k=0;
                    for(TaskStore.Task t:shown)if(selected.contains(t.id)&&!t.doneToday()){TaskStore.toggle(this,t.id);k++;}
                    selecting=false;selected.clear();toast(k+" moved to Done");render(false);});}
            TextView del=pill("Delete",true);bar.addView(del);horizontalSpace(bar,6);
            del.setOnClickListener(v->{if(selected.isEmpty())return;int k=selected.size();
                new AlertDialog.Builder(this).setTitle("Delete "+k+" task"+(k==1?"":"s")+"?")
                    .setMessage("Their subtasks and reminders are removed too. You can undo this right after.")
                    .setNegativeButton("Cancel",null)
                    .setPositiveButton("Delete",(a,b)->{int gone=TaskStore.deleteMany(this,new ArrayList<>(selected));
                        selecting=false;selected.clear();render(false);
                        new AlertDialog.Builder(this).setMessage(gone+" deleted")
                            .setNegativeButton("Close",null)
                            .setPositiveButton("Undo",(x,y)->{TaskStore.undoDelete(this);render(false);}).show();}).show();});
            TextView cancel=pill("✕",false);cancel.setContentDescription("Stop selecting");bar.addView(cancel);
            cancel.setOnClickListener(v->{selecting=false;selected.clear();refreshTaskList();});
        }
        taskResults.addView(bar);gap(taskResults,10);
    }
    private boolean matches(TaskStore.Task t){
        String q=search.trim().toLowerCase(Locale.US);if(!q.isEmpty()&&!(t.title+" "+t.notes+" "+t.category).toLowerCase(Locale.US).contains(q))return false;
        if(filter==5)return t.archived;
        if(t.archived)return false;
        if(filter==4)return t.doneToday();
        if(t.doneToday())return false; // completed tasks live only under Done
        if(filter==1)return t.onToday();
        if(filter==2)return !t.doneToday()&&!t.recurring()&&!t.dueDate.isEmpty()&&t.dueDate.compareTo(TaskStore.today())>0;
        if(filter==3)return t.overdue();if(filter==4)return t.doneToday();return true;
    }
    private void showTask(TaskStore.Task t,LinearLayout destination){
        LinearLayout tile=card(PANEL);tile.setPadding(d(14),d(14),d(14),d(14));LinearLayout top=row();
        TextView mark=text(t.doneToday()?"✓":"○",28,t.doneToday()?MINT:SOFT,true);mark.setGravity(Gravity.CENTER);
        top.addView(mark,new LinearLayout.LayoutParams(d(41),d(44)));mark.setContentDescription("Toggle task completion");
        mark.setOnClickListener(v->{boolean was=t.doneToday();AnchorMotion.success(mark,()->{TaskStore.toggle(this,t.id);if(!was&&filter!=4)toast("Moved to Done");render(false);});});
        LinearLayout title=column();TextView name=text(t.title,17,t.doneToday()?MUTED:TEXT,true);
        if(t.doneToday())name.setPaintFlags(name.getPaintFlags()|android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
        title.addView(name);gap(title,5);
        String meta=t.category+"  ·  "+(t.recurring()?"Repeats "+t.repeat:TaskStore.displayDate(t.dueDate))
            +(t.dueTime.isEmpty()?"":" · "+t.dueTime)+(t.priority==2?"  ·  High priority":"")
            +(t.overdue()?"  ·  Overdue":"")+(t.focusMinutes>0?" · "+t.focusMinutes+"m focused":"");
        title.addView(text(meta,12,t.overdue()?RED:MUTED,false));
        top.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        TextView more=text("⋯",23,MUTED,true);more.setGravity(Gravity.CENTER);top.addView(more,new LinearLayout.LayoutParams(d(36),d(44)));
        more.setOnClickListener(v->taskOptions(t));title.setOnClickListener(v->editTask(t,false));tile.addView(top);
        if(!t.subtasks.isEmpty()){
            gap(tile,10);View line=new View(this);line.setBackgroundColor(LINE);tile.addView(line,new LinearLayout.LayoutParams(-1,d(1)));gap(tile,7);
            for(int i=0;i<t.subtasks.size();i++){int index=i;TaskStore.Subtask s=t.subtasks.get(i);
                TextView sub=text((s.done?"☑  ":"☐  ")+s.name,17,s.done?MUTED:TEXT,false);
                sub.setGravity(Gravity.CENTER_VERTICAL);sub.setMinHeight(d(48));
                sub.setPadding(d(10),d(9),d(8),d(9));
                sub.setContentDescription((s.done?"Mark incomplete: ":"Complete subtask: ")+s.name);
                tile.addView(sub);sub.setOnClickListener(v->{if(TaskStore.toggleSubtask(this,t.id,index)&&filter!=4)toast("All steps done · moved to Done");render(false);});}
            gap(tile,8);tile.addView(text(t.subtaskDone()+" / "+t.subtasks.size()+" steps complete",13,MINT,true));
        }
        if(selecting){ // in selection mode a tap anywhere on the card only toggles its selection
            boolean on=selected.contains(t.id);
            mark.setText(on?"☑":"☐");mark.setTextColor(on?MINT:SOFT);more.setVisibility(View.INVISIBLE);
            if(on)tile.setBackground(shape(RAISED,24,MINT));
            View.OnClickListener pick=v->{if(!selected.remove(t.id))selected.add(t.id);refreshTaskList();};
            tile.setOnClickListener(pick);mark.setOnClickListener(pick);title.setOnClickListener(pick);
            for(int i=0;i<tile.getChildCount();i++)tile.getChildAt(i).setOnClickListener(pick);
            tile.setContentDescription((on?"Selected: ":"Not selected: ")+t.title);
        } else {
            View.OnLongClickListener begin=v->{v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
                selecting=true;selected.clear();selected.add(t.id);refreshTaskList();return true;};
            tile.setOnLongClickListener(begin);title.setOnLongClickListener(begin);
        }
        destination.addView(tile);
    }
    private void taskOptions(TaskStore.Task t){
        String[] opts={t.routine?"Edit routine":"Edit task","Mark "+(t.doneToday()?"incomplete":"complete"),
                "Add to My Day","Move to tomorrow","Focus on this task",
                t.archived?"Restore from archive":"Archive task","Delete task"};
        new AlertDialog.Builder(this).setTitle(t.title).setItems(opts,(dialog,index)->{
            if(index==0)editTask(t,false);
            else if(index==1){TaskStore.toggle(this,t.id);render(false);}
            else if(index==2){TaskStore.planToday(this,t.id);toast("Added to My Day");render(false);}
            else if(index==3){Calendar c=Calendar.getInstance();c.add(Calendar.DAY_OF_MONTH,1);
                TaskStore.reschedule(this,t.id,new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(c.getTime()));render(false);}
            else if(index==4){selectedFocusTask=t.id;tab=2;render(true);}
            else if(index==5){TaskStore.archive(this,t.id,!t.archived);render(false);}
            else new AlertDialog.Builder(this).setTitle("Delete task?")
                .setMessage("You can undo the last deletion. This removes the task and its subtasks.").setNegativeButton("Cancel",null)
                .setPositiveButton("Delete",(a,b)->{TaskStore.delete(this,t.id);render(false);
                    new AlertDialog.Builder(this).setMessage("Task deleted")
                        .setNegativeButton("Close",null)
                        .setPositiveButton("Undo",(x,y)->{TaskStore.undoDelete(this);render(false);}).show();}).show();
        }).show();
    }
    private EditText input(String hint,boolean multiline){EditText e=new EditText(this);e.setTextColor(TEXT);e.setHintTextColor(SOFT);e.setTextSize(16);
        e.setHint(hint);e.setSingleLine(!multiline);e.setPadding(d(14),d(12),d(14),d(12));
        e.setBackground(shape(RAISED,14,LINE));if(multiline)e.setMinLines(2);return e;}
    private void editorLabel(LinearLayout box,String label){gap(box,14);TextView v=text(label.toUpperCase(Locale.US),13,MUTED,true);box.addView(v);gap(box,7);}
    private void editTask(TaskStore.Task original,boolean dueToday){
        if(original != null && original.routine && original.recurring()){
            startActivity(new Intent(this,RoutinesActivity.class)
                .putExtra(RoutinesActivity.EXTRA_EDIT_ROUTINE_ID,original.id));
            return;
        }
        TaskStore.Task t=original==null?new TaskStore.Task(""):original;
        LinearLayout form=column();form.setPadding(d(20),d(4),d(20),d(8));
        editorLabel(form,"Task name");EditText title=input("What needs doing?",false);title.setText(t.title);form.addView(title);
        editorLabel(form,"Details · write across multiple lines");EditText notes=input("Notes, links, context…",true);
        notes.setMinLines(5);notes.setGravity(Gravity.TOP|Gravity.START);
        notes.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        notes.setText(t.notes);form.addView(notes,new LinearLayout.LayoutParams(-1,-2));
        editorLabel(form,"Category");EditText category=input("Study / Coding / Personal / Custom",false);
        category.setText(t.category);form.addView(category);
        editorLabel(form,"Priority");Spinner priority=new Spinner(this);ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Low","Normal","High"});
        priority.setAdapter(adapter);priority.setSelection(t.priority);priority.setBackground(shape(RAISED,14,LINE));form.addView(priority,new LinearLayout.LayoutParams(-1,d(48)));
        editorLabel(form,"Schedule");LinearLayout dates=row();
        final String[] date={dueToday&&original==null?TaskStore.today():t.dueDate};
        TextView pick=action(date[0].isEmpty()?"Choose date":TaskStore.displayDate(date[0]),false);
        dates.addView(pick,new LinearLayout.LayoutParams(0,d(48),1));horizontalSpace(dates,8);
        TextView clear=action("Clear",false);dates.addView(clear);clear.setOnClickListener(v->{date[0]="";pick.setText("Choose date");});
        pick.setOnClickListener(v->{Calendar cal=Calendar.getInstance();if(!date[0].isEmpty())try{
            Date chosen=new SimpleDateFormat("yyyy-MM-dd",Locale.US).parse(date[0]);if(chosen!=null)cal.setTime(chosen);
        }catch(Exception ignored){}
            new DatePickerDialog(this,(picker,y,m,dd)->{date[0]=String.format(Locale.US,"%04d-%02d-%02d",y,m+1,dd);pick.setText(TaskStore.displayDate(date[0]));},
                cal.get(Calendar.YEAR),cal.get(Calendar.MONTH),cal.get(Calendar.DAY_OF_MONTH)).show();});
        form.addView(dates);
        editorLabel(form,"Time (optional)");LinearLayout timeLine=row();
        EditText dueTime=input("HH:mm — e.g. 18:30",false);dueTime.setText(t.dueTime);
        timeLine.addView(dueTime,new LinearLayout.LayoutParams(0,d(49),1));horizontalSpace(timeLine,8);
        TextView clock=action("Pick",false);timeLine.addView(clock);
        clock.setOnClickListener(v->{Calendar cal=Calendar.getInstance();
            if(dueTime.getText().toString().matches("[0-2][0-9]:[0-5][0-9]")){
                String[] parts=dueTime.getText().toString().split(":");
                cal.set(Calendar.HOUR_OF_DAY,Integer.parseInt(parts[0]));cal.set(Calendar.MINUTE,Integer.parseInt(parts[1]));}
            new TimePickerDialog(this,(picker,h,m)->dueTime.setText(String.format(Locale.US,"%02d:%02d",h,m)),
                cal.get(Calendar.HOUR_OF_DAY),cal.get(Calendar.MINUTE),true).show();});
        form.addView(timeLine);
        editorLabel(form,"Checklist — one step per line");EditText steps=input("Read chapter\nSolve problems\nReview notes",true);
        StringBuilder sub=new StringBuilder();for(TaskStore.Subtask s:t.subtasks){if(sub.length()>0)sub.append('\n');sub.append(s.name);}
        steps.setText(sub.toString());form.addView(steps);
        editorLabel(form,"Repeat rule");Spinner repeat=new Spinner(this);
        ArrayAdapter<String> repeatAdapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,TaskStore.REPEAT);
        repeat.setAdapter(repeatAdapter);repeat.setBackground(shape(RAISED,14,LINE));form.addView(repeat,new LinearLayout.LayoutParams(-1,d(48)));
        String rule=t.daily?"daily":t.repeat;
        int repeatIndex=0;for(int i=0;i<TaskStore.REPEAT.length;i++)if(TaskStore.REPEAT[i].equalsIgnoreCase(rule))repeatIndex=i;
        repeat.setSelection(repeatIndex);
        editorLabel(form,"Estimated work (minutes)");EditText estimate=input("25",false);
        estimate.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);estimate.setText(String.valueOf(t.estimatedMinutes));form.addView(estimate);
        gap(form,12);CheckBox myDay=new CheckBox(this);myDay.setText("Include in My Day today");
        myDay.setTextColor(TEXT);myDay.setChecked(dueToday||TaskStore.today().equals(t.myDayDate));form.addView(myDay);
        ScrollView scroll=new ScrollView(this);scroll.addView(form);scroll.setFillViewport(false);
        AlertDialog dlg=new AlertDialog.Builder(this).setTitle(original==null?"New task":"Edit task")
                .setView(scroll).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();
        dlg.setOnShowListener(v->{dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(btn->{
            String name=title.getText().toString().trim();if(name.isEmpty()){title.setError("Task name is required");return;}
            String time=dueTime.getText().toString().trim();if(!time.isEmpty()&&!time.matches("(?:[01][0-9]|2[0-3]):[0-5][0-9]")){
                dueTime.setError("Use 24-hour HH:mm (e.g. 09:30)");return;}
            t.title=name;t.notes=notes.getText().toString().trim();t.category=category.getText().toString().trim();
            if(t.category.isEmpty())t.category="Personal";
            t.priority=priority.getSelectedItemPosition();t.dueDate=date[0];t.dueTime=time;
            int ruleIndex=repeat.getSelectedItemPosition();t.repeat=TaskStore.REPEAT[ruleIndex].toLowerCase(Locale.US);
            t.daily=ruleIndex==1;t.myDayDate=myDay.isChecked()?TaskStore.today():"";
            try{t.estimatedMinutes=Math.max(5,Math.min(600,Integer.parseInt(estimate.getText().toString().trim())));}
            catch(NumberFormatException ignored){t.estimatedMinutes=25;}
            java.util.HashMap<String,Boolean> old=new java.util.HashMap<>();for(TaskStore.Subtask s:t.subtasks)old.put(s.name,s.done);
            t.subtasks.clear();String[] lines=steps.getText().toString().split("\\n");
            for(String line:lines){String step=line.trim();if(!step.isEmpty())t.subtasks.add(new TaskStore.Subtask(step,Boolean.TRUE.equals(old.get(step))));}
            TaskStore.upsert(this,t);ReminderScheduler.schedule(this,t);dlg.dismiss();render(false);
            if(!t.dueTime.isEmpty())NotificationAccess.askInContext(this,"reminder");
        });});dlg.show();
    }

    /** One compact dashboard with metric tabs; unavailable history is not zero. */
    private void focusTrends(){
        section("Your activity","LAST 7 DAYS",null);
        LinearLayout panel=card(PANEL);panel.setPadding(d(14),d(17),d(14),d(14));
        body.addView(panel);gap(body,14);
        final int[] focused=new int[7];final String[] days=new String[7],dates=new String[7];
        for(int i=0;i<7;i++){
            Calendar date=Calendar.getInstance();date.add(Calendar.DAY_OF_MONTH,i-6);
            focused[i]=TaskStore.minutesOn(this,new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(date.getTime()));
            days[i]=new SimpleDateFormat("EEE",Locale.US).format(date.getTime());
            dates[i]=new SimpleDateFormat("EEE, d MMM",Locale.US).format(date.getTime());
        }
        drawActivityPanel(panel,focused,days,dates,null,true);
        if(UsageReader.permitted(this))new Thread(()->{
            UsageReader.Week week=UsageReader.week(getApplicationContext());
            runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()&&panel.getParent()==body)drawActivityPanel(panel,focused,days,dates,week,false);});
        },"AnchorUsageHistory").start();
    }
    private void drawActivityPanel(LinearLayout panel,int[] focused,String[] days,String[] dates,UsageReader.Week week,boolean initial){
        panel.removeAllViews();LinearLayout tabs=row();String[] names={"Focus","Screen","Social"};
        for(int i=0;i<3;i++){final int metric=i;TextView t=pill(names[i],trendMetric==i);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,d(42),1);lp.setMargins(d(2),0,d(2),0);tabs.addView(t,lp);
            t.setOnClickListener(v->{trendMetric=metric;drawActivityPanel(panel,focused,days,dates,week,true);});}
        panel.addView(tabs);gap(panel,16);
        if(trendMetric!=0&&week==null){
            panel.addView(text(UsageReader.permitted(this)?"Reading Android activity…":"Usage access required",16,TEXT,true));gap(panel,8);
            if(!UsageReader.permitted(this)){TextView grant=action("Enable usage access",false);panel.addView(grant);grant.setOnClickListener(v->startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));}return;
        }
        int[] values=focused.clone(),secondary=trendMetric==2?new int[7]:null;int color=trendMetric==0?MINT:trendMetric==1?BLUE:0xFFD6A6F4;
        int available=0;boolean partial=false;long total=0;
        for(int i=0;i<7;i++){
            if(trendMetric!=0){UsageTimeline.Day day=week.days[i];values[i]=!day.available?-1:(int)((trendMetric==1?day.screen:day.instagram)/60000L);
                if(secondary!=null)secondary[i]=day.available?(int)(day.youtube/60000L):0;
                partial|=day.partial;}
            if(values[i]>=0){available++;total+=values[i]+(secondary==null?0:secondary[i]);}
        }
        LinearLayout stats=row();LinearLayout weekly=column();weekly.addView(text(available==7?"THIS WEEK":"RECORDED DAYS",10,MUTED,true));
        weekly.addView(text(available==0?"—":DurationLabel.full(total),26,TEXT,true));stats.addView(weekly,new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout daily=column();TextView date=text(dates[trendDay],11,MUTED,false);date.setGravity(Gravity.END);daily.addView(date);
        TextView selected=text(values[trendDay]<0?"—":DurationLabel.full(values[trendDay]+(secondary==null?0:secondary[trendDay])),19,color,true);selected.setGravity(Gravity.END);daily.addView(selected);stats.addView(daily);panel.addView(stats);gap(panel,9);
        final int[] second=secondary;
        TextView detail=text("Tap a day to inspect",12,MUTED,false);
        Runnable updateDetail=()->{if(trendMetric==2){int k=trendDay;detail.setText(values[k]<0?"No retained usage events":"Instagram  "+DurationLabel.full(values[k])+"   ·   YouTube  "+DurationLabel.full(second[k]));}else detail.setText(trendMetric==0?"Completed Focus sessions only":"Foreground app time · Android estimate");};
        updateDetail.run();
        FocusTrendsView chart=new FocusTrendsView(this,values,secondary,days,color,trendDay,initial&&AnchorMotion.allowed(this),i->{trendDay=i;date.setText(dates[i]);selected.setText(values[i]<0?"—":DurationLabel.full(values[i]+(second==null?0:second[i])));updateDetail.run();});
        panel.addView(chart,new LinearLayout.LayoutParams(-1,d(220)));gap(panel,8);
        if(trendMetric==2){LinearLayout legend=row();legend.addView(text("● Instagram",12,color,true));horizontalSpace(legend,15);legend.addView(text("● YouTube",12,0xFFF1BD86,true));panel.addView(legend);gap(panel,5);}
        panel.addView(detail);gap(panel,7);
        if(trendMetric!=0&&(available<7||partial))panel.addView(text("Incomplete Android history · — means unavailable. Totals cover recorded time only.",11,GOLD,false));
        if(trendMetric==2){TextView info=text("Individual Reels / Shorts counts unavailable  ⓘ",11,MUTED,false);gap(panel,6);panel.addView(info);info.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Short-video tracking").setMessage("Android Usage Access reports app sessions, not individual videos. Social time includes all Instagram and YouTube activity. Anchor does not enable Accessibility, which may interfere with UPI payments.").setPositiveButton("OK",null).show());}
    }

    private String focusStatus(){
        if(!TaskStore.isFocusing(this))return "READY WHEN YOU ARE";
        if(TaskStore.isPaused(this))return "SESSION PAUSED";
        return FocusGuardService.guardHealthy(this)?"FOCUS GUARD RUNNING":"TIMER RUNNING · GUARD NOT VERIFIED";
    }
    private void focus(){
        header("Make time for what matters","Focus.","One session at a time.");
        LinearLayout selector=card(PANEL);selector.addView(text("FOCUS WITH INTENTION",11,MINT,true));gap(selector,8);
        List<TaskStore.Task> choices=new ArrayList<>();choices.add(new TaskStore.Task("General deep work"));
        for(TaskStore.Task t:TaskStore.ordered(this))if(!t.archived&&!t.doneToday())choices.add(t);
        String[] names=new String[choices.size()];int focusChoice=0;
        for(int i=0;i<choices.size();i++){TaskStore.Task t=choices.get(i);
            names[i]=t.title+(i==0?"":"  ·  "+t.estimatedMinutes+"m estimated");
            if(t.id.equals(selectedFocusTask))focusChoice=i;}
        Spinner taskPicker=new Spinner(this);
        ArrayAdapter<String> taskAdapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,names);
        taskPicker.setAdapter(taskAdapter);taskPicker.setSelection(focusChoice);
        taskPicker.setEnabled(!TaskStore.isFocusing(this));selector.addView(taskPicker);
        body.addView(selector);gap(body,14);
        LinearLayout timerCard=card(PANEL);timerCard.setGravity(Gravity.CENTER_HORIZONTAL);
        ring=new RingView();timerCard.addView(ring,new LinearLayout.LayoutParams(d(250),d(250)));gap(timerCard,5);
        boolean active=TaskStore.isFocusing(this);boolean paused=TaskStore.isPaused(this);
        focusHint=text(focusStatus(),12,FocusGuardService.guardHealthy(this)?MINT:GOLD,true);
        focusHint.setGravity(Gravity.CENTER);timerCard.addView(focusHint);gap(timerCard,16);
        LinearLayout presets=row();presets.setGravity(Gravity.CENTER);
        for(int m:new int[]{25,45,60,90}){TextView p=pill(m+"m",duration==m);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,d(37),1);
            lp.setMargins(d(3),0,d(3),0);presets.addView(p,lp);p.setAlpha(active?.55f:1f);
            p.setOnClickListener(v->{if(!TaskStore.isFocusing(this)){duration=m;render(false);}});}
        timerCard.addView(presets);gap(timerCard,17);
        if(!active){TextView start=action("▶  Start focus session",true);timerCard.addView(start);
            start.setOnClickListener(v->{String task=taskPicker.getSelectedItemPosition()>0?
                    choices.get(taskPicker.getSelectedItemPosition()).id:"";
                selectedFocusTask=task;
                if(!FocusGuardService.ready(this)){
                    new AlertDialog.Builder(this).setTitle("Focus blocker needs two permissions")
                        .setMessage("Anchor uses Usage Access to detect the foreground app, then an overlay ONLY over apps you selected for blocking. It does not use Accessibility. Payment apps are never selected by Anchor, but payment-app compatibility must be tested on your device. Without both permissions the timer works, but apps are not blocked.")
                        .setNegativeButton("Not now",null)
                        .setNeutralButton("Timer only",(a,b)->{TaskStore.startFocus(this,duration,task);lastActive=true;render(false);NotificationAccess.askInContext(this,"focus");})
                        .setPositiveButton("Set up blocking",(a,b)->openGuardSettings())
                        .show();return;
                }
                TaskStore.startFocus(this,duration,task);NotificationAccess.askInContext(this,"focus");
                FocusGuardService.start(this);lastActive=true;render(false);});}
        else {TextView pause=action(paused?"▶  Resume focus + blocking":"Ⅱ  Emergency pause",true);
            timerCard.addView(pause);pause.setOnClickListener(v->{if(TaskStore.isPaused(this)){
                    TaskStore.resumeFocus(this);FocusGuardService.start(this);
                }else{TaskStore.pauseFocus(this);FocusGuardService.stop(this);}
                render(false);});gap(timerCard,9);
            TextView stop=action("End session · no credit",false);timerCard.addView(stop);
            stop.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("End this session?")
                .setMessage("Unfinished sessions don't earn forest progress. Emergency pause keeps your place.")
                .setNegativeButton("Keep focusing",null)
                .setPositiveButton("End",(a,b)->{TaskStore.stopFocus(this);FocusGuardService.stop(this);lastActive=false;render(false);}).show());}
        gap(timerCard,12);timerCard.addView(text("Pausing stops the Focus clock and guard. If enabled, Mindful Pause still applies. Breaks earn no credit.",11,MUTED,false));
        body.addView(timerCard);gap(body,16);
        focusTrends();
        focusTools();gap(body,15);
        mindfulPanel();gap(body,18);
        TextView expand=action(showFocusInsights?"Hide insights ↑":"App use, blockers & insights ↓",false);
        body.addView(expand);expand.setOnClickListener(v->{showFocusInsights=!showFocusInsights;render(false);});
        gap(body,14);
        if(showFocusInsights){
        if(active&&!TaskStore.focusedTask(this).isEmpty())for(TaskStore.Task t:TaskStore.all(this))
            if(t.id.equals(TaskStore.focusedTask(this))){body.addView(text("Working on: "+t.title,14,MINT,true));gap(body,14);break;}
        section("Your most-used apps","Today",null);usageSection();gap(body,22);
        } // end optional focus insights
    }
    /** Dedicated tools, not extra permanent homepage icons. */
    private void focusTools(){
        section("FOCUS TOOLS","",null);
        LinearLayout row=row();
        TextView pomo=action("Pomodoro Studio  →",false);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,d(54),1);p.rightMargin=d(5);
        row.addView(pomo,p);pomo.setOnClickListener(v->startActivity(new Intent(this,PomodoroActivity.class)));
        TextView sounds=action("Sound Studio  ♪",false);
        LinearLayout.LayoutParams a=new LinearLayout.LayoutParams(0,d(54),1);a.leftMargin=d(5);
        row.addView(sounds,a);sounds.setOnClickListener(v->startActivity(new Intent(this,AnchorSoundStudioActivity.class)));
        body.addView(row);
        gap(body,8);
        body.addView(text("Classic, Deep Work, custom work/break cycles · Rain, wind, forest and more.",12,MUTED,false));
    }
    /** Voluntary, separately configured delay BEFORE using distractions outside a Focus session. */
    private void mindfulPanel(){
        section("MINDFUL PAUSE","Outside Focus",null);
        LinearLayout panel=card(PANEL);
        panel.addView(text("A moment to reconsider.",17,TEXT,true));gap(panel,6);
        panel.addView(text("Wait before continuing to selected apps.",12,MUTED,false));gap(panel,7);
        CheckBox enabled=new CheckBox(this);enabled.setText("Enable Mindful Pause");
        enabled.setTextColor(TEXT);enabled.setChecked(MindfulPause.enabled(this));panel.addView(enabled);
        enabled.setOnCheckedChangeListener((button,on)->{
            MindfulPause.setEnabled(this,on);
            if(on){if(FocusGuardService.ready(this))FocusGuardService.start(this);
                else new AlertDialog.Builder(this).setTitle("Permission required")
                    .setMessage("Mindful Pause uses Usage Access and Display over other apps. No Accessibility service is used. Payments may still reject overlay permission, even without an overlay on their screen.")
                    .setPositiveButton("Review permissions",(a,b)->openGuardSettings())
                    .setNegativeButton("Later",null).show();
            }else FocusGuardService.stop(this);
            handler.postDelayed(()->{if(tab==2&&!isFinishing())render(false);},650);
        });gap(panel,8);
        panel.addView(text("WAIT BEFORE CONTINUING",11,MINT,true));gap(panel,7);
        LinearLayout time=row();int seconds=MindfulPause.seconds(this);
        for(int delay:new int[]{15,20,30}){
            TextView pill=pill(delay+" sec",delay==seconds);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,d(44),1);lp.setMargins(d(3),0,d(3),0);
            time.addView(pill,lp);pill.setOnClickListener(v->{MindfulPause.setSeconds(this,delay);render(false);});
        }panel.addView(time);gap(panel,10);
        TextView choose=action("Choose apps for Mindful Pause  →",false);panel.addView(choose);
        choose.setOnClickListener(v->chooseMindfulApps());gap(panel,9);
        panel.addView(text(MindfulPause.selected(this).size()+" apps selected · "+(FocusGuardService.mindfulHealthy(this)?"Guard running":MindfulPause.enabled(this)?"Guard not running — review permissions":"Guard off"),12,MUTED,false));
        if(MindfulPause.enabled(this)&&!FocusGuardService.mindfulHealthy(this)){gap(panel,7);TextView retry=action("Check / restart guard",false);panel.addView(retry);retry.setOnClickListener(v->{if(!FocusGuardService.ready(this))openGuardSettings();else {FocusGuardService.start(this);handler.postDelayed(()->render(false),500);}});}
        gap(panel,7);TextView about=text("How the guard works  ⓘ",11,MUTED,false);panel.addView(about);about.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Mindful Pause").setMessage("Android detects apps after launch. Keep the guard notification active. The pause covers detected apps but is not a system-level launch lock. Payment and system apps are exempt.").setPositiveButton("OK",null).show());
        body.addView(panel);
    }
    private void chooseMindfulApps(){
        if(!UsageReader.permitted(this)){openGuardSettings();return;}
        List<UsageReader.UsedApp> apps=UsageReader.installed(this);
        LinearLayout list=column();list.setPadding(d(18),d(8),d(18),d(8));
        final java.util.HashSet<String> added=new java.util.HashSet<>();
        final java.util.Set<String> selection=MindfulPause.selected(this);
        for(UsageReader.UsedApp app:apps){
            
            if(FocusGuardPolicy.protectedPackage(app.pkg)||!added.add(app.pkg))continue;
            CheckBox cb=new CheckBox(this);cb.setText(app.label);cb.setTextColor(TEXT);
            cb.setChecked(selection.contains(app.pkg));list.addView(cb);
            cb.setOnCheckedChangeListener((v,on)->MindfulPause.select(this,app.pkg,on));
        }
        if(added.isEmpty())list.addView(text("No selectable installed apps found.",13,TEXT,false));
        ScrollView scroll=new ScrollView(this);scroll.addView(list);
        new AlertDialog.Builder(this).setTitle("Choose apps to pause")
            .setView(scroll).setPositiveButton("Done",(d,w)->{if(MindfulPause.enabled(this))FocusGuardService.start(this);render(false);}).show();
    }
    private void usageSection(){
        if(!UsageReader.permitted(this)){
            TextView setup=action("Enable usage tracking in Settings  →",false);
            setup.setOnClickListener(v->navTo(5));body.addView(setup);return;
        }
        LinearLayout tools=card(PANEL);
        boolean ready=FocusGuardService.ready(this);
        boolean guarding=FocusGuardService.guardHealthy(this);
        TextView status=text(guarding?"●  BLOCKER RUNNING · NO ACCESSIBILITY":
            ready?"●  BLOCKER READY · START A FOCUS SESSION":"○  SET UP APP BLOCKING",
            13,ready?MINT:GOLD,true);
        tools.addView(status);gap(tools,6);
        tools.addView(text("Choose distracting apps below. During an active Focus session, Anchor covers selected apps using Usage Access and a temporary overlay. UPI/payment apps remain allowed. This method is less tamper-resistant than Accessibility and depends on Android background-service policies. If the blocker stops, the notification and Focus screen help you verify it.",12,MUTED,false));
        gap(tools,10);
        TextView permission=action(ready?"Review blocking permissions":"ENABLE APP BLOCKING  →",false);
        tools.addView(permission);permission.setOnClickListener(v->openGuardSettings());
        body.addView(tools);gap(body,11);
        List<UsageReader.UsedApp> most=UsageReader.today(this);
        if(most.isEmpty()){LinearLayout empty=card(PANEL);empty.addView(text("No retained app-usage sessions for today. Android may not provide complete history.",12,MUTED,false));body.addView(empty);return;}
        Set<String> blocked=TaskStore.blocked(this);int rank=1;
        for(UsageReader.UsedApp app:most){if(rank>18)break;final int number=rank++;
            LinearLayout entry=card(PANEL);entry.setPadding(d(12),d(10),d(12),d(10));
            LinearLayout line=row();TextView order=text(String.format(Locale.US,"%02d",number),14,SOFT,true);
            line.addView(order,new LinearLayout.LayoutParams(d(38),d(43)));
            LinearLayout info=column();TextView label=text(app.label,14,TEXT,true);label.setMaxLines(1);info.addView(label);
            int cap=TaskStore.limitFor(this,app.pkg);
            info.addView(text(formatDuration(app.ms)+" today"+(cap>0?" · limit "+cap+"m":""),11,MUTED,false));
            line.addView(info,new LinearLayout.LayoutParams(0,-2,1));
            CheckBox select=new CheckBox(this);select.setButtonTintList(ColorStateList.valueOf(MINT));
            boolean protectedApp=FocusGuardPolicy.protectedPackage(app.pkg);
            select.setChecked(!protectedApp && blocked.contains(app.pkg));
            select.setEnabled(!protectedApp);select.setContentDescription(protectedApp?"Payment/system app always allowed":"Block "+app.label);
            select.setOnCheckedChangeListener((v,on)->{Set<String> set=TaskStore.blocked(this);
                if(on&&!FocusGuardPolicy.protectedPackage(app.pkg))set.add(app.pkg);
                else set.remove(app.pkg);TaskStore.setBlocked(this,set);});
            if(protectedApp)info.addView(text("ALWAYS ALLOWED · payments/system",10,MINT,true));
            line.addView(select);entry.addView(line);
            entry.setOnClickListener(v->{if(!protectedApp)select.setChecked(!select.isChecked());});
            entry.setOnLongClickListener(v->{if(!protectedApp)appOptions(app);return true;});
            body.addView(entry);gap(body,8);
        }
        gap(body,12);section("Weekly usage ranking","7 days",null);
        List<UsageReader.UsedApp> week=UsageReader.last7Days(this);
        for(int i=0;i<Math.min(5,week.size());i++){
            UsageReader.UsedApp app=week.get(i);
            LinearLayout item=card(PANEL);LinearLayout line=row();
            line.addView(text((i+1)+"  "+app.label,13,TEXT,true),new LinearLayout.LayoutParams(0,d(25),1));
            line.addView(text(formatDuration(app.ms),12,MINT,true));item.addView(line);
            body.addView(item);gap(body,6);
        }
    }
    private void appOptions(UsageReader.UsedApp app){
        new AlertDialog.Builder(this).setTitle(app.label)
            .setItems(new String[]{"Set limit (enforced in Focus)","Remove limit","Allow 5-minute exception"},
                (dialog,which)->{
                    if(which==0){EditText input=input("Minutes per day (e.g. 30)",false);
                        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
                        input.setText(String.valueOf(Math.max(15,TaskStore.limitFor(this,app.pkg))));
                        new AlertDialog.Builder(this).setTitle("Daily cap for "+app.label)
                            .setView(input).setNegativeButton("Cancel",null)
                            .setPositiveButton("Save",(a,b)->{try{
                                int minutes=Integer.parseInt(input.getText().toString());
                                TaskStore.setLimit(this,app.pkg,minutes);render(false);
                            }catch(Exception ex){toast("Enter a valid number of minutes");}}).show();
                    }else if(which==1){TaskStore.setLimit(this,app.pkg,0);render(false);}
                    else {TaskStore.allowAppBriefly(this,app.pkg,5);
                        toast("5-minute exception for "+app.label);}
                }).show();
    }
    private void dashboardInsights(){
        section("Your weekly momentum","Last 7 days",null);
        LinearLayout plot=card(PANEL);plot.addView(text("TASKS  /  FOCUS MINUTES",11,MINT,true));gap(plot,11);
        int max=1;int[] minutes=new int[7],done=new int[7];String[] day=new String[7];
        for(int i=0;i<7;i++){Calendar c=Calendar.getInstance();c.add(Calendar.DAY_OF_MONTH,i-6);
            day[i]=new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(c.getTime());
            minutes[i]=TaskStore.minutesOn(this,day[i]);done[i]=TaskStore.completionsOn(this,day[i]);
            max=Math.max(max,minutes[i]);}
        for(int i=0;i<7;i++){LinearLayout r=row();r.addView(text(day[i].substring(5),11,MUTED,false),new LinearLayout.LayoutParams(d(46),d(30)));
            FrameLayout track=new FrameLayout(this);track.setBackground(shape(RAISED,6,0));
            View bar=new View(this);bar.setBackground(shape(MINT,6,0));
            FrameLayout.LayoutParams b=new FrameLayout.LayoutParams(0,d(12),Gravity.CENTER_VERTICAL);track.addView(bar,b);
            r.addView(track,new LinearLayout.LayoutParams(0,d(22),1));
            final int value=minutes[i],maxValue=max;
            track.post(()->{FrameLayout.LayoutParams layout=(FrameLayout.LayoutParams)bar.getLayoutParams();
                layout.width=Math.round((float)value/maxValue*track.getWidth());bar.setLayoutParams(layout);});
            r.addView(text("  "+minutes[i]+"m · "+done[i]+"✓",11,TEXT,false));plot.addView(r);}
        body.addView(plot);
    }
    private String formatDuration(long ms){long mins=ms/60000;if(mins>=60)return (mins/60)+"h "+(mins%60)+"m";return Math.max(1,mins)+"m";}
    private void openGuardSettings(){
        boolean usage=UsageReader.permitted(this);
        boolean overlay=Build.VERSION.SDK_INT>=26&&Settings.canDrawOverlays(this);
        String msg="Step 1: Allow Usage Access so Anchor can identify which APP (not its screen contents) is open. "
            +"Step 2: Allow Display over other apps for selected distractions. Anchor never requests Accessibility. "
            +"Payments may still be restricted by individual payment apps if they detect an active overlay. "
            +"If payments fail, turn off Display over other apps and use Timer-only Focus. "
            +"Mindful Pause may also monitor selected apps outside Focus when explicitly enabled.\n\n"+
            "Usage Access: "+(usage?"ON":"OFF")+"     Display over other apps: "+(overlay?"ON":"OFF");
        new AlertDialog.Builder(this).setTitle("Focus blocking · UPI-aware trial")
            .setMessage(msg)
            .setNegativeButton("Cancel",null)
            .setPositiveButton(usage?"Overlay permission":"Usage Access",(a,b)->{
                try{if(!UsageReader.permitted(this))startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
                else startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));}
                catch(Exception e){toast("Open Settings → Apps → Special app access");}
            }).show();
    }
    /** Dedicated fifth tab: shows actual saved alarms and quick actions, not another redundant menu. */
    private void alarms(){
        header("Wake with intention", "Your alarms.",
            "Choose your sound, set your schedule, and solve to dismiss.");
        List<WakeAlarmStore.Alarm> all=WakeAlarmStore.all(this);
        WakeAlarmStore.Alarm next=null;long nextWhen=Long.MAX_VALUE;int enabled=0;
        for(WakeAlarmStore.Alarm alarm:all){
            if(!alarm.enabled)continue;enabled++;
            long when=WakeAlarmScheduler.nextAt(alarm);
            if(when>0&&when<nextWhen){nextWhen=when;next=alarm;}
        }
        LinearLayout hero=card(PANEL);hero.addView(text("NEXT WAKE-UP",12,GOLD,true));gap(hero,10);
        if(next!=null){
            String at=new SimpleDateFormat(android.text.format.DateFormat.is24HourFormat(this)?"HH:mm":"h:mm a",Locale.getDefault()).format(new Date(nextWhen));
            hero.addView(text(at,43,TEXT,true));gap(hero,8);
            hero.addView(text(next.label+"  ·  "+new SimpleDateFormat("EEE, d MMM",Locale.getDefault()).format(new Date(nextWhen)),13,MUTED,false));
        }else{hero.addView(text("No active alarm",29,TEXT,true));gap(hero,8);
            hero.addView(text("Create an alarm to start your morning with purpose.",13,MUTED,false));}
        gap(hero,14);
        if(!WakeAlarmScheduler.canSchedule(this))hero.addView(text("Exact alarms need permission before they will ring reliably.",12,GOLD,true));
        else hero.addView(text(enabled+" alarm"+(enabled==1?"":"s")+" active  ·  Challenge dismissal",12,MINT,true));
        body.addView(hero);gap(body,14);
        if(enabled>0 && !WakeAlarmService.canShowWakeScreen(this)){
            LinearLayout warning=card(RAISED);
            warning.addView(text("WAKE SCREEN NEEDS ANDROID ACCESS",12,GOLD,true));gap(warning,8);
            warning.addView(text("Alarm audio may ring without showing your challenge. Allow notifications and full-screen alarms.",13,TEXT,false));
            gap(warning,10);
            TextView grant=action("ENABLE FULL-SCREEN ALARMS  →",true);warning.addView(grant);
            grant.setOnClickListener(v->{
                try{
                    Intent settings;
                    if(Build.VERSION.SDK_INT>=34){
                        android.app.NotificationManager nm=(android.app.NotificationManager)getSystemService(NOTIFICATION_SERVICE);
                        if(nm!=null&&!nm.canUseFullScreenIntent())
                            settings=new Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                                Uri.parse("package:"+getPackageName()));
                        else settings=new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName());
                    }else settings=new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName());
                    startActivity(settings);
                }catch(Exception e){
                    startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:"+getPackageName())));
                }
            });body.addView(warning);gap(body,14);
        }
        if(WakeAlarmService.isRinging(this)){
            TextView challenge=action("↗  OPEN WAKE-UP CHALLENGE",true);
            body.addView(challenge);gap(body,10);
            challenge.setOnClickListener(v->{Intent wake=WakeAlarmService.challengeIntent(this);
                if(wake!=null)startActivity(wake);});
        }
        TextView add=action("＋  CREATE ALARM",true);body.addView(add);
        add.setOnClickListener(v->startActivity(new Intent(this,WakeAlarmsActivity.class)
            .putExtra(WakeAlarmsActivity.EXTRA_CREATE_FROM_WIDGET,true)));
        gap(body,10);
        TextView manage=action("Manage sounds, repeat days & challenges  →",false);body.addView(manage);
        manage.setOnClickListener(v->startActivity(new Intent(this,WakeAlarmsActivity.class)));
        gap(body,24);section("Saved alarms",all.size()+" total",null);
        if(all.isEmpty()){
            LinearLayout empty=card(PANEL);empty.addView(text("Your mornings start here. Add an alarm to get started.",14,MUTED,false));
            body.addView(empty);
        }
        for(WakeAlarmStore.Alarm alarm:all){
            LinearLayout entry=card(PANEL);LinearLayout head=row();
            String when=String.format(Locale.getDefault(),"%02d:%02d",alarm.hour,alarm.minute);
            LinearLayout details=column();details.addView(text(when,25,TEXT,true));gap(details,4);
            details.addView(text(alarm.label+"  ·  "+(alarm.days==127?"Every day":alarm.days==0?"One time":"Custom repeat"),12,MUTED,false));
            head.addView(details,new LinearLayout.LayoutParams(0,-2,1));
            android.widget.Switch toggle=new android.widget.Switch(this);toggle.setChecked(alarm.enabled);
            toggle.setThumbTintList(ColorStateList.valueOf(alarm.enabled?MINT:MUTED));
            toggle.setContentDescription("Enable "+alarm.label);
            toggle.setOnCheckedChangeListener((v,on)->{
                alarm.enabled=on;WakeAlarmStore.put(this,alarm);
                if(on&&!WakeAlarmScheduler.canSchedule(this))toast("Enable Alarms & reminders permission");
                render(false);
            });head.addView(toggle);entry.addView(head);
            entry.setOnClickListener(v->startActivity(new Intent(this,WakeAlarmsActivity.class)));
            body.addView(entry);gap(body,9);
        }
        gap(body,18);
        TextView tools=action("◷  Timer & stopwatch  →",false);
        body.addView(tools);tools.setOnClickListener(v->startActivity(new Intent(this,TimerActivity.class)));
        gap(body,12);
        // Permission checks and live diagnostic tests live under Settings, not on the daily Alarm screen.
    }
    private void settings(){
        header("Personalize your space","Settings.","Everything you do not need every day, in one place.");
        String line=Commerce.prefs(this).getString("home_line","");
        settingsAction("Today line",line.isEmpty()?"Write your own greeting for the home screen":line,()->{
            EditText e=new EditText(this);e.setText(line);e.setHint("Leave empty for the rotating greeting");
            new AlertDialog.Builder(this).setTitle("Today line").setView(e).setNegativeButton("Cancel",null)
                .setPositiveButton("Save",(a,b)->{Commerce.prefs(this).edit().putString("home_line",e.getText().toString().trim()).apply();render(false);}).show();});
        gap(body,12);
        TextView openThemes=new TextView(this);
        openThemes.setText("✦  Animated themes · 11 styles");
        openThemes.setTextColor(0xFF9BEFBC);openThemes.setTextSize(15);
        openThemes.setGravity(android.view.Gravity.CENTER);
        openThemes.setPadding(d(12),d(15),d(12),d(15));
        openThemes.setBackgroundColor(0xFF1A333D);
        body.addView(openThemes);
        openThemes.setOnClickListener(v->startActivity(new Intent(this,AnchorThemeChooserActivity.class)));
        gap(body,15);

        section("Focus controls","",null);
        LinearLayout focusSettings=card(PANEL);
        focusSettings.addView(text("UPI-AWARE APP BLOCKER",13,MINT,true));gap(focusSettings,8);
        focusSettings.addView(text("Block chosen apps only while Focus is active, using Usage Access and an optional overlay—not Accessibility. UPI apps are excluded. Payment compatibility must be checked on your phone; some payment apps also restrict screen overlays. Individual video counts are unavailable through Usage Access.",12,MUTED,false));
        body.addView(focusSettings);gap(body,17);
        section("Permissions","",null);
        settingsAction("App usage access",UsageReader.permitted(this)?"Enabled":"Required for app blocking",
            ()->startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        settingsAction("Focus blocking overlay",FocusGuardService.ready(this)?"Ready (no Accessibility)":"Tap to configure",
            ()->openGuardSettings());
        settingsAction("Alarms & reminders",WakeAlarmScheduler.canSchedule(this)?"Ready":"Exact alarms not allowed",
            ()->{if(Build.VERSION.SDK_INT>=31)try{
                startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));
            }catch(Exception e){toast("Open Alarms & reminders from App info");}
            else toast("Exact alarm permission not required on this Android version");});
        if(Build.VERSION.SDK_INT>=34){
            android.app.NotificationManager nm=(android.app.NotificationManager)getSystemService(NOTIFICATION_SERVICE);
            settingsAction("Full-screen alarm display",nm!=null&&nm.canUseFullScreenIntent()?"Allowed":"Tap to enable lock-screen alerts",()->{
                try{startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                    Uri.parse("package:"+getPackageName())));}catch(Exception e){toast("Open Special app access in Android Settings");}
            });
        }
        settingsAction("Notifications & sounds","Focus completion and alarm alerts",()->NotificationAccess.requestOrOpenSettings(this));gap(body,17);
        section("Tests & support","",null);
        settingsAction("Test focus completion sound","Check sound and notification channel",()->FocusCompletionNotifier.test(this));
        settingsAction("Test alarm & challenge","Test your full-screen wake-up challenge",()->startActivity(new Intent(this,WakeAlarmsActivity.class)));
        settingsAction("Alarm diagnostics","Scheduling, notification, ringing and dismissal events",()->
            new AlertDialog.Builder(this).setTitle("Alarm diagnostics")
                .setMessage(AlarmEvents.report(this)).setPositiveButton("Close",null).show());
        gap(body,17);section("App privacy","No app-opening PIN",null);
        gap(body,17);section("Your data","Saved on this device",null);
        settingsAction("Export backup","Create an offline JSON backup",()->chooseBackup(true));
        settingsAction("Restore backup","Import your previous tasks and world",()->chooseBackup(false));
        settingsAction("Privacy policy","Read how Anchor uses permissions",()->startActivity(new Intent(this,PrivacyPolicyActivity.class)));
        gap(body,12);
        body.addView(text("Anchor is offline-first. Android may restrict background alarms and widgets. Use your system Clock as a backup until alarms have been tested on your phone.",12,MUTED,false));
    }
    private void settingsAction(String name,String detail,Runnable click){
        LinearLayout card=card(PANEL);LinearLayout line=row();
        LinearLayout words=column();words.addView(text(name,16,TEXT,true));gap(words,5);
        words.addView(text(detail,12,MUTED,false));
        line.addView(words,new LinearLayout.LayoutParams(0,-2,1));
        line.addView(text("›",25,MINT,true));card.addView(line);
        body.addView(card);gap(body,8);card.setOnClickListener(v->click.run());AnchorMotion.touch(card);
    }
    @Override public void onBackPressed(){if(tab!=0){navTo(0);}else super.onBackPressed();}
    private void forest(){
        header("A living world powered by real work","Your forest.",
            "Finish sessions, plant seeds, discover new habitats.");
        List<Integer> planted=TaskStore.planted(this);
        int seeds=TaskStore.seeds(this);long total=TaskStore.creditedMinutes(this);
        LinearLayout summary=card(PANEL);
        summary.addView(text("FOREST PROGRESS",11,MINT,true));gap(summary,10);
        LinearLayout metrics=row();metrics.addView(text(planted.size()+" trees",23,TEXT,true),
            new LinearLayout.LayoutParams(0,d(36),1));
        metrics.addView(text(seeds+" seeds",19,GOLD,true));summary.addView(metrics);gap(summary,7);
        summary.addView(text((total%60)+" of 60 minutes to the next seed  ·  "+
            total+" total productive minutes",12,MUTED,false));
        body.addView(summary);gap(body,14);
        int biome=TaskStore.biome(this);
        scene=new ForestScene(planted,TaskStore.treePositions(this),biome);
        scene.setContentDescription("Interactive forest. Tap a patch of land to plant a tree if you have a seed.");
        scene.setOnTouchListener((v,e)->{
            if(e.getAction()==android.view.MotionEvent.ACTION_UP){
                float x=e.getX()/Math.max(1,scene.getWidth());
                float y=e.getY()/Math.max(1,scene.getHeight());
                chooseTree(x,y);v.performClick();return true;
            }
            return true;
        });
        body.addView(scene,new LinearLayout.LayoutParams(-1,d(325)));gap(body,11);
        TextView plant=action(seeds>0?"✦  Plant a seed on your island":"Earn a seed with 60 focused minutes",seeds>0);
        body.addView(plant);plant.setOnClickListener(v->{if(TaskStore.seeds(this)>0)chooseTree(.50f,.78f);else navTo(2);});
        gap(body,18);section("Explore habitats","Your island",null);
        HorizontalScrollView horizontal=new HorizontalScrollView(this);horizontal.setHorizontalScrollBarEnabled(false);
        LinearLayout choices=row();
        for(int i=0;i<TaskStore.BIOMES.length;i++){
            int location=i;
            boolean unlocked=planted.size()>=TaskStore.biomeUnlockAt(i);
            String name=TaskStore.BIOMES[i]+(unlocked?"":" · "+TaskStore.biomeUnlockAt(i)+" trees");
            TextView chip=pill(name,biome==i);chip.setAlpha(unlocked?1f:.65f);
            choices.addView(chip);horizontalSpace(choices,8);
            chip.setOnClickListener(v->{
                if(TaskStore.setBiome(this,location))render(false);
                else toast("Plant "+TaskStore.biomeUnlockAt(location)+" trees to unlock this habitat");
            });
        }
        horizontal.addView(choices);body.addView(horizontal);gap(body,19);
        int nextMilestone=planted.size()<5?5:planted.size()<15?15:planted.size()<30?30:50;
        LinearLayout discovery=card(PANEL);discovery.addView(text("NEXT DISCOVERY",11,GOLD,true));gap(discovery,6);
        discovery.addView(text(planted.size()+" / "+nextMilestone+" trees planted",18,TEXT,true));gap(discovery,5);
        discovery.addView(text(nextMilestone==5?"Unlock a riverbank and see birds visit.":
            nextMilestone==15?"Unlock the mountain habitat.":"Expand the wildlife of your island.",12,MUTED,false));
        body.addView(discovery);gap(body,22);
        section("Your tree collection",TaskStore.SPECIES.length+" species",null);
        String[] emoji={"🌳","🌲","🌸","🍁","🌿","🌴","🌲","🎋","💜","🌴"};
        for(int i=0;i<TaskStore.SPECIES.length;i++){
            int quantity=0;for(int plantedType:planted)if(plantedType==i)quantity++;
            LinearLayout item=card(PANEL);LinearLayout content=row();
            content.addView(text(emoji[i],25,TEXT,true),new LinearLayout.LayoutParams(d(47),d(37)));
            content.addView(text(TaskStore.SPECIES[i],15,TEXT,true),new LinearLayout.LayoutParams(0,-2,1));
            content.addView(text(quantity+" planted",13,quantity>0?MINT:MUTED,true));item.addView(content);
            body.addView(item);gap(body,7);
        }
    }
    private void chooseTree(){chooseTree(.50f,.78f);}
    private void chooseTree(float x,float y){
        if(TaskStore.seeds(this)<=0){toast("Complete more focus time to earn a seed");return;}
        String[] emojis={"🌳","🌲","🌸","🍁","🌿","🌴","🌲","🎋","💜","🌴"};
        String[] choices=new String[TaskStore.SPECIES.length];
        for(int i=0;i<choices.length;i++)choices[i]=emojis[i]+"  "+TaskStore.SPECIES[i];
        new AlertDialog.Builder(this).setTitle("Plant a tree in your forest")
            .setItems(choices,(a,index)->{
                if(TaskStore.plantAt(this,index,x,y)){
                    toast(TaskStore.SPECIES[index]+" planted! Your world is growing.");render(false);
                    if(scene!=null)scene.bloom();
                }else toast("No seeds available yet.");
            }).setNegativeButton("Cancel",null).show();
    }
    /** Vector navigation icons rendered locally: no emoji/font-dependent glyphs. */
    private final class NavGlyph extends View {
        private final int type;private final Paint pen=new Paint(3);private final boolean active;
        NavGlyph(int type,boolean active){super(MainActivity.this);this.type=type;this.active=active;}
        @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);
            float cx=getWidth()/2f,cy=getHeight()/2f,size=d(9);
            pen.setColor(active?MINT:MUTED);pen.setStrokeWidth(d(2));pen.setStyle(Paint.Style.STROKE);
            pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);
            if(type==0){Path house=new Path();house.moveTo(cx-size,cy-size*.08f);
                house.lineTo(cx,cy-size);house.lineTo(cx+size,cy-size*.08f);
                house.lineTo(cx+size,cy+size);house.lineTo(cx-size,cy+size);house.close();canvas.drawPath(house,pen);
                canvas.drawLine(cx-size*.27f,cy+size,cx-size*.27f,cy+size*.22f,pen);
                canvas.drawLine(cx+size*.27f,cy+size,cx+size*.27f,cy+size*.22f,pen);
            }else if(type==1){for(int i=-1;i<=1;i++){
                canvas.drawCircle(cx-size*.75f,cy+i*size*.69f,d(1.3f),pen);
                canvas.drawLine(cx-size*.30f,cy+i*size*.69f,cx+size,cy+i*size*.69f,pen);
            }}else if(type==2){canvas.drawCircle(cx,cy,size,pen);
                canvas.drawCircle(cx,cy,size*.53f,pen);pen.setStyle(Paint.Style.FILL);
                canvas.drawCircle(cx,cy,d(2.6f),pen);
            }else if(type==4){
                Path bell=new Path();bell.moveTo(cx-size*.75f,cy+size*.46f);
                bell.quadTo(cx-size*.45f,cy+size*.05f,cx-size*.45f,cy-size*.43f);
                bell.cubicTo(cx-size*.45f,cy-size*1.20f,cx+size*.45f,cy-size*1.20f,cx+size*.45f,cy-size*.43f);
                bell.quadTo(cx+size*.45f,cy+size*.05f,cx+size*.75f,cy+size*.46f);
                bell.close();canvas.drawPath(bell,pen);
                pen.setStyle(Paint.Style.FILL);canvas.drawCircle(cx,cy+size*.73f,size*.16f,pen);
            }else{pen.setStyle(Paint.Style.FILL);canvas.drawRoundRect(cx-d(2),cy,
                cx+d(2),cy+size,d(1),d(1),pen);
                canvas.drawCircle(cx,cy-size*.48f,size*.53f,pen);
                canvas.drawCircle(cx-size*.47f,cy-size*.25f,size*.40f,pen);
                canvas.drawCircle(cx+size*.47f,cy-size*.25f,size*.40f,pen);
            }
            pen.setStyle(Paint.Style.FILL);
        }
    }
    private final class RingView extends View {
        private final Paint p=new Paint(3);private final RectF arc=new RectF();
        RingView(){super(MainActivity.this);}
        @Override protected void onDraw(Canvas c){super.onDraw(c);
            float cx=getWidth()/2f,cy=getHeight()/2f,r=Math.min(cx,cy)-d(17),stroke=d(11);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(stroke);p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(RAISED);c.drawCircle(cx,cy,r,p);arc.set(cx-r,cy-r,cx+r,cy+r);
            long remaining=TaskStore.remainingMs(MainActivity.this);boolean running=TaskStore.isFocusing(MainActivity.this);
            float fraction=running?Math.max(0f,Math.min(1f,1f-(float)remaining/(TaskStore.focusDuration(MainActivity.this)*60000f))):0f;
            p.setColor(MINT);c.drawArc(arc,-90,Math.max(0.5f,fraction*360),false,p);
            p.setStyle(Paint.Style.FILL);
            if(running){p.setColor(0x1D9BEFBC);c.drawCircle(cx,cy,d(82)+d(3)*(float)Math.sin(System.currentTimeMillis()/400.0),p);}
            p.setColor(MUTED);p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));p.setTextAlign(Paint.Align.CENTER);p.setTextSize(d(13));
            c.drawText(running?"SESSION REMAINING":"YOUR NEXT SESSION",cx,cy-d(26),p);
            // The animated clock is drawn directly to Canvas to avoid text layout jitter.
            long secs=running?(remaining+999)/1000:duration*60L;
            p.setColor(TEXT);p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));p.setTextSize(d(43));
            c.drawText(String.format(Locale.US,"%02d:%02d",secs/60,secs%60),cx,cy+d(26),p);
        }
    }
    /** Procedural animated game scene: swaying multi-species forest, no image assets or paid SDK. */
    /** Original, local-only Canvas forest. All animation stops when its page is detached. */
    private final class ForestScene extends View {
        private final Paint p=new Paint(3);
        private final List<Integer> trees;
        private final List<float[]> positions;
        private final int biome;
        private ValueAnimator wind;
        private float phase=0,scale=1;
        ForestScene(List<Integer> plants,List<float[]> spots,int theme){
            super(MainActivity.this);trees=new ArrayList<>(plants);positions=new ArrayList<>(spots);
            biome=theme;setLayerType(View.LAYER_TYPE_SOFTWARE,null);
            wind=ValueAnimator.ofFloat(0,(float)(Math.PI*2));
            wind.setRepeatCount(ValueAnimator.INFINITE);wind.setDuration(6500);
            wind.addUpdateListener(a->{phase=(float)a.getAnimatedValue();invalidate();});
        }
        @Override protected void onAttachedToWindow(){super.onAttachedToWindow();
            if(ValueAnimator.areAnimatorsEnabled())wind.start();else invalidate();
        }
        @Override protected void onDetachedFromWindow(){wind.cancel();super.onDetachedFromWindow();}
        @Override public boolean performClick(){super.performClick();return true;}
        void bloom(){if(!ValueAnimator.areAnimatorsEnabled())return;
            ValueAnimator grow=ValueAnimator.ofFloat(.58f,1f);grow.setDuration(1250);
            grow.setInterpolator(new android.view.animation.OvershootInterpolator());
            grow.addUpdateListener(v->{scale=(float)v.getAnimatedValue();invalidate();});grow.start();
        }
        @Override protected void onDraw(Canvas c){super.onDraw(c);
            float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
            int sky1=biome==1?0xFF164354:biome==2?0xFF2C3A54:0xFF1A353D;
            int sky2=biome==1?0xFF173E45:biome==2?0xFF253F3B:0xFF122A30;
            p.setShader(new LinearGradient(0,0,0,h,new int[]{sky1,sky2,0xFF142F28},null,Shader.TileMode.CLAMP));
            c.drawRoundRect(0,0,w,h,d(24),d(24),p);p.setShader(null);
            p.setStyle(Paint.Style.FILL);p.setColor(0x337FE7CF);
            c.drawCircle(w*.78f,h*.20f,d(25),p);
            // Slow, ambient glowing particles; deterministic positions and no resource-heavy images.
            for(int i=0;i<25;i++){
                float x=(i*79+13)%Math.max(1,w),y=(i*53+9)%(h*.6f);
                p.setColor(i%4==0?0x77F8CE88:0x509BEFBC);
                c.drawCircle(x+(float)Math.sin(phase+i)*d(3),y,d(i%3==0?1.5f:.75f),p);
            }
            if(biome==2){p.setColor(0xFF54665D);Path mountain=new Path();mountain.moveTo(0,h*.62f);
                mountain.lineTo(w*.18f,h*.34f);mountain.lineTo(w*.37f,h*.56f);
                mountain.lineTo(w*.66f,h*.27f);mountain.lineTo(w,h*.62f);mountain.close();c.drawPath(mountain,p);
                p.setColor(0xFFB4D4D0);Path snow=new Path();snow.moveTo(w*.56f,h*.38f);
                snow.lineTo(w*.66f,h*.27f);snow.lineTo(w*.74f,h*.38f);snow.close();c.drawPath(snow,p);
            }
            p.setColor(biome==1?0xFF316C61:0xFF355947);Path hill=new Path();hill.moveTo(0,h*.72f);
            hill.cubicTo(w*.25f,h*.52f,w*.55f,h*.83f,w,h*.62f);
            hill.lineTo(w,h);hill.lineTo(0,h);hill.close();c.drawPath(hill,p);
            p.setColor(0xFF204739);Path foreground=new Path();foreground.moveTo(0,h*.86f);
            foreground.cubicTo(w*.28f,h*.70f,w*.52f,h*.95f,w,h*.74f);
            foreground.lineTo(w,h);foreground.lineTo(0,h);foreground.close();c.drawPath(foreground,p);
            if(biome==1){p.setColor(0xFF2D7181);Path water=new Path();water.moveTo(w*.74f,h*.61f);
                water.cubicTo(w*.55f,h*.82f,w*.30f,h*.85f,w*.15f,h);
                water.lineTo(w*.49f,h);water.cubicTo(w*.61f,h*.86f,w*.87f,h*.73f,w,h*.66f);
                water.close();c.drawPath(water,p);
                p.setColor(0x3378DAE2);for(int i=0;i<6;i++)c.drawRoundRect(w*(.2f+i*.12f),h*(.92f-i*.034f),
                    w*(.26f+i*.12f),h*(.925f-i*.034f),d(2),d(2),p);
            }
            if(trees.size()>=3){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(d(1.6f));p.setColor(0xAAE9F5ED);
                for(int i=0;i<3;i++){
                    float bx=w*(.24f+i*.18f)+(float)Math.sin(phase*.4f+i)*d(13);
                    float by=h*(.21f+(i%2)*.07f);
                    c.drawArc(bx,by,bx+d(14),by+d(8),200,140,false,p);
                    c.drawArc(bx+d(14),by,bx+d(28),by+d(8),200,140,false,p);
                }
                p.setStyle(Paint.Style.FILL);
            }
            int count=Math.min(trees.size(),150);
            if(count==0){p.setTextAlign(Paint.Align.CENTER);p.setColor(TEXT);
                p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));p.setTextSize(d(18));
                c.drawText("Your first seed starts a forest.",w/2,h*.47f,p);
                p.setColor(MUTED);p.setTextSize(d(13));
                c.drawText("Finish 60 minutes of focused work.",w/2,h*.56f,p);
            }else{
                for(int i=0;i<count;i++){
                    float[] spot=i<positions.size()?positions.get(i):null;
                    float x=spot==null?w*(.08f+(i%8)*.11f):w*spot[0];
                    float ground=spot==null?h*(.64f+(i/8%6)*.05f):h*spot[1];
                    float size=d(16+Math.min(i/8,5)*2);
                    float sway=(float)Math.sin(phase+i*.43f)*d(2);
                    drawTree(c,x,ground,size,trees.get(i),sway);
                }
            }
            p.setTextAlign(Paint.Align.LEFT);p.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
            p.setTextSize(d(12));p.setColor(0xFFE9F9EF);
            c.drawText(TaskStore.BIOMES[biome].toUpperCase(Locale.US)+"  ·  "+count+" TREES",d(16),d(25),p);
            p.setTextAlign(Paint.Align.CENTER);p.setTextSize(d(11));p.setColor(0xFFA8D5C0);
            c.drawText("TAP THE LAND TO PLANT",w/2,h-d(16),p);
        }
        private void drawTree(Canvas c,float x,float ground,float size,int type,float sway){
            int green=type==2?0xFFEFB4D4:type==3?0xFFE3A16D:type==4?0xFFAADFC0:
                type==5?0xFF76CC9F:type==1?0xFF4AA887:type==6?0xFF479C75:
                type==7?0xFF96D998:type==8?0xFFBC99E3:type==9?0xFF64CFA6:0xFF67B987;
            p.setStyle(Paint.Style.FILL);p.setColor(0xFF765A43);
            c.drawRoundRect(x-size*.12f,ground-size*.98f,x+size*.12f,ground,
                size*.09f,size*.09f,p);
            if(type==1||type==6){p.setColor(green);for(int j=0;j<4;j++){
                float height=type==6?1.9f:1.65f;
                float top=ground-size*(height-j*.28f),bot=top+size*.63f;
                Path point=new Path();point.moveTo(x+sway*.5f,top);
                point.lineTo(x-size*(.61f-j*.10f),bot);
                point.lineTo(x+size*(.61f-j*.10f),bot);point.close();c.drawPath(point,p);
            }return;}
            if(type==7){p.setColor(green);for(int i=0;i<3;i++){
                float xx=x+size*(i-1)*.20f;
                c.drawRoundRect(xx-size*.05f,ground-size*1.8f,xx+size*.05f,ground,
                    size*.03f,size*.03f,p);
                c.drawOval(xx-size*.3f,ground-size*1.4f,xx+size*.26f,ground-size*1.1f,p);
            }return;}
            if(type==9){p.setColor(green);for(int j=0;j<5;j++){
                float a=(float)(j*Math.PI*2/5+phase*.05),xx=x+(float)Math.cos(a)*size*.9f;
                float yy=ground-size*1.25f+(float)Math.sin(a)*size*.38f;
                c.drawOval(Math.min(x,xx)-size*.10f,Math.min(ground-size*1.2f,yy)-size*.12f,
                    Math.max(x,xx)+size*.10f,Math.max(ground-size*1.2f,yy)+size*.12f,p);
            }return;}
            p.setColor(green);float crownY=ground-size*1.27f;
            c.drawCircle(x+sway,crownY,size*.67f*scale,p);
            if(type==5){c.drawOval(x-size*.85f+sway,crownY-size*.3f,x+size*.85f+sway,
                crownY+size*.55f,p);}
            else{c.drawCircle(x-size*.35f+sway,crownY+size*.25f,size*.45f*scale,p);
                c.drawCircle(x+size*.39f+sway,crownY+size*.21f,size*.42f*scale,p);}
            p.setColor(0x40FFFFFF);c.drawCircle(x-size*.18f+sway,crownY-size*.24f,
                size*.24f*scale,p);
        }
    }

}
