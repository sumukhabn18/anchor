package com.anchor.focus;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.os.Bundle;

/** No app PIN. Preserve the important open-the-challenge behavior while a wake alarm rings. */
public final class AnchorApplication extends Application implements Application.ActivityLifecycleCallbacks {
    @Override public void onCreate(){
        super.onCreate();
        // Old users no longer need a stored app PIN. Remove only the retired PIN data.
        getSharedPreferences("anchor_local_pin_v1",MODE_PRIVATE).edit().clear().apply();
        registerActivityLifecycleCallbacks(this);
    }
    @Override public void onActivityResumed(Activity a){
        if(a instanceof WakeRingingActivity)return;
        Intent challenge=WakeAlarmService.challengeIntent(a);
        if(challenge!=null){
            try{a.startActivity(challenge);}
            catch(RuntimeException ex){/* Notification remains a secondary challenge entrypoint. */}
        }
    }
    @Override public void onActivityCreated(Activity a,Bundle b){}
    @Override public void onActivityStarted(Activity a){}
    @Override public void onActivityPaused(Activity a){}
    @Override public void onActivityStopped(Activity a){}
    @Override public void onActivitySaveInstanceState(Activity a,Bundle b){}
    @Override public void onActivityDestroyed(Activity a){}
}
