package com.anchor.focus;

/** Pure state arithmetic shared by separate timer and its deterministic JVM tests. */
public final class TimerMath {
    private TimerMath() {}
    public static long since(long start,long now){return Math.max(0,now-start);}
    public static long countdown(long savedRemaining,long start,long now,boolean running){
        return Math.max(0,Math.max(0,savedRemaining)-(running?since(start,now):0));
    }
    public static long stopwatch(long savedElapsed,long start,long now,boolean running){
        return Math.max(0,savedElapsed)+(running?since(start,now):0);
    }
}
