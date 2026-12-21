package com.anchor.focus;
/** Ensure both card totals and small bar labels use human-readable durations. */
public final class DurationLabelTest {
    public static void main(String[] args){
        eq("25h 25m",DurationLabel.full(1525));
        eq("98h 35m",DurationLabel.full(5915));
        eq("81h 34m",DurationLabel.full(4894));
        eq("0h 00m",DurationLabel.full(0));
        eq("59m",DurationLabel.chart(59));
        eq("7h55m",DurationLabel.chart(475));
        eq("32h05m",DurationLabel.chart(1925));
        eq("0h 00m",DurationLabel.full(-7));
        System.out.println("PASS 8 duration-format assertions");
    }
    static void eq(String expected,String actual){if(!expected.equals(actual))
        throw new AssertionError("expected="+expected+" actual="+actual);}
}
