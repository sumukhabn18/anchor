package com.anchor.focus;

/** Pure, read-only campaign calculations. Never changes a purchase or wallet. */
final class RealmProgress {
    private RealmProgress(){}
    static int districts(int[] levels){int n=0;for(int level:levels)n+=Math.max(0,Math.min(RealmCatalog.STAGES,level));return n;}
    static int remainingEssence(int[] levels,int wallet){return Math.max(0,RealmCatalog.totalCost()-RealmCatalog.completedCost(levels)-Math.max(0,wallet));}
    static int minutesFor(int essence){return (int)((Math.max(0,essence)+9L)/10L);}
    static int daysFor(int minutes,int dailyMinutes){if(dailyMinutes<=0)throw new IllegalArgumentException("Daily focus must be positive");return (int)((Math.max(0,minutes)+(long)dailyMinutes-1)/dailyMinutes);}
    static boolean canVisit(int realm,int current){return realm>=0&&realm<RealmCatalog.COUNT&&realm<=current;}
    static int visualStage(int realm,int current,int stored){
        if(!canVisit(realm,current))throw new IllegalArgumentException("Realm is locked");
        return Math.max(0,Math.min(RealmCatalog.STAGES,stored));
    }
    static String duration(int minutes){return (minutes/60)+"h "+(minutes%60)+"m";}
}
