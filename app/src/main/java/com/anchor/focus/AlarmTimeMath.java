package com.anchor.focus;

import java.util.Calendar;
import java.util.TimeZone;

/** Pure Java alarm clock arithmetic, unit-testable without Android. */
final class AlarmTimeMath {
    private AlarmTimeMath(){}
    static long nextAt(int hour,int minute,int days,long now,TimeZone zone){
        if(hour<0||hour>23||minute<0||minute>59||days<0||days>127)return -1;
        Calendar cal=Calendar.getInstance(zone);
        cal.setTimeInMillis(now);
        cal.set(Calendar.SECOND,0);cal.set(Calendar.MILLISECOND,0);
        cal.set(Calendar.HOUR_OF_DAY,hour);cal.set(Calendar.MINUTE,minute);
        for(int i=0;i<=7;i++){
            int bit=1<<(cal.get(Calendar.DAY_OF_WEEK)-1);
            if(cal.getTimeInMillis()>now && (days==0 || (days&bit)!=0))
                return cal.getTimeInMillis();
            cal.add(Calendar.DAY_OF_MONTH,1);
        }
        return -1;
    }
}
