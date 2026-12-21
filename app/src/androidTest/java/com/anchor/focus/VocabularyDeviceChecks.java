package com.anchor.focus;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** Run on a debug emulator with am instrument -e stage online|offline|retry|ai|deadline.
 * Disable emulator networking for offline; enable it for retry and ai. The AI stage uses live quota. */
public final class VocabularyDeviceChecks extends Instrumentation {
    private Bundle args;
    private final StringBuilder report = new StringBuilder();
    private Context context;
    private VocabularyStore db;
    private VocabularyActivity notebook;
    private EditText editor;
    private String book;

    @Override public void onCreate(Bundle arguments) { super.onCreate(arguments); args = arguments; start(); }
    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            context = getTargetContext();
            check(context.getPackageName().endsWith(".studio18"), "Use an isolated debug install");
            if("releaseBatchInput".equals(args.getString("stage"))){
                submitReleaseBatch();
                result.putString("stream",report.toString());finish(Activity.RESULT_OK,result);return;
            }
            try (VocabularyStore store = new VocabularyStore(context)) {
                db = store;
                String stage = args.getString("stage", "");
                if (stage.equals("online") || stage.equals("offlineCoverage")) {
                    book = db.createNotebook("Vocabulary checks " + System.currentTimeMillis());
                    context.getSharedPreferences("vocabulary_checks",0).edit().putString("book",book).commit();
                } else book = context.getSharedPreferences("vocabulary_checks",0).getString("book",null);
                if(stage.equals("duplicates"))book=db.createNotebook("Duplicate checks "+System.nanoTime());
                if(stage.equals("bulk600")){
                    book=db.createNotebook("600-entry import "+System.currentTimeMillis());
                    context.getSharedPreferences("vocabulary_checks",0).edit().putString("bulkBook",book).commit();
                }else if(stage.equals("bulkRestart")){
                    book=context.getSharedPreferences("vocabulary_checks",0).getString("bulkBook",null);
                }
                check(book != null, "Run online checks or the bulk import first");
                if(stage.equals("largeBook") || stage.equals("largePdf"))prepareLargeBook();
                if(!stage.equals("longNote"))openFromNotes();
                switch(stage) {
                    case "duplicates": duplicates();break;
                    case "online": online(); break;
                    case "offlineCoverage": offlineCoverage(); break;
                    case "priority": priorityAndBudget(); break;
                    case "budgetRestart": budgetRestart(); break;
                    case "dataUpdate": dataUpdate(); break;
                    case "notebookSearch": notebookSearch(); break;
                    case "longNote": longNote(); break;
                    case "largeBook": largeBook(); break;
                    case "dictionary": liveDictionary(); break;
                    case "restore": restoreEditors(); break;
                    case "context": contextAction(); break;
                    case "largePdf": largePdf(); break;
                    case "migration": migration(); break;
                    case "offline": offline(); break;
                    case "retry": retry(); break;
                    case "ai": ai(); break;
                    case "words": wordCoverage(); break;
                    case "bulk600": bulkImport(); break;
                    case "bulkRestart": checkBulkAfterRestart(); break;
                    case "deadline": deadline(); break;
                    default: throw new AssertionError("Choose a test stage");
                }
            }
            result.putString("stream",report.toString()); finish(Activity.RESULT_OK,result);
        } catch (Throwable e) {
            result.putString("stream",report + "\nFAIL " + e); finish(Activity.RESULT_CANCELED,result);
        }
    }

    private void duplicates() throws Exception {
        String term="Serendipity "+System.nanoTime();
        VocabularyStore.Entry original=db.add(book,term);
        db.define(original.id,"My saved meaning","","Your definition","custom");
        ui(()->{editor.setText("  "+term.toUpperCase(java.util.Locale.ROOT).replace(" ","   ")+"! ");editor.onEditorAction(EditorInfo.IME_ACTION_DONE);});
        waitForView(notebook,"My saved meaning");
        String other=db.createNotebook("Second notebook "+System.nanoTime());
        check(db.add(other,term+".").id.equals(original.id) && db.entryCount(other)==0,"Cross-notebook duplicate");
        VocabularyStore.Entry sense=db.add(other,term,"A different context");
        check(!sense.existing && !sense.id.equals(original.id),"Explicit sense");
        String fresh=term+" race";
        ExecutorService pool=java.util.concurrent.Executors.newFixedThreadPool(4);
        try{
            java.util.Set<String> ids=new java.util.HashSet<>();
            List<java.util.concurrent.Future<String>> tasks=new ArrayList<>();
            for(int i=0;i<20;i++)tasks.add(pool.submit(()->{try(VocabularyStore helper=new VocabularyStore(context)){return helper.add(book,fresh).id;}}));
            for(java.util.concurrent.Future<String> task:tasks)ids.add(task.get(10,TimeUnit.SECONDS));
            check(ids.size()==1,"Concurrent submissions duplicated rows");
        }finally{pool.shutdownNow();}
        check(db.entryCount(book)==2 && db.entryCount(other)==1,"Unexpected entry counts");
        check(!VocabularyStore.termKey("C++").equals(VocabularyStore.termKey("C")),"Technical spelling merged");
        VocabularyStore.Entry failed=db.add(other,term+" failed");
        db.define(failed.id,"","","","unknown");
        VocabularyStore.Entry retry=db.add(book,failed.term);
        check(retry.existing && retry.id.equals(failed.id) && db.markPending(retry,""),"Failed entry must be retryable in place");
        check(!db.markPending(retry,""),"Retry must reserve one attempt");
        db.define(retry.id,"Corrected","","Your definition","custom");
        check(!db.completeLookup(retry,VocabularyDefinitionService.Result.defined("Late","","","","test")),"Late response overwrote correction");
        check(!VocabularyStore.termKey("US").equals(VocabularyStore.termKey("us")),"Ambiguous acronym merged");
        long[] times=new long[1000];
        VocabularyStore.Entry cacheProbe=db.add(book,term+" cache");
        db.completeLookup(cacheProbe,VocabularyDefinitionService.Result.defined("Cached","","","","test"));
        for(int i=0;i<times.length;i++){
            long start=System.nanoTime();
            check(db.cachedLookup(cacheProbe.term,"")!=null,"Cache miss");
            times[i]=System.nanoTime()-start;
        }
        java.util.Arrays.sort(times);
        pass("1000 warm permanent cache reads on emulator: median "+times[500]/1000+" us, p95 "+times[949]/1000+" us");
        pass("Retry reservation and manual correction survived a stale response");
        pass("Normalized UI submission, cross-notebook reuse, explicit contextual sense and 20 concurrent submissions");
    }
    private void openFromNotes() {
        String title = db.notebook(book).title;
        Intent intent = new Intent(context, NotesActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_MULTIPLE_TASK);
        Activity notes = startActivitySync(intent);
        ActivityMonitor opened = addMonitor(VocabularyActivity.class.getName(),null,false);
        runOnMainSync(() -> {
            View tile = find(notes.getWindow().getDecorView(), title);
            check(tile != null, "Notebook missing in Notes");
            ((View)tile.getParent()).performClick();
        });
        notebook = (VocabularyActivity)waitForMonitorWithTimeout(opened,5000);
        removeMonitor(opened);
        check(notebook != null, "Notes could not open vocabulary");
        waitForIdleSync();
        runOnMainSync(() -> {
            editor = (EditText)find(notebook.getWindow().getDecorView(),"Type a word, press Enter…");
            check(editor != null && editor.requestFocus(), "Missing entry field");
        });
    }

    private void waitForView(Activity activity,String label){
        long end=SystemClock.elapsedRealtime()+3500;
        do {
            final boolean[] seen={false};
            runOnMainSync(()->seen[0]=find(activity.getWindow().getDecorView(),label)!=null);
            if(seen[0])return;
            SystemClock.sleep(35);
        }while(SystemClock.elapsedRealtime()<end);
        throw new AssertionError("Missing visible label: "+label);
    }
    private static View find(View view,String value) {
        if(view.getVisibility()!=View.VISIBLE)return null;
        if (view instanceof TextView) {
            TextView text=(TextView)view;
            if(value.contentEquals(text.getText()) || value.equals(String.valueOf(text.getHint())))return view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++){ View item=find(group.getChildAt(i),value); if(item!=null)return item; }
        }
        return null;
    }

    private VocabularyStore.Entry enter(String term,boolean ime) {
        boolean saved=db.savedDefinition(term,"")!=null;
        int count=db.entryCount(book);
        runOnMainSync(()->{ editor.requestFocus(); editor.setText(term); if(ime)editor.onEditorAction(EditorInfo.IME_ACTION_DONE); });
        if(!ime)sendKeyDownUpSync(KeyEvent.KEYCODE_ENTER);
        waitForIdleSync();
        check(db.entryCount(book)==count+(saved?0:1), "Enter must reuse a saved entry or create one new entry");
        check(!notebook.isFinishing() && editor.length()==0, "Enter left the notebook or retained input");
        return awaitTerm(term);
    }

    private VocabularyStore.Entry awaitTerm(String term) {
        long until=SystemClock.elapsedRealtime()+35000;
        do {
            List<VocabularyStore.Entry> rows=db.entries(book,term);
            for(int i=rows.size()-1;i>=0;i--){
                VocabularyStore.Entry entry=rows.get(i);
                if(entry.term.equalsIgnoreCase(term)) {
                    if(!entry.status.equals("pending") && !VocabularyStore.FREE_PENDING.equals(entry.status))return entry;
                    break;
                }
            }
            SystemClock.sleep(40);
        }while(SystemClock.elapsedRealtime()<until);
        throw new AssertionError(term+" stuck pending");
    }

    private void definition(String word,boolean ime,String source,String expected) {
        long start=SystemClock.elapsedRealtime();
        VocabularyStore.Entry e=enter(word,ime);
        check(e.status.equals("verified") && e.source.contains(source) &&
            Pattern.compile(expected,Pattern.CASE_INSENSITIVE).matcher(e.meaning).find(),word+" / "+e.status+" / "+e.meaning);
        waitForView(notebook,e.meaning);
        pass(word+" ["+e.source+", "+(SystemClock.elapsedRealtime()-start)+" ms] "+e.meaning);
    }

    private void online() throws Exception {
        definition("Misogyny", false, "dictionary", "women");
        definition("Anchor",true,"dictionary","moor|vessel|ship");
        definition("Prudent",false,"offline","careful|sensible|practical|discretion");
        definition("Carpe diem",true,"offline","seiz|present|today");
        definition("Serendipity",false,"offline","valuable|luck|unexpected|fortunate");
        runOnMainSync(()->{
            View root=notebook.getWindow().getDecorView();
            find(root,"⌕  Search").performClick();
            ((EditText)find(root,"Find words and meanings…")).setText("women");
        });
        waitForView(notebook,"1.  Misogyny");
        SystemClock.sleep(160);
        runOnMainSync(()->{
            View root=notebook.getWindow().getDecorView();
            check(find(root,"2.  Anchor")==null,"Search filter failed");
            find(root,"Close search").performClick();
        });
        pass("Search by meaning");
        File pdf = new File(context.getCacheDir(),"vocabulary-checks-"+System.nanoTime()+".pdf");
        runOnMainSync(()->notebook.onActivityResult(4503,Activity.RESULT_OK,new Intent().setData(Uri.fromFile(pdf))));
        long until=SystemClock.elapsedRealtime()+5000;
        while(pdf.length()==0 && SystemClock.elapsedRealtime()<until)SystemClock.sleep(50);
        try(android.os.ParcelFileDescriptor fd=android.os.ParcelFileDescriptor.open(pdf,android.os.ParcelFileDescriptor.MODE_READ_ONLY);
            android.graphics.pdf.PdfRenderer renderer=new android.graphics.pdf.PdfRenderer(fd)) {
            check(renderer.getPageCount()>0,"Empty PDF");
            pass("Export opened in Android PdfRenderer ("+renderer.getPageCount()+" page); "+pdf.getName());
        }
        VocabularyStore.Entry manual=db.add(book,"manual edit fixture");
        db.define(manual.id,"My correction","","Your definition","custom");
        check(!db.completeLookup(manual,VocabularyDefinitionService.Result.defined("Late result","","","","AI")),"Late response overwrote edit");
        check(db.cachedDefinition(manual.term).meaning.equals("My correction"),"Correction cache mismatch");
        pass("Late result preserves manual edit");
        try(SQLiteDatabase legacy=SQLiteDatabase.create(null)){
            legacy.execSQL("CREATE TABLE notebooks(id TEXT PRIMARY KEY,title TEXT,created INTEGER)");
            legacy.execSQL("INSERT INTO notebooks VALUES('existing','Previous notebook',5)");
            db.onUpgrade(legacy,1,2);
            try(android.database.Cursor c=legacy.rawQuery("SELECT title,updated,pinned,archived FROM notebooks",null)){
                check(c.moveToFirst() && c.getString(0).equals("Previous notebook") && c.getLong(1)==5 && c.getInt(2)==0 && c.getInt(3)==0,"Migration lost notebook");
            }
        }
        pass("Legacy SQLite notebook upgrade");
        db.add(book,"Meticulous");
    }

    private void offline() {
        check(awaitTerm("Meticulous").status.equals("verified"),"Pending entry did not recover");
        pass("Pending entry recovered on restart");
        definition("Misogyny",true,"dictionary","women");
        String miss="unlisted classroom shorthand "+System.nanoTime();
        context.getSharedPreferences("vocabulary_checks",0).edit().putString("offlineTerm",miss).commit();
        VocabularyStore.Entry e=enter(miss,false);
        check(e.status.equals("unknown"),"Offline miss should fail");
        waitForView(notebook,"Retry");
        pass("Offline miss with Retry: "+e.meaning);
    }

    private void retry() {
        int count=db.entryCount(book);
        String term=context.getSharedPreferences("vocabulary_checks",0).getString("offlineTerm","");
        String other=db.createNotebook("Correction fixture "+System.nanoTime());
        VocabularyStore.Entry corrected=db.add(other,term);
        db.define(corrected.id,"A teacher-defined classroom expression.","","Your definition","custom");
        ui(()->{
            View root=notebook.getWindow().getDecorView();
            find(root,"⌕  Search").performClick();
            ((EditText)find(root,"Find words and meanings…")).setText(term);
        });
        waitForView(notebook,"Retry");
        ui(()->find(notebook.getWindow().getDecorView(),"Retry").performClick());
        VocabularyStore.Entry e=awaitTerm(context.getSharedPreferences("vocabulary_checks",0).getString("offlineTerm",""));
        check(e.status.equals("verified") && db.entryCount(book)==count,"Retry failed or duplicated entry: "+e.meaning);
        pass("Retry updated same row: "+e.meaning);
    }

    private void ai(){
        String expression=args.getString("term","main-character energy in a changelog");
        check(db.cachedDefinition(expression)==null,"Live gate requires a cache miss");
        check(OfflineDictionary.lookup(context,expression,"")==null,"Choose an unresolved expression for the live test");
        definition(expression,true,"Anchor AI","attention|drama|foc(us|al)|prominen|importance|emphasis|self");
    }

    private void ui(Runnable action){
        java.util.concurrent.atomic.AtomicReference<Throwable> error=new java.util.concurrent.atomic.AtomicReference<>();
        runOnMainSync(()->{try{action.run();}catch(Throwable e){error.set(e);}});
        if(error.get()!=null)throw new AssertionError(error.get());
    }
    private void paste(EditText target,String value){
        ui(()->{
            ((android.content.ClipboardManager)context.getSystemService(Context.CLIPBOARD_SERVICE))
                    .setPrimaryClip(android.content.ClipData.newPlainText("test passage",value));
            check(target.onTextContextMenuItem(android.R.id.paste),"Android paste failed");
        });
    }
    private void showGboard(Activity a,EditText field){
        String keyboard=android.provider.Settings.Secure.getString(context.getContentResolver(),"default_input_method");
        check(keyboard!=null && keyboard.startsWith("com.google.android.inputmethod.latin/"),"Gboard is not selected");
        long ready=SystemClock.elapsedRealtime()+4000;
        while(!field.hasWindowFocus() && SystemClock.elapsedRealtime()<ready)SystemClock.sleep(40);
        waitForIdleSync();
        int[] at=new int[2];
        ui(()->field.getLocationOnScreen(at));
        float x=at[0]+field.getWidth()/2f,y=at[1]+Math.min(field.getHeight()/2f,40f);
        long tap=SystemClock.uptimeMillis();
        android.view.MotionEvent down=android.view.MotionEvent.obtain(tap,tap,android.view.MotionEvent.ACTION_DOWN,x,y,0);
        android.view.MotionEvent up=android.view.MotionEvent.obtain(tap,tap+65,android.view.MotionEvent.ACTION_UP,x,y,0);
        try{sendPointerSync(down);sendPointerSync(up);}finally{down.recycle();up.recycle();}
        ui(()->{
            field.requestFocus();
            ((android.view.inputmethod.InputMethodManager)a.getSystemService(Context.INPUT_METHOD_SERVICE))
                    .showSoftInput(field,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
        });
        long end=SystemClock.elapsedRealtime()+5000;
        while(SystemClock.elapsedRealtime()<end){
            android.view.WindowInsets insets=field.getRootWindowInsets();
            if(insets!=null&&insets.isVisible(android.view.WindowInsets.Type.ime())){
                SystemClock.sleep(600);if(field.getRootWindowInsets().isVisible(android.view.WindowInsets.Type.ime()))return;
            }
            SystemClock.sleep(50);
        }
        throw new AssertionError("Gboard did not open");
    }
    private void checkCaret(Activity a,EditText field,View control,String description){
        SystemClock.sleep(180);
        ui(()->{
            View decor=a.getWindow().getDecorView();
            android.view.WindowInsets insets=decor.getRootWindowInsets();
            int keyboard=insets.getInsets(android.view.WindowInsets.Type.ime()).bottom;
            check(keyboard>0 && insets.isVisible(android.view.WindowInsets.Type.ime()),"Keyboard not visible "+description+" focus="+field.isFocused()+" window="+field.hasWindowFocus()+" type="+field.getInputType());
            int edge=decor.getHeight()-keyboard;
            int[] location=new int[2];
            field.getLocationInWindow(location);
            int top=location[1],bottom=top+field.getHeight();
            android.text.Layout layout=field.getLayout();
            int line=layout.getLineForOffset(field.getSelectionEnd());
            int origin=top+field.getTotalPaddingTop()-field.getScrollY();
            int lineTop=origin+layout.getLineTop(line),lineBottom=origin+layout.getLineBottom(line);
            check(lineTop>=top-1 && lineBottom<=bottom+1 && bottom<=edge+1,
                    description+" caret="+lineTop+".."+lineBottom+" editor="+top+".."+bottom+" keyboardTop="+edge);
            control.getLocationInWindow(location);
            check(location[1]>=0 && location[1]+control.getHeight()<=edge+1,description+" control under keyboard");
            pass(description+" (Gboard "+keyboard+" px, cursor line "+(line+1)+")");
        });
    }
    private void longNote(){
        Activity notes=startActivitySync(new Intent(context,NotesActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_MULTIPLE_TASK));
        ui(()->find(notes.getWindow().getDecorView(),"+  Normal note").performClick());
        View root=notes.getWindow().getDecorView();
        EditText body=(EditText)find(root,"Start writing…");
        String title="Gboard note "+System.nanoTime();
        ui(()->((EditText)find(root,"Title")).setText(title));
        showGboard(notes,body);
        StringBuilder content=new StringBuilder();
        for(int i=1;i<=140;i++)content.append("Line ").append(i).append(" of the keyboard scroll test.\n");
        paste(body,content.toString());
        check(body.getText().toString().equals(content.toString()),"Paste changed the note");
        check(body.getSelectionEnd()==body.length(),"Paste moved the cursor");
        View save=find(root,"‹ Notes");
        checkCaret(notes,body,save,"140-line paste, final line visible");
        sendKeyDownUpSync(KeyEvent.KEYCODE_ENTER);
        waitForIdleSync();
        check(body.getText().toString().equals(content+"\n"),"Enter in a normal note must insert a newline; length="+body.length()+" expected="+(content.length()+1)+" fieldFocus="+body.hasFocus()+" window="+body.hasWindowFocus()+" focused="+notes.getCurrentFocus());
        checkCaret(notes,body,save,"Newline at end");
        int earlier=content.indexOf("Line 11 ")+4;
        ui(()->body.setSelection(earlier));
        checkCaret(notes,body,save,"Returning to earlier paragraph");
        sendStringSync("X");
        check(body.getSelectionEnd()==earlier+1,"Typing lost cursor position");
        checkCaret(notes,body,save,"Typing in earlier paragraph");
        String expected=body.getText().toString();
        ui(()->save.performClick());
        check(NoteStore.all(context).stream().anyMatch(n->title.equals(n.title)&&expected.equals(n.body)),"Saved note lost content");
        pass("Local note persisted with all lines and the edit");
    }
    private void prepareLargeBook(){
        android.content.SharedPreferences prefs=context.getSharedPreferences("vocabulary_checks",0);
        String previous=prefs.getString("largeBook","");
        if(!previous.isEmpty()&&db.notebook(previous)!=null){book=previous;return;}
        book=db.createNotebook("Scrolling fixture "+System.currentTimeMillis());
        SQLiteDatabase disk=db.getWritableDatabase();
        disk.beginTransaction();
        try{
            for(int i=1;i<=1200;i++){
                VocabularyStore.Entry e=db.add(book,"Stored word "+i);
                db.define(e.id,"Sample meaning "+i,"","Your definition","custom");
            }
            disk.setTransactionSuccessful();
        }finally{disk.endTransaction();}
        prefs.edit().putString("largeBook",book).commit();
    }
    private android.widget.ListView list(View v){
        if(v instanceof android.widget.ListView)return (android.widget.ListView)v;
        if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){
            android.widget.ListView found=list(((ViewGroup)v).getChildAt(i));if(found!=null)return found;
        }
        return null;
    }
    private void largeBook(){
        View root=notebook.getWindow().getDecorView();
        android.widget.ListView list=list(root);
        check(list.getCount()>=1200 && list.getChildCount()<40,"Notebook did not recycle offscreen rows");
        pass("Opened "+list.getCount()+" entries with "+list.getChildCount()+" attached rows");
        showGboard(notebook,editor);
        int before=db.entryCount(book);
        String passage="A long vocabulary passage repeated to wrap around the editor. ".repeat(5);
        paste(editor,passage+"\nA second line.");
        check(db.entryCount(book)==before && editor.getText().toString().equals(passage+"\nA second line."),"Paste submitted or lost draft");
        View define=find(root,"Define ↵");
        checkCaret(notebook,editor,define,"Last line of wrapped vocabulary input");
        ui(()->editor.setSelection(3));checkCaret(notebook,editor,define,"Earlier vocabulary cursor");
        String term=null;
        for(String candidate:new String[]{"zeugmatic","anaglyphic","incunabula","antediluvian","abecedarian","sesquipedalian"})
            if(db.savedDefinition(candidate,"")==null){term=candidate;break;}
        check(term!=null,"Need an unused dictionary word for fresh submission");
        final String freshTerm=term;
        ui(()->{editor.setText(freshTerm);editor.setSelection(editor.length());});
        sendKeyDownUpSync(KeyEvent.KEYCODE_ENTER);
        waitForIdleSync();
        check(db.entryCount(book)==before+1 && awaitTerm(freshTerm).status.equals("verified"),
                "Enter in large notebook failed: count="+db.entryCount(book)+" before="+before+" draft="+editor.getText()+" focus="+editor.hasFocus()+" window="+editor.hasWindowFocus()+" focused="+notebook.getCurrentFocus());
        checkCaret(notebook,editor,define,"Define and input after submission");
        ui(()->list.setSelection(45));
        SystemClock.sleep(160);
        int anchor=list.getFirstVisiblePosition();
        check(Math.abs(anchor-45)<3,"Could not scroll back to older entries");
        ui(()->find(root,"⌕  Search").performClick());
        ui(()->((EditText)find(root,"Find words and meanings…")).setText("Sample meaning 1177"));
        waitForView(notebook,"1.  Stored word 1177");
        check(list.getCount()==1,"Large notebook search failed");
        pass("Scrolling and searching older definitions");
    }
    private Activity recreate(Activity previous)throws Exception {
        CountDownLatch resumed=new CountDownLatch(1);
        Activity[] next=new Activity[1];
        android.app.Application.ActivityLifecycleCallbacks callbacks=new android.app.Application.ActivityLifecycleCallbacks(){
            public void onActivityCreated(Activity a,Bundle b){}
            public void onActivityStarted(Activity a){}
            public void onActivityResumed(Activity a){if(a!=previous && a.getClass()==previous.getClass()){next[0]=a;resumed.countDown();}}
            public void onActivityPaused(Activity a){}
            public void onActivityStopped(Activity a){}
            public void onActivitySaveInstanceState(Activity a,Bundle b){}
            public void onActivityDestroyed(Activity a){}
        };
        previous.getApplication().registerActivityLifecycleCallbacks(callbacks);
        try{
            ui(previous::recreate);check(resumed.await(6,TimeUnit.SECONDS),"Activity did not resume");waitForIdleSync();return next[0];
        }finally{previous.getApplication().unregisterActivityLifecycleCallbacks(callbacks);}
    }
    private void restoreEditors()throws Exception{
        String draft="A vocabulary draft before recreation";
        ui(()->{editor.setText(draft);editor.setSelection(7);});
        Activity restored=recreate(notebook);
        EditText recovered=(EditText)find(restored.getWindow().getDecorView(),"Type a word, press Enter…");
        check(recovered!=null && draft.contentEquals(recovered.getText()) && recovered.getSelectionEnd()==7,"Vocabulary draft or cursor lost");
        EditText draftField=recovered;
        ui(()->draftField.setText(""));
        pass("Vocabulary draft and cursor survived activity recreation");
        Activity notes=startActivitySync(new Intent(context,NotesActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_MULTIPLE_TASK));
        ui(()->find(notes.getWindow().getDecorView(),"+  Normal note").performClick());
        String passage="An autosaved note line.\n".repeat(105);
        EditText body=(EditText)find(notes.getWindow().getDecorView(),"Start writing…");
        ui(()->{body.requestFocus();body.setText(passage);body.setSelection(150);});
        restored=recreate(notes);
        recovered=(EditText)find(restored.getWindow().getDecorView(),"Start writing…");
        check(recovered!=null && passage.contentEquals(recovered.getText()) && recovered.getSelectionEnd()==150,"Normal note or cursor lost");
        pass("105-line normal note and earlier cursor survived activity recreation");
    }
    private static android.view.accessibility.AccessibilityNodeInfo editableField(android.view.accessibility.AccessibilityNodeInfo node){
        if(node==null)return null;
        if(node.isEditable())return node;
        for(int i=0;i<node.getChildCount();i++){
            android.view.accessibility.AccessibilityNodeInfo field=editableField(node.getChild(i));
            if(field!=null)return field;
        }
        return null;
    }
    private void contextAction(){
        String term="Context action "+System.nanoTime();
        String usage="An example from an existing saved entry.";
        VocabularyStore.Entry saved=db.add(book,term,usage);
        db.completeLookup(saved,VocabularyDefinitionService.Result.defined("Saved contextual meaning","Usage information","Example sentence","informal","Fixture"));
        VocabularyStore.Entry ambiguous=db.add(book,term);
        db.completeLookup(ambiguous,VocabularyDefinitionService.Result.needsContext());
        int count=db.entryCount(book);
        openFromNotes();
        ui(()->{
            View root=notebook.getWindow().getDecorView();
            find(root,"⌕  Search").performClick();
            ((EditText)find(root,"Find words and meanings…")).setText(term);
        });
        waitForView(notebook,"Add context");
        // Inspect the actual Android dialog and submit its positive button.
        ui(()->find(notebook.getWindow().getDecorView(),"Add context").performClick());
        android.app.UiAutomation automation=getUiAutomation();
        android.view.accessibility.AccessibilityNodeInfo root=automation.getRootInActiveWindow();
        long limit=SystemClock.elapsedRealtime()+3500;
        android.view.accessibility.AccessibilityNodeInfo field=null;
        while(SystemClock.elapsedRealtime()<limit){
            root=automation.getRootInActiveWindow();
            if(root!=null && !root.findAccessibilityNodeInfosByText("Usage of").isEmpty())field=editableField(root);
            if(field!=null)break;
            SystemClock.sleep(50);
        }
        check(field!=null,"Missing context sentence field");
        Bundle text=new Bundle();
        text.putCharSequence(android.view.accessibility.AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,usage);
        check(field.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SET_TEXT,text),"Context entry failed");
        root=automation.getRootInActiveWindow();
        java.util.List<android.view.accessibility.AccessibilityNodeInfo> save=root.findAccessibilityNodeInfosByViewId("android:id/button1");
        if(save.isEmpty())save=root.findAccessibilityNodeInfosByText("Define");
        check(!save.isEmpty() && save.get(0).performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK),"Define in context failed");
        waitForView(notebook,"Saved contextual meaning");
        VocabularyStore.Entry result=db.entries(book,term).stream().filter(e->e.id.equals(ambiguous.id)).findFirst().get();
        check("verified".equals(result.status)&&result.usage.equals(usage)&&result.tone.equals("informal")&&db.entryCount(book)==count,"Context action changed the wrong row");
        pass("Add context reused the matching saved sentence and updated the ambiguous row");
    }
    private void largePdf()throws Exception {
        File pdf=new File(context.getCacheDir(),"large-vocabulary-checks-"+System.nanoTime()+".pdf");
        long start=SystemClock.elapsedRealtime();
        ui(()->notebook.onActivityResult(4503,Activity.RESULT_OK,new Intent().setData(Uri.fromFile(pdf))));
        long limit=start+18000;int pages=0;
        while(pages==0 && SystemClock.elapsedRealtime()<limit){
            if(pdf.length()>0)try(android.os.ParcelFileDescriptor fd=android.os.ParcelFileDescriptor.open(pdf,android.os.ParcelFileDescriptor.MODE_READ_ONLY);
                android.graphics.pdf.PdfRenderer reader=new android.graphics.pdf.PdfRenderer(fd)){pages=reader.getPageCount();}
            catch(java.io.IOException incomplete){/* Writer still owns the stream. */}
            if(pages==0)SystemClock.sleep(100);
        }
        check(pages>5,"Large PDF missing or truncated");
        pass(db.entryCount(book)+" entries exported to "+pages+" pages in "+(SystemClock.elapsedRealtime()-start)+" ms; "+pdf.getName());
    }
    private void offlineCoverage(){
        requireOffline();
        java.io.File[] installed=context.getNoBackupFilesDir().listFiles((dir,n)->n.matches("anchor-english-[0-9a-f]{64}\\.db"));
        long start=System.nanoTime();
        check(OfflineDictionary.lookup(context,"epistemology","")!=null,"Missing offline database");
        pass("First open and lookup "+(System.nanoTime()-start)/1000000+" ms, previously extracted="+(installed!=null && installed.length>0));
        long[] nanos=new long[2000];int count=0;
        try(android.database.Cursor words=OfflineDictionary.open(context).rawQuery("SELECT word FROM words WHERE key=word ORDER BY key LIMIT 2000 OFFSET 120000",null)){
            while(words.moveToNext()){
                String term=words.getString(0);long before=System.nanoTime();
                check(OfflineDictionary.lookup(context,term,"")!=null,"Indexed lookup failed for "+term);
                nanos[count++]=System.nanoTime()-before;
            }
        }
        java.util.Arrays.sort(nanos);
        check(count==2000,"Missing benchmark population");
        pass("2000 indexed offline lookups, median "+nanos[999]/1000+" us, p95 "+nanos[1899]/1000+" us");
        String[][] cases={{"Piece of cake","easy|simple"},{"Stop the cap","lying|exaggerat"},{"No cap","truth|genuine"},
            {"Not my circus, not my monkeys","responsib|problem|business"},{"In the nick of time","last|moment"},
            {"Bite the bullet","accept|difficult"},{"Break a leg","luck"},{"Let him cook","time|interrupt"},
            {"Rizz","charm|attract"},{"Delulu","delus"},{"Aura farming","impress|charisma|cool"}};
        for(String[] item:cases)definition(item[0],true,"offline dictionary",item[1]);
        for(String term:new String[]{"Spit bowling","Aquistic"}){
            VocabularyStore.Entry row=enter(term,true);
            check("needs_context".equals(row.status)&&row.source.isEmpty(),"Unexpected definition for "+term);
            waitForView(notebook,"Add context");pass(term+" asks for spelling or context");
        }
        VocabularyDefinitionService.Result alias=OfflineDictionary.lookup(context,"spitballing","");
        check(alias!=null && (alias.context+" "+alias.meaning).contains("brainstorm"),"Verb form lost alternative sense");
        wordCoverage();
    }
    private void priorityAndBudget(){
        requireOffline();
        String scratch=db.createNotebook("Priority "+System.nanoTime());
        String term="";
        for(String candidate:new String[]{"discombobulate","umbrageous","inchoative","phlogiston","sesquipedalian","nugatory","diaspora"})if(db.savedDefinition(candidate,"")==null){term=candidate;break;}
        check(!term.isEmpty(),"Need an unused ordinary dictionary fixture");
        VocabularyStore.Entry cached=db.add(scratch,term);
        db.completeLookup(cached,VocabularyDefinitionService.Result.defined("Earlier web gloss","","","","English dictionary"));
        db.deleteEntry(cached.id);
        check(db.savedDefinition(term,"")==null && db.cachedLookup(term,"")!=null,"Need cache-only fixture");
        VocabularyStore.Entry offline=enter(term,true);
        check(offline.meaning.equals("Earlier web gloss"),"Permanent cache must precede the bundled dictionary");
        db.define(offline.id,"My corrected meaning","","Your definition","custom");
        check(enter(term,true).meaning.equals("My corrected meaning"),"Manual correction lost priority");
        String fresh="unlisted cache fixture "+System.nanoTime();
        VocabularyStore.Entry earlier=db.add(scratch,fresh);
        db.completeLookup(earlier,VocabularyDefinitionService.Result.defined("Previously cached sense","","","","English dictionary"));
        db.deleteEntry(earlier.id);
        check(enter(fresh,true).meaning.equals("Previously cached sense"),"Offline cache miss did not reuse a previous online result");
        VocabularyDefinitionService.recordDailyPause(context,true);
        pass("Saved correction, local dictionary, previous online cache and unresolved lookup priority");
    }
    private void budgetRestart(){
        check(VocabularyDefinitionService.dailyPause(context)!=null,"Paid limit forgotten on restart");
        VocabularyStore.Entry limited=enter("unlisted quota fixture "+System.nanoTime(),true);
        check(limited.meaning.contains("daily AI allowance") && "unknown".equals(limited.status),"Unresolved term did not report the paid quota");
        int before=db.entryCount(book);
        String unused=null;
        try(android.database.Cursor c=OfflineDictionary.open(context).rawQuery("SELECT word FROM words WHERE key=word AND length(word)>6 AND word NOT GLOB '*[^a-z]*' ORDER BY key",null)){
            while(c.moveToNext())if(db.savedDefinition(c.getString(0),"")==null){unused=c.getString(0);break;}
        }
        check(unused!=null && enter(unused,true).status.equals("verified") && db.entryCount(book)==before+1,"Daily paid limit blocked local saving");
        context.getSharedPreferences("anchor_vocabulary_ai_budget",0).edit().clear().commit();
        pass("Daily AI pause survived process death and allowed new offline entries");
    }
    private void notebookSearch(){
        String marker="crossbook"+System.nanoTime();
        List<String> titles=new ArrayList<>();
        for(String prefix:new String[]{"First ","Second "}){
            String title=prefix+marker;String id=db.createNotebook(title+" notebook");
            db.renameNotebook(id,prefix+"search test "+System.nanoTime());
            titles.add(db.notebook(id).title);
            VocabularyStore.Entry e=db.add(id,title+" search fixture");db.define(e.id,marker,"","Your definition","custom");
            for(int i=0;i<4;i++){VocabularyStore.Entry more=db.add(id,title+" entry "+i);db.define(more.id,"Other text","","Your definition","custom");}
        }
        Activity notes=startActivitySync(new Intent(context,NotesActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_MULTIPLE_TASK));
        ui(()->((EditText)find(notes.getWindow().getDecorView(),"Search all notes, words and definitions…")).setText(marker));
        for(String title:titles)waitForView(notes,title);
        pass("Notes search found a saved meaning in two separate notebooks outside their previews");
    }
    private void dataUpdate()throws Exception{
        String file=args.getString("pack","");
        String bad=args.getString("bad","");
        check(!file.isEmpty()&&!bad.isEmpty(),"Update fixture missing");
        android.net.Uri valid=android.net.Uri.fromFile(new File(context.getFilesDir(),file));
        android.net.Uri corrupt=android.net.Uri.fromFile(new File(context.getFilesDir(),bad));
        boolean rejected=false;
        try{VocabularyUpdates.install(context,corrupt);}catch(Exception expected){rejected=true;}
        check(rejected,"Tampered dictionary patch accepted");
        String first=VocabularyUpdates.install(context,valid);
        check(first.contains("updated")||first.contains("already"),"Verified pack failed: "+first);
        check(VocabularyUpdates.install(context,valid).contains("already"),"Duplicate pack reapplied");
        VocabularyDefinitionService.Result updated=OfflineDictionary.lookup(context,"offline update validation fixture","");
        check(updated!=null && updated.meaning.contains("publisher-signed"),"Installed dictionary entry unavailable");
        pass("Rejected a tampered patch, installed a publisher-signed data-only update, and safely replayed it");
    }
    private void wordCoverage(){
        String[][] cases={
            {"Misogyny","women"},{"Serendipity","valuable|fortunate|luck|unexpected"},{"Prudent","careful|sensible|practical|discretion"},
            {"Carpe diem","seiz|today|present"},{"Obstreperous","defiant|boisterous|tumultuous"},{"Epistemology","knowledge"},
            {"Obfuscate","obscure|unclear"},{"Parsimonious","spend"},{"Taciturn","uncommunicative|reserved"},
            {"Abstruse","difficult|incomprehensible"},{"Obdurate","stubborn"},{"Ambivalent","uncertain"},
            {"Empirical","experiment|observation"},{"Fastidious","detail|cleanliness"},
            {"Intransigent","persuasion|unwilling"},{"Juxtaposition","close together|side by side"},
            {"Ameliorate","better"},{"Supersede","place|position"},{"Equivocal","interpretation|uncertain"},
            {"Equanimity","steadiness|calm"},{"Loquacious","conversation|talk"},{"Perfunctory","hasty|thorough"},
            {"Crowdfunding","fund|money"},{"Emoji","graphic|icon"},{"Hashtag","tag"}
        };
        for(String[] item:cases)definition(item[0],true,"dictionary",item[1]);
    }

    private void confirmBulkDialog(){
        android.app.UiAutomation auto=getUiAutomation();
        long end=SystemClock.elapsedRealtime()+6000;
        do{
            android.view.accessibility.AccessibilityNodeInfo root=auto.getRootInActiveWindow();
            if(root!=null)for(android.view.accessibility.AccessibilityNodeInfo n:root.findAccessibilityNodeInfosByText("Import")){
                if("android.widget.Button".contentEquals(n.getClassName()) && "Import".equalsIgnoreCase(String.valueOf(n.getText())) &&
                        n.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))return;
            }
            SystemClock.sleep(60);
        }while(SystemClock.elapsedRealtime()<end);
        throw new AssertionError("Missing import confirmation");
    }
    private void submitReleaseBatch(){
        requireOffline();
        String batch=new String(android.util.Base64.decode(args.getString("fixture"),android.util.Base64.DEFAULT),
                java.nio.charset.StandardCharsets.UTF_8);
        check(batch.split("\\n").length==600,"Expected a 600-entry signed-release fixture");
        android.app.UiAutomation automation=getUiAutomation();
        android.view.accessibility.AccessibilityNodeInfo root=null;
        long deadline=SystemClock.elapsedRealtime()+8000;
        do{
            root=automation.getRootInActiveWindow();
            if(root!=null && "com.anchor.focus".contentEquals(root.getPackageName()) && editableField(root)!=null)break;
            SystemClock.sleep(100);
        }while(SystemClock.elapsedRealtime()<deadline);
        check(root!=null && "com.anchor.focus".contentEquals(root.getPackageName()),"Open the signed release notebook first");
        android.view.accessibility.AccessibilityNodeInfo input=editableField(root);
        check(input!=null && "Type a word, press Enter…".contentEquals(input.getHintText()),"Signed release editor missing");
        Bundle text=new Bundle();
        text.putCharSequence(android.view.accessibility.AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,batch);
        check(input.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SET_TEXT,text),"Cannot enter signed-release batch");
        root=automation.getRootInActiveWindow();
        android.view.accessibility.AccessibilityNodeInfo submit=root.findAccessibilityNodeInfosByText("Save and define this word")
                .stream().filter(node->"Save and define this word".contentEquals(node.getContentDescription())).findFirst().orElse(null);
        check(submit!=null && submit.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK),"Missing signed-release Define action");
        confirmBulkDialog();
        pass("Confirmed 600 lines through the signed app's import dialog");
    }
    private void requireOffline(){
        android.net.ConnectivityManager network=(android.net.ConnectivityManager)context.getSystemService(Context.CONNECTIVITY_SERVICE);
        check(network.getActiveNetwork()==null,"Run bulk coverage with emulator networking disabled");
    }
    private void bulkImport(){
        requireOffline();
        check(OfflineDictionary.lookup(context,"epistemology","")!=null,"Bundled dictionary unavailable");
        List<String> terms=new ArrayList<>(600);
        try(android.database.Cursor c=OfflineDictionary.open(context).rawQuery("SELECT word FROM words WHERE key=word AND length(word) BETWEEN 6 AND 14 AND word NOT GLOB '*[^a-z]*' ORDER BY key",null)){
            while(terms.size()<600 && c.moveToNext()){
                String word=c.getString(0);
                if(db.cachedDefinition(word)==null && VocabularyDefinitionService.offline(word)==null)terms.add(word);
            }
        }
        check(terms.size()==600 && db.entryCount(book)==0,"Bulk fixture needs 600 fresh headwords");
        long start=SystemClock.elapsedRealtime();
        paste(editor,String.join("\n",terms));
        check(db.entryCount(book)==0 && editor.getText().toString().equals(String.join("\n",terms)),"Pasting submitted or lost lines");
        ui(()->editor.onEditorAction(EditorInfo.IME_ACTION_DONE));
        confirmBulkDialog();
        long end=SystemClock.elapsedRealtime()+100000;
        int verified=0;
        while(SystemClock.elapsedRealtime()<end){
            verified=(int)android.database.DatabaseUtils.longForQuery(db.getReadableDatabase(),
                    "SELECT COUNT(*) FROM definitions WHERE notebook_id=? AND status='verified'",new String[]{book});
            if(verified==600)break;
            SystemClock.sleep(100);
        }
        List<VocabularyStore.Entry> saved=db.entries(book,"");
        check(saved.size()==600 && verified==600,"Bulk import ended with "+saved.size()+" saved and "+verified+" defined");
        for(int i=0;i<600;i++){
            VocabularyStore.Entry row=saved.get(i);
            check(terms.get(i).equals(row.term) && row.source.contains("offline dictionary") && !row.meaning.isEmpty(),"Invalid imported row "+i);
        }
        pass("600 distinct pasted words saved in order and defined by the offline dictionary in "+(SystemClock.elapsedRealtime()-start)+" ms");
    }
    private void checkBulkAfterRestart(){
        requireOffline();
        List<VocabularyStore.Entry> saved=db.entries(book,"");
        check(saved.size()==600 && saved.stream().allMatch(e->"verified".equals(e.status) && !e.meaning.isEmpty()),
                "The imported notebook did not survive a cold restart");
        VocabularyStore.Entry original=saved.get(421);
        VocabularyStore.Entry repeated=enter(original.term,true);
        check(repeated.meaning.equals(original.meaning)&&repeated.source.equals(original.source)&&repeated.id.equals(original.id)&&db.entryCount(book)==600,
                "Repeated lookup changed the original entry or count");
        pass("Cold restart preserved 600 definitions; repeat returned the original row without network access");
    }

    private void liveDictionary()throws Exception{
        long start=SystemClock.elapsedRealtime();
        VocabularyDefinitionService.Result result=VocabularyDefinitionService.dictionary("crowdfunding");
        check(result!=null && result.source.startsWith("English dictionary") && result.meaning.toLowerCase(java.util.Locale.ROOT).contains("fund"),"Free dictionary GET failed");
        check(result.source.contains("CC BY-SA") && result.source.contains("https://en.wiktionary.org/"),"Free dictionary attribution missing");
        VocabularyDefinitionService.Result contextual=VocabularyDefinitionService.dictionary("crowdfunding","We pooled money online to fund our project.");
        check(contextual!=null && contextual.meaning.toLowerCase(java.util.Locale.ROOT).contains("fund"),"Known context should resolve on the free service");
        pass("Live free headword and contextual dictionary checks with attribution in "+(SystemClock.elapsedRealtime()-start)+" ms");
    }
    private void migration(){
        try(SQLiteDatabase old=SQLiteDatabase.create(null)){
            old.execSQL("CREATE TABLE definitions(id TEXT PRIMARY KEY,notebook_id TEXT,term TEXT,meaning TEXT,example TEXT,source TEXT,status TEXT,created INTEGER)");
            old.execSQL("INSERT INTO definitions VALUES('legacy','book','Term','My own meaning','','Your definition','custom',7)");
            db.onUpgrade(old,2,5);
            try(android.database.Cursor c=old.rawQuery("SELECT meaning,status,context,tone,usage,attempt FROM definitions",null)){
                check(c.moveToFirst()&&c.getString(0).equals("My own meaning")&&c.getString(1).equals("custom"),"v2 data lost");
                for(int i=2;i<6;i++)check(c.getString(i).isEmpty(),"Optional metadata must begin empty");
            }
        }
        VocabularyStore.Entry x=db.add(book,"Context fixture "+System.nanoTime(),"In this test sentence.");
        db.completeLookup(x,VocabularyDefinitionService.Result.defined("Meaning","Usage note","Example","informal","test fixture"));
        db.deleteEntry(x.id);
        VocabularyStore.Entry cached=db.cachedDefinition(x.term,x.usage);
        check(cached!=null&&cached.context.equals("Usage note")&&cached.tone.equals("informal"),"Context metadata not persisted");
        check(db.cachedDefinition(x.term)==null,"Context-specific meaning escaped its sentence");
        pass("v2 to v5 preserved a manual meaning; a deleted automatic entry stayed cached only for its sentence");
    }

    private void deadline() throws Exception {
        // Saturate the lookup executor without making a provider request. Exercise the real UI deadline.
        java.lang.reflect.Field field=VocabularyDefinitionService.class.getDeclaredField("EXEC");
        field.setAccessible(true);
        ExecutorService workers=(ExecutorService)field.get(null);
        CountDownLatch started=new CountDownLatch(4),release=new CountDownLatch(1);
        try {
            for(int i=0;i<4;i++)workers.submit(()->{started.countDown(); try{release.await(40,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}});
            check(started.await(5,TimeUnit.SECONDS),"Lookup workers unavailable");
            VocabularyStore.Entry e=enter("timeout fixture "+System.nanoTime(),true);
            check(e.status.equals("unknown") && e.meaning.contains("timed out"),"Missing terminal timeout error");
            pass("Queued lookup expired with Retry");
        } finally { release.countDown(); }
    }
    private static void check(boolean ok,String reason) { if(!ok)throw new AssertionError(reason); }
    private void pass(String message) { report.append("\nPASS ").append(message); }
}
