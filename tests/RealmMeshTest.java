package com.anchor.focus;
/** Every realm and build stage must produce valid 3D geometry, never erase older construction. */
public final class RealmMeshTest {
    public static void main(String[] args){
        int checks=0,maxVertices=0;
        for(int realm=0;realm<RealmCatalog.COUNT;realm++){
            int previous=-1;
            for(int stage=0;stage<=RealmCatalog.STAGES;stage++){
                IslandMesh scene=IslandMesh.makeRealm(realm,stage);
                float[] vertices=scene.data();int count=scene.vertexCount();
                if(count<5000||count>320000)throw new AssertionError("scene size "+realm+":"+stage+"="+count);
                if(vertices.length!=count*IslandMesh.STRIDE)throw new AssertionError("stride mismatch");
                for(float v:vertices)if(!Float.isFinite(v))throw new AssertionError("invalid float");
                if(previous>count)throw new AssertionError("upgrade removed geometry");
                previous=count;maxVertices=Math.max(maxVertices,count);checks+=4;
            }
            if(IslandMesh.makeRealm(realm,RealmCatalog.STAGES).vertexCount()==IslandMesh.makeRealm(realm,0).vertexCount())throw new AssertionError("no visual construction");checks++;
        }
        System.out.println("PASS "+checks+" procedural geometry checks (13 realms x 13 states), peak "+maxVertices+" vertices");
    }
}
