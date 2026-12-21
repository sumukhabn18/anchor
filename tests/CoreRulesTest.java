package com.anchor.focus;

/** Run with scripts/test-core.ps1 or tools/test_core.sh. */
public final class CoreRulesTest {
    private static void eq(boolean actual,boolean expected,String name){
        if(actual!=expected)throw new AssertionError(name+" actual="+actual+" expected="+expected);
    }
    private static void eq(long actual,long expected,String name){
        if(actual!=expected)throw new AssertionError(name+" actual="+actual+" expected="+expected);
    }
    public static void main(String[] args){
        eq(CoreRules.repeatsOn("daily",127,"2026-11-05","2026-11-04"),false,"not before start");
        eq(CoreRules.repeatsOn("daily",127,"2026-11-04","2026-11-04"),true,"daily starts today");
        eq(CoreRules.repeatsOn("daily",127,"2026-11-04","2026-11-06"),true,"daily persists");
        eq(CoreRules.repeatsOn("weekdays",0,"2026-11-04","2026-11-07"),false,"weekdays excludes Saturday");
        eq(CoreRules.repeatsOn("weekdays",0,"2026-11-04","2026-11-09"),true,"weekdays includes Monday");
        eq(CoreRules.repeatsOn("custom",1<<1,"2026-11-04","2026-11-09"),true,"custom Monday");
        eq(CoreRules.repeatsOn("custom",1<<1,"2026-11-04","2026-11-10"),false,"custom ignores Tuesday");
        eq(CoreRules.repeatsOn("weekly",0,"2026-11-04","2026-11-11"),true,"weekly Wednesday");
        eq(CoreRules.repeatsOn("monthly",0,"2026-11-04","2026-12-04"),true,"monthly day four");
        eq(CoreRules.repeatsOn("monthly",0,"2026-11-04","2026-12-05"),false,"monthly day differs");
        eq(CoreRules.repeatsOn("daily",0,"bad","2026-11-04"),false,"reject bad date");
        eq(CoreRules.repeatsOn("never",0,"2026-11-04","2026-11-05"),false,"nonrecurring");
        eq(CoreRules.overdue("2026-11-03","2026-11-04",false,false),true,"overdue pending");
        eq(CoreRules.overdue("2026-11-03","2026-11-04",true,false),false,"completed not overdue");
        eq(CoreRules.overdue("2026-11-03","2026-11-04",false,true),false,"recurring not overdue");
        eq(CoreRules.earnedSeeds(0,25),0,"25min no seed");
        eq(CoreRules.earnedSeeds(25,50),0,"50min no seed");
        eq(CoreRules.earnedSeeds(50,75),1,"60 crossing earns seed");
        eq(CoreRules.earnedSeeds(75,135),1,"second hour");
        eq(CoreRules.earnedSeeds(135,135),0,"replay no extra seed");
        eq(CoreRules.earnedSeeds(120,119),0,"backwards time no seed");
        System.out.println("PASS: 20 core rule assertions");
    }
}
