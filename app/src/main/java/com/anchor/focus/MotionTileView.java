package com.anchor.focus;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.widget.LinearLayout;

/** Dynamic portal tile: moving highlight, orbiting sparks and breathing edge.
 * Draws behind labels and buttons, leaves tap / TalkBack behavior untouched.
 */
final class MotionTileView extends LinearLayout {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds=new RectF();
    private final Path rounded=new Path();
    private final int portal;
    private long epoch=SystemClock.uptimeMillis();
    MotionTileView(Context c,int kind){super(c);portal=kind;setOrientation(VERTICAL);setWillNotDraw(false);}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        float w=getWidth(),h=getHeight();if(w<1||h<1)return;
        boolean moving=AnchorMotion.allowed(getContext());
        float t=moving?(SystemClock.uptimeMillis()-epoch)*.001f:0;
        float radius=24*getResources().getDisplayMetrics().density;
        bounds.set(1,1,w-1,h-1);rounded.reset();rounded.addRoundRect(bounds,radius,radius,Path.Direction.CW);
        c.save();c.clipPath(rounded);
        int accent=portal==1?0xFF69CDAF:portal==2?0xFF79C4ED:portal==3?0xFF9BEFBC:0xFFFFC68F;
        float orbitX=w*(.50f+.45f*(float)Math.sin(t*.35f+portal));
        float orbitY=h*(.18f+.37f*(float)Math.cos(t*.32f+portal*.6f));
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(orbitX,orbitY,Math.max(w,h)*.55f,
            new int[]{((accent&0x00FFFFFF)|0x66000000),((accent&0x00FFFFFF)|0x18000000),0},null,Shader.TileMode.CLAMP));
        c.drawCircle(orbitX,orbitY,Math.max(w,h)*.55f,paint);paint.setShader(null);
        // Quiet breathing outline plus a travelling glint, not a static card border.
        float breathe=.5f+.5f*(float)Math.sin(t*1.45f+portal);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth((1.2f+.7f*breathe)*getResources().getDisplayMetrics().density);
        paint.setColor(((int)(66+95*breathe)<<24)|(accent&0x00FFFFFF));
        c.drawRoundRect(bounds,radius,radius,paint);
        paint.setStyle(Paint.Style.FILL);
        float sparkX=w*(.5f+.45f*(float)Math.cos(t*.64f+portal));
        float sparkY=h*(.5f+.42f*(float)Math.sin(t*.64f+portal));
        paint.setColor(0xDDC8FBE4);c.drawCircle(sparkX,sparkY,2.4f*getResources().getDisplayMetrics().density,paint);
        float dustX=w*(.5f+.40f*(float)Math.cos(-t*.49f+portal+2.1f));
        float dustY=h*(.5f+.34f*(float)Math.sin(-t*.49f+portal+2.1f));
        paint.setColor(0xAAFFDDAA);c.drawCircle(dustX,dustY,1.8f*getResources().getDisplayMetrics().density,paint);
        // Light ray slowly travels through a tile. Clip guarantees clean rounded edges.
        float sweep=(float)((t*.075f+portal*.21f)%1.45f)-.2f;
        paint.setShader(new android.graphics.LinearGradient(w*sweep-w*.18f,0,w*sweep+w*.18f,h,
            new int[]{0,0x17FFFFFF,0},null,Shader.TileMode.CLAMP));
        c.drawRoundRect(bounds,radius,radius,paint);paint.setShader(null);
        c.restore();
        if(moving&&isShown())postInvalidateDelayed(AnchorMotion.frameDelay(getContext(),48));
    }
}
