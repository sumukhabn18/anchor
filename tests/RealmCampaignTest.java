package com.anchor.focus;
/** JVM regression checks for new 13-realm economy, fair point scale and migration. */
public final class RealmCampaignTest {
    public static void main(String[] args){
        int checks=0;
        int[] levels=new int[RealmCatalog.COUNT];
        if(RealmCatalog.COUNT!=13||RealmCatalog.STAGES!=12)throw new AssertionError();checks++;
        if(RealmCatalog.POINTS_PER_MINUTE!=10)throw new AssertionError();checks++;
        if(RealmCatalog.totalCost()!=592332)throw new AssertionError("wrong total: "+RealmCatalog.totalCost());checks++;
        if(RealmCatalog.totalCost()/600.<900||RealmCatalog.totalCost()/600.>1100)throw new AssertionError("campaign too short/long");checks++;
        if(RealmCatalog.firstIncomplete(levels)!=0)throw new AssertionError();checks++;
        if(RealmCatalog.canUpgrade(levels,1,999999))throw new AssertionError("skipped realm");checks++;
        int spent=0,totalArea=0;
        for(int r=0;r<RealmCatalog.COUNT;r++){
            if(RealmCatalog.firstIncomplete(levels)!=r)throw new AssertionError("wrong active realm");checks++;
            int priorCost=0;
            for(int s=0;s<RealmCatalog.STAGES;s++){
                int cost=RealmCatalog.cost(r,s),area=RealmCatalog.areaGain(s);
                if(cost<area/3||cost<=priorCost)throw new AssertionError("not proportional/monotonic cost");checks++;
                if(RealmCatalog.canUpgrade(levels,r,cost-1))throw new AssertionError("underpriced");checks++;
                if(!RealmCatalog.canUpgrade(levels,r,cost))throw new AssertionError("affordable rejected");checks++;
                if(RealmCatalog.developedArea(s+1)-RealmCatalog.developedArea(s)!=area)throw new AssertionError();checks++;
                levels[r]++;spent+=cost;totalArea+=area;priorCost=cost;
                if(RealmCatalog.completedCost(levels)!=spent)throw new AssertionError("double spend / incorrect spent");checks++;
            }
            if(RealmCatalog.canUpgrade(levels,r,999999))throw new AssertionError("duplicate purchase");checks++;
        }
        if(spent!=RealmCatalog.totalCost())throw new AssertionError();checks++;
        if(RealmCatalog.firstIncomplete(levels)!=RealmCatalog.COUNT-1)throw new AssertionError();checks++;
        if(RealmCatalog.canUpgrade(levels,RealmCatalog.COUNT-1,999999))throw new AssertionError();checks++;
        if(RealmCatalog.developedArea(12)<=RealmCatalog.developedArea(7))throw new AssertionError();checks++;
        if(RealmCatalog.developedArea(0)!=0)throw new AssertionError();checks++;
        if(RealmCatalog.hoursToComplete()!=988)throw new AssertionError();checks++;
        System.out.println("PASS "+checks+" economy checks; "+spent+" Essence / 600h = "+(spent/600.)+" focus hours; "+totalArea+" virtual area units");
    }
}
