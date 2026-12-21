package com.anchor.focus;

import java.util.*;

/** Reconstruct a single foreground timeline. No bucket expansion or overlapping app totals. */
public final class UsageTimeline {
    public static final int RESUME=1, PAUSE=2, SCREEN_ON=15, SCREEN_OFF=16,
        UNLOCK=18, LOCK=17, SHUTDOWN=26, STARTUP=27;
    public static final class Event {
        public final long time; public final int type; public final String pkg, cls;
        public Event(long time,int type,String pkg,String cls){this.time=time;this.type=type;this.pkg=pkg==null?"":pkg;this.cls=cls==null?"":cls;}
    }
    public static final class Day {
        public long screen, instagram, youtube;
        public boolean available, partial;
        public final Map<String,Long> apps=new HashMap<>();
    }
    private UsageTimeline(){}
    public static Day[] build(List<Event> input,long[] boundaries,long now,Set<String> apps){
        Day[] result=new Day[boundaries.length-1];for(int i=0;i<result.length;i++)result[i]=new Day();
        List<Event> events=new ArrayList<>(input);events.sort(Comparator.comparingLong(e->e.time));
        if(events.isEmpty())return result;
        long first=events.get(0).time;
        // A day with no retained events is unknown, not zero. Do not silently
        // extrapolate a stale foreground session across an unobserved day.
        for(Event e:events)if(e.time<=now)for(int i=0;i<result.length;i++)
            if(e.time>=boundaries[i]&&e.time<boundaries[i+1])result[i].available=true;
        for(int i=0;i<result.length;i++)result[i].partial=result[i].available&&first>boundaries[i];
        String pkg="",cls="";boolean interactive=true,locked=false;long previous=first;
        for(Event e:events){
            if(e.time>now)break;
            if(interactive&&!locked&&!pkg.isEmpty()&&apps.contains(pkg)&&!crossesMissingDay(result,boundaries,previous,e.time))add(result,boundaries,previous,e.time,pkg);
            previous=e.time;
            switch(e.type){
                case RESUME: pkg=e.pkg;cls=e.cls;break;
                case PAUSE: if(pkg.equals(e.pkg)&&(cls.isEmpty()||e.cls.isEmpty()||cls.equals(e.cls))){pkg="";cls="";}break;
                case SCREEN_ON: interactive=true;break;
                case SCREEN_OFF: interactive=false;pkg="";cls="";break;
                case LOCK: locked=true;pkg="";cls="";break;
                case UNLOCK: locked=false;break;
                case SHUTDOWN: case STARTUP: interactive=false;locked=false;pkg="";cls="";break;
                default:break;
            }
        }
        if(interactive&&!locked&&!pkg.isEmpty()&&apps.contains(pkg)&&!crossesMissingDay(result,boundaries,previous,now))add(result,boundaries,previous,now,pkg);
        return result;
    }
    private static boolean crossesMissingDay(Day[] days,long[] b,long start,long end){
        for(int i=0;i<days.length;i++)if(!days[i].available&&start<=b[i]&&end>=b[i+1])return true;
        return false;
    }
    private static void add(Day[] days,long[] b,long start,long end,String pkg){
        for(int i=0;i<days.length;i++){
            long ms=Math.max(0,Math.min(end,b[i+1])-Math.max(start,b[i]));if(ms==0)continue;
            Day d=days[i];if(!d.available)continue;d.screen+=ms;d.apps.merge(pkg,ms,Long::sum);
            if(pkg.equals("com.instagram.android")||pkg.equals("com.instagram.lite"))d.instagram+=ms;
            if(pkg.equals("com.google.android.youtube"))d.youtube+=ms;
        }
    }
}
