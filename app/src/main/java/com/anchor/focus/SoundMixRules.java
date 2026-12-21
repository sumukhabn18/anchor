package com.anchor.focus;

/** A bounded mix, with headroom as more independent sources are enabled. */
final class SoundMixRules {
    private SoundMixRules(){}
    static float gain(int[] amounts,int index){
        float sum=0;for(int a:amounts)sum+=Math.max(0,Math.min(100,a))/100f;
        return .72f*(Math.max(0,Math.min(100,amounts[index]))/100f)/Math.max(1f,sum);
    }
    static long deadline(long now,int minutes){return minutes<=0?0:now+Math.min(180,minutes)*60000L;}
    static float fade(long now,long deadline){return deadline==0?1f:Math.max(0f,Math.min(1f,(deadline-now)/5000f));}
}
