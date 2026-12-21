package com.anchor.focus;

import android.animation.ValueAnimator;
import android.content.Context;
import android.os.PowerManager;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

/** One motion language across Anchor. Honors Android's disabled-animation setting;
 * battery saver reduces custom redraw frequency instead of making the app static.
 */
final class AnchorMotion {
    private AnchorMotion(){}
    static boolean allowed(Context c) {return ValueAnimator.areAnimatorsEnabled();}
    static long frameDelay(Context c,long normalMs){
        PowerManager p=(PowerManager)c.getSystemService(Context.POWER_SERVICE);
        return p!=null&&p.isPowerSaveMode()?Math.max(110L,normalMs*3L):normalMs;
    }
    /** Applied only to tappable controls; deliberately returns false to preserve click/accessibility behavior. */
    static void touch(View v) {
        v.setOnTouchListener((view,event)->{
            if(!allowed(v.getContext()))return false;
            if(event.getActionMasked()==MotionEvent.ACTION_DOWN) {
                view.animate().cancel();
                view.animate().scaleX(.975f).scaleY(.975f).setDuration(115).start();
            } else if(event.getActionMasked()==MotionEvent.ACTION_UP||
                      event.getActionMasked()==MotionEvent.ACTION_CANCEL){
                view.animate().cancel();
                view.animate().scaleX(1f).scaleY(1f).setDuration(240)
                    .setInterpolator(new OvershootInterpolator(.8f)).start();
            }
            return false;
        });
    }
    static void enter(View v,int delay){
        if(!allowed(v.getContext()))return;
        v.animate().cancel();v.setAlpha(0f);v.setTranslationY(34f);v.setScaleX(.985f);v.setScaleY(.985f);
        v.animate().alpha(1f).translationY(0).scaleX(1).scaleY(1)
            .setStartDelay(delay).setDuration(420).setInterpolator(new DecelerateInterpolator(1.5f)).start();
    }
    static void success(View v,Runnable after){
        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        if(!allowed(v.getContext())){after.run();return;}
        v.animate().cancel();v.animate().scaleX(.78f).scaleY(.78f).alpha(.3f).setDuration(160)
            .withEndAction(after).start();
    }
}
