package com.anchor.focus;

import java.util.*;
/** Desktop JVM checks for all major game progression states. */
public final class IslandMeshTest {
  static final List<Integer> OLD=Collections.emptyList();
  static final List<float[]> POS=Collections.emptyList();
  static final List<IslandMesh.WorldSceneObject> NONE=Collections.emptyList();
  static IslandMesh island(Set<String> owned,List<IslandMesh.WorldSceneObject> plants){
      return IslandMesh.make(0,OLD,POS,-1,owned,plants,-1);
  }
  static void valid(IslandMesh m){
    float[] v=m.data();
    if(v.length%IslandMesh.STRIDE!=0||m.vertexCount()<1200)throw new AssertionError("bad mesh count");
    for(float f:v)if(!Float.isFinite(f))throw new AssertionError("invalid vertex");
  }
  static boolean hasMotion(IslandMesh m,float max){
    float[] arr=m.data();for(int i=9;i<arr.length;i+=IslandMesh.STRIDE)if(arr[i]<max)return true;
    return false;
  }
  public static void main(String[] args){
    int checks=0;
    Set<String> owned=new HashSet<>();
    IslandMesh barren=island(owned,NONE);valid(barren);
    if(hasMotion(barren,-.5f))throw new AssertionError("free water on barren world");checks++;
    owned.add("soil");valid(island(owned,NONE));checks++;
    owned.add("grass");valid(island(owned,NONE));checks++;
    owned.add("meadow");valid(island(owned,NONE));checks++;
    owned.add("river");IslandMesh river=island(owned,NONE);valid(river);
    if(!hasMotion(river,-.5f))throw new AssertionError("earned river missing");checks++;
    owned.add("bridge");IslandMesh bridge=island(owned,NONE);valid(bridge);
    if(bridge.vertexCount()<=river.vertexCount())throw new AssertionError("bridge did not appear");checks++;
    owned.add("woodland");owned.add("cottage");owned.add("village");
    owned.add("mountains");IslandMesh peaks=island(owned,NONE);valid(peaks);checks++;
    owned.add("castle");IslandMesh castle=island(owned,NONE);valid(castle);
    if(castle.vertexCount()<=peaks.vertexCount())throw new AssertionError("earned castle missing");checks++;
    owned.add("snow");owned.add("citadel");valid(island(owned,NONE));checks++;
    for(int count:new int[]{1,10,50,150}){
       List<IslandMesh.WorldSceneObject> planted=new ArrayList<>();
       for(int i=0;i<count;i++)planted.add(new IslandMesh.WorldSceneObject(
           new String[]{"oak","pine","cherry","maple","flower"}[i%5],.15f+(i%8)*.09f,.65f+(i/8%5)*.045f));
       valid(island(owned,planted));checks++;
    }
    for(int biome=0;biome<3;biome++){
        IslandMesh mesh=IslandMesh.make(biome,OLD,POS,-1,owned,NONE,-1);
        valid(mesh);checks++;
    }
    // No free water/flower forest in the locked final region.
    IslandMesh locked=IslandMesh.make(3,OLD,POS,-1,Collections.<String>emptySet(),NONE,-1);valid(locked);
    if(hasMotion(locked,-.5f))throw new AssertionError("unearned endgame lake");checks++;
    Set<String> restored=new HashSet<>(owned);
    restored.add("elysium");restored.add("great_lake");
    IslandMesh elysium=IslandMesh.make(3,OLD,POS,-1,restored,NONE,-1);
    valid(elysium);
    if(!hasMotion(elysium,-.5f))throw new AssertionError("earned grand lake missing");checks++;
    if(elysium.vertexCount()<=locked.vertexCount()+30000)throw new AssertionError("final realm visually empty");checks++;
    if(elysium.vertexCount()>1700000)throw new AssertionError("world too complex for mobile");checks++;
    System.out.println("Elysian Sanctuary geometry: "+elysium.vertexCount()+" vertices");
    System.out.println("PASS "+checks+" world geometry/progression tests; castle vertices: "+castle.vertexCount());
  }
}
