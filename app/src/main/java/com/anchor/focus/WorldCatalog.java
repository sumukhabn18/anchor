package com.anchor.focus;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Pure Java economy catalog; prices are earned points, not real money.
 * Completing one eligible minute of focus earns 10 world points.
 * No purchases or unlocks are derived from the mere act of opening the world.
 */
public final class WorldCatalog {
    private WorldCatalog(){}
    public static final int POINTS_PER_MINUTE = 10;
    public static final class Item {
        public final String id,name,group,description,requires;
        public final int cost;
        public final boolean unique,placeable;
        Item(String id,String name,String group,int cost,boolean unique,boolean placeable,String requires,String description){
            this.id=id;this.name=name;this.group=group;this.cost=cost;
            this.unique=unique;this.placeable=placeable;this.requires=requires;this.description=description;
        }
    }
    private static Item item(String id,String title,String group,int cost,boolean unique,boolean placeable,String prerequisite,String detail){
        return new Item(id,title,group,cost,unique,placeable,prerequisite,detail);
    }
    public static final List<Item> ALL=Collections.unmodifiableList(Arrays.asList(
        item("soil","Restore the soil","Restore",60,true,false,"","The first patch of living earth"),
        item("grass","Grassland","Restore",120,true,false,"soil","Green ground spreads across the island"),
        item("flower","Wildflowers","Nature",90,false,true,"grass","Add a colorful clump of flowers"),
        item("shrub","Shrub","Nature",120,false,true,"grass","Plant a flowering green bush"),
        item("oak","Oak tree","Trees",240,false,true,"grass","A broad oak with animated leaves"),
        item("pine","Pine tree","Trees",290,false,true,"grass","A tall evergreen pine"),
        item("birch","Birch tree","Trees",330,false,true,"grass","White-barked birch"),
        item("cherry","Cherry blossom","Trees",490,false,true,"grass","Pink blossoms moving in the wind"),
        item("maple","Autumn maple","Trees",520,false,true,"grass","Warm orange and gold canopy"),
        item("meadow","Blooming meadow","Restore",650,true,false,"grass","Restore the meadow and insect life"),
        item("pond","Freshwater pond","Water",850,true,false,"meadow","Unlock the still-water habitat"),
        item("river","Winding river","Water",1450,true,false,"meadow","Bring flowing water to the island"),
        item("bridge","Wooden bridge","Buildings",850,true,false,"river","A bridge over the flowing river"),
        item("waterfall","Waterfall","Water",2100,true,false,"river","Animated water down the cliffs"),
        item("woodland","Woodland biome","Biomes",2500,true,false,"meadow","Unlock a denser woodland landscape"),
        item("birds","Songbirds","Wildlife",1100,true,false,"woodland","Birds soar above the recovering island"),
        item("fox","Forest fox","Wildlife",1350,true,false,"woodland","A small forest companion"),
        item("mountains","Mountain range","Terrain",4200,true,false,"meadow","Raise three rocky peaks"),
        item("snow","Snowy peaks","Terrain",2250,true,false,"mountains","Snow caps and cold mountain wind"),
        item("cottage","Woodland cottage","Buildings",2800,true,false,"woodland","Build a warm cottage with a glowing door"),
        item("lighthouse","Lighthouse","Buildings",3900,true,false,"river","A shining tower at the shore"),
        item("village","Forest village","Buildings",5600,true,false,"cottage","Open a small village of homes"),
        item("deer","Wild deer","Wildlife",1450,true,false,"woodland","A deer visits your forest"),
        item("castle","Grand castle","Landmarks",12500,true,false,"village+mountains","Build walls, towers, flags and a great keep"),
        item("citadel","Sky citadel","Landmarks",22000,true,false,"castle+snow","A spectacular skyward fortress"),
        // The Elysian Sanctuary is intentionally a long-term, very expensive final biome.
        item("tulip","Single tulip bouquet","Nature",450,false,true,"meadow","Choose a place for vibrant tulip blossoms"),
        item("willow","Weeping willow","Trees",1100,false,true,"river","A graceful lakeshore tree with hanging branches"),
        item("great_lake","Great lake","Endgame",18000,true,false,"pond+river","Excavate a beautiful inland lake"),
        item("lake_bridge","Marble lake bridge","Endgame",13000,true,false,"great_lake","Arching bridges and carved stone balustrades"),
        item("tulip_valley","Valley of tulips","Endgame",15000,true,false,"great_lake+meadow","Restore vast beds of gold, crimson and violet tulips"),
        item("royal_garden","Royal gardens","Endgame",24000,true,false,"tulip_valley+woodland","A lakeside garden with flowering terraces"),
        item("lake_forest","Enchanted lake forest","Endgame",35000,true,false,"royal_garden+great_lake","A sprawling ring of willows and cherry trees"),
        item("lakeside_palace","Palace of reflections","Endgame",85000,true,false,"lake_forest+lake_bridge+castle","Marble halls, colonnades, golden roofs and reflecting pools"),
        item("elysium","ELYSIAN SANCTUARY — FINAL BIOME","Final Realm",120000,true,false,"lakeside_palace+citadel+snow","An entire explorable paradise: vast lake, tulip forests, palace and wildlife")
    ));
    private static final Map<String,Item> INDEX=new HashMap<>();
    static{for(Item i:ALL)INDEX.put(i.id,i);}
    public static Item get(String id){return INDEX.get(id);}
    public static int earnedPoints(long minutes){return (int)Math.min(Integer.MAX_VALUE,Math.max(0,Math.min(minutes,Integer.MAX_VALUE/POINTS_PER_MINUTE))*POINTS_PER_MINUTE);}
    public static boolean prerequisitesMet(Item item,Set<String> unlocked){
        if(item==null)return false;
        if(item.requires.isEmpty())return true;
        for(String part:item.requires.split("\\+"))if(!unlocked.contains(part))return false;
        return true;
    }
    public static boolean canPurchase(Item item,Set<String> owned,int balance){
        return item!=null&&balance>=item.cost&&prerequisitesMet(item,owned)&&(!item.unique||!owned.contains(item.id));
    }
    public static String remainingRequirements(Item item,Set<String> unlocked){
        if(item==null)return "Unknown item";
        if(item.requires.isEmpty())return "";
        List<String> missing=new ArrayList<>();
        for(String part:item.requires.split("\\+"))if(!unlocked.contains(part)){
            Item need=get(part);missing.add(need==null?part:need.name);
        }
        return String.join(", ",missing);
    }
    public static String phase(Set<String> owned){
        if(owned.contains("elysium"))return "THE ELYSIAN SANCTUARY";
        if(owned.contains("lakeside_palace"))return "THE PALACE OF REFLECTIONS";
        if(owned.contains("great_lake"))return "THE GREAT LAKE AWAKENS";
        if(owned.contains("castle"))return "THE AGE OF CASTLES";
        if(owned.contains("mountains"))return "THE RISING HIGHLANDS";
        if(owned.contains("river"))return "THE RETURN OF WATER";
        if(owned.contains("meadow"))return "THE GREEN AWAKENING";
        if(owned.contains("grass"))return "FIRST GREEN";
        if(owned.contains("soil"))return "THE FIRST SPROUT";
        return "A BARREN BEGINNING";
    }
    public static Set<String> copyOf(Set<String> originals){return new HashSet<>(originals);}
}
