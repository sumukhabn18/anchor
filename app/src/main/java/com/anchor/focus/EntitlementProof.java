package com.anchor.focus;
import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.nio.charset.StandardCharsets;
/** Verify server signature before reading claims. Private signing key never ships with the app. */
final class EntitlementProof {
    static byte[] verified(String proof,String publicKey) throws Exception {
        if(proof==null||proof.length()>16384)throw new SecurityException("Invalid proof");
        String[] p=proof.split("\\.",-1);if(p.length!=2)throw new SecurityException("Invalid proof");
        PublicKey key=KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(publicKey)));
        Signature verifier=Signature.getInstance("SHA256withRSA");verifier.initVerify(key);verifier.update(p[0].getBytes(StandardCharsets.US_ASCII));
        if(!verifier.verify(Base64.getUrlDecoder().decode(p[1])))throw new SecurityException("Invalid signature");
        return Base64.getUrlDecoder().decode(p[0]);
    }
    static String accountHash(String uid){try{byte[] digest=MessageDigest.getInstance("SHA-256").digest(uid.getBytes(StandardCharsets.UTF_8));StringBuilder b=new StringBuilder();for(byte x:digest)b.append(String.format(java.util.Locale.ROOT,"%02x",x&255));return b.toString();}catch(Exception ex){throw new IllegalStateException(ex);}}
    static boolean validWindow(long issued,long expiry,long now){return issued>0&&issued<=now+300&&expiry>now&&expiry>issued&&expiry-issued<=7L*24*3600;}
}
