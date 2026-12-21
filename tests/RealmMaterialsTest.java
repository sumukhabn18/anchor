package com.anchor.focus;
/** Pure-Java material contract: preserves the v23 progress model and checks v24 vertex data. */
public final class RealmMaterialsTest {
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    public static void main(String[] args){
        int checks=0,highest=0;
        for(int realm=0;realm<RealmCatalog.COUNT;realm++){
            for(int stage:new int[]{0,2,3,5,9,12}){
                IslandMesh scene=IslandMesh.makeRealm(realm,stage);
                float[] data=scene.data();int n=scene.vertexCount();
                check(n>0 && n<320000,"vertex budget realm="+realm+" stage="+stage+" n="+n);
                check(data.length==n*IslandMesh.STRIDE,"vertex format mismatch");
                int water=0,roof=0,stone=0;
                for(int i=0;i<n;i++){
                    float m=data[i*IslandMesh.STRIDE+10];
                    check(m>=0f&&m<=15f&&m==(int)m,"invalid material ID "+m);
                    if(m==7)water++;
                    if(m==2)roof++;
                    if(m==1||m==8)stone++;
                }
                check(stage<2 || water>100,"missing animated water in realm "+realm);
                check(stage<5||realm!=0||roof>100,"Sakura temple roof still untextured");
                check(stone>100,"missing textured architecture");
                highest=Math.max(highest,n);checks+=5;
            }
        }
        System.out.println("PASS "+checks+" v24 material contracts, peak "+highest+" vertices");
    }
}
