package com.anchor.focus;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
public final class WakeChallengeDeckTest {
    private static int ok=0;
    private static void check(boolean cond,String reason){if(!cond)throw new AssertionError(reason);ok++;}
    private static int expected(WakeChallengeDeck.Question q){
        switch(q.style){
            case 0:return q.a+q.b;case 1:return q.a-q.b;case 2:return q.a*q.b;
            case 3:return q.a;case 4:return q.b;case 5:return q.a*q.b+q.c;
            case 6:return q.a+3*q.b;case 7:return q.a*q.a;
            case 8:return q.a+q.b*q.c;case 9:return q.a-q.b;case 10:return q.a;
            case 11:return q.a*(new int[]{10,25,50}[q.b])/100;
            default:throw new AssertionError("unknown style "+q.style);
        }
    }
    public static void main(String[] args){
        for(int d=0;d<4;d++){
            WakeChallengeDeck deck=new WakeChallengeDeck(new Random(121+d));
            int types=d==0?5:d==1?8:d==2?11:12;
            Set<Integer> styles=new HashSet<>();Set<String> prompts=new HashSet<>();
            for(int n=0;n<types;n++){
                WakeChallengeDeck.Question q=deck.math(d);
                check(styles.add(q.style),"repeat maths format in cycle");
                check(prompts.add(q.prompt),"duplicate maths question in cycle");
                check(Integer.parseInt(q.answer)==expected(q),"math formula wrong: "+q.prompt);
                check(AlarmChallengeRules.correct("math",q.answer,q.answer),"answer not accepted");
                check(!AlarmChallengeRules.correct("math",q.answer,String.valueOf(Integer.parseInt(q.answer)+1)),"wrong answer accepted");
            }
            for(int n=0;n<200;n++){
                WakeChallengeDeck.Question q=deck.math(d);
                check(Integer.parseInt(q.answer)==expected(q),"math formula wrong after shuffle");
            }
        }
        for(int d=0;d<4;d++){
            WakeChallengeDeck deck=new WakeChallengeDeck(new Random(610+d));
            int choices=d==0?10:d==1?20:d==2?27:32;
            Set<String> used=new HashSet<>();String previous="";
            for(int n=0;n<choices;n++){
                WakeChallengeDeck.Question q=deck.typing(d,"not in list");
                check(used.add(q.prompt),"repeated typing phrase");
                check(!q.prompt.equals(previous),"consecutive typing repeat");
                check(AlarmChallengeRules.correct("typing",q.answer,q.prompt.toUpperCase()),"typing mismatch");
                previous=q.prompt;
            }
            for(int n=0;n<50;n++){
                WakeChallengeDeck.Question q=deck.typing(d,"not in list");
                check(!q.prompt.equals(previous),"typing repeat across shuffle boundary");
                previous=q.prompt;
            }
        }
        WakeChallengeDeck cdeck=new WakeChallengeDeck(new Random(44));
        Set<Integer> combos=new HashSet<>();boolean previousInk=false;
        for(int n=0;n<30;n++){
            WakeChallengeDeck.Question q=cdeck.color();
            check(combos.add(q.style),"color pair repeats");
            check(q.a!=q.b,"word and ink should differ");
            check(q.answer.equals(WakeChallengeDeck.COLORS[q.colorInk?q.b:q.a]),"color target wrong");
            check(AlarmChallengeRules.correct("colors",q.answer,q.answer),"correct color rejected");
            if(n>0)check(q.colorInk!=previousInk,"color task should alternate INK / WORD");
            previousInk=q.colorInk;
        }
        WakeChallengeDeck a=new WakeChallengeDeck(new Random(710));
        String previous=a.typing(1,"").prompt;
        WakeChallengeDeck b=new WakeChallengeDeck(new Random(710));
        check(!b.typing(1,previous).prompt.equals(previous),"typing repeats last alarm's phrase");
        System.out.println("PASS: "+ok+" wake challenge generator assertions");
    }
}
