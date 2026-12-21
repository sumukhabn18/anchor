package com.anchor.focus;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Unified Notes library: local long-form notes + color-coded vocabulary notebooks. */
public final class NotesActivity extends Activity {
    private static final int BG=0xFF0A151C,CARD=0xFF1B3038,VOCAB=0xFF153B35,FG=0xFFE9F5F0,MINT=0xFF9BEFBC,SOFT=0xFF95AEA8;
    private static final int PDF_REQUEST=4502;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private NotesViewport.Layout root;private LinearLayout list;private NoteStore.Note current;
    private TextView saveStatus;
    private EditText title,body;private boolean editing=false,archive=false;private String lastSearch="",pdfNotebook=null;
    private final Runnable autosave=this::saveDraft;
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private GradientDrawable bg(int color){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(15));return d;}
    private TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextColor(color);t.setTextSize(size);return t;}
    private TextView button(String s){TextView t=text(s,15,FG);t.setGravity(Gravity.CENTER);t.setPadding(dp(12),dp(10),dp(12),dp(10));t.setBackground(bg(CARD));t.setMinHeight(dp(48));return t;}
    private View gap(LinearLayout parent,int h){View v=new View(this);parent.addView(v,new LinearLayout.LayoutParams(1,dp(h)));return v;}
    private LinearLayout column(){LinearLayout c=new LinearLayout(this);c.setOrientation(1);return c;}
    private LinearLayout row(){LinearLayout c=new LinearLayout(this);c.setOrientation(0);c.setGravity(Gravity.CENTER_VERTICAL);return c;}
    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        showList(b==null?"":b.getString("search",""));
        if(b!=null){
            pdfNotebook=b.getString("pdfBook");
            String id=b.getString("editingId");
            if(id!=null){
                for(NoteStore.Note n:NoteStore.all(this))if(id.equals(n.id)){
                    edit(n);
                    EditText field=b.getBoolean("titleFocus")?title:body;
                    field.requestFocus();
                    int start=Math.max(0,Math.min(field.length(),b.getInt("start")));
                    int end=Math.max(0,Math.min(field.length(),b.getInt("end")));
                    field.setSelection(start,end);
                    break;
                }
            }
        }
    }
    @Override protected void onSaveInstanceState(Bundle state){
        super.onSaveInstanceState(state);
        state.putString("search",lastSearch);state.putString("pdfBook",pdfNotebook);
        if(editing){
            saveDraft();state.putString("editingId",current.id);
            EditText field=title.isFocused()?title:body;
            state.putBoolean("titleFocus",field==title);
            state.putInt("start",field.getSelectionStart());state.putInt("end",field.getSelectionEnd());
        }
    }
    private void base(){root=new NotesViewport.Layout(this);root.setPadding(dp(15),dp(11),dp(15),dp(12));root.setBackgroundColor(BG);root.setFocusableInTouchMode(true);setContentView(root);NotesViewport.attach(this,root);}
    private View logoHeader(String section,Runnable back){
        LinearLayout bar=row();root.addView(bar);
        TextView logo=button("◉ ANCHOR");logo.setTextColor(MINT);logo.setContentDescription("Anchor logo — return Home");
        bar.addView(logo,new LinearLayout.LayoutParams(dp(113),dp(46)));logo.setOnClickListener(v->home());
        TextView name=text(section,16,FG);name.setGravity(Gravity.CENTER);bar.addView(name,new LinearLayout.LayoutParams(0,dp(46),1));
        if(back!=null){TextView b=button("‹ Notes");bar.addView(b);b.setOnClickListener(v->back.run());}
        else {TextView more=button("⋮");bar.addView(more,new LinearLayout.LayoutParams(dp(45),dp(46)));more.setContentDescription("Notes options");
            more.setOnClickListener(v->new AlertDialog.Builder(this).setItems(new String[]{archive?"Show active notes":"Show archived notes"},(d,w)->{archive=!archive;showList("");}).show());}
        return gap(root,18);
    }
    private void home(){saveDraft();Intent i=new Intent(this,MainActivity.class);i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        i.putExtra(MainActivity.EXTRA_OPEN_HOME,true);startActivity(i);finish();}
    private static final class Tile {NoteStore.Note note;VocabularyStore.Notebook vocab;long updated;boolean pinned;}
    private void showList(String q){
        editing=false;current=null;title=null;body=null;lastSearch=q;base();logoHeader("Notes",null);
        TextView heading=text(archive?"Archive":"Your notes",29,FG);heading.setTypeface(null,Typeface.BOLD);root.addView(heading);gap(root,5);
        gap(root,9);
        LinearLayout actions=row();root.addView(actions);
        TextView newNote=button("+  Normal note");newNote.setTextColor(FG);actions.addView(newNote,new LinearLayout.LayoutParams(0,dp(63),1));newNote.setBackground(bg(CARD));
        TextView newWords=button("✦  Vocabulary note");newWords.setTextColor(MINT);newWords.setBackground(bg(VOCAB));
        LinearLayout.LayoutParams wp=new LinearLayout.LayoutParams(0,dp(63),1);wp.leftMargin=dp(9);actions.addView(newWords,wp);
        newNote.setOnClickListener(v->edit(null));newWords.setOnClickListener(v->newVocabulary());gap(root,15);
        EditText search=new EditText(this);search.setSingleLine(true);search.setHint("Search all notes, words and definitions…");
        search.setHintTextColor(SOFT);search.setTextColor(FG);search.setTextSize(14);search.setPadding(dp(15),dp(11),dp(15),dp(11));
        search.setBackground(bg(CARD));root.addView(search);gap(root,14);
        ScrollView sc=new ScrollView(this);sc.setFillViewport(true);sc.setClipToPadding(false);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
        list=column();list.setPadding(dp(1),dp(1),dp(1),dp(10));sc.addView(list);
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int st,int b,int c){lastSearch=s.toString();populate(lastSearch);}public void afterTextChanged(Editable e){} });
        search.setText(q);populate(q);
    }
    private void populate(String q){
        if(list==null)return;list.removeAllViews();String needle=q.toLowerCase(Locale.ROOT).trim();List<Tile> tiles=new ArrayList<>();
        for(NoteStore.Note n:NoteStore.all(this)){
            if(n.archived!=archive)continue;
            if(!needle.isEmpty()&&!(n.title+" "+n.body).toLowerCase(Locale.ROOT).contains(needle))continue;
            Tile tile=new Tile();tile.note=n;tile.updated=n.updated;tile.pinned=n.pinned;tiles.add(tile);
        }
        java.util.Map<String,String> previews=new java.util.HashMap<>();
        try(VocabularyStore store=new VocabularyStore(this)){
            for(VocabularyStore.Notebook b:store.notebooks()){
                if(b.archived!=archive)continue;
                String preview=store.preview(b.id);
                previews.put(b.id,preview);
                boolean matches=needle.isEmpty()||(b.title+" "+preview).toLowerCase(Locale.ROOT).contains(needle);
                if(!matches)matches=store.hasMatch(b.id,needle);
                if(!matches)continue;
                Tile tile=new Tile();tile.vocab=b;tile.updated=b.updated;tile.pinned=b.pinned;tiles.add(tile);
            }
        }
        tiles.sort((a,b)->{if(a.pinned!=b.pinned)return a.pinned?-1:1;return Long.compare(b.updated,a.updated);});
        for(Tile t:tiles){
            LinearLayout tile=column();tile.setPadding(dp(16),dp(14),dp(16),dp(14));
            boolean vocab=t.vocab!=null;tile.setBackground(bg(vocab?VOCAB:CARD));
            String name=vocab?t.vocab.title:t.note.title;
            TextView heading=text((t.pinned?"✦  ":"")+(name.trim().isEmpty()?"Untitled note":name),17,FG);heading.setTypeface(null,Typeface.BOLD);tile.addView(heading);
            if(vocab){TextView type=text("✦  Vocabulary notebook",11,MINT);LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-1,-2);tp.topMargin=dp(4);tile.addView(type,tp);}
            String excerpt;
            if(vocab)excerpt=previews.getOrDefault(t.vocab.id,"");
            else excerpt=t.note.body.replace('\n',' ');
            if(excerpt.isEmpty())excerpt=vocab?"Tap to start collecting words and meanings":"Tap to start writing";
            TextView snippet=text(excerpt,13,SOFT);snippet.setMaxLines(3);LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,-2);sp.topMargin=dp(5);tile.addView(snippet,sp);
            long changed=t.updated>0?t.updated:System.currentTimeMillis();
            TextView modified=text(DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT).format(new Date(changed)),11,SOFT);
            LinearLayout.LayoutParams mt=new LinearLayout.LayoutParams(-1,-2);mt.topMargin=dp(9);tile.addView(modified,mt);
            LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-1,-2);tp.bottomMargin=dp(9);list.addView(tile,tp);
            tile.setOnClickListener(v->{if(vocab)openVocabulary(t.vocab.id);else edit(t.note);});
            tile.setOnLongClickListener(v->{if(vocab)vocabularyActions(t.vocab);else noteActions(t.note);return true;});
            if(needle.isEmpty()){tile.setAlpha(0f);tile.animate().alpha(1f).setDuration(160).start();}
        }
        if(tiles.isEmpty()){TextView empty=text(archive?"Nothing archived yet.":"Nothing here yet. Create a note or a vocabulary notebook.",14,SOFT);
            empty.setPadding(dp(8),dp(25),dp(8),dp(5));list.addView(empty);}
    }
    private void openVocabulary(String id){Intent i=new Intent(this,VocabularyActivity.class);i.putExtra(VocabularyActivity.EXTRA_NOTEBOOK_ID,id);startActivity(i);}
    private void newVocabulary(){EditText e=new EditText(this);e.setSingleLine(true);e.setHint("e.g. English words, Engineering, Phrases");
        e.setPadding(dp(20),dp(12),dp(20),dp(12));
        new AlertDialog.Builder(this).setTitle("New vocabulary notebook").setView(e).setNegativeButton("Cancel",null).setPositiveButton("Create",(d,w)->{
            String name=e.getText().toString().trim();if(name.isEmpty())name="New vocabulary";
            try(VocabularyStore store=new VocabularyStore(this)){String id=store.createNotebook(name);openVocabulary(id);}
        }).show();}
    private void vocabularyActions(VocabularyStore.Notebook b){
        String[] items={b.pinned?"Unpin":"Pin to top",b.archived?"Unarchive":"Archive","Rename","Export PDF","Delete notebook"};
        new AlertDialog.Builder(this).setTitle(b.title).setItems(items,(d,which)->{
            try(VocabularyStore store=new VocabularyStore(this)){
                if(which==0)store.pinNotebook(b.id,!b.pinned);
                else if(which==1)store.archiveNotebook(b.id,!b.archived);
                else if(which==2){renameVocabulary(b);return;}
                else if(which==3){exportVocabulary(b);return;}
                else if(which==4){deleteVocabulary(b);return;}
            }populate(lastSearch);
        }).show();
    }
    private void renameVocabulary(VocabularyStore.Notebook b){EditText e=new EditText(this);e.setText(b.title);e.selectAll();
        new AlertDialog.Builder(this).setTitle("Rename notebook").setView(e).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{
            String value=e.getText().toString().trim();if(value.isEmpty())return;
            try(VocabularyStore store=new VocabularyStore(this)){store.renameNotebook(b.id,value);}populate(lastSearch);
        }).show();}
    private void deleteVocabulary(VocabularyStore.Notebook b){if("default".equals(b.id)){
            new AlertDialog.Builder(this).setTitle("Default notebook").setMessage("This notebook is required. You can archive it instead.").setPositiveButton("OK",null).show();return;}
        new AlertDialog.Builder(this).setTitle("Delete "+b.title+"?").setMessage("Its saved words and meanings will be permanently deleted.")
            .setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->{try(VocabularyStore store=new VocabularyStore(this)){store.deleteNotebook(b.id);}populate(lastSearch);}).show();}
    private void exportVocabulary(VocabularyStore.Notebook b){pdfNotebook=b.id;Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);intent.setType("application/pdf");intent.putExtra(Intent.EXTRA_TITLE,"Anchor - "+b.title.replaceAll("[^a-zA-Z0-9 _-]","")+".pdf");startActivityForResult(intent,PDF_REQUEST);}
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);
        if(req==PDF_REQUEST&&result==RESULT_OK&&data!=null&&data.getData()!=null&&pdfNotebook!=null){
            try(VocabularyStore store=new VocabularyStore(this)){VocabularyStore.Notebook b=store.notebook(pdfNotebook);if(b!=null)VocabularyPdf.export(this,data.getData(),b.title,store.entries(pdfNotebook,""));}
        }if(req==PDF_REQUEST)pdfNotebook=null;
    }
    private void noteActions(NoteStore.Note n){
        String[] options={n.pinned?"Unpin":"Pin to top",n.archived?"Unarchive":"Archive","Share text","Delete"};
        new AlertDialog.Builder(this).setTitle(n.title.isEmpty()?"Note options":n.title).setItems(options,(dialog,which)->{
            if(which==0){n.pinned=!n.pinned;NoteStore.save(this,n);populate(lastSearch);}
            else if(which==1){n.archived=!n.archived;NoteStore.save(this,n);populate(lastSearch);}
            else if(which==2)share(n);
            else confirmDelete(n);
        }).show();
    }
    private void share(NoteStore.Note n){Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");i.putExtra(Intent.EXTRA_TEXT,n.title+"\n\n"+n.body);startActivity(Intent.createChooser(i,"Share note"));}
    private void confirmDelete(NoteStore.Note n){new AlertDialog.Builder(this).setTitle("Delete note?").setMessage("This cannot be undone.")
        .setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->{NoteStore.delete(this,n.id);if(editing)saveAndBackWithoutSave();else populate(lastSearch);}).show();}
    private void edit(NoteStore.Note note){
        editing=true;current=note==null?new NoteStore.Note():note;base();View headerGap=logoHeader(note==null?"New note":"Edit note",this::saveAndBack);
        title=new EditText(this);title.setSingleLine(true);title.setTextSize(22);title.setTextColor(FG);title.setHintTextColor(SOFT);
        title.setHint("Title");title.setText(current.title);title.setPadding(dp(15),dp(13),dp(15),dp(13));title.setBackground(bg(CARD));root.addView(title);View titleGap=gap(root,10);
        body=new NotesViewport.Editor(this);body.setTextSize(17);body.setLineSpacing(dp(3),1.05f);body.setTextColor(FG);body.setHintTextColor(SOFT);
        body.setHint("Start writing…");body.setGravity(Gravity.TOP|Gravity.START);body.setSingleLine(false);
        body.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        body.setVerticalScrollBarEnabled(true);body.setHorizontallyScrolling(false);
        body.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI | android.view.inputmethod.EditorInfo.IME_FLAG_NO_FULLSCREEN | android.view.inputmethod.EditorInfo.IME_FLAG_NO_ENTER_ACTION);
        body.setPadding(dp(15),dp(18),dp(15),dp(20));body.setBackground(bg(CARD));body.setText(current.body);
        root.addView(body,new LinearLayout.LayoutParams(-1,0,1));View statusGap=gap(root,10);
        saveStatus=text("Saved on this device",12,SOFT);root.addView(saveStatus);View bottomGap=gap(root,4);
        int preferredHeight=dp(48+18+10+10+4+38)+title.getLineHeight()+title.getPaddingTop()+title.getPaddingBottom()+saveStatus.getLineHeight()+3*body.getLineHeight();
        root.fitEditor(preferredHeight,compact->{
            if(!editing || body==null)return;
            NotesViewport.show(!compact,headerGap,titleGap,statusGap,bottomGap,saveStatus);
            NotesViewport.show(!compact || title.isFocused(),title);
            body.setPadding(dp(15),dp(compact?2:18),dp(15),dp(compact?3:20));
        });
        TextWatcher watcher=new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int st,int b,int c){handler.removeCallbacks(autosave);handler.postDelayed(autosave,650);
            saveStatus.setText("Saving…");}
            public void afterTextChanged(Editable e){} };
        title.addTextChangedListener(watcher);body.addTextChangedListener(watcher);title.clearFocus();body.clearFocus();
    }
    private void saveAndBackWithoutSave(){editing=false;handler.removeCallbacks(autosave);showList(lastSearch);}
    private void saveAndBack(){saveDraft();editing=false;handler.removeCallbacks(autosave);showList(lastSearch);}
    private void saveDraft(){if(!editing||current==null||title==null||body==null)return;current.title=title.getText().toString();current.body=body.getText().toString();
        if(!current.id.isEmpty()||!current.title.trim().isEmpty()||!current.body.trim().isEmpty()){
            NoteStore.save(this,current);
            String words=current.body.trim();
            saveStatus.setText((words.isEmpty()?0:words.split("\\s+").length)+" words · saved on this device");
        }}
    @Override protected void onPause(){saveDraft();super.onPause();}
    @Override protected void onResume(){super.onResume();if(!editing && root!=null)populate(lastSearch);}
    @Override protected void onDestroy(){handler.removeCallbacks(autosave);super.onDestroy();}
    @Override public void onBackPressed(){if(editing)saveAndBack();else home();}
}
