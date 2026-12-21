package com.anchor.focus;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.text.InputType;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** User-created recurring work. One record per routine; dates are evaluated, never cloned. */
public final class RoutinesActivity extends Activity {
    private AmbientMotionView atmosphere;
    public static final String EXTRA_EDIT_ROUTINE_ID="com.anchor.focus.EDIT_ROUTINE_ID";
    private static final int BG=0xFF0A1014, PANEL=0xFF18282D, MINT=0xFF9BEFBC;
    private static final int TEXT=0xFFEAF6EF, MUTED=0xFFABBDB7;
    private LinearLayout list;
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView text(String value,int size,int color){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);
        t.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));return t;
    }
    private Button button(String title){
        Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextSize(14);
        b.setTextColor(TEXT);b.setMinHeight(dp(48));
        GradientDrawable gd=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{0xFF27434A,0xFF182D36});gd.setCornerRadius(dp(15));
        gd.setStroke(dp(1),0xFF3D675D);b.setBackground(gd);AnchorMotion.touch(b);
        return b;
    }
    private void space(LinearLayout box,int h){box.addView(new android.view.View(this),new LinearLayout.LayoutParams(1,dp(h)));}
    private LinearLayout vertical(){LinearLayout b=new LinearLayout(this);b.setOrientation(LinearLayout.VERTICAL);return b;}
    private GradientDrawable surface(){
        GradientDrawable gd=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{0xFF213B43,0xFF152A31});gd.setCornerRadius(dp(20));
        gd.setStroke(dp(1),0xFF3E5F5B);return gd;
    }
    @Override public void onCreate(Bundle state){super.onCreate(state);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        ScrollView scroller=new ScrollView(this);scroller.setFillViewport(true);
        LinearLayout root=vertical();root.setBackgroundColor(Color.TRANSPARENT);root.setPadding(dp(20),dp(24),dp(20),dp(34));
        scroller.addView(root);
        android.widget.FrameLayout frame=new android.widget.FrameLayout(this);
        atmosphere=new AmbientMotionView(this);atmosphere.setMode(1);
        frame.addView(atmosphere,new android.widget.FrameLayout.LayoutParams(-1,-1));
        frame.addView(scroller,new android.widget.FrameLayout.LayoutParams(-1,-1));
        setContentView(frame);
        TextView back=text("‹  Today",16,MINT);back.setPadding(0,dp(10),0,dp(10));
        root.addView(back);back.setOnClickListener(v->finish());space(root,20);
        TextView title=text("Your routines",32,TEXT);title.setTypeface(Typeface.DEFAULT_BOLD);root.addView(title);
        space(root,9);root.addView(text("Build routines that repeat automatically. Skip any day without losing your history.",15,MUTED));
        space(root,15);
        // Keep routines practical; no repeated artwork or extra screen height.
        space(root,22);Button add=button("+  Create a routine");root.addView(add);add.setOnClickListener(v->edit(null));
        space(root,17);list=vertical();root.addView(list);
        space(root,15);root.addView(text("Completed routine occurrences remain in History. Pausing or skipping does not delete a routine.",13,MUTED));
        String editId=getIntent().getStringExtra(EXTRA_EDIT_ROUTINE_ID);
        if(editId!=null){for(TaskStore.Task routine:TaskStore.routines(this))if(editId.equals(routine.id)){
            root.post(()->edit(routine));break;
        }}
    }
    @Override protected void onResume(){super.onResume();if(list!=null)render();
        if(atmosphere!=null)atmosphere.resume();}
    @Override protected void onPause(){if(atmosphere!=null)atmosphere.pause();super.onPause();}
    private void render(){
        list.removeAllViews();List<TaskStore.Task> routines=TaskStore.routines(this);
        java.util.Set<String> signatures=new java.util.HashSet<>();
        boolean duplicates=false;
        for(TaskStore.Task candidate:routines){
            String key=candidate.title.trim().toLowerCase(Locale.US)+"|"+candidate.repeat+"|"+
                candidate.repeatDaysMask+"|"+candidate.dueTime;
            if(!signatures.add(key))duplicates=true;
        }
        if(duplicates){TextView warning=text("Possible duplicates detected. Long-press an unwanted routine to delete it safely.",14,0xFFF8CE88);
            warning.setPadding(dp(8),dp(8),dp(8),dp(14));list.addView(warning);}
        if(routines.isEmpty()){
            TextView empty=text("No routines yet. Create your own schedule above.",16,MUTED);
            empty.setPadding(dp(8),dp(22),dp(8),dp(22));list.addView(empty);return;
        }
        for(TaskStore.Task t:routines){
            LinearLayout card=vertical();card.setPadding(dp(16),dp(15),dp(16),dp(16));card.setBackground(surface());
            String status=t.archived?"PAUSED":TaskStore.today().equals(t.skippedOn)?"SKIPPED TODAY":
                    t.doneToday()?"DONE TODAY":t.repeatsOn(TaskStore.today())?"DUE TODAY":"SCHEDULED";
            TextView name=text(t.title,20,TEXT);name.setTypeface(Typeface.DEFAULT_BOLD);card.addView(name);
            space(card,5);card.addView(text(ruleText(t)+"  ·  "+t.estimatedMinutes+" min"+
                (t.dueTime.isEmpty()?"":"  ·  "+t.dueTime),14,MUTED));
            space(card,5);card.addView(text(status,12,MINT));space(card,10);
            LinearLayout controls=new LinearLayout(this);controls.setOrientation(LinearLayout.HORIZONTAL);
            Button edit=button("Edit"),skip=button(TaskStore.today().equals(t.skippedOn)?"Undo skip":"Skip today"),
                pause=button(t.archived?"Resume":"Pause");
            controls.addView(edit,new LinearLayout.LayoutParams(0,dp(51),1));
            controls.addView(skip,new LinearLayout.LayoutParams(0,dp(51),1));
            controls.addView(pause,new LinearLayout.LayoutParams(0,dp(51),1));card.addView(controls);
            edit.setOnClickListener(v->edit(t));
            skip.setEnabled(!t.archived);skip.setOnClickListener(v->{TaskStore.skipRoutineToday(this,t.id);render();});
            pause.setOnClickListener(v->{TaskStore.archive(this,t.id,!t.archived);render();});
            card.setOnLongClickListener(v->{new AlertDialog.Builder(this).setTitle(t.title)
                .setMessage("Delete this routine? Its historical completion records will remain.")
                .setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->{
                    TaskStore.delete(this,t.id);render();}).show();return true;});
            list.addView(card);space(list,12);
            AnchorMotion.enter(card,Math.min(220,list.getChildCount()*25));
        }
    }
    private String ruleText(TaskStore.Task t){
        if(t.daily||"daily".equals(t.repeat))return "Daily";
        if("weekdays".equals(t.repeat))return "Weekdays";
        if("weekly".equals(t.repeat))return "Weekly";
        if("monthly".equals(t.repeat))return "Monthly";
        if("custom".equals(t.repeat)){
            String[] days={"Su","Mo","Tu","We","Th","Fr","Sa"};StringBuilder b=new StringBuilder();
            for(int i=0;i<7;i++)if((t.repeatDaysMask&(1<<i))!=0){if(b.length()>0)b.append(" · ");b.append(days[i]);}
            return b.toString();
        }
        return "Repeats";
    }
    private void edit(TaskStore.Task source){
        final TaskStore.Task task=source==null?new TaskStore.Task(""):source;
        LinearLayout form=vertical();form.setPadding(dp(20),dp(8),dp(20),dp(8));
        TextView nameLabel=text("NAME",13,MUTED);form.addView(nameLabel);
        EditText name=new EditText(this);name.setTextSize(17);name.setSingleLine(true);name.setHint("e.g. Revise mathematics");
        name.setText(task.title);form.addView(name);space(form,12);
        form.addView(text("REPEAT",13,MUTED));
        final String[] rules={"Every day","Weekdays","Custom weekdays","Every week","Every month"};
        Spinner repeat=new Spinner(this);repeat.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,rules));
        int selected=0;
        switch(task.repeat){case "weekdays":selected=1;break;case "custom":selected=2;break;
            case "weekly":selected=3;break;case "monthly":selected=4;break;default:selected=0;}
        repeat.setSelection(selected);form.addView(repeat);space(form,10);
        String[] dayNames={"Sun","Mon","Tue","Wed","Thu","Fri","Sat"};
        CheckBox[] days=new CheckBox[7];
        LinearLayout daysRow=vertical();daysRow.addView(text("For Custom weekdays, select the days:",13,MUTED));
        for(int i=0;i<7;i++){
            CheckBox check=new CheckBox(this);check.setText(dayNames[i]);check.setChecked((task.repeatDaysMask&(1<<i))!=0);
            days[i]=check;daysRow.addView(check);
        }
        form.addView(daysRow);space(form,10);
        form.addView(text("ESTIMATED MINUTES",13,MUTED));EditText estimate=new EditText(this);
        estimate.setInputType(InputType.TYPE_CLASS_NUMBER);estimate.setText(String.valueOf(task.estimatedMinutes));form.addView(estimate);
        space(form,9);form.addView(text("PRIORITY",13,MUTED));
        Spinner priority=new Spinner(this);priority.setAdapter(new ArrayAdapter<>(this,
            android.R.layout.simple_spinner_dropdown_item,new String[]{"Low","Normal","High"}));
        priority.setSelection(Math.max(0,Math.min(2,task.priority)));form.addView(priority);
        space(form,8);form.addView(text("CATEGORY",13,MUTED));EditText category=new EditText(this);
        category.setSingleLine(true);category.setText(task.category);form.addView(category);
        space(form,10);form.addView(text("NOTES (OPTIONAL)",13,MUTED));
        EditText notes=new EditText(this);notes.setSingleLine(false);notes.setMinLines(2);
        notes.setText(task.notes);notes.setTextSize(16);form.addView(notes);
        space(form,10);form.addView(text("SUBTASKS · ONE PER LINE",13,MUTED));
        EditText steps=new EditText(this);steps.setSingleLine(false);steps.setMinLines(2);
        StringBuilder stepText=new StringBuilder();
        for(TaskStore.Subtask sub:task.subtasks){
            if(stepText.length()>0)stepText.append('\n');stepText.append(sub.name);
        }
        steps.setText(stepText.toString());steps.setTextSize(16);form.addView(steps);
        space(form,14);
        final String[] time={task.dueTime};
        Button chooseTime=button(time[0].isEmpty()?"Set optional reminder time":"Reminder: "+time[0]);
        form.addView(chooseTime);
        chooseTime.setOnClickListener(v->{Calendar now=Calendar.getInstance();
            if(time[0].matches("(?:[01][0-9]|2[0-3]):[0-5][0-9]")){
                now.set(Calendar.HOUR_OF_DAY,Integer.parseInt(time[0].substring(0,2)));
                now.set(Calendar.MINUTE,Integer.parseInt(time[0].substring(3)));
            }
            new TimePickerDialog(this,(picker,h,m)->{
                time[0]=String.format(Locale.US,"%02d:%02d",h,m);chooseTime.setText("Reminder: "+time[0]);
            },now.get(Calendar.HOUR_OF_DAY),now.get(Calendar.MINUTE),false).show();
        });
        Button clearTime=button("No reminder");form.addView(clearTime);
        clearTime.setOnClickListener(v->{time[0]="";chooseTime.setText("Set optional reminder time");});
        ScrollView scroll=new ScrollView(this);scroll.addView(form);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(source==null?"New routine":"Edit routine")
            .setView(scroll).setNegativeButton("Cancel",null).setPositiveButton("Save routine",null).create();
        dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view->{
            String title=name.getText().toString().trim();if(title.isEmpty()){name.setError("Enter a name");return;}
            int mins;try{mins=Integer.parseInt(estimate.getText().toString().trim());}
            catch(NumberFormatException ex){estimate.setError("Enter minutes");return;}
            if(mins<5||mins>600){estimate.setError("Use 5 to 600 minutes");return;}
            int mask=0;for(int i=0;i<7;i++)if(days[i].isChecked())mask|=1<<i;
            if(repeat.getSelectedItemPosition()==2&&mask==0){
                new AlertDialog.Builder(this).setMessage("Select at least one weekday for a custom routine.")
                    .setPositiveButton("OK",null).show();return;}
            task.title=title;task.category=category.getText().toString().trim();
            if(task.category.isEmpty())task.category="Personal";
            String[] values={"daily","weekdays","custom","weekly","monthly"};
            task.repeat=values[repeat.getSelectedItemPosition()];task.daily="daily".equals(task.repeat);
            task.repeatDaysMask=mask;task.routine=true;task.dueTime=time[0];task.estimatedMinutes=mins;
            task.priority=priority.getSelectedItemPosition();task.notes=notes.getText().toString().trim();
            java.util.HashMap<String,Boolean> previous=new java.util.HashMap<>();
            for(TaskStore.Subtask item:task.subtasks)previous.put(item.name,item.done);
            task.subtasks.clear();
            for(String raw:steps.getText().toString().split("\\n")){
                String step=raw.trim();
                if(!step.isEmpty())task.subtasks.add(new TaskStore.Subtask(step,
                    Boolean.TRUE.equals(previous.get(step))));
            }
            if(source==null){task.dueDate=TaskStore.today();task.myDayDate="";}
            TaskStore.Task duplicate=TaskStore.sameRoutine(this,task);
            if(duplicate!=null){new AlertDialog.Builder(this).setTitle("Routine already exists")
                .setMessage("A routine with this name, schedule and time already exists. Edit that routine instead of adding a duplicate.")
                .setPositiveButton("OK",null).show();return;}
            TaskStore.upsert(this,task);ReminderScheduler.schedule(this,task);
            dialog.dismiss();render();
        }));dialog.show();
    }
}
