package com.anchor.focus;
public final class PomodoroPlanTest {
    public static void main(String[] a){
        int n=0;
        for(int i=0;i<3;i++){
            PomodoroPlan p=PomodoroPlan.preset(i);
            require(p.focus>0 && p.shortBreak>0 && p.longBreak>0);n++;
            for(int r=1;r<=p.cycles*2;r++){
                require(p.isLongBreak(r)==(r%p.cycles==0));n++;
                require(p.breakMinutes(r)==(r%p.cycles==0?p.longBreak:p.shortBreak));n++;
            }
        }
        PomodoroPlan clamped=new PomodoroPlan("test",999,0,999,1);
        require(clamped.focus==240 && clamped.shortBreak==1 && clamped.longBreak==90 && clamped.cycles==2);n++;
        System.out.println("PASS Pomodoro plan "+n+" assertions");
    }
    private static void require(boolean v){if(!v)throw new AssertionError("pomodoro");}
}
