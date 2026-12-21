package com.anchor.focus;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/** Pure-Java rules for routines and rewards. Tested without Android SDK. */
public final class CoreRules {
    private CoreRules() {}
    public static boolean repeatsOn(String rule, int mask, String startIso, String dateIso) {
        if(rule==null||"never".equals(rule)||dateIso==null||startIso==null)return false;
        try {
            SimpleDateFormat parser=new SimpleDateFormat("yyyy-MM-dd",Locale.US);
            parser.setLenient(false);
            Calendar today=Calendar.getInstance(),start=Calendar.getInstance();
            today.setTime(parser.parse(dateIso));start.setTime(parser.parse(startIso));
            if(today.before(start))return false;
            int weekday=today.get(Calendar.DAY_OF_WEEK);
            switch(rule) {
                case "daily":return true;
                case "weekdays":return weekday!=Calendar.SATURDAY&&weekday!=Calendar.SUNDAY;
                case "custom":return (mask & (1<<(weekday-1)))!=0;
                case "weekly":return weekday==start.get(Calendar.DAY_OF_WEEK);
                case "monthly":return today.get(Calendar.DAY_OF_MONTH)==start.get(Calendar.DAY_OF_MONTH);
                default:return false;
            }
        }catch(Exception invalidDate){return false;}
    }
    public static long earnedSeeds(long previouslyCredited,long newCredit){
        if(previouslyCredited<0||newCredit<previouslyCredited)return 0;
        return newCredit/60-previouslyCredited/60;
    }
    public static boolean overdue(String dueIso,String nowIso,boolean completed,boolean recurring){
        return !completed&&!recurring&&dueIso!=null&&!dueIso.isEmpty()&&nowIso!=null&&dueIso.compareTo(nowIso)<0;
    }
}
