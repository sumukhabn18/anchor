package com.anchor.focus;
import java.util.*;
/** JVM-only economy test: cost scale, dependencies, finite progression and uniqueness. */
public final class WorldEconomyTest {
  public static void main(String[] args){
    int checks=0;
    if(WorldCatalog.earnedPoints(60)!=600)throw new AssertionError();checks++;
    if(WorldCatalog.earnedPoints(-100)!=0)throw new AssertionError();checks++;
    if(WorldCatalog.get("castle").cost<=WorldCatalog.get("oak").cost*20)throw new AssertionError("Castle too cheap");checks++;
    Set<String> owned=new HashSet<>();
    if(WorldCatalog.canPurchase(WorldCatalog.get("river"),owned,999999))throw new AssertionError("river before meadow");checks++;
    for(String id:new String[]{"soil","grass","meadow","river","woodland","cottage","village","mountains"}){
        WorldCatalog.Item i=WorldCatalog.get(id);
        if(!WorldCatalog.prerequisitesMet(i,owned))throw new AssertionError("invalid ordering: "+id);
        owned.add(id);checks++;
    }
    if(!WorldCatalog.prerequisitesMet(WorldCatalog.get("castle"),owned))throw new AssertionError("castle req");checks++;
    if(WorldCatalog.canPurchase(WorldCatalog.get("castle"),owned,10000))throw new AssertionError("castle price");checks++;
    if(!WorldCatalog.canPurchase(WorldCatalog.get("castle"),owned,12500))throw new AssertionError("castle not available");checks++;
    owned.add("castle");
    if(WorldCatalog.canPurchase(WorldCatalog.get("castle"),owned,999999))throw new AssertionError("duplicate castle");checks++;
    if(!WorldCatalog.canPurchase(WorldCatalog.get("oak"),owned,999999))throw new AssertionError("repeatable trees broken");checks++;
    if(WorldCatalog.canPurchase(WorldCatalog.get("elysium"),owned,500000))throw new AssertionError("final realm bypasses palace and citadel");checks++;
    for(String id:new String[]{"pond","great_lake","lake_bridge","tulip_valley","royal_garden","lake_forest","lakeside_palace","snow","citadel"}){
        WorldCatalog.Item item=WorldCatalog.get(id);
        if(!WorldCatalog.prerequisitesMet(item,owned))throw new AssertionError("blocked endgame item: "+id);
        owned.add(id);checks++;
    }
    if(!WorldCatalog.prerequisitesMet(WorldCatalog.get("elysium"),owned))throw new AssertionError("endgame req");checks++;
    if(WorldCatalog.get("elysium").cost<WorldCatalog.get("lakeside_palace").cost)throw new AssertionError("final cost is too low");checks++;
    if(WorldCatalog.canPurchase(WorldCatalog.get("elysium"),owned,119999))throw new AssertionError("underpriced final realm");checks++;
    if(!WorldCatalog.canPurchase(WorldCatalog.get("elysium"),owned,120000))throw new AssertionError("final realm not purchasable");checks++;
    owned.add("elysium");
    if(WorldCatalog.canPurchase(WorldCatalog.get("elysium"),owned,999999))throw new AssertionError("double purchase final realm");checks++;
    if(!"THE ELYSIAN SANCTUARY".equals(WorldCatalog.phase(owned)))throw new AssertionError("final stage wrong");checks++;
    if(WorldCatalog.ALL.size()<30)throw new AssertionError("too little game content");checks++;
    System.out.println("PASS: "+checks+" world economy assertions; "+WorldCatalog.ALL.size()+" catalog items");
  }
}
