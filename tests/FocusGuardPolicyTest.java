package com.anchor.focus;
import java.util.Set;
import java.util.HashSet;
public final class FocusGuardPolicyTest {
    static int checks=0;
    static void ok(boolean v, String why){checks++;if(!v)throw new AssertionError(why);}
    public static void main(String[] args) {
        Set<String> selected=new HashSet<>(Set.of(
            "com.instagram.android", "com.google.android.youtube", "com.android.chrome",
            "com.google.android.apps.nbu.paisa.user", "com.phonepe.app",
            "net.one97.paytm", "in.org.npci.upiapp"));
        for(String pkg:new String[]{"com.google.android.apps.nbu.paisa.user","com.phonepe.app",
                "net.one97.paytm","in.org.npci.upiapp",
                "com.android.settings","com.android.systemui","com.android.dialer","android"}){
            ok(FocusGuardPolicy.protectedPackage(pkg), "should protect: "+pkg);
            ok(!FocusGuardPolicy.shouldInterrupt(pkg,true,selected,true,false),"must not intercept: "+pkg);
        }
        for(String pkg:new String[]{"com.instagram.android","com.google.android.youtube","com.android.chrome"}){
            ok(!FocusGuardPolicy.protectedPackage(pkg),"should permit blocking: "+pkg);
            ok(FocusGuardPolicy.shouldInterrupt(pkg,true,selected,false,false),"selected should block: "+pkg);
            ok(!FocusGuardPolicy.shouldInterrupt(pkg,false,selected,true,false),"no focus should not block: "+pkg);
            ok(!FocusGuardPolicy.shouldInterrupt(pkg,true,selected,true,true),"exception should allow: "+pkg);
        }
        ok(!FocusGuardPolicy.protectedPackage("com.whatsapp"),"WhatsApp is not an automatic payment exception");
        ok(FocusGuardPolicy.shouldInterrupt("com.whatsapp",true,Set.of("com.whatsapp"),false,false),
            "WhatsApp can be blocked when selected");
        ok(!FocusGuardPolicy.shouldInterrupt("com.whatsapp",true,Set.of(),false,false),
            "Unselected WhatsApp remains available");
        ok(FocusGuardPolicy.shouldInterrupt("com.example.distraction",true,Set.of(),true,false),"daily cap during focus");
        ok(!FocusGuardPolicy.shouldInterrupt("com.example.distraction",true,Set.of(),false,false),"not selected");
        ok(FocusGuardPolicy.protectedPackage(null),"null safe");
        System.out.println("PASS: "+checks+" Focus guard and payment-exemption assertions");
    }
}
