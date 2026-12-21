package com.anchor.focus;

/** Android-free rules for adjustable Pomodoro techniques. */
public final class PomodoroPlan {
    public final String name;public final int focus,shortBreak,longBreak,cycles;
    public PomodoroPlan(String name,int focus,int shortBreak,int longBreak,int cycles){
        this.name=name;
        this.focus=Math.max(1,Math.min(240,focus));
        this.shortBreak=Math.max(1,Math.min(60,shortBreak));
        this.longBreak=Math.max(1,Math.min(90,longBreak));
        this.cycles=Math.max(2,Math.min(8,cycles));
    }
    public boolean isLongBreak(int completed){return completed>0&&completed%cycles==0;}
    public int breakMinutes(int completed){return isLongBreak(completed)?longBreak:shortBreak;}
    public static PomodoroPlan preset(int index){
        switch(index){
            case 1:return new PomodoroPlan("Deep Work",50,10,25,3);
            case 2:return new PomodoroPlan("Ultradian",90,20,30,2);
            default:return new PomodoroPlan("Classic",25,5,15,4);
        }
    }
}
