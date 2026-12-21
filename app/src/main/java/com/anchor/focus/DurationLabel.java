package com.anchor.focus;

import java.util.Locale;

/** Display duration without confusing a number of minutes for hours. */
public final class DurationLabel {
    private DurationLabel(){}
    public static String full(long minutes){
        long value=Math.max(0,minutes);
        return String.format(Locale.US,"%dh %02dm",value/60,value%60);
    }
    /** Compact bar labels that fit seven columns on a phone display. */
    public static String chart(long minutes){
        long value=Math.max(0,minutes);
        return value>=60?String.format(Locale.US,"%dh%02dm",value/60,value%60):value+"m";
    }
}
