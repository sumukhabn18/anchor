package com.anchor.focus;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

/** Four original kinetic symbols, drawn in real time. Unlike an image they actually move.
 * Paint work is bounded and redraws stop when not shown / when reduced motion is on.
 */
final class PortalIconView extends View {
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int kind;
    private long epoch = SystemClock.uptimeMillis();
    PortalIconView(Context c, int type){
        super(c);kind=type;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    private void stroke(int color,float width){pen.setColor(color);pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(width);pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);}
    private void fill(int color){pen.setStyle(Paint.Style.FILL);pen.setColor(color);}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        if(getWidth()==0||getHeight()==0)return;
        final boolean moving=AnchorMotion.allowed(getContext());
        final float t=moving?(SystemClock.uptimeMillis()-epoch)*.001f:0;
        c.save();c.translate(getWidth()/2f,getHeight()/2f);
        float size=Math.min(getWidth(),getHeight());c.scale(size/110f,size/110f);
        int mint=0xFFB0F4CE,gold=0xFFFFD59E,muted=0xFF7FB5AD;
        if(kind==1){ // tasks — complete a checklist, one check at a time
            stroke(muted,3.7f);c.drawRoundRect(new RectF(-30,-38,30,38),8,8,pen);
            for(int i=0;i<3;i++){
                float y=-22+i*22;
                stroke(muted,3);c.drawLine(-2,y,19,y,pen);
                if(i==0||Math.sin(t*.8f-i*2.2f)>.15f){
                    stroke(mint,4);Path tick=new Path();tick.moveTo(-22,y);tick.lineTo(-17,y+5);tick.lineTo(-10,y-6);c.drawPath(tick,pen);
                }else{stroke(gold,3);c.drawCircle(-17,y,5,pen);}
            }
        }else if(kind==2){ // focus — orbiting rings and a steady center
            stroke(muted,3);c.drawCircle(0,0,28,pen);
            stroke(mint,5);c.drawArc(new RectF(-28,-28,28,28),-90+t*21,115,false,pen);
            fill(mint);c.drawCircle(0,0,9,pen);
            c.rotate(t*-17);stroke(gold,3);c.drawArc(new RectF(-37,-37,37,37),22,60,false,pen);
        }else if(kind==3){ // world — an island, tree and gliding fireflies
            fill(0xFF6B9982);Path rock=new Path();rock.moveTo(-36,14);rock.lineTo(0,31);rock.lineTo(36,14);rock.lineTo(0,-1);rock.close();c.drawPath(rock,pen);
            fill(0xFF385B55);Path deep=new Path();deep.moveTo(-36,14);deep.lineTo(0,31);deep.lineTo(0,39);deep.lineTo(-36,23);deep.close();c.drawPath(deep,pen);
            fill(0xFF4A7767);deep.reset();deep.moveTo(0,31);deep.lineTo(36,14);deep.lineTo(36,23);deep.lineTo(0,39);deep.close();c.drawPath(deep,pen);
            stroke(gold,4);c.drawLine(0,9,0,-11,pen);
            fill(mint);Path tree=new Path();tree.moveTo(0,-33);tree.lineTo(-17,-9);tree.lineTo(17,-9);tree.close();c.drawPath(tree,pen);
            for(int i=0;i<4;i++){
                double ang=t*.36+i*1.57;fill(i%2==0?gold:mint);
                c.drawCircle((float)Math.cos(ang)*30,(float)Math.sin(ang)*13-15,1.8f,pen);
            }
        }else{ // alarms — softly swinging bell + live second hand
            c.save();c.rotate((float)Math.sin(t*2.2f)*5f);
            stroke(mint,3.7f);Path bell=new Path();bell.moveTo(-28,22);bell.quadTo(-18,12,-18,-6);
            bell.cubicTo(-18,-31,18,-31,18,-6);bell.quadTo(18,12,28,22);bell.close();c.drawPath(bell,pen);
            fill(gold);c.drawCircle(0,31,5,pen);c.restore();
            stroke(gold,3);c.drawArc(new RectF(-37,-35,37,35),-132+t*7,36,false,pen);
        }
        c.restore();
        if(moving&&isShown())postInvalidateDelayed(AnchorMotion.frameDelay(getContext(),42L));
    }
}
