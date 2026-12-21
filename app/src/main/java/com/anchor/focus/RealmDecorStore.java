package com.anchor.focus;
import android.content.Context;
import android.content.SharedPreferences;

/** Reversible visual decoration toggles. Never charges Essence or changes campaign stages. */
public final class RealmDecorStore {
    private RealmDecorStore(){}
    static final String KEY="v23_city_decor_masks",EMPTY="0,0,0,0,0,0,0,0,0,0,0,0,0";
    public static final String[] DECORATIONS={"Sacred tree grove","Lantern promenade","Garden pavilion","Lotus pools",
        "Royal fountain","Festival banners","Crystal observatory","Maze garden"};
    static int[] parse(String raw){
        int[] masks=new int[RealmCatalog.COUNT];
        if(raw==null)return masks;
        String[] fields=raw.split(",",-1);
        if(fields.length!=RealmCatalog.COUNT && fields.length!=RealmCatalog.COUNT-1)return masks;
        try{for(int i=0;i<fields.length;i++){
            int mask=Integer.parseInt(fields[i]);
            if(mask<0||mask>255)return new int[RealmCatalog.COUNT];
            masks[i]=mask;
        }}catch(NumberFormatException ex){return new int[RealmCatalog.COUNT];}
        return masks;
    }
    static boolean validBackup(String raw){
        if(raw==null)return false;
        String[] fields=raw.split(",",-1);if(fields.length!=RealmCatalog.COUNT && fields.length!=RealmCatalog.COUNT-1)return false;
        try{for(String v:fields){int n=Integer.parseInt(v);if(n<0||n>255)return false;}}
        catch(Exception e){return false;}
        return true;
    }
    static boolean validLegacyBackup(String raw){
        if(raw==null)return false;
        String[] fields=raw.split(",",-1);if(fields.length!=8)return false;
        try{for(String v:fields){int n=Integer.parseInt(v);if(n<0||n>15)return false;}}
        catch(NumberFormatException e){return false;}
        return true;
    }
    static String encode(int[] masks){
        StringBuilder b=new StringBuilder();for(int i=0;i<RealmCatalog.COUNT;i++){
            if(i>0)b.append(',');b.append(masks[i]);
        }return b.toString();
    }
    public static String backup(Context c){return TaskStore.prefs(c).getString(KEY,EMPTY);}
    private static int[] masks(Context c){String raw=backup(c);int[] m=parse(raw);
        if(DataGuard.allZero(m)&&!DataGuard.zeroCsv(raw))DataGuard.preserve(TaskStore.prefs(c),KEY,raw,"world decorations");return m;}
    public static int get(Context c,int realm){return realm<0||realm>=RealmCatalog.COUNT?0:masks(c)[realm];}
    public static synchronized boolean toggle(Context c,int realm,int decor){
        if(realm<0||realm>=RealmCatalog.COUNT||decor<0||decor>=DECORATIONS.length)return false;
        if(RealmGameStore.levels(c)[realm]<4)return false;
        int[] masks=masks(c);masks[realm]^=1<<decor;
        return TaskStore.prefs(c).edit().putString(KEY,encode(masks)).commit();
    }
}
