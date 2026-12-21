package com.anchor.focus;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Process;
import android.os.SystemClock;
import java.util.*;

public final class UsageReader {
    private UsageReader(){}
    public static class UsedApp {public String pkg,label;public long ms;public UsedApp(String p,String l,long m){pkg=p;label=l;ms=m;}}
    public static final class Week {
        public final long[] boundaries;public final UsageTimeline.Day[] days;public final Map<String,String> names;
        Week(long[] b,UsageTimeline.Day[] d,Map<String,String> n){boundaries=b;days=d;names=n;}
    }
    private static Week cached;private static long cachedAt;
    public static boolean permitted(Context c){
        AppOpsManager ops=(AppOpsManager)c.getSystemService(Context.APP_OPS_SERVICE);
        return ops!=null&&ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,Process.myUid(),c.getPackageName())==AppOpsManager.MODE_ALLOWED;
    }
    private static Map<String,String> launchable(Context c){
        PackageManager pm=c.getPackageManager();Intent launcher=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        Map<String,String> names=new HashMap<>();for(ResolveInfo a:pm.queryIntentActivities(launcher,0))if(a.activityInfo!=null)names.put(a.activityInfo.packageName,a.loadLabel(pm).toString());
        Intent home=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        ResolveInfo h=pm.resolveActivity(home,PackageManager.MATCH_DEFAULT_ONLY);if(h!=null&&h.activityInfo!=null)names.remove(h.activityInfo.packageName);
        names.remove("com.android.systemui");return names;
    }
    public static List<UsedApp> installed(Context c){
        List<UsedApp> out=new ArrayList<>();for(Map.Entry<String,String> e:launchable(c).entrySet())out.add(new UsedApp(e.getKey(),e.getValue(),0));
        out.sort((a,b)->a.label.compareToIgnoreCase(b.label));return out;
    }
    public static synchronized Week week(Context c){
        long now=System.currentTimeMillis();Calendar cal=Calendar.getInstance();cal.setTimeInMillis(now);cal.set(Calendar.HOUR_OF_DAY,0);cal.set(Calendar.MINUTE,0);cal.set(Calendar.SECOND,0);cal.set(Calendar.MILLISECOND,0);cal.add(Calendar.DAY_OF_MONTH,-6);
        long[] b=new long[8];for(int i=0;i<8;i++){b[i]=cal.getTimeInMillis();cal.add(Calendar.DAY_OF_MONTH,1);}
        boolean allowed=permitted(c);long elapsed=SystemClock.elapsedRealtime();
        if(allowed&&cached!=null&&Arrays.equals(b,cached.boundaries)&&elapsed-cachedAt<30000L)return cached;
        Map<String,String> names=launchable(c);List<UsageTimeline.Event> list=new ArrayList<>();
        UsageStatsManager mgr=(UsageStatsManager)c.getSystemService(Context.USAGE_STATS_SERVICE);
        if(allowed&&mgr!=null){
            try{
                // Look back one day to seed sessions spanning midnight. OS may retain fewer days.
                UsageEvents events=mgr.queryEvents(b[0]-86400000L,now);
                UsageEvents.Event e=new UsageEvents.Event();
                while(events!=null&&events.hasNextEvent()){
                    events.getNextEvent(e);int t=e.getEventType();
                    if(t==1||t==2||t==15||t==16||t==17||t==18||t==26||t==27)
                        list.add(new UsageTimeline.Event(e.getTimeStamp(),t,e.getPackageName(),e.getClassName()));
                }
            }catch(RuntimeException ex){list.clear();}
        }
        Week out=new Week(b,UsageTimeline.build(list,b,now,names.keySet()),names);
        if(allowed){cached=out;cachedAt=elapsed;}else cached=null;
        return out;
    }
    private static List<UsedApp> ranked(Week w,int first){
        Map<String,Long> totals=new HashMap<>();for(int i=first;i<7;i++)for(Map.Entry<String,Long> e:w.days[i].apps.entrySet())totals.merge(e.getKey(),e.getValue(),Long::sum);
        List<UsedApp> out=new ArrayList<>();for(Map.Entry<String,Long> e:totals.entrySet())if(e.getValue()>=1000)out.add(new UsedApp(e.getKey(),w.names.getOrDefault(e.getKey(),e.getKey()),e.getValue()));
        out.sort((a,b)->Long.compare(b.ms,a.ms));return out;
    }
    public static List<UsedApp> today(Context c){return ranked(week(c),6);}
    public static List<UsedApp> last7Days(Context c){return ranked(week(c),0);}
    public static long todayForPackage(Context c,String pkg){return week(c).days[6].apps.getOrDefault(pkg,0L);}
    // Legacy callers use exact local-day windows; never use aggregated buckets.
    public static int screenMinutesBetween(Context c,long from,long until){Week w=week(c);for(int i=0;i<7;i++)if(w.boundaries[i]==from)return (int)(w.days[i].screen/60000L);return 0;}
    public static int instagramYouTubeMinutesBetween(Context c,long from,long until){Week w=week(c);for(int i=0;i<7;i++)if(w.boundaries[i]==from)return (int)((w.days[i].instagram+w.days[i].youtube)/60000L);return 0;}
}
