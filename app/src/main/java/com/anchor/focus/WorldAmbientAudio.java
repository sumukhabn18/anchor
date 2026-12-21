package com.anchor.focus;

import android.content.Context;
import android.media.MediaPlayer;
import java.util.Set;

/** Optional original background soundscapes; released immediately when leaving World. */
final class WorldAmbientAudio {
    private final Context context;
    private MediaPlayer player;
    private int currentResource=-1;
    WorldAmbientAudio(Context c){context=c.getApplicationContext();}
    void update(Set<String> bought,int region,boolean enabled){
        if(!enabled){stop();return;}
        int target=region==3?R.raw.ambience_elysium:
            region==2||bought.contains("mountains")?R.raw.ambience_highlands:
            region==1||bought.contains("river")?R.raw.ambience_river:
            bought.contains("woodland")?R.raw.ambience_woodland:
            bought.contains("meadow")?R.raw.ambience_meadow:R.raw.ambience_barren;
        if(player!=null&&currentResource==target){if(!player.isPlaying())player.start();return;}
        stop();currentResource=target;
        try{
            player=MediaPlayer.create(context,target);
            if(player!=null){player.setLooping(true);player.setVolume(.26f,.26f);player.start();}
        }catch(Exception error){stop();}
    }
    void stop(){if(player!=null){try{player.stop();}catch(Exception ignored){}player.release();player=null;}currentResource=-1;}
    void release(){stop();}
}
