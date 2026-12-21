package com.anchor.focus;
import java.security.*;import java.util.Base64;import java.nio.charset.StandardCharsets;
public final class HomeCommerceTest{
 public static void main(String[] args)throws Exception{
  String previous=null;for(int i=0;i<2000;i++){String n=HomeLines.next(previous);if(n.equals(previous)||n.toLowerCase().contains("good morning"))throw new AssertionError("Repeated greeting");previous=n;}
  KeyPairGenerator g=KeyPairGenerator.getInstance("RSA");g.initialize(2048);KeyPair k=g.generateKeyPair();String key=Base64.getEncoder().encodeToString(k.getPublic().getEncoded());String payload=Base64.getUrlEncoder().withoutPadding().encodeToString("{\"tier\":\"pro\"}".getBytes(StandardCharsets.UTF_8));Signature s=Signature.getInstance("SHA256withRSA");s.initSign(k.getPrivate());s.update(payload.getBytes(StandardCharsets.US_ASCII));String sig=Base64.getUrlEncoder().withoutPadding().encodeToString(s.sign());if(!new String(EntitlementProof.verified(payload+"."+sig,key),StandardCharsets.UTF_8).equals("{\"tier\":\"pro\"}"))throw new AssertionError("valid signature");
  try{EntitlementProof.verified(payload+"x."+sig,key);throw new AssertionError("Tamper accepted");}catch(SecurityException expected){}
  if(!EntitlementProof.validWindow(1000,1000+604800,1001)||EntitlementProof.validWindow(1000,1000+604801,1001)||EntitlementProof.validWindow(1000,1100,1100)||EntitlementProof.validWindow(2000,2100,1000))throw new AssertionError("expiry rules");
  if(!EntitlementProof.accountHash("abc").equals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"))throw new AssertionError("account hash");
  System.out.println("PASS Home rotation (2,000 transitions), RSA verification, tamper rejection, validity window, account hash");
 }
}
