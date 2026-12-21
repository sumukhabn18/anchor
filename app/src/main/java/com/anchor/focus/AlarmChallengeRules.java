package com.anchor.focus;

/** Testable answer rules. The UI handles randomness and sensor/QR/photographic missions. */
final class AlarmChallengeRules {
    private AlarmChallengeRules(){}
    static boolean correct(String mission,String expected,String input){
        if(expected==null||input==null)return false;
        String a=input.trim();
        if(a.isEmpty())return false;
        if("math".equals(mission)){
            try{return Integer.parseInt(a)==Integer.parseInt(expected.trim());}
            catch(NumberFormatException ignored){return false;}
        }
        if("memory".equals(mission))return a.equals(expected);
        if("typing".equals(mission))return a.equalsIgnoreCase(expected);
        if("colors".equals(mission))return a.equalsIgnoreCase(expected);
        return false;
    }
}
