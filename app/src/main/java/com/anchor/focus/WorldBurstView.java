package com.anchor.focus;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

/** Short GPU-friendly purchase celebration: particles and light rings.
 * Never runs in the background or with reduced motion/battery saver.
 */
final class WorldBurstView extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final long started=SystemClock.uptimeMillis();
    WorldBurstView(Context c){super(c);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        if(!AnchorMotion.allowed(getContext()))return;
        float t=(SystemClock.uptimeMillis()-started)/1000f;
        if(t>=2.5f)return;
        float cx=getWidth()/2f,cy=getHeight()*.43f;
        float a=Math.min(1,t/1.35f),fade=Math.max(0,1-t/2.5f);
        for(int i=0;i<65;i++){
            float angle=(float)(i*2.3999632297),speed=65+(i*37%145);
            float x=cx+(float)Math.cos(angle)*(12+speed*a),
                y=cy+(float)Math.sin(angle)*(12+speed*a)+74*a*a;
            int color=i%4==0?0xFFFFD887:i%4==1?0xFF9BEFBC:i%4==2?0xFF8BDBEC:0xFFEAD5F8;
            p.setColor((Math.max(0,Math.min(255,(int)(fade*255)))<<24)|(color&0xFFFFFF));
            c.drawCircle(x,y,2.4f+(i%4),p);
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(4);
        p.setColor((Math.max(0,Math.min(255,(int)(fade*160)))<<24)|0x9BEFBC);
        c.drawCircle(cx,cy,35+150*a,p);
        p.setStyle(Paint.Style.FILL);
        postInvalidateDelayed(32);
    }
}
