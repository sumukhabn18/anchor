package com.anchor.focus;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/** Opt-in, independent of Focus. Local-only interruption, never inspects app contents. */
public final class MindfulPause {
    private static final String PREFS="anchor_mindful_pause_v32";
    private MindfulPause() {}
    private static SharedPreferences p(Context c){return c.getApplicationContext().getSharedPreferences(PREFS,Context.MODE_PRIVATE);}
    public static boolean enabled(Context c){return p(c).getBoolean("enabled",false);}
    public static void setEnabled(Context c,boolean on){p(c).edit().putBoolean("enabled",on).apply();}
    public static int seconds(Context c){return Math.max(15,Math.min(30,p(c).getInt("seconds",20)));}
    public static void setSeconds(Context c,int seconds){if(seconds==15||seconds==20||seconds==30)p(c).edit().putInt("seconds",seconds).apply();}
    public static Set<String> selected(Context c){return new HashSet<>(p(c).getStringSet("selected",Collections.emptySet()));}
    public static void select(Context c,String pkg,boolean on){
        if(FocusGuardPolicy.protectedPackage(pkg))return;
        Set<String> s=selected(c);if(on)s.add(pkg);else s.remove(pkg);
        p(c).edit().putStringSet("selected",s).apply();
    }
    public static boolean shouldPause(String pkg,boolean enabled,boolean focusActive,Set<String> selected){
        return MindfulRules.shouldPause(pkg,enabled,focusActive,selected);
    }
}
