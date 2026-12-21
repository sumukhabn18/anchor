package com.anchor.focus;

public final class TimerMathTest {
    private static int checks=0;
    private static void check(boolean v,String label){checks++;if(!v)throw new AssertionError(label);}
    public static void main(String[] args){
        check(TimerMath.countdown(25_000,1000,1000,true)==25_000,"start");
        check(TimerMath.countdown(25_000,1000,6000,true)==20_000,"running");
        check(TimerMath.countdown(25_000,1000,40_000,true)==0,"settled");
        check(TimerMath.countdown(25_000,1000,40_000,false)==25_000,"paused");
        check(TimerMath.countdown(25_000,10_000,2000,true)==25_000,"clock anomaly");
        check(TimerMath.stopwatch(2000,1000,6000,true)==7000,"stopwatch running");
        check(TimerMath.stopwatch(2000,1000,6000,false)==2000,"stopwatch paused");
        check(TimerMath.stopwatch(0,1000,1000,true)==0,"stopwatch start");
        check(TimerMath.since(10_000,9000)==0,"monotonic restart");
        check(TimerMath.since(2000,9000)==7000,"elapsed delta");
        System.out.println("PASS: "+checks+" separate timer assertions");
    }
}
