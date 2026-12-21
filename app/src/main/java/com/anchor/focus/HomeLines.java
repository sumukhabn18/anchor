package com.anchor.focus;
import java.util.concurrent.ThreadLocalRandom;
/** Original short, non-time-dependent lines. No network or animation timer. */
final class HomeLines {
    static final String[] LINES={"Make today count.","Small steps. Real progress.","Choose your next move.","Build quietly.","Focus on what matters.","Consistency creates change.","One thing at a time.","Start where you are.","Make room for better.","Protect your attention.","Keep showing up.","Progress over perfection.","Your day. Your pace.","Create a little momentum."};
    static String next(String previous){int old=-1;for(int i=0;i<LINES.length;i++)if(LINES[i].equals(previous))old=i;int n=ThreadLocalRandom.current().nextInt(LINES.length-(old<0?0:1));return LINES[old>=0&&n>=old?n+1:n];}
}
