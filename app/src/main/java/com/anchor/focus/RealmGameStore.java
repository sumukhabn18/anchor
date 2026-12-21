package com.anchor.focus;

import android.content.Context;
import android.content.SharedPreferences;

/** Atomic city purchase ledger. The v22 8x7 campaign is archived, never overwritten.
 * Starting the expanded v23 campaign at stage zero does NOT erase old rewards or focus time:
 * all historical eligible minutes remain credited to the wallet; legacy stages stay in their key.
 */
public final class RealmGameStore {
    private RealmGameStore(){}
    static final String LEVELS="v23_city_campaign_levels";
    static final String LEGACY_LEVELS="v22_realm_campaign_levels";
    static final String EMPTY="0,0,0,0,0,0,0,0,0,0,0,0,0";
    static final String LEGACY_EMPTY="0,0,0,0,0,0,0,0";
    public enum Result{SUCCESS,NOT_ENOUGH_POINTS,LOCKED,COMPLETED,SAVE_FAILED}
    private static SharedPreferences pref(Context c){return TaskStore.prefs(c);}
    static int[] parse(String raw){
        int[] result=new int[RealmCatalog.COUNT];
        if(raw==null)return result;
        String[] pieces=raw.split(",",-1);
        if(pieces.length!=RealmCatalog.COUNT && pieces.length!=RealmCatalog.COUNT-1)return result;
        try{
            boolean foundIncomplete=false;
            for(int i=0;i<pieces.length;i++){
                int v=Integer.parseInt(pieces[i]);
                if(v<0||v>RealmCatalog.STAGES || (foundIncomplete&&v!=0))return new int[RealmCatalog.COUNT];
                result[i]=v;
                if(v<RealmCatalog.STAGES)foundIncomplete=true;
            }
        }catch(NumberFormatException ex){return new int[RealmCatalog.COUNT];}
        return result;
    }
    public static int[] levels(Context c){
        String raw=pref(c).getString(LEVELS,EMPTY);int[] parsed=parse(raw);
        // parse() returns zeros for damaged data; keep the original before an upgrade can overwrite it.
        if(DataGuard.allZero(parsed)&&!DataGuard.zeroCsv(raw))DataGuard.preserve(pref(c),LEVELS,raw,"world progress");
        return parsed;}
    public static String backupLevels(Context c){
        // Export canonical 13-entry data even when the installed v37 save is 12 entries.
        int[] levels=levels(c);
        StringBuilder csv=new StringBuilder();
        for(int i=0;i<levels.length;i++){if(i>0)csv.append(',');csv.append(levels[i]);}
        return csv.toString();
    }
    static boolean validBackup(String encoded,long incomingCredit){
        if(encoded==null||incomingCredit<0)return false;
        String[] fields=encoded.split(",",-1);
        if(fields.length!=RealmCatalog.COUNT && fields.length!=RealmCatalog.COUNT-1)return false;
        int[] levels=new int[RealmCatalog.COUNT];boolean foundIncomplete=false;
        try{for(int i=0;i<fields.length;i++){
            int v=Integer.parseInt(fields[i]);
            if(v<0||v>RealmCatalog.STAGES || (foundIncomplete&&v!=0))return false;
            levels[i]=v;
            if(v<RealmCatalog.STAGES)foundIncomplete=true;
        }}catch(NumberFormatException ex){return false;}
        return RealmCatalog.completedCost(levels)<=WorldCatalog.earnedPoints(incomingCredit);
    }
    static boolean validLegacyBackup(String raw,long credit){
        if(raw==null||credit<0)return false;
        String[] values=raw.split(",",-1);if(values.length!=8)return false;
        int spent=0;boolean blocked=false;
        try{for(int r=0;r<8;r++){
            int n=Integer.parseInt(values[r]);if(n<0||n>7||(blocked&&n!=0))return false;
            for(int s=0;s<n;s++)spent+=new int[]{350,800,1500,2300,3250,4550,6100,8300}[r]+s*120;
            if(n<7)blocked=true;
        }}catch(NumberFormatException e){return false;}
        return spent<=WorldCatalog.earnedPoints(credit);
    }
    public static int earned(Context c){return WorldCatalog.earnedPoints(TaskStore.creditedMinutes(c));}
    public static int spent(Context c){return RealmCatalog.completedCost(levels(c));}
    public static int balance(Context c){return Math.max(0,earned(c)-spent(c));}
    public static int current(Context c){return RealmCatalog.firstIncomplete(levels(c));}
    public static int completed(Context c){int n=0;for(int level:levels(c))if(level==RealmCatalog.STAGES)n++;return n;}
    public static synchronized Result upgrade(Context c,int realm){
        if(realm<0||realm>=RealmCatalog.COUNT)return Result.LOCKED;
        int[] levels=levels(c);
        if(levels[realm]>=RealmCatalog.STAGES)return Result.COMPLETED;
        for(int i=0;i<realm;i++)if(levels[i]!=RealmCatalog.STAGES)return Result.LOCKED;
        int amount=RealmCatalog.cost(realm,levels[realm]);
        if(balance(c)<amount)return Result.NOT_ENOUGH_POINTS;
        levels[realm]++;
        StringBuilder b=new StringBuilder();for(int i=0;i<levels.length;i++){if(i>0)b.append(',');b.append(levels[i]);}
        return pref(c).edit().putString(LEVELS,b.toString()).commit()?Result.SUCCESS:Result.SAVE_FAILED;
    }
}
