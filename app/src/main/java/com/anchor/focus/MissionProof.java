package com.anchor.focus;

import android.graphics.Bitmap;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

/** Local-only verification helpers. Never stores raw barcode contents or photos. */
final class MissionProof {
    private MissionProof() {}
    static String sha256(String value) {
        if(value==null) return "";
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder out=new StringBuilder(bytes.length*2);
            for(byte b:bytes)out.append(String.format(java.util.Locale.US,"%02x",b&255));
            return out.toString();
        } catch(Exception ex) { return ""; }
    }
    static String averageHash(Bitmap source) {
        if(source==null)return "";
        Bitmap small=Bitmap.createScaledBitmap(source,8,8,true);
        long sum=0;
        int[] gray=new int[64];
        for(int y=0;y<8;y++)for(int x=0;x<8;x++) {
            int c=small.getPixel(x,y),i=y*8+x;
            gray[i]=((c>>>16)&255)*299/1000+((c>>>8)&255)*587/1000+(c&255)*114/1000;
            sum+=gray[i];
        }
        if(small!=source)small.recycle();
        int avg=(int)(sum/64);long mask=0;
        for(int i=0;i<64;i++)if(gray[i]>=avg)mask|=1L<<i;
        return Long.toUnsignedString(mask,16);
    }
    static int hamming(String a,String b){
        try{return Long.bitCount(Long.parseUnsignedLong(a,16)^Long.parseUnsignedLong(b,16));}
        catch(Exception e){return 64;}
    }
}
