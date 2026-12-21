package com.anchor.focus;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayDeque;
import android.widget.TextView;
import android.widget.Toast;


/** Minimal vocabulary notebook: enter a term on the page, press Enter to append a definition. */
public final class VocabularyActivity extends Activity {
    public static final String EXTRA_NOTEBOOK_ID="anchor_vocab_notebook_id";
    private static final int BG=0xFF0A151C,PAPER=0xFF142D2C,CARD=0xFF1C3935,FG=0xFFE9F5F0,MINT=0xFF9BEFBC,SOFT=0xFFA1BDB4;
    private static final int PDF_REQUEST=4503,DICTIONARY_UPDATE=4604;
    private VocabularyStore store;
    private String active="default",search="";private boolean destroyed=false,searching=false;
    private NotesViewport.Layout root;
    private ListView page;
    private VocabularyRows rows;
    private EditText entryEditor,searchField;
    private TextView empty;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ArrayDeque<VocabularyStore.Entry> recovery=new ArrayDeque<>();
    private boolean refreshQueued,scrollToNew,compactKeyboard,recoveryBusy,confirmingImport;
    private LinearLayout entryRow;
    private final Runnable refresh=()->render(false);
    private TextView notebookTitle,searchToggle,wordCount,lookupStatus;
    private boolean adjustingInput=false;
    private long lastEnterHandledAt=0L;
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private LinearLayout column(){LinearLayout c=new LinearLayout(this);c.setOrientation(1);return c;}
    private LinearLayout row(){LinearLayout c=new LinearLayout(this);c.setOrientation(0);c.setGravity(Gravity.CENTER_VERTICAL);return c;}
    private TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);return t;}
    private TextView button(String label){TextView t=text(label,14,FG);t.setGravity(Gravity.CENTER);t.setPadding(dp(12),dp(9),dp(12),dp(9));t.setBackground(shape(CARD,12));t.setMinHeight(dp(45));return t;}
    private View gap(LinearLayout p,int height){View v=new View(this);p.addView(v,new LinearLayout.LayoutParams(1,dp(height)));return v;}
    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        store=new VocabularyStore(this);
        active=b!=null?b.getString("notebook", "default"):getIntent().getStringExtra(EXTRA_NOTEBOOK_ID);
        if(active==null||store.notebook(active)==null)active="default";
        build();
        if(b!=null){
            int cursor=Math.max(0,Math.min(entryEditor.length(),b.getInt("cursor",entryEditor.length())));
            entryEditor.setSelection(cursor);
            page.setSelectionFromTop(b.getInt("first"),b.getInt("offset"));
        }else if(getIntent().hasExtra("entry"))reveal(getIntent().getStringExtra("entry"));
        else if(rows.getCount()>0)page.setSelection(rows.getCount()-1);
        recoverPending();
    }
    @Override protected void onSaveInstanceState(Bundle b){b.putString("notebook",active);b.putInt("cursor",entryEditor.getSelectionEnd());
        b.putInt("first",page.getFirstVisiblePosition());b.putInt("offset",page.getChildCount()==0?0:page.getChildAt(0).getTop());super.onSaveInstanceState(b);}
    private void home(){Intent i=new Intent(this,MainActivity.class);i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        i.putExtra(MainActivity.EXTRA_OPEN_HOME,true);startActivity(i);finish();}
    private void notes(){finish();}
    private void build(){
        root=new NotesViewport.Layout(this);root.setPadding(dp(15),dp(11),dp(15),dp(10));root.setBackgroundColor(BG);root.setFocusableInTouchMode(true);setContentView(root);NotesViewport.attach(this,root);
        LinearLayout nav=row();root.addView(nav);
        TextView anchor=button("◉ ANCHOR");anchor.setTextColor(MINT);nav.addView(anchor,new LinearLayout.LayoutParams(dp(111),dp(46)));
        anchor.setContentDescription("Anchor logo — return Home");anchor.setOnClickListener(v->home());
        TextView section=text("Vocabulary note",15,FG);section.setGravity(Gravity.CENTER);nav.addView(section,new LinearLayout.LayoutParams(0,dp(46),1));
        TextView back=button("‹ Notes");nav.addView(back);back.setOnClickListener(v->notes());View navGap=gap(root,6);
        VocabularyStore.Notebook book=store.notebook(active);
        LinearLayout heading=row();root.addView(heading);
        notebookTitle=text(book==null?"My vocabulary":book.title,24,FG);
        notebookTitle.setTypeface(null,Typeface.BOLD);notebookTitle.setSingleLine(true);
        notebookTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        heading.addView(notebookTitle,new LinearLayout.LayoutParams(0,-2,1));
        notebookTitle.setOnLongClickListener(v->{notebookActions();return true;});
        searchToggle=text("⌕  Search",14,MINT);searchToggle.setPadding(dp(8),dp(10),dp(5),dp(10));heading.addView(searchToggle);
        searchToggle.setOnClickListener(v->{searching=!searching;searchField.setVisibility(searching?View.VISIBLE:View.GONE);
            searchToggle.setText(searching?"Close search":"⌕  Search");
            NotesViewport.show(!compactKeyboard || !searching,entryRow);
            if(searching)searchField.requestFocus();else{search="";searchField.setText("");entryEditor.requestFocus();render(false);}});
        wordCount=text("",12,SOFT);root.addView(wordCount);
        lookupStatus=text("",12,MINT);lookupStatus.setVisibility(View.GONE);root.addView(lookupStatus);
        searchField=new EditText(this);searchField.setSingleLine(true);searchField.setImeOptions(EditorInfo.IME_ACTION_SEARCH|EditorInfo.IME_FLAG_NO_FULLSCREEN);searchField.setTextColor(FG);searchField.setHintTextColor(SOFT);searchField.setHint("Find words and meanings…");
        searchField.setTextSize(14);searchField.setBackground(shape(CARD,12));searchField.setPadding(dp(12),dp(9),dp(12),dp(9));searchField.setVisibility(View.GONE);
        root.addView(searchField);searchField.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}
            public void onTextChanged(CharSequence s,int st,int before,int count){search=s.toString();handler.removeCallbacks(refresh);handler.postDelayed(refresh,100);}public void afterTextChanged(Editable e){} });View searchGap=gap(root,9);
        LinearLayout paper=column();paper.setBackground(shape(PAPER,17));paper.setPadding(dp(6),dp(3),dp(6),dp(3));
        root.addView(paper,new LinearLayout.LayoutParams(-1,0,1));
        page=new ListView(this);page.setDivider(null);page.setSelector(android.R.color.transparent);
        page.setCacheColorHint(android.graphics.Color.TRANSPARENT);page.setClipToPadding(false);
        page.setTranscriptMode(android.widget.AbsListView.TRANSCRIPT_MODE_NORMAL);
        page.setPadding(0,dp(2),0,dp(2));paper.addView(page,new LinearLayout.LayoutParams(-1,0,1));
        empty=text("",14,SOFT);empty.setGravity(Gravity.CENTER);paper.addView(empty,new LinearLayout.LayoutParams(-1,0,1));
        page.setEmptyView(empty);
        rows=new VocabularyRows(this,new VocabularyRows.Actions(){
            public void menu(VocabularyStore.Entry e){entryActions(e);}
            public void retry(VocabularyStore.Entry e){VocabularyActivity.this.retry(e);}
            public void context(VocabularyStore.Entry e){askContext(e);}
        });page.setAdapter(rows);
        LinearLayout newLine=entryRow=row();newLine.setPadding(dp(5),dp(4),dp(2),dp(4));paper.addView(newLine);
        entryEditor=new NotesViewport.Editor(this);
        // A real newline is more reliable across keyboards than a single-line Done action.
        entryEditor.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        entryEditor.setSingleLine(false);entryEditor.setMinLines(1);entryEditor.setMaxLines(3);entryEditor.setHorizontallyScrolling(false);
        entryEditor.setImeOptions(EditorInfo.IME_ACTION_DONE|EditorInfo.IME_FLAG_NO_EXTRACT_UI|EditorInfo.IME_FLAG_NO_FULLSCREEN);
        entryEditor.setHint("Type a word, press Enter…");
        entryEditor.setHintTextColor(SOFT);entryEditor.setTextColor(FG);entryEditor.setTextSize(16);
        entryEditor.setBackgroundColor(android.graphics.Color.TRANSPARENT);entryEditor.setPadding(dp(3),dp(5),dp(6),dp(8));
        newLine.addView(entryEditor,new LinearLayout.LayoutParams(0,-2,1));
        entryEditor.setText(getSharedPreferences("anchor_vocab_drafts",MODE_PRIVATE).getString(active,""));
        entryEditor.addTextChangedListener(new TextWatcher(){
            private int added,startAt;
            public void beforeTextChanged(CharSequence text,int start,int count,int after){}
            public void onTextChanged(CharSequence text,int start,int before,int count){startAt=start;added=count;}
            public void afterTextChanged(Editable text){
                if(adjustingInput || added!=1 || startAt<0 || startAt>=text.length())return;
                char inserted=text.charAt(startAt);
                if(inserted!='\n' && inserted!='\r')return;
                // Preserve multiline pastes. Submit only an individual Enter at the current cursor.
                adjustingInput=true;
                try{text.delete(startAt,startAt+1);}finally{adjustingInput=false;}
                submit();
            }
        });
        // Hardware keyboards and IMEs that send action events instead of newline text.
        entryEditor.setOnEditorActionListener((v,action,event)->{
            if(event!=null&&event.getKeyCode()==KeyEvent.KEYCODE_ENTER){
                if(event.getAction()==KeyEvent.ACTION_DOWN&&event.getRepeatCount()==0)submit();
                return true; // Consume DOWN and UP: never forward Enter to navigation.
            }
            if(action==EditorInfo.IME_ACTION_DONE||action==EditorInfo.IME_ACTION_GO||
               action==EditorInfo.IME_ACTION_SEND||action==EditorInfo.IME_ACTION_NEXT||
               action==EditorInfo.IME_NULL||action==EditorInfo.IME_ACTION_NONE){submit();return true;}
            return false;
        });
        entryEditor.setOnKeyListener((view,key,event)->{
            if(key==KeyEvent.KEYCODE_ENTER){
                if(event.getAction()==KeyEvent.ACTION_DOWN&&event.getRepeatCount()==0)submit();
                return true;
            }
            return false;
        });
        TextView add=button("Define ↵");add.setTextColor(MINT);add.setContentDescription("Save and define this word");
        newLine.addView(add,new LinearLayout.LayoutParams(dp(88),dp(48)));add.setOnClickListener(v->submit());
        int preferredHeight=dp(46+6+9+48+20)+wordCount.getLineHeight()+notebookTitle.getLineHeight()+3*entryEditor.getLineHeight();
        root.fitEditor(preferredHeight,compact->{
            compactKeyboard=compact;
            NotesViewport.show(!compact,nav,navGap,wordCount,searchGap);
            NotesViewport.show(!compact || !searching,newLine);
            entryEditor.setMaxLines(compact?1:3);
            searchToggle.setPadding(dp(8),dp(compact?1:10),dp(5),dp(compact?1:10));
        });
        render(false);
    }
    private void render(boolean scrollBottom){
        if(destroyed || rows==null)return;
        rows.changeCursor(store.entriesCursor(active,search));
        int total=search.isEmpty()?rows.getCount():store.entryCount(active);
        wordCount.setText(total+" "+(total==1?"entry":"entries")+" · Hold title for options");
        empty.setText(search.isEmpty()?"Your definitions will appear here.":"No matching words in this notebook.");
        if(scrollBottom && rows.getCount()>0){
            int last=rows.getCount()-1;
            if(last-page.getLastVisiblePosition()>8)page.setSelection(last);
            else page.smoothScrollToPosition(last);
        }
    }
    private void updateRows(boolean scroll){
        scrollToNew|=scroll;
        if(destroyed||refreshQueued)return;
        refreshQueued=true;
        page.postOnAnimation(()->{refreshQueued=false;boolean follow=scrollToNew;scrollToNew=false;render(follow);});
    }
    private void feedback(String message){
        lookupStatus.setText(message);lookupStatus.setVisibility(message.isEmpty()?View.GONE:View.VISIBLE);
    }
    private void submit(){
        String draft=entryEditor.getText().toString().trim();
        if(draft.isEmpty() || confirmingImport)return;
        if(draft.indexOf('\n')>=0 || draft.indexOf('\r')>=0){
            confirmImport(draft);
            return;
        }
        String term=draft.replaceAll("\\s+"," ");
        if(term.length()>180){entryEditor.setError("Use up to 180 characters for a word or phrase.");return;}
        submitTerm(term);
    }
    private void confirmImport(String draft){
        java.util.List<String> terms=new java.util.ArrayList<>();
        int lineNo=0;
        for(String line:draft.split("\\r\\n|[\\r\\n]")){
            lineNo++;
            String term=line.trim().replaceAll("\\s+"," ");
            if(term.isEmpty())continue;
            if(term.length()>180){entryEditor.setError("Line "+lineNo+" is longer than 180 characters.");return;}
            terms.add(term);
            if(terms.size()>VocabularyStore.MAX_IMPORT_LINES){
                entryEditor.setError("Import up to "+VocabularyStore.MAX_IMPORT_LINES+" entries at a time.");return;
            }
        }
        if(terms.isEmpty())return;
        AlertDialog.Builder prompt=new AlertDialog.Builder(this).setTitle("Import "+terms.size()+" entries?")
                .setMessage("Each line will be saved separately. The queue checks saved meanings and dictionaries. For a missing definition, tap Retry to use AI.")
                .setNegativeButton("Cancel",null).setPositiveButton("Import",(dialog,which)->{
                    int added=0;
                    VocabularyStore.Entry duplicate=null;
                    try{
                        for(VocabularyStore.Entry e:store.addImport(active,terms)){
                            if(e.existing){if(duplicate==null || active.equals(duplicate.notebookId))duplicate=e;}
                            else{recovery.add(e);added++;}
                        }
                    }
                    catch(RuntimeException failure){
                        feedback("Could not save this list. Your draft is still here.");return;
                    }
                    clearDraft();
                    updateRows(added>0 && duplicate==null);
                    feedback(added+" saved, "+(terms.size()-added)+" already present");
                    if(duplicate!=null)showExisting(duplicate);
                    recoverNext();
                });
        String phrase=String.join(" ",terms);
        if(phrase.length()<=180)prompt.setNeutralButton("One phrase",(dialog,which)->submitTerm(phrase));
        confirmingImport=true;
        AlertDialog dialog=prompt.create();
        dialog.setOnDismissListener(ignored->confirmingImport=false);
        dialog.show();
    }

    private void submitTerm(String word){
        if(destroyed)return;
        lastEnterHandledAt=android.os.SystemClock.uptimeMillis();
        final VocabularyStore.Entry entry;
        try{entry=store.add(active,word);}
        catch(RuntimeException e){android.util.Log.e("AnchorVocabulary","Could not save vocabulary entry",e);
            feedback("Could not save this word. Your draft is still here.");return;}
        clearDraft();
        if(entry.existing){showExisting(entry);return;}
        rows.animateEntry(entry.id);resolveEntry(entry,true,false);
    }
    private void showExisting(VocabularyStore.Entry e){
        if(!active.equals(e.notebookId)){
            VocabularyStore.Notebook book=store.notebook(e.notebookId);
            if(book!=null)new AlertDialog.Builder(this).setTitle("Already in "+book.title).setMessage(e.term)
                    .setNegativeButton("Stay here",null).setPositiveButton("Open notebook",(d,w)->startActivity(
                    new Intent(this,VocabularyActivity.class).putExtra(EXTRA_NOTEBOOK_ID,e.notebookId).putExtra("entry",e.id))).show();
            return;
        }
        String msg="Already in your vocabulary — taking you to the saved meaning.";
        if("unknown".equals(e.status)||"needs_context".equals(e.status))msg="Previous lookup found. Retry or add context on this entry.";
        if(e.status.startsWith("pending"))msg="This entry is already waiting for a definition.";
        Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();
        reveal(e.id);
    }
    private void reveal(String id){
        scrollToNew=false;
        android.view.inputmethod.InputMethodManager ime=getSystemService(android.view.inputmethod.InputMethodManager.class);
        if(ime!=null)ime.hideSoftInputFromWindow(entryEditor.getWindowToken(),0);
        render(false);
        android.database.Cursor c=rows.getCursor();
        for(c.moveToPosition(-1);c.moveToNext();){
            if(id.equals(c.getString(0))){
                rows.highlight(id);
                page.setSelectionFromTop(c.getPosition(),dp(4));
                return;
            }
        }
    }
    private void clearDraft(){
        entryEditor.setText("");
        getSharedPreferences("anchor_vocab_drafts",MODE_PRIVATE).edit().remove(active).apply();
        if(searching){searching=false;search="";searchField.setText("");searchField.setVisibility(View.GONE);searchToggle.setText("⌕  Search");NotesViewport.show(true,entryRow);}
        feedback("");entryEditor.requestFocus();
    }
    private void recoverPending(){
        recovery.addAll(store.pending(active));
        recoverNext();
    }
    private void recoverNext(){
        if(destroyed || recoveryBusy || recovery.isEmpty())return;
        recoveryBusy=true;
        resolveEntry(recovery.removeFirst(),false,true);
    }
    private void finishQueuedLookup(){
        recoveryBusy=false;
        if(!destroyed)handler.post(this::recoverNext);
    }
    private void resolveEntry(VocabularyStore.Entry entry,boolean scroll,boolean recovering){
        String word=entry.term;
        VocabularyStore.Entry cached=store.savedDefinition(word,entry.usage);
        if(cached!=null){
            VocabularyDefinitionService.Result result=VocabularyDefinitionService.saved(cached);
            store.completeLookup(entry,result);updateRows(scroll);
            if(recovering)finishQueuedLookup();
            return;
        }
        updateRows(scroll);
        if(!recovering)VocabularyDefinitionService.userRetry(getApplicationContext());
        VocabularyDefinitionService.lookup(getApplicationContext(),entry,answer->{
            try{
                if(destroyed){
                    try(VocabularyStore fresh=new VocabularyStore(getApplicationContext())){fresh.completeLookup(entry,answer);}
                }else{store.completeLookup(entry,answer);updateRows(false);}
            }catch(RuntimeException failure){
                android.util.Log.e("AnchorVocabulary","Could not save definition",failure);
                if(!destroyed)feedback("Storage unavailable. Reopen the notebook to recover this entry.");
            }
            if(recovering)finishQueuedLookup();
        });
    }
    private void retry(VocabularyStore.Entry entry){
        if(store.markPending(entry,entry.usage))resolveEntry(entry,false,false);
    }
    private void askContext(VocabularyStore.Entry entry){
        EditText text=new NotesViewport.Editor(this);
        text.setHint("Sentence where you saw the expression");text.setText(entry.usage);
        text.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        text.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(400)});
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Usage of “"+entry.term+"”").setView(text)
                .setNegativeButton("Cancel",null).setPositiveButton("Define",null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String usage=text.getText().toString().trim().replaceAll("\\s+"," ");
            if(usage.isEmpty()){text.setError("Enter a sentence.");return;}
            if("needs_context".equals(entry.status)||"unknown".equals(entry.status)){
                if(store.markPending(entry,usage))resolveEntry(entry,false,false);
            }else{
                VocabularyStore.Entry extra=store.add(active,entry.term,usage);
                if(extra.existing)showExisting(extra);else{rows.animateEntry(extra.id);resolveEntry(extra,true,false);}
            }
            dialog.dismiss();
        }));
        dialog.show();
    }
    private void entryActions(VocabularyStore.Entry e){String[] items={"Edit definition","Copy word & meaning","Add another meaning","Delete entry"};
        new AlertDialog.Builder(this).setTitle(e.term).setItems(items,(d,w)->{
            if(w==0){EditText edit=new EditText(this);edit.setText(e.meaning);edit.setMinLines(3);edit.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
                new AlertDialog.Builder(this).setTitle("Meaning of "+e.term).setView(edit).setNegativeButton("Cancel",null).setPositiveButton("Save",(di,a)->{
                    store.define(e.id,edit.getText().toString(),"","Your definition","custom");render(false);}).show();}
            else if(w==1){ClipboardManager cb=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);cb.setPrimaryClip(ClipData.newPlainText("Anchor vocabulary",e.term+" — "+e.meaning));
                Toast.makeText(this,"Copied",Toast.LENGTH_SHORT).show();}
            else if(w==2)askContext(e);
            else new AlertDialog.Builder(this).setTitle("Remove this word?").setNegativeButton("Cancel",null).setPositiveButton("Delete",(di,a)->{
                store.deleteEntry(e.id);render(false);}).show();
        }).show();
    }
    private void notebookActions(){VocabularyStore.Notebook n=store.notebook(active);if(n==null)return;
        String[] actions={n.pinned?"Unpin":"Pin to top",n.archived?"Unarchive":"Archive","Rename notebook","Export as PDF","Delete notebook","Dictionary credits and updates"};
        new AlertDialog.Builder(this).setTitle(n.title).setItems(actions,(d,index)->{
            if(index==0)store.pinNotebook(active,!n.pinned);
            else if(index==1)store.archiveNotebook(active,!n.archived);
            else if(index==2){rename(n);return;}
            else if(index==3){export();return;}
            else if(index==4){deleteNotebook(n);return;}
            else if(index==5){dictionaryInfo();return;}
            Toast.makeText(this,"Updated",Toast.LENGTH_SHORT).show();
        }).show();
    }
    private void dictionaryInfo(){
        android.widget.ScrollView scroll=new android.widget.ScrollView(this);
        TextView credits=new TextView(this);
        credits.setAutoLinkMask(android.text.util.Linkify.WEB_URLS);
        credits.setPadding(dp(22),dp(12),dp(22),dp(12));
        try(java.io.InputStream stream=getAssets().open("vocabulary/NOTICES.txt");
            java.util.Scanner scan=new java.util.Scanner(stream,"UTF-8").useDelimiter("\\A")){
            credits.setText(scan.hasNext()?scan.next():"");
        }catch(java.io.IOException e){credits.setText("Dictionary attribution is available in the vocabulary assets.");}
        scroll.addView(credits);
        new AlertDialog.Builder(this).setTitle("Offline dictionary").setView(scroll).setNegativeButton("Close",null)
                .setPositiveButton("Open update file",(d,w)->{
                    Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
                    startActivityForResult(i,DICTIONARY_UPDATE);
                }).show();
    }
    private void rename(VocabularyStore.Notebook n){EditText edit=new EditText(this);edit.setText(n.title);edit.selectAll();
        new AlertDialog.Builder(this).setTitle("Rename notebook").setView(edit).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{
            String name=edit.getText().toString().trim();if(!name.isEmpty()){store.renameNotebook(active,name);notebookTitle.setText(name);}
        }).show();
    }
    private void deleteNotebook(VocabularyStore.Notebook n){if("default".equals(n.id)){Toast.makeText(this,"The default notebook can be archived but not deleted.",Toast.LENGTH_LONG).show();return;}
        new AlertDialog.Builder(this).setTitle("Delete notebook and its words?").setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->{store.deleteNotebook(active);notes();}).show();
    }
    private void export(){VocabularyStore.Notebook n=store.notebook(active);if(n==null)return;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/pdf");i.putExtra(Intent.EXTRA_TITLE,"Anchor - "+n.title.replaceAll("[^a-zA-Z0-9 _-]","")+".pdf");
        startActivityForResult(i,PDF_REQUEST);
    }
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);
        if(request==DICTIONARY_UPDATE && result==RESULT_OK && data!=null && data.getData()!=null){
            android.net.Uri uri=data.getData();
            new Thread(()->{
                String message;
                try{message=VocabularyUpdates.install(getApplicationContext(),uri);}
                catch(Exception error){message=error instanceof java.io.IOException?error.getMessage():"Could not read this dictionary update.";}
                final String outcome=message;
                runOnUiThread(()->{if(!isDestroyed())Toast.makeText(this,outcome,Toast.LENGTH_LONG).show();});
            },"anchor-dictionary-update").start();
        }
        if(request==PDF_REQUEST&&result==RESULT_OK&&data!=null&&data.getData()!=null){VocabularyStore.Notebook n=store.notebook(active);
            if(n!=null)VocabularyPdf.export(this,data.getData(),n.title,store.entries(active,""));}
    }
    private boolean keyboardVisible(){
        android.view.View decor=getWindow().getDecorView();
        if(android.os.Build.VERSION.SDK_INT>=30){
            android.view.WindowInsets insets=decor.getRootWindowInsets();
            if(insets!=null&&insets.isVisible(android.view.WindowInsets.Type.ime()))return true;
        }
        android.graphics.Rect visible=new android.graphics.Rect();decor.getWindowVisibleDisplayFrame(visible);
        android.view.WindowInsets insets=decor.getRootWindowInsets();
        return insets!=null && decor.getRootView().getHeight()-visible.bottom>insets.getStableInsetBottom();
    }
    @Override public void onBackPressed(){
        // A keyboard action must never accidentally close the notebook.
        if(android.os.SystemClock.uptimeMillis()-lastEnterHandledAt<850)return;
        if(keyboardVisible()){
            android.view.inputmethod.InputMethodManager ime=
                (android.view.inputmethod.InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE);
            if(ime!=null&&entryEditor!=null)ime.hideSoftInputFromWindow(entryEditor.getWindowToken(),0);
            return;
        }
        notes();
    }
    @Override protected void onPause(){
        if(entryEditor!=null)getSharedPreferences("anchor_vocab_drafts",MODE_PRIVATE).edit()
            .putString(active,entryEditor.getText().toString()).apply();
        super.onPause();
    }
    @Override protected void onDestroy(){destroyed=true;handler.removeCallbacksAndMessages(null);recovery.clear();rows.changeCursor(null);store.close();super.onDestroy();}
}
