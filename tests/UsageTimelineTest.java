package com.anchor.focus;
import java.util.*;
public class UsageTimelineTest {
    static int checks=0;static long m=60000L;
    static final String IG="com.instagram.android",YT="com.google.android.youtube",OTHER="other",HOME="home";
    static UsageTimeline.Event e(long min,int type,String pkg){return new UsageTimeline.Event(min*m,type,pkg,"Main");}
    static UsageTimeline.Day[] run(long now, UsageTimeline.Event... events){return UsageTimeline.build(Arrays.asList(events),new long[]{0,1440*m,2880*m,4320*m},now*m,new HashSet<>(Arrays.asList(IG,YT,OTHER)));}
    static void ck(boolean x,String n){checks++;if(!x)throw new AssertionError(n);}
    static void eq(long a,long b,String n){ck(a==b,n+" actual="+a+" expected="+b);}
    public static void main(String[] args){
        var d=run(150,e(0,1,IG),e(50,1,YT),e(70,1,YT),e(75,2,IG),e(90,1,HOME));
        eq(d[0].screen,90*m,"overlap never doubles screen");eq(d[0].instagram,50*m,"Instagram");eq(d[0].youtube,40*m,"YouTube");ck(!d[1].available,"future not zero");
        d=run(1510,e(1430,1,IG),e(1450,1,YT),e(1470,16,""),e(1490,15,""),e(1491,1,OTHER));
        eq(d[0].screen,10*m,"midnight previous");eq(d[1].screen,49*m,"midnight today and screen off");eq(d[1].instagram,10*m,"cross-midnight Instagram");eq(d[1].youtube,20*m,"cross-midnight YouTube");
        d=run(60,e(0,1,IG),e(10,17,""),e(20,1,YT),e(30,18,""),e(40,2,YT));eq(d[0].screen,20*m,"locked time excluded");
        d=run(100,e(0,1,IG),e(10,26,""),e(50,27,""),e(51,15,""),e(55,1,OTHER));eq(d[0].screen,55*m,"shutdown gap");
        d=run(3000,e(2980,1,IG));ck(!d[0].available&&!d[1].available&&d[2].partial,"partial retained history");eq(d[2].screen,20*m,"today stops now");
        d=run(3000,e(0,1,IG),e(2990,1,YT));ck(!d[1].available,"missing calendar day not fabricated");eq(d[1].screen,0,"no extrapolated unavailable day");
        Random rng=new Random(39);for(int j=0;j<500;j++){
            List<UsageTimeline.Event> events=new ArrayList<>();for(int i=0;i<100;i++)events.add(e(rng.nextInt(4320),rng.nextBoolean()?1:2,rng.nextBoolean()?IG:YT));
            d=UsageTimeline.build(events,new long[]{0,1440*m,2880*m,4320*m},4320*m,Set.of(IG,YT));
            for(var day:d){ck(day.screen>=0&&day.screen<=1440*m,"day cap");ck(day.instagram+day.youtube==day.screen,"social subset");}
        }
        System.out.println("PASS "+checks+" usage timeline assertions");
    }
}
