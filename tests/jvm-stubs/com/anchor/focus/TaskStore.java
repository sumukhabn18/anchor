package com.anchor.focus;
import android.content.Context;
import android.content.SharedPreferences;
import java.util.HashMap;
import java.util.Map;
/** JVM-only test stub; production TaskStore lives in app/src/main. */
public class TaskStore {
    static long creditMinutes;
    private static final Map<String,String> data=new HashMap<>();
    private static final SharedPreferences pref=new SharedPreferences(){
        @Override public String getString(String key,String def){return data.getOrDefault(key,def);}
        @Override public Editor edit(){return new Editor(){
            private final Map<String,String> changes=new HashMap<>();
            @Override public Editor putString(String key,String value){changes.put(key,value);return this;}
            @Override public boolean commit(){data.putAll(changes);return true;}
        };}
    };
    static SharedPreferences prefs(Context context){return pref;}
    static long creditedMinutes(Context context){return creditMinutes;}
    static void reset(long minutes){data.clear();creditMinutes=minutes;}
}
