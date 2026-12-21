package com.anchor.focus;

import android.content.Context;
import android.net.Uri;

/** Six original procedural alarm soundscapes. Built-in selection remains available offline. */
final class AnchorTones {
    private AnchorTones(){}
    static final String[] TITLES={"Dawn bells · gentle","Crystal morning · melodic",
        "Riverbell · calm","Pulse · firm","Beacon · strong","Aurora · shimmering"};
    private static final String[] IDS={"dawn","crystal","riverbell","pulse","beacon","aurora"};
    static String value(int pos){return "anchor-tone:"+IDS[pos];}
    static int resource(String value){
        if(value==null)return 0;
        switch(value){
            case "anchor-tone:dawn": return R.raw.alarm_dawn;
            case "anchor-tone:crystal": return R.raw.alarm_crystal;
            case "anchor-tone:riverbell": return R.raw.alarm_riverbell;
            case "anchor-tone:pulse": return R.raw.alarm_pulse;
            case "anchor-tone:beacon": return R.raw.alarm_beacon;
            case "anchor-tone:aurora": return R.raw.alarm_aurora;
            default: return 0;
        }
    }
    static String title(String value){for(int i=0;i<IDS.length;i++)if(value(i).equals(value))return TITLES[i];return null;}
    static Uri uri(Context c,String value){int res=resource(value);
        return res==0?null:Uri.parse("android.resource://"+c.getPackageName()+"/"+res);
    }
}
