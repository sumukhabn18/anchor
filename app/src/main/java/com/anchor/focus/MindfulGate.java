package com.anchor.focus;

/** Local state of a single foreground visit. A new visit never inherits a countdown or allowance. */
public final class MindfulGate {
    private String foreground="",allowed="";
    private long started=-1;
    private int seconds;
    public boolean transition(String pkg){
        String next=pkg==null?"":pkg;
        if(next.equals(foreground))return false;
        foreground=next;allowed="";started=-1;return true;
    }
    public void reset(){foreground="";allowed="";started=-1;}
    public void begin(String pkg,long now,int delay){transition(pkg);started=now;seconds=delay;allowed="";}
    public boolean allowed(String pkg){return pkg!=null&&!pkg.isEmpty()&&pkg.equals(foreground)&&pkg.equals(allowed);}
    public boolean grant(String pkg,long now){
        if(started<0||!foreground.equals(pkg)||now-started<seconds*1000L)return false;
        allowed=pkg;started=-1;return true;
    }
}
