package com.anchor.focus;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Authoritative, offline and atomic world-economy persistence.
 * A purchase commits its total spent points and the unlocked/placed item together.
 * World points are calculated from the same credited focus minutes as existing forest seeds.
 */
public final class WorldGameStore {
    private WorldGameStore(){}
    static final String SPENT="v12_world_spent_points", ITEMS="v12_world_purchases";
    static final String REGION="v12_world_region",AUDIO="v12_world_audio";
    public static final class Placement {
        public final String id;
        public final float x,y;
        Placement(String id,float x,float y){this.id=id;this.x=x;this.y=y;}
    }
    public enum Result { SUCCESS,UNKNOWN_ITEM,LOCKED,ALREADY_OWNED,NOT_ENOUGH_POINTS,INVALID_LOCATION,SAVE_FAILED }
    private static SharedPreferences p(Context c){return TaskStore.prefs(c);}
    public static List<Placement> placements(Context c){
        ArrayList<Placement> out=new ArrayList<>();
        try{JSONArray src=new JSONArray(p(c).getString(ITEMS,"[]"));
            for(int i=0;i<src.length();i++){
                JSONObject v=src.optJSONObject(i);if(v==null)continue;
                String id=v.optString("id","");if(WorldCatalog.get(id)==null)continue;
                float x=(float)v.optDouble("x",.5),y=(float)v.optDouble("y",.76);
                if(Float.isFinite(x)&&Float.isFinite(y))out.add(new Placement(id,x,y));
            }
        }catch(JSONException ignored){}
        return out;
    }
    public static Set<String> unlocked(Context c){
        Set<String> out=new HashSet<>();for(Placement e:placements(c))out.add(e.id);return out;
    }
    public static int totalEarned(Context c){return WorldCatalog.earnedPoints(TaskStore.creditedMinutes(c));}
    public static int spent(Context c){return Math.max(0,p(c).getInt(SPENT,0));}
    public static int balance(Context c){return Math.max(0,totalEarned(c)-spent(c));}
    public static synchronized Result buy(Context c,String itemId,float x,float y){
        WorldCatalog.Item item=WorldCatalog.get(itemId);
        if(item==null)return Result.UNKNOWN_ITEM;
        if(item.placeable && (!Float.isFinite(x)||!Float.isFinite(y)||x<.06f||x>.94f||y<.63f||y>.91f))return Result.INVALID_LOCATION;
        Set<String> owned=unlocked(c);
        if(item.unique && owned.contains(itemId))return Result.ALREADY_OWNED;
        if(!WorldCatalog.prerequisitesMet(item,owned))return Result.LOCKED;
        if(balance(c)<item.cost)return Result.NOT_ENOUGH_POINTS;
        JSONArray updated;
        try{
            updated=new JSONArray(p(c).getString(ITEMS,"[]"));
            JSONObject obj=new JSONObject();
            obj.put("id",itemId);obj.put("x",x);obj.put("y",y);
            updated.put(obj);
        }catch(JSONException ex){return Result.SAVE_FAILED;}
        long newTotal=(long)spent(c)+item.cost;
        if(newTotal>Integer.MAX_VALUE)return Result.SAVE_FAILED;
        boolean saved=p(c).edit().putString(ITEMS,updated.toString()).putInt(SPENT,(int)newTotal).commit();
        return saved?Result.SUCCESS:Result.SAVE_FAILED;
    }
    public static int region(Context c){return Math.max(0,Math.min(3,p(c).getInt(REGION,0)));}
    public static boolean setRegion(Context c,int region){
        Set<String> unlocks=unlocked(c);
        if(region<0||region>3)return false;
        if(region==1&&!unlocks.contains("river"))return false;
        if(region==2&&!unlocks.contains("mountains"))return false;
        if(region==3&&!unlocks.contains("elysium"))return false;
        return p(c).edit().putInt(REGION,region).commit();
    }
    public static boolean musicEnabled(Context c){return p(c).getBoolean(AUDIO,false);}
    public static void setMusicEnabled(Context c,boolean yes){p(c).edit().putBoolean(AUDIO,yes).apply();}
    public static JSONArray backupPlacements(Context c){
        try{return new JSONArray(p(c).getString(ITEMS,"[]"));}catch(JSONException e){return new JSONArray();}
    }
    /** Validate all purchases before any imported user data is written. */
    static boolean validBackup(JSONArray items,int spent,int region,long savedCredit){
        if(items==null||spent<0||region<0||region>3||spent>WorldCatalog.earnedPoints(savedCredit))return false;
        Set<String> uniq=new HashSet<>();Set<String> seen=new HashSet<>();long calculated=0;
        for(int i=0;i<items.length();i++){
            JSONObject e=items.optJSONObject(i);if(e==null)return false;
            WorldCatalog.Item item=WorldCatalog.get(e.optString("id"));
            if(item==null)return false;
            if(!WorldCatalog.prerequisitesMet(item,seen))return false;
            if(item.unique&&!uniq.add(item.id))return false;
            seen.add(item.id);
            double x=e.optDouble("x",.5),y=e.optDouble("y",.76);
            if(!Double.isFinite(x)||!Double.isFinite(y)||x<.06||x>.94||y<.63||y>.91)return false;
            calculated+=item.cost;
        }
        if(region==1&&!seen.contains("river"))return false;
        if(region==2&&!seen.contains("mountains"))return false;
        if(region==3&&!seen.contains("elysium"))return false;
        return calculated==spent;
    }
}
