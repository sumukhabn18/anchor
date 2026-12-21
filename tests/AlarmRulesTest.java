package com.anchor.focus;
import java.util.*;
public final class AlarmRulesTest {
    private static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
    static long time(int year,int month,int day,int h,int m){
        Calendar c=new GregorianCalendar(TimeZone.getTimeZone("Asia/Kolkata"));
        c.clear();c.set(year,month-1,day,h,m);return c.getTimeInMillis();
    }
    public static void main(String[] args){
        TimeZone india=TimeZone.getTimeZone("Asia/Kolkata");
        long at=time(2026,11,7,5,59); // Saturday
        check(AlarmTimeMath.nextAt(6,0,127,at,india)==time(2026,11,7,6,0),"alarm in one minute");
        check(AlarmTimeMath.nextAt(6,0,0,time(2026,11,7,6,0),india)==time(2026,11,8,6,0),"one-time tomorrow");
        check(AlarmTimeMath.nextAt(6,0,1<<1,at,india)==time(2026,11,9,6,0),"Monday-only repeat");
        check(AlarmTimeMath.nextAt(6,0,1<<6,time(2026,11,7,6,0),india)==time(2026,11,14,6,0),"Saturday next week");
        check(AlarmTimeMath.nextAt(25,0,0,at,india)==-1,"reject invalid hour");
        check(AlarmTimeMath.nextAt(6,99,0,at,india)==-1,"reject invalid minute");
        check(AlarmTimeMath.nextAt(6,0,255,at,india)==-1,"reject invalid day mask");
        check(AlarmChallengeRules.correct("math","-21","-21"),"signed math result");
        check(AlarmChallengeRules.correct("math","14","014"),"numeric equivalence");
        check(!AlarmChallengeRules.correct("math","12","garbage"),"invalid numeric input");
        check(AlarmChallengeRules.correct("colors","GREEN","green"),"colour challenge");
        check(!AlarmChallengeRules.correct("colors","GREEN","RED"),"incorrect colour rejected");
        check(AlarmChallengeRules.correct("memory","10204","10204"),"memory challenge");
        check(!AlarmChallengeRules.correct("memory","10204","1204"),"memory mismatch");
        check(AlarmChallengeRules.correct("typing","I AM FULLY AWAKE","i am fully awake"),"typing phrase");
        check(!AlarmChallengeRules.correct("typing","I AM FULLY AWAKE","I FULLY AWAKE"),"typing missing word");
        check(!AlarmChallengeRules.correct("shake","5","5"),"sensor-only mission cannot type-dismiss");
        check(!AlarmChallengeRules.correct("math","2",""),"blank result rejected");
        // Real-world boundary: calendar arithmetic must land in the new year.
        check(AlarmTimeMath.nextAt(0,1,127,time(2026,12,31,23,59),india)
            ==time(2027,1,1,0,1),"new-year boundary");
        System.out.println("PASS 19 alarm time and challenge cases");
    }
}
