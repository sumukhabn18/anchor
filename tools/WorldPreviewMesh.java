package com.anchor.focus;
import java.io.DataOutputStream;
import java.io.FileOutputStream;
import java.util.*;
/** Pure Java preview data exporter for game geometry validation (not a rendered phone screenshot). */
public final class WorldPreviewMesh {
  public static void main(String[] args)throws Exception{
    boolean restored=args.length>1&&( "restored".equals(args[1]) || "elysium".equals(args[1]) );
    boolean finalRealm=args.length>1&&"elysium".equals(args[1]);
    Set<String> owned=new HashSet<>();
    List<IslandMesh.WorldSceneObject> plants=new ArrayList<>();
    if(restored){
      for(WorldCatalog.Item item:WorldCatalog.ALL)if(item.unique)owned.add(item.id);
      String[] kinds={"oak","pine","cherry","maple","birch","flower","shrub"};
      for(int i=0;i<36;i++){
        float angle=(float)(i*2.3999632297),rad=.12f+(i%6)*.06f;
        float x=Math.max(.07f,Math.min(.93f,.5f+(float)Math.cos(angle)*rad));
        float y=Math.max(.64f,Math.min(.9f,.76f+(float)Math.sin(angle)*rad*.33f));
        plants.add(new IslandMesh.WorldSceneObject(kinds[i%kinds.length],x,y));
      }
    }
    IslandMesh island=IslandMesh.make(finalRealm?3:0,Collections.emptyList(),Collections.emptyList(),-1,owned,plants,-1);
    try(DataOutputStream out=new DataOutputStream(new FileOutputStream(args[0]))){
      for(float value:island.data())out.writeFloat(value);
    }
    System.out.println("Exported "+island.vertexCount()+" vertices");
  }
}
