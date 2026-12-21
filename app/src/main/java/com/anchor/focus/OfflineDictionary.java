package com.anchor.focus;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.util.Log;
import org.json.JSONArray;
import java.io.*;
import java.security.MessageDigest;
import java.text.Normalizer;
import java.util.HashSet;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Pattern;

/** Read-only lexical data. Notebook rows and dictionary updates live in separate files. */
final class OfflineDictionary {
    private static final String ASSET="vocabulary/english.db";
    private static final String WP="https://en.wikipedia.org/w/index.php?oldid=1389970809#";
    private static final Pattern SEPARATORS=Pattern.compile("[,;:!?…“”\"‐‑–—\\-\\s]+");
    private static SQLiteDatabase base;
    private static long retryAfter;
    private OfflineDictionary(){}

    static String key(String term){
        String s=Normalizer.normalize(term,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
                .replace('’','\'').replace('‘','\'').replace('ʼ','\'');
        return SEPARATORS.matcher(s).replaceAll(" ").replaceAll("^[ .]+|[ .]+$","");
    }

    static synchronized SQLiteDatabase open(Context context){
        if(base!=null)return base;
        if(android.os.SystemClock.elapsedRealtime()<retryAfter)return null;
        try{
            Properties props=new Properties();
            try(InputStream in=context.getAssets().open("vocabulary/english.properties")){props.load(in);}
            String digest=props.getProperty("sha256");
            long bytes=Long.parseLong(props.getProperty("bytes"));
            if(!digest.matches("[0-9a-f]{64}")||bytes<=0)throw new IOException("Invalid dictionary manifest");
            File dir=context.getNoBackupFilesDir();
            File file=new File(dir,"anchor-english-"+digest+".db");
            if(!file.isFile()||file.length()!=bytes){
                File staging=File.createTempFile("anchor-english-",".part",dir);
                try{
                    MessageDigest sha=MessageDigest.getInstance("SHA-256");
                    try(InputStream in=context.getAssets().open(ASSET);
                        FileOutputStream out=new FileOutputStream(staging)){
                        byte[] buf=new byte[131072];
                        int count;
                        while((count=in.read(buf))!=-1){out.write(buf,0,count);sha.update(buf,0,count);}
                        out.getFD().sync();
                    }
                    StringBuilder actual=new StringBuilder();
                    for(byte b:sha.digest())actual.append(String.format(Locale.ROOT,"%02x",b & 255));
                    if(staging.length()!=bytes||!digest.contentEquals(actual)||!staging.renameTo(file))
                        throw new IOException("Could not verify or publish dictionary");
                }finally{if(staging.exists()&&!staging.delete())Log.w("AnchorVocabulary","Unused dictionary staging file");}
            }
            base=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY|SQLiteDatabase.NO_LOCALIZED_COLLATORS);
            File[] outdated=dir.listFiles((ignored,name)->name.equals("wordnet-3.0-v1.db")||
                    (name.matches("anchor-english-[0-9a-f]{64}\\.db")&&!name.equals(file.getName())));
            if(outdated!=null)for(File old:outdated)if(!old.delete())Log.w("AnchorVocabulary","Old dictionary could not be removed");
        }catch(Exception failure){
            retryAfter=android.os.SystemClock.elapsedRealtime()+5000;
            Log.w("AnchorVocabulary","Offline dictionary could not be opened",failure);
        }
        return base;
    }

    static VocabularyDefinitionService.Result lookup(Context context,String term,String usage){
        String normalized=key(term);
        if(normalized.isEmpty())return null;
        SQLiteDatabase dictionary=open(context);
        if(dictionary==null)return null;
        try{
            String[] patch=VocabularyUpdates.find(context,normalized,term);
            if(patch!=null)return decode(patch[0],patch[1],usage,false);
            try(Cursor words=query(dictionary,"words","word","senses",normalized,term)){
                if(words.moveToFirst())return decode(words.getString(0),words.getString(1),usage,false);
            }
            try(Cursor aliases=query(dictionary,"aliases","alias","target,pos",normalized,term)){
                if(!aliases.moveToFirst())return null;
                String target=aliases.getString(1);
                String pos=aliases.getString(2);
                String[] updated=VocabularyUpdates.find(context,key(target),target);
                if(updated!=null)return decodeAlias(target,updated[1],usage,pos);
                try(Cursor words=dictionary.rawQuery("SELECT word,senses FROM words WHERE key=? AND word=?",new String[]{key(target),target})){
                    return words.moveToFirst()?decodeAlias(words.getString(0),words.getString(1),usage,pos):null;
                }
            }
        }catch(Exception error){Log.w("AnchorVocabulary","Unable to read a dictionary entry",error);return null;}
    }

    static Cursor query(SQLiteDatabase db,String table,String spelling,String value,String normalized,String term){
        String match=VocabularyDefinitionService.isInitialism(term)?" AND "+spelling+"=?":
                " AND ("+spelling+"=lower("+spelling+") OR "+spelling+"=?)";
        String sql="SELECT "+spelling+","+value+" FROM "+table+" WHERE key=?"+match+
                " ORDER BY ("+spelling+"=?) DESC,("+spelling+"=lower("+spelling+")) DESC LIMIT 1";
        return db.rawQuery(sql,new String[]{normalized,term,term});
    }

    private static VocabularyDefinitionService.Result decodeAlias(String target,String json,String usage,String pos)throws org.json.JSONException{
        if(pos.isEmpty())return decode(target,json,usage,true);
        JSONArray senses=new JSONArray(json),matching=new JSONArray();
        for(int i=0;i<senses.length();i++){
            JSONArray sense=senses.getJSONArray(i);
            if(pos.equals(sense.getString(0)))matching.put(sense);
        }
        return matching.length()>0?decode(target,matching.toString(),usage,true):null;
    }
    static Set<String> keywords(String text){
        Set<String> words=new HashSet<>();
        for(String w:key(text).split("[^\\p{L}]+"))
            if(w.length()>3 && !" this that have will they your with from into there were them their then when which something someone ".contains(" "+w+" "))words.add(w);
        return words;
    }
    static VocabularyDefinitionService.Result decode(String word,String json,String usage,boolean alias) throws org.json.JSONException{
        JSONArray senses=new JSONArray(json);
        if(senses.length()==0)return null;
        JSONArray chosen=senses.getJSONArray(0);
        if(!usage.isEmpty() && senses.length()>1){
            Set<String> clues=keywords(usage);clues.removeAll(keywords(word));
            int best=0;boolean tied=false;
            for(int i=0;i<senses.length();i++){
                JSONArray sense=senses.getJSONArray(i);
                Set<String> match=keywords(sense.getString(1)+" "+sense.getString(2));match.retainAll(clues);
                if(match.size()>best){best=match.size();chosen=sense;tied=false;}
                else if(match.size()==best && !sense.getString(1).equals(chosen.getString(1)))tied=true;
            }
            if(best==0||tied)return null;
        }
        String source=chosen.getString(4),page=chosen.getString(5);
        String credit;
        switch(source){
            case "wn":credit="Princeton WordNet · offline dictionary";break;
            case "wk":credit="English Wiktionary · offline dictionary · CC BY-SA 4.0\nhttps://en.wiktionary.org/wiki/"+Uri.encode((page.isEmpty()?word:page).replace(' ','_'))+"#English";break;
            case "wp":credit="Wikipedia contributors · offline dictionary · CC BY-SA 4.0\n"+(page.startsWith("https://en.wikipedia.org/")?page:WP+Uri.encode(page));break;
            case "ed":credit="Anchor vocabulary editors · offline dictionary · CC BY-SA 4.0\n"+page;break;
            default:return null;
        }
        String pos=chosen.getString(0);
        switch(pos){case "adj":pos="adjective";break;case "adv":pos="adverb";break;case "intj":pos="interjection";break;case "prep":pos="preposition";break;case "conj":pos="conjunction";break;case "pron":pos="pronoun";break;case "det":pos="determiner";break;
            case "prep_phrase":pos="prepositional phrase";break;case "adj_phrase":pos="adjective phrase";break;
            case "adv_phrase":pos="adverb phrase";break;default:break;}
        String note=alias?"Form of “"+word+"”.":"";
        if(usage.isEmpty())for(int i=1;i<senses.length();i++){
            JSONArray other=senses.getJSONArray(i);
            if(!other.getString(4).equals(source)||!other.getString(5).equals(page)||other.getString(1).length()>115)continue;
            if(!alias && other.getString(0).equals(chosen.getString(0)))continue;
            note+=(note.isEmpty()?"":" ")+"Also ("+other.getString(0)+") · "+other.getString(1);
            break;
        }
        return VocabularyDefinitionService.Result.defined(pos+" · "+chosen.getString(1),note,
                chosen.getString(2),chosen.getString(3),credit);
    }
}
