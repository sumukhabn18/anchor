package com.anchor.focus;

import java.util.Set;

/** Pure decision policy, shared by Android code and the local regression tests. */
public final class MindfulRules {
    private MindfulRules(){}
    public static boolean shouldPause(String pkg,boolean optedIn,boolean focusSession,Set<String> selected){
        return optedIn&&!focusSession&&!FocusGuardPolicy.protectedPackage(pkg)
                &&selected!=null&&selected.contains(pkg);
    }
}
