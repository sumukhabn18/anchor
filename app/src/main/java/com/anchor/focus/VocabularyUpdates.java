package com.anchor.focus;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.cert.Certificate;
import java.util.Arrays;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import org.json.JSONArray;
import org.json.JSONObject;

/** Small data-only dictionaries signed by the same publisher as this installed APK. */
final class VocabularyUpdates {
    private static final int MAX_BYTES=4*1024*1024;
    private static SQLiteDatabase overlay;
    private VocabularyUpdates(){}
    private static File file(Context c){return new File(c.getNoBackupFilesDir(),"anchor-lexical-updates-1.db");}
    private static SQLiteDatabase open(Context c){
        if(overlay==null){
            SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file(c),null);
            try{
                db.execSQL("CREATE TABLE IF NOT EXISTS words(key TEXT,word TEXT,senses TEXT NOT NULL,PRIMARY KEY(key,word)) WITHOUT ROWID");
                db.execSQL("CREATE TABLE IF NOT EXISTS state(id INTEGER PRIMARY KEY,revision INTEGER NOT NULL,digest TEXT NOT NULL)");
                overlay=db;
            }finally{if(overlay==null)db.close();}
        }
        return overlay;
    }
    static synchronized String[] find(Context c,String key,String term){
        if(overlay==null && !file(c).isFile())return null;
        try(Cursor cur=OfflineDictionary.query(open(c),"words","word","senses",key,term)){
            return cur.moveToFirst()?new String[]{cur.getString(0),cur.getString(1)}:null;
        }
    }
    private static void copy(InputStream in,OutputStream out,int maximum)throws IOException{
        byte[] b=new byte[16384];int count,total=0;
        while((count=in.read(b))!=-1){
            total+=count;if(total>maximum)throw new IOException("Dictionary update exceeds the size limit.");
            out.write(b,0,count);
        }
    }
    @SuppressWarnings("deprecation")
    private static boolean signedByApp(Context c,Certificate[] chain)throws Exception{
        if(chain==null || chain.length==0)return false;
        PackageInfo info=c.getPackageManager().getPackageInfo(c.getPackageName(),PackageManager.GET_SIGNATURES);
        for(android.content.pm.Signature signer:info.signatures)
            if(Arrays.equals(signer.toByteArray(),chain[0].getEncoded()))return true;
        return false;
    }
    static String install(Context c,Uri uri)throws Exception{
        File downloaded=File.createTempFile("anchor-dict-",".jar",c.getCacheDir());
        try{
            try(InputStream input=c.getContentResolver().openInputStream(uri);FileOutputStream output=new FileOutputStream(downloaded)){
                if(input==null)throw new IOException("Could not open the selected file.");
                copy(input,output,MAX_BYTES+131072);
            }
            byte[] payload;
            try(JarFile jar=new JarFile(downloaded,true)){
                JarEntry entry=jar.getJarEntry("dictionary.jsonl");
                if(entry==null||jar.size()>12)throw new IOException("This file is not an Anchor dictionary update.");
                ByteArrayOutputStream out=new ByteArrayOutputStream();
                try(InputStream contents=jar.getInputStream(entry)){copy(contents,out,MAX_BYTES);}
                if(!signedByApp(c,entry.getCertificates()))throw new IOException("Dictionary update signature does not match this app.");
                payload=out.toByteArray();
            }catch(SecurityException invalid){throw new IOException("Dictionary update signature is invalid.");}
            return apply(c,payload);
        }finally{if(!downloaded.delete())android.util.Log.w("AnchorVocabulary","Could not remove temporary update file");}
    }
    private static synchronized String apply(Context c,byte[] data)throws Exception{
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(new ByteArrayInputStream(data),StandardCharsets.UTF_8))){
            String first=reader.readLine();
            if(first==null || first.length()>2048)throw new IOException("Missing dictionary update header.");
            JSONObject header=new JSONObject(first);
            int from=header.getInt("from"),to=header.getInt("to");
            if(!"anchor-english-1".equals(header.getString("series"))||from<1||to<=from)throw new IOException("Incompatible dictionary update.");
            String digest=android.util.Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(data),android.util.Base64.NO_WRAP);
            SQLiteDatabase db=open(c);
            db.beginTransaction();
            try{
                int current=1;
                try(Cursor state=db.rawQuery("SELECT revision,digest FROM state WHERE id=1",null)){
                    if(state.moveToFirst()){
                        current=state.getInt(0);
                        if(current==to && digest.equals(state.getString(1)))return "This dictionary update is already installed.";
                    }
                }
                if(current!=from)throw new IOException("This update needs dictionary revision "+from+". Current revision is "+current+".");
                String line;int count=0;
                while((line=reader.readLine())!=null){
                    if(++count>5000 || line.length()>24000)throw new IOException("Dictionary update record limit exceeded.");
                    JSONObject row=new JSONObject(line);
                    String word=row.getString("word");JSONArray senses=row.getJSONArray("senses");
                    if(word.isEmpty()||word.length()>180||OfflineDictionary.key(word).isEmpty()||senses.length()<1||senses.length()>8)throw new IOException("Invalid dictionary entry.");
                    for(int i=0;i<senses.length();i++){
                        JSONArray s=senses.getJSONArray(i);
                        if(s.length()!=6)throw new IOException("Invalid dictionary sense.");
                        for(int j=0;j<6;j++)if(!(s.get(j) instanceof String)||s.getString(j).length()>1200)throw new IOException("Invalid dictionary text.");
                        if(s.getString(1).trim().isEmpty()||!s.getString(4).matches("wn|wk|wp|ed")||
                                ("ed".equals(s.getString(4))&&!s.getString(5).startsWith("https://")))throw new IOException("Invalid dictionary source.");
                    }
                    db.execSQL("INSERT OR REPLACE INTO words VALUES(?,?,?)",new Object[]{OfflineDictionary.key(word),word,senses.toString()});
                }
                if(count==0)throw new IOException("The dictionary update is empty.");
                db.execSQL("INSERT OR REPLACE INTO state VALUES(1,?,?)",new Object[]{to,digest});
                db.setTransactionSuccessful();
                return count+" dictionary entries updated.";
            }finally{db.endTransaction();}
        }
    }
}
