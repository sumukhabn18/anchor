package com.anchor.focus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Offline, testable alarm question generator. New values and shuffled prompts per session.
 * No network, account, private data, or externally loaded questions are required.
 */
final class WakeChallengeDeck {
    static final String[] COLORS={"RED","BLUE","GREEN","YELLOW","PURPLE","ORANGE"};
    private static final String[] SENTENCES={
        "Today is a fresh start", "I am awake and ready", "Small steps build progress",
        "I choose to begin now", "I will make today count", "My day starts with action",
        "I can do difficult things", "The morning is full of promise",
        "Focus begins with one choice", "I will finish what matters",
        "I am present in this moment", "Every new day is an opportunity",
        "I will take the next small step", "I can learn something new today",
        "My time matters and I use it well", "I am ready to do meaningful work",
        "Curiosity helps me understand the world", "Progress comes from steady daily practice",
        "My future grows through patient effort", "A clear mind begins with simple actions",
        "I can focus on one important goal at a time",
        "Consistency matters more than a perfect beginning",
        "I choose thoughtful action over endless scrolling",
        "The first five minutes are the hardest part",
        "Today I will use my time with intention",
        "I will keep going even when progress feels slow",
        "My attention is valuable and I protect it carefully",
        "A strong routine is built one day at a time",
        "I am responsible for the direction of my day",
        "Deep work creates space to discover better ideas",
        "I can start again whenever I lose my concentration",
        "With patience and practice I can improve every day"
    };
    static final class Question {
        final String prompt, answer, instruction;
        final int style, a, b, c;
        final boolean colorInk;
        Question(String p,String ans,String info,int style,int a,int b,int c,boolean ink){
            this.prompt=p;this.answer=ans;this.instruction=info;
            this.style=style;this.a=a;this.b=b;this.c=c;this.colorInk=ink;
        }
    }
    private final Random rng;
    private final ArrayList<Integer> mathStyles=new ArrayList<>();
    private final ArrayList<Integer> typingIndices=new ArrayList<>();
    private final ArrayList<Integer> colorPairs=new ArrayList<>();
    private int mathLevel=-1,typingLevel=-1,lastMathStyle=-1,lastColorPair=-1;
    private String lastSentence="";
    private boolean previousInk=false;
    private boolean hadColor=false;

    WakeChallengeDeck(){this(new Random());}
    WakeChallengeDeck(Random random){if(random==null)throw new IllegalArgumentException("Random required");rng=random;}
    private int between(int low,int high){return low+rng.nextInt(high-low+1);}
    private void refill(List<Integer> destination,int size,int avoid){
        destination.clear();for(int i=0;i<size;i++)destination.add(i);
        Collections.shuffle(destination,rng);
        if(destination.size()>1&&destination.get(0)==avoid)Collections.swap(destination,0,1);
    }
    Question math(int difficulty){
        int d=Math.max(0,Math.min(3,difficulty));
        int n=d==0?5:d==1?8:d==2?11:12;
        if(mathLevel!=d||mathStyles.isEmpty()){refill(mathStyles,n,lastMathStyle);mathLevel=d;}
        int style=mathStyles.remove(0);lastMathStyle=style;
        int m=new int[]{12,25,45,85}[d];
        int a=0,b=0,c=0,result=0;
        String prompt;
        switch(style){
            case 0: a=between(2,m);b=between(2,m);result=a+b;prompt=a+" + "+b+" = ?";break;
            case 1: a=between(7,m+12);b=between(2,Math.min(a-1,m));result=a-b;prompt=a+" − "+b+" = ?";break;
            case 2: a=between(2,5+d*3);b=between(2,5+d*3);result=a*b;prompt=a+" × "+b+" = ?";break;
            case 3: a=between(2,7+d*3);b=between(2,6+d*3);result=a;prompt=(a*b)+" ÷ "+b+" = ?";break;
            case 4: a=between(2,m);b=between(2,m);result=b;prompt=a+" + ? = "+(a+b);break;
            case 5: a=between(2,6+d*2);b=between(2,6+d*2);c=between(1,m);result=a*b+c;prompt=a+" × "+b+" + "+c+" = ?";break;
            case 6: a=between(2,m);b=between(2,3+d*3);result=a+3*b;
                prompt="Continue: "+a+", "+(a+b)+", "+(a+2*b)+", ?";break;
            case 7: a=between(3,8+d*3);result=a*a;prompt=a+"² = ?";break;
            case 8: a=between(2,m);b=between(2,7+d*2);c=between(2,7+d*2);
                result=a+b*c;prompt=a+" + "+b+" × "+c+" = ?";break;
            case 9: a=between(9,m+12);b=between(1,a-2);result=a-b;
                prompt=a+" − ? = "+b;break;
            case 10: a=between(3,10+d*3);b=between(2,7+d*2);c=between(1,a*b-1);
                result=a;prompt="("+c+" + "+(a*b-c)+") ÷ "+b+" = ?";break;
            default: a=between(2,15)*20;b=between(0,2);int percent=new int[]{10,25,50}[b];
                // Values divisible by 20 keep all three possible percentages integral.
                result=a*percent/100;prompt="What is "+percent+"% of "+a+"?";break;
        }
        return new Question(prompt,String.valueOf(result),"Solve this wake-up problem.",style,a,b,c,false);
    }
    Question typing(int difficulty,String excludeLastSession){
        int d=Math.max(0,Math.min(3,difficulty));
        int max=d==0?10:d==1?20:d==2?27:SENTENCES.length;
        if(typingLevel!=d||typingIndices.isEmpty()){
            refill(typingIndices,max,-1);typingLevel=d;
        }
        // Avoid the previous prompt, including the last prompt from another alarm.
        String exclude=excludeLastSession==null?"":excludeLastSession;
        int at=-1;
        for(int i=0;i<typingIndices.size();i++){
            String candidate=SENTENCES[typingIndices.get(i)];
            if(!candidate.equals(lastSentence)&&!candidate.equals(exclude)){at=i;break;}
        }
        if(at<0){refill(typingIndices,max,-1);at=0;
            for(int i=0;i<typingIndices.size();i++){
                String candidate=SENTENCES[typingIndices.get(i)];
                if(!candidate.equals(lastSentence)&&!candidate.equals(exclude)){at=i;break;}
            }
        }
        int index=typingIndices.remove(at);lastSentence=SENTENCES[index];
        return new Question(lastSentence,lastSentence,"Type the sentence as shown (spaces matter; case does not).",index,0,0,0,false);
    }
    Question color(){
        if(colorPairs.isEmpty())refill(colorPairs,COLORS.length*(COLORS.length-1),lastColorPair);
        int pair=colorPairs.remove(0);lastColorPair=pair;
        int word=pair/(COLORS.length-1),ink=pair%(COLORS.length-1);
        if(ink>=word)ink++;
        boolean inkMode=!hadColor?rng.nextBoolean():!previousInk;
        previousInk=inkMode;hadColor=true;
        String answer=COLORS[inkMode?ink:word];
        String hint=inkMode?"Tap the INK colour, not the written word.":
                "Tap the colour NAME written on the screen, not its ink.";
        return new Question(COLORS[word],answer,hint,pair,word,ink,0,inkMode);
    }
}
