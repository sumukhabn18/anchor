package com.anchor.focus;
import java.util.HashSet;
import java.util.Set;
public final class MindfulRulesTest {
    public static void main(String[] a){
        Set<String> s=Set.of("com.instagram.android","com.google.android.youtube","com.google.android.apps.nbu.paisa.user");
        int n=0;
        for(String p:new String[]{"com.instagram.android","com.google.android.youtube"}){
            require(MindfulRules.shouldPause(p,true,false,s));n++;
            require(!MindfulRules.shouldPause(p,false,false,s));n++;
            require(!MindfulRules.shouldPause(p,true,true,s));n++;
        }
        for(String pkg:new String[]{"com.google.android.apps.nbu.paisa.user","com.phonepe.app","net.one97.paytm","in.org.npci.upiapp","com.android.settings","com.google.android.apps.nexuslauncher"}){
            require(!MindfulRules.shouldPause(pkg,true,false,s));n++;
        }
        require(!MindfulRules.shouldPause("com.example.other",true,false,s));n++;
        System.out.println("PASS Mindful rules "+n+" assertions");
    }
    private static void require(boolean v){if(!v)throw new AssertionError("mindful policy");}
}
