package com.anchor.focus;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Local-only notebook. Does not require authentication, internet or new permissions. */
public final class NoteStore {
    private static final String PREF="anchor_notebook_v1";
    private static final String KEY="notes";
    public static final class Note {
        public String id="", title="",body="";
        public long updated;
        public boolean pinned=false, archived=false;
    }
    private NoteStore() {}
    public static synchronized List<Note> all(Context c){
        ArrayList<Note> notes=new ArrayList<>();
        SharedPreferences pref=c.getSharedPreferences(PREF,Context.MODE_PRIVATE);
        String raw=pref.getString(KEY,"[]");
        try{
            JSONArray data=new JSONArray(raw);
            for(int i=0;i<data.length();i++){
                JSONObject obj=data.optJSONObject(i);if(obj==null){DataGuard.preserve(pref,KEY,raw,"notes");continue;}
                Note n=new Note();n.id=obj.optString("id","");n.title=obj.optString("title","");
                n.body=obj.optString("body","");n.updated=obj.optLong("updated",0);
                n.pinned=obj.optBoolean("pinned",false);n.archived=obj.optBoolean("archived",false);
                if(!n.id.isEmpty())notes.add(n);
            }
        }catch(Exception e){
            // The next save would replace the unreadable notebook, so keep the original first.
            DataGuard.preserve(pref,KEY,raw,"notes");android.util.Log.e("AnchorNotes","Invalid notebook data; original preserved",e);}
        notes.sort((a,b)->{if(a.pinned!=b.pinned)return a.pinned?-1:1;return Long.compare(b.updated,a.updated);});return notes;
    }
    public static synchronized void save(Context c,Note item){
        if(item.id==null||item.id.isEmpty())item.id=UUID.randomUUID().toString();
        item.updated=System.currentTimeMillis();
        List<Note> notes=all(c);boolean replaced=false;
        for(int i=0;i<notes.size();i++)if(notes.get(i).id.equals(item.id)){notes.set(i,item);replaced=true;break;}
        if(!replaced)notes.add(item);
        write(c,notes);
    }
    public static synchronized void delete(Context c,String id){
        List<Note> notes=all(c);notes.removeIf(n->n.id.equals(id));write(c,notes);
    }
    private static void write(Context c,List<Note> notes){
        JSONArray data=new JSONArray();
        try{
            for(Note n:notes){JSONObject j=new JSONObject();j.put("id",n.id);j.put("title",n.title);
                j.put("body",n.body);j.put("updated",n.updated);j.put("pinned",n.pinned);j.put("archived",n.archived);data.put(j);}
            if(!c.getSharedPreferences(PREF,Context.MODE_PRIVATE).edit().putString(KEY,data.toString()).commit())
                android.util.Log.e("AnchorNotes","Storage write did not commit");
        }catch(Exception e){android.util.Log.e("AnchorNotes","Could not save notebook",e);}
    }
}
