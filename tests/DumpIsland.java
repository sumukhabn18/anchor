package com.anchor.focus;
import java.io.*;
import java.util.*;
public final class DumpIsland {
    public static void main(String[] args)throws Exception{
        int n=Integer.parseInt(args[1]);List<Integer>types=new ArrayList<>();List<float[]>coords=new ArrayList<>();
        for(int i=0;i<n;i++){types.add(i%10);coords.add(new float[]{.14f+(i%7)*.12f,.72f+(i/7%4)*.045f});}
        float[] m=IslandMesh.make(0,types,coords,-1).data();
        try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(args[0])))){
            for(float f:m)out.writeFloat(f);
        }
    }
}
