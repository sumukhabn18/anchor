package com.anchor.focus;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Independent durable notebook database. Never migrates or edits normal notes or Focus data. */
public final class VocabularyStore extends SQLiteOpenHelper {
    private static final String DB="anchor_vocabulary_v1.db";
    static final int MAX_IMPORT_LINES=1000;
    static final String FREE_PENDING="pending_dictionary";
    public static final class Notebook {public String id,title;public long created,updated;public boolean pinned,archived;}
    public static final class Entry {
        public String id,notebookId,term,meaning,example,source,status;
        public String context="",tone="",usage="",attempt="";
        public boolean existing;
        public long created;
        String requestId() {
            // v1/v2 pending rows have no attempt column value yet.
            return attempt.isEmpty() ? UUID.nameUUIDFromBytes(id.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString() : attempt;
        }
    }
    public VocabularyStore(Context context){super(context.getApplicationContext(),DB,null,5);}
    @Override public void onCreate(SQLiteDatabase d){
        d.execSQL("CREATE TABLE notebooks(id TEXT PRIMARY KEY,title TEXT NOT NULL,created INTEGER NOT NULL,updated INTEGER NOT NULL DEFAULT 0,pinned INTEGER NOT NULL DEFAULT 0,archived INTEGER NOT NULL DEFAULT 0)");
        d.execSQL("CREATE TABLE definitions(id TEXT PRIMARY KEY,notebook_id TEXT NOT NULL,term TEXT NOT NULL,meaning TEXT NOT NULL DEFAULT '',example TEXT NOT NULL DEFAULT '',source TEXT NOT NULL DEFAULT '',status TEXT NOT NULL DEFAULT 'pending',context TEXT NOT NULL DEFAULT '',tone TEXT NOT NULL DEFAULT '',usage TEXT NOT NULL DEFAULT '',attempt TEXT NOT NULL DEFAULT '',created INTEGER NOT NULL,FOREIGN KEY(notebook_id) REFERENCES notebooks(id))");
        d.execSQL("CREATE INDEX definitions_lookup ON definitions(notebook_id,created DESC)");
        createCacheIndex(d);
        createPermanentCache(d);
        indexTerms(d);
        d.execSQL("INSERT INTO notebooks(id,title,created,updated) VALUES('default','My vocabulary',"+System.currentTimeMillis()+","+System.currentTimeMillis()+")");
    }
    @Override public void onUpgrade(SQLiteDatabase d,int oldV,int newV){
        if(oldV<2){
            d.execSQL("ALTER TABLE notebooks ADD COLUMN updated INTEGER NOT NULL DEFAULT 0");
            d.execSQL("ALTER TABLE notebooks ADD COLUMN pinned INTEGER NOT NULL DEFAULT 0");
            d.execSQL("ALTER TABLE notebooks ADD COLUMN archived INTEGER NOT NULL DEFAULT 0");
            d.execSQL("UPDATE notebooks SET updated=created WHERE updated=0");
        }
        if(oldV<3 && newV>=3){
            for(String column:new String[]{"context","tone","usage","attempt"})
                d.execSQL("ALTER TABLE definitions ADD COLUMN "+column+" TEXT NOT NULL DEFAULT ''");
            createCacheIndex(d);
        }
        if(oldV<4 && newV>=4){
            createPermanentCache(d);
            d.execSQL("INSERT OR REPLACE INTO vocabulary_cache(headword,usage,meaning,example,source,context,tone) "+
                    "SELECT CASE WHEN length(trim(term)) BETWEEN 2 AND 5 AND trim(term) NOT GLOB '*[^A-Z]*' "+
                    "THEN trim(term) ELSE lower(trim(term)) END,usage,meaning,example,source,context,tone FROM definitions "+
                    "WHERE status='verified' AND source<>'Your definition' AND length(trim(meaning))>0 ORDER BY created,rowid");
        }
        if(oldV<5 && newV>=5)indexTerms(d);
    }
    static String termKey(String term){
        String word=java.text.Normalizer.normalize(term,java.text.Normalizer.Form.NFC)
                .replaceAll("[\\p{Z}\\p{javaWhitespace}]+"," ").trim();
        // Preserve dotted abbreviations, punctuation-only entries and technical spellings.
        if(word.matches("[\\p{L}\\p{M}\\p{N} '\u2019-]+[.!?]+") && !word.matches("(?i)(mr|mrs|ms|dr|st|vs|etc|prof|sr|jr)\\."))
            word=word.replaceFirst("[.!?]+$","").trim();
        // These case-sensitive abbreviations also spell distinct ordinary English words.
        if(word.matches("US|IT|AS|IS|WHO|UN|AM|PM|IN|OR|ER|MD|ME|NO|ID|CAT|SAT|PIN|LED|RAM|ROM|DO"))return word;
        return word.toLowerCase(java.util.Locale.ROOT);
    }
    private static void indexTerms(SQLiteDatabase db){
        db.execSQL("ALTER TABLE definitions ADD COLUMN term_key TEXT NOT NULL DEFAULT ''");
        try(Cursor c=db.rawQuery("SELECT id,term FROM definitions",null);
            android.database.sqlite.SQLiteStatement set=db.compileStatement("UPDATE definitions SET term_key=? WHERE id=?")){
            while(c.moveToNext()){
                set.bindString(1,termKey(c.getString(1)));set.bindString(2,c.getString(0));set.executeUpdateDelete();
            }
        }
        db.execSQL("CREATE INDEX definitions_term_key ON definitions(term_key,usage)");
    }
    private static void createPermanentCache(SQLiteDatabase d){
        d.execSQL("CREATE TABLE vocabulary_cache(headword TEXT NOT NULL,usage TEXT NOT NULL,meaning TEXT NOT NULL,"+
                "example TEXT NOT NULL,source TEXT NOT NULL,context TEXT NOT NULL,tone TEXT NOT NULL,PRIMARY KEY(headword,usage))");
    }
    private static String cacheHeadword(String term){
        String word=term.trim();
        return VocabularyDefinitionService.isInitialism(word)?word:word.toLowerCase(java.util.Locale.ROOT);
    }
    private static void createCacheIndex(SQLiteDatabase d){
        d.execSQL("CREATE INDEX definitions_saved ON definitions(lower(trim(term)), usage) WHERE status IN ('verified','custom')");
    }
    private static Notebook readNotebook(Cursor c){Notebook n=new Notebook();n.id=c.getString(0);n.title=c.getString(1);n.created=c.getLong(2);
        n.updated=c.getLong(3);n.pinned=c.getInt(4)!=0;n.archived=c.getInt(5)!=0;return n;}
    public List<Notebook> notebooks(){List<Notebook> out=new ArrayList<>();try(Cursor c=getReadableDatabase().rawQuery("SELECT id,title,created,updated,pinned,archived FROM notebooks ORDER BY pinned DESC,updated DESC",null)){
        while(c.moveToNext())out.add(readNotebook(c));}return out;}
    public Notebook notebook(String id){try(Cursor c=getReadableDatabase().rawQuery("SELECT id,title,created,updated,pinned,archived FROM notebooks WHERE id=?",new String[]{id})){
        if(c.moveToFirst())return readNotebook(c);}return null;}
    public String createNotebook(String title){String id=UUID.randomUUID().toString();ContentValues v=new ContentValues();v.put("id",id);v.put("title",title.trim());long now=System.currentTimeMillis();v.put("created",now);v.put("updated",now);getWritableDatabase().insertOrThrow("notebooks",null,v);return id;}
    public void renameNotebook(String id,String title){ContentValues v=new ContentValues();v.put("title",title);v.put("updated",System.currentTimeMillis());getWritableDatabase().update("notebooks",v,"id=?",new String[]{id});}
    public void pinNotebook(String id,boolean pinned){ContentValues v=new ContentValues();v.put("pinned",pinned?1:0);getWritableDatabase().update("notebooks",v,"id=?",new String[]{id});}
    public void archiveNotebook(String id,boolean archived){ContentValues v=new ContentValues();v.put("archived",archived?1:0);getWritableDatabase().update("notebooks",v,"id=?",new String[]{id});}
    public int entryCount(String id){try(Cursor c=getReadableDatabase().rawQuery("SELECT COUNT(*) FROM definitions WHERE notebook_id=?",new String[]{id})){return c.moveToFirst()?c.getInt(0):0;}}
    public String preview(String id){try(Cursor c=getReadableDatabase().rawQuery("SELECT term,meaning FROM definitions WHERE notebook_id=? ORDER BY created DESC LIMIT 3",new String[]{id})){
        StringBuilder s=new StringBuilder();while(c.moveToNext()){if(s.length()>0)s.append("   ·   ");s.append(c.getString(0));String m=c.getString(1);if(m!=null&&!m.trim().isEmpty())s.append(": ").append(m);}return s.toString();}}
    private static final String[] COLUMNS = {"id","notebook_id","term","meaning","example","source","status","created",
            "context","tone","usage","attempt","rowid AS _id"};
    private static final String MATCH = "(term LIKE ? ESCAPE '\\' OR meaning LIKE ? ESCAPE '\\' OR example LIKE ? ESCAPE '\\' OR context LIKE ? ESCAPE '\\')";
    private static String pattern(String needle) {
        return "%" + needle.replace("\\","\\\\").replace("%","\\%").replace("_","\\_") + "%";
    }

    static Entry readEntry(Cursor c) {
        Entry e=new Entry();
        e.id=c.getString(0); e.notebookId=c.getString(1); e.term=c.getString(2); e.meaning=c.getString(3);
        e.example=c.getString(4); e.source=c.getString(5); e.status=c.getString(6); e.created=c.getLong(7);
        e.context=c.getString(8); e.tone=c.getString(9); e.usage=c.getString(10); e.attempt=c.getString(11);
        return e;
    }
    public Entry cachedDefinition(String term) { return cachedDefinition(term,""); }
    public Entry cachedDefinition(String term,String usage) {
        Entry saved=savedDefinition(term,usage);
        return saved!=null?saved:cachedLookup(term,usage);
    }
    Entry savedDefinition(String term,String usage) {
        String where="lower(trim(term))=lower(trim(?)) AND usage=? AND status IN ('verified','custom') AND length(trim(meaning))>0";
        // Keep short all-caps abbreviations (US) apart from ordinary words (us).
        if(term.matches("[A-Za-z]{2,5}")){
            where+=VocabularyDefinitionService.isInitialism(term)?" AND trim(term)=upper(trim(term))":" AND trim(term)<>upper(trim(term))";
        }
        try(Cursor c=getReadableDatabase().query("definitions",COLUMNS,where,new String[]{term,usage},null,null,
                "(status='custom') DESC,created DESC,rowid DESC","1")) {
            return c.moveToFirst()?readEntry(c):null;
        }
    }
    Entry cachedLookup(String term,String usage) {
        try(Cursor c=getReadableDatabase().query("vocabulary_cache",new String[]{"meaning","example","source","context","tone"},
                "headword=? AND usage=?",new String[]{cacheHeadword(term),usage},null,null,null)){
            if(!c.moveToFirst())return null;
            Entry cached=new Entry();
            cached.term=term;cached.usage=usage;cached.status="verified";
            cached.meaning=c.getString(0);cached.example=c.getString(1);cached.source=c.getString(2);
            cached.context=c.getString(3);cached.tone=c.getString(4);
            return cached;
        }
    }
    public void deleteNotebook(String id){if("default".equals(id))return;SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{db.delete("definitions","notebook_id=?",new String[]{id});db.delete("notebooks","id=?",new String[]{id});db.setTransactionSuccessful();}finally{db.endTransaction();}}
    public Entry add(String notebookId,String term) { return add(notebookId,term,""); }
    public Entry add(String notebookId,String term,String usage) {
        return insertEntries(notebookId,java.util.Collections.singletonList(term),usage,"pending").get(0);
    }

    List<Entry> addImport(String notebookId,List<String> terms){
        if(terms.isEmpty() || terms.size()>MAX_IMPORT_LINES)throw new IllegalArgumentException("Invalid import size");
        for(String term:terms)if(term.trim().isEmpty() || term.length()>180)throw new IllegalArgumentException("Invalid import term");
        return insertEntries(notebookId,terms,"",FREE_PENDING);
    }

    private List<Entry> insertEntries(String notebookId,List<String> terms,String usage,String status){
        List<Entry> entries=new ArrayList<>(terms.size());
        SQLiteDatabase db=getWritableDatabase();
        long now=System.currentTimeMillis();
        db.beginTransaction();
        try(android.database.sqlite.SQLiteStatement insert=db.compileStatement(
                "INSERT INTO definitions(id,attempt,notebook_id,term,usage,status,created,term_key) VALUES(?,?,?,?,?,?,?,?)")){
            insert.bindString(3,notebookId);
            insert.bindString(5,usage);
            insert.bindString(6,status);
            insert.bindLong(7,now);
            for(String term:terms){
                String key=termKey(term);
                String filter=usage.isEmpty()?"term_key=?":"term_key=? AND usage=?";
                String[] args=usage.isEmpty()?new String[]{key,notebookId}:new String[]{key,usage,notebookId};
                // The write transaction serializes the check and insert across helpers and imports.
                try(Cursor matches=db.rawQuery("SELECT "+String.join(",",COLUMNS)+" FROM definitions WHERE "+filter+
                        " ORDER BY (status='custom' AND trim(meaning)<>'') DESC,(status='verified') DESC,(notebook_id=?) DESC,(usage='') DESC,created,rowid LIMIT 1",args)){
                    if(matches.moveToFirst()){
                        Entry found=readEntry(matches);found.existing=true;entries.add(found);continue;
                    }
                }
                insert.bindString(8,key);
                Entry e=new Entry();
                e.id=UUID.randomUUID().toString(); e.attempt=e.id; e.notebookId=notebookId; e.term=term; e.usage=usage;
                e.meaning=""; e.example=""; e.source=""; e.status=status; e.created=now;
                insert.bindString(1,e.id);
                insert.bindString(2,e.attempt);
                insert.bindString(4,e.term);
                insert.executeInsert();
                entries.add(e);
            }
            ContentValues changed=new ContentValues();
            changed.put("updated",now);
            if(entries.stream().anyMatch(e->!e.existing))db.update("notebooks",changed,"id=?",new String[]{notebookId});
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
        return entries;
    }

    public void define(String id,String meaning,String example,String source,String status) {
        ContentValues v=new ContentValues();
        v.put("meaning",meaning); v.put("example",example); v.put("source",source); v.put("status",status);
        v.put("context",""); v.put("tone","");
        getWritableDatabase().update("definitions",v,"id=?",new String[]{id});
    }
    public boolean completeLookup(Entry entry,VocabularyDefinitionService.Result result) {
        ContentValues v=new ContentValues();
        v.put("meaning",result.meaning); v.put("example",result.example); v.put("source",result.source);
        v.put("status",result.status); v.put("context",result.context); v.put("tone",result.tone);
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try{
            boolean updated=db.update("definitions",v,"id=? AND status=? AND attempt=?",
                    new String[]{entry.id,FREE_PENDING.equals(entry.status)?FREE_PENDING:"pending",entry.attempt})==1;
            if(updated && "verified".equals(result.status) && !"Your definition".equals(result.source)){
                v.remove("status");
                v.put("headword",cacheHeadword(entry.term));v.put("usage",entry.usage);
                db.replaceOrThrow("vocabulary_cache",null,v);
            }
            db.setTransactionSuccessful();
            return updated;
        }finally{db.endTransaction();}
    }
    public boolean markPending(Entry entry,String usage) {
        String attempt=UUID.randomUUID().toString();
        ContentValues v=new ContentValues();
        v.put("status","pending"); v.put("meaning",""); v.put("source",""); v.put("example","");
        v.put("tone",""); v.put("context",""); v.put("usage",usage); v.put("attempt",attempt);
        int changed=getWritableDatabase().update("definitions",v,
                "id=? AND status IN ('unknown','needs_context') AND attempt=?",new String[]{entry.id,entry.attempt});
        if(changed==0)return false;
        entry.attempt=attempt; entry.usage=usage; entry.status="pending";
        return true;
    }
    public void deleteEntry(String id){getWritableDatabase().delete("definitions","id=?",new String[]{id});}

    Cursor entriesCursor(String notebookId,String search) {
        String needle=search==null?"":search.trim();
        String selection="notebook_id=?";
        String[] args={notebookId};
        if(!needle.isEmpty()){
            String q=pattern(needle);
            selection+=" AND "+MATCH; args=new String[]{notebookId,q,q,q,q};
        }
        return getReadableDatabase().query("definitions",COLUMNS,selection,args,null,null,"created ASC,rowid ASC");
    }
    private static List<Entry> collect(Cursor cursor) {
        try(Cursor c=cursor) {
            List<Entry> out=new ArrayList<>();
            while(c.moveToNext())out.add(readEntry(c));
            return out;
        }
    }
    public List<Entry> entries(String notebookId,String search) { return collect(entriesCursor(notebookId,search)); }
    List<Entry> pending(String notebookId) {
        return collect(getReadableDatabase().query("definitions",COLUMNS,"notebook_id=? AND status IN ('pending',?)",
                new String[]{notebookId,FREE_PENDING},null,null,"created ASC,rowid ASC"));
    }
    boolean hasMatch(String notebookId,String search) {
        String q=pattern(search);
        try(Cursor c=getReadableDatabase().query("definitions",new String[]{"id"},"notebook_id=? AND "+MATCH,
                new String[]{notebookId,q,q,q,q},null,null,null,"1")){return c.moveToFirst();}
    }
    public List<Entry> searchAcross(String search) {
        if(search==null||search.trim().isEmpty())return new ArrayList<>();
        String q=pattern(search.trim());
        return collect(getReadableDatabase().query("definitions",COLUMNS,MATCH,new String[]{q,q,q,q},null,null,"created DESC","200"));
    }
}
