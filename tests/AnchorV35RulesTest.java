package com.anchor.focus;

public class AnchorV35RulesTest {
    private static int count;
    static void check(boolean v,String label){if(!v)throw new AssertionError(label);count++;}
    public static void main(String[] args){
        int[] levels=new int[RealmCatalog.COUNT];
        check(RealmProgress.districts(levels)==0,"empty campaign");
        check(RealmProgress.remainingEssence(levels,0)==RealmCatalog.totalCost(),"total cost");
        levels[0]=12;levels[1]=4;
        check(RealmProgress.districts(levels)==16,"exact completed count");
        check(RealmProgress.remainingEssence(levels,248)==RealmCatalog.totalCost()-RealmCatalog.completedCost(levels)-248,"credit balance reduces remaining");
        check(RealmProgress.remainingEssence(levels,Integer.MAX_VALUE)==0,"no negative remaining");
        check(RealmProgress.minutesFor(666)==67,"ceil minutes");check(RealmProgress.minutesFor(0)==0,"zero minutes");
        check(RealmProgress.daysFor(121,120)==2,"ceil days");check(RealmProgress.daysFor(0,60)==0,"complete today");
        for(int current=0;current<RealmCatalog.COUNT;current++)for(int realm=0;realm<RealmCatalog.COUNT;realm++)for(int stage=0;stage<=12;stage++){
            check(RealmProgress.canVisit(realm,current)==(realm<=current),"sequential unlock");
            if(realm<=current)check(RealmProgress.visualStage(realm,current,stage)==stage,"purchased display only");
            else {boolean denied=false;try{RealmProgress.visualStage(realm,current,stage);}catch(IllegalArgumentException expected){denied=true;}check(denied,"locked render denied");}
        }
        check(levels[0]==12&&levels[1]==4&&levels[2]==0,"source array never mutated");
        for(int mask=1;mask<256;mask++){
            int[] a=new int[8];for(int i=0;i<8;i++)a[i]=(mask&(1<<i))!=0?100:0;
            float sum=0;for(int i=0;i<8;i++){float g=SoundMixRules.gain(a,i);sum+=g;check(g>=0f&&g<=.72f,"bounded gain");if(a[i]==0)check(g==0,"silent track");}
            check(sum<=.72001f,"mix headroom");
        }
        check(SoundMixRules.deadline(100,15)==900100,"15m deadline");check(SoundMixRules.deadline(100,0)==0,"no timer");
        check(SoundMixRules.fade(10000,15000)==1,"full volume before fade");check(SoundMixRules.fade(12500,15000)==.5f,"fade halfway");
        check(SoundMixRules.fade(16000,15000)==0,"deadline reached");check(SoundMixRules.fade(100,0)==1,"no fade without timer");
        System.out.println("PASS "+count+" campaign unlock, display, and sound-mix assertions");
    }
}
