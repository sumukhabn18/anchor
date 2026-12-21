package com.anchor.focus;
public class MindfulGateTest {
    static int checks=0;static void ck(boolean x){checks++;if(!x)throw new AssertionError("case "+checks);}
    public static void main(String[] args){
        for(int duration:new int[]{15,20,30}){
            MindfulGate gate=new MindfulGate();gate.transition("ig");gate.begin("ig",100,duration);
            ck(!gate.allowed("ig"));ck(!gate.grant("ig",99+duration*1000L));ck(!gate.grant("yt",100+duration*1000L));
            ck(gate.grant("ig",100+duration*1000L));ck(gate.allowed("ig"));ck(!gate.transition("ig"));ck(gate.allowed("ig"));
            ck(gate.transition("home"));ck(gate.transition("ig"));ck(!gate.allowed("ig"));ck(!gate.grant("ig",999999));
            gate.begin("ig",1000,duration);gate.transition("yt");gate.transition("ig");ck(!gate.grant("ig",999999));
            gate.begin("ig",3000,duration);gate.reset();ck(!gate.grant("ig",999999));ck(!gate.allowed("ig"));
        }
        System.out.println("PASS "+checks+" Mindful visit/countdown assertions");
    }
}
