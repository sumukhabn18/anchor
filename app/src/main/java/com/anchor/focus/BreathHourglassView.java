package com.anchor.focus;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/** Animated hourglass: sand pours continuously; rising/falling particles and slow breath halo. */
public final class BreathHourglassView extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private long start=android.os.SystemClock.elapsedRealtime();
    private float progress;
    private boolean running=true;
    public BreathHourglassView(Context c){super(c);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        // Canvas hardware acceleration is much cheaper than a software-only full redraw.
    }
    public void setProgress(float x){progress=Math.max(0,Math.min(1,x));invalidate();}
    public void stop(){running=false;}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        float t=(android.os.SystemClock.elapsedRealtime()-start)/1000f;
        float cx=getWidth()/2f,cy=getHeight()/2f;
        float s=Math.min(getWidth()/220f,getHeight()/230f);
        c.save();c.translate(cx,cy);c.scale(s,s);
        float breath=.5f+.5f*(float)Math.sin(t*Math.PI/4);
        // A quiet kinetic dial and orbital dust make the timer feel alive without
        // requiring a full-screen particle renderer or any added permissions.
        p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.6f);
        p.setColor(0x3577F3CF);c.drawCircle(0,0,112+breath*6,p);
        p.setColor(0x6082D9BF);
        c.drawArc(-112,-112,112,112,-90,progress*360,false,p);
        p.setStyle(Paint.Style.FILL);
        for(int i=0;i<16;i++){
            double a=i*6.2831853/16.0+t*(i%2==0?.13:-.08);
            float r=118+6*(float)Math.sin(i*1.8+t*.4);
            p.setColor(i%3==0?0xAAE6D3A6:0x608AF1C9);
            c.drawCircle((float)Math.cos(a)*r,(float)Math.sin(a)*r,i%4==0?2.2f:1.1f,p);
        }
        p.setShader(new RadialGradient(0,0,106+breath*14,new int[]{0x3D89DCC1,0x0C8BECCC,0x008BECCC},null,Shader.TileMode.CLAMP));
        c.drawCircle(0,0,106+breath*14,p);p.setShader(null);
        // hourglass silhouette, gold lattice frame
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(5);p.setStrokeCap(Paint.Cap.ROUND);p.setColor(0xFFACEFD5);
        // Double glass rim and glowing shoulders add material depth to the vessel.
        p.setColor(0x55F6EDC6);c.drawLine(-68,-98,68,-98,p);c.drawLine(-68,98,68,98,p);
        p.setColor(0xFFACEFD5);
        c.drawLine(-65,-92,65,-92,p);c.drawLine(-65,92,65,92,p);
        p.setStrokeWidth(3);p.setColor(0xDFA3E8D2);
        Path glass=new Path();glass.moveTo(-55,-82);glass.cubicTo(-55,-36,-20,-15,0,0);
        glass.cubicTo(25,18,55,49,55,82);glass.lineTo(-55,82);
        glass.cubicTo(-55,44,-26,16,0,0);glass.cubicTo(27,-20,55,-43,55,-82);glass.close();
        c.drawPath(glass,p);p.setStyle(Paint.Style.FILL);
        // top sand shrinks with timer; bottom sand accumulates
        p.setShader(new LinearGradient(0,-85,0,85,0xFFF9D49E,0xFFAE7547,Shader.TileMode.CLAMP));
        Path top=new Path();float topY=-17-(1-progress)*54;
        top.moveTo(-49,-77);top.lineTo(49,-77);top.lineTo(0,-17);top.close();
        c.save();c.clipPath(top);c.drawRect(-55,topY,55,-12,p);c.restore();
        Path bottom=new Path();float height=progress*63;
        bottom.moveTo(-50,82);bottom.lineTo(50,82);bottom.lineTo(50-height*.50f,82-height);
        bottom.lineTo(-50+height*.50f,82-height);bottom.close();c.drawPath(bottom,p);
        if(progress<.995f){p.setStrokeWidth(2.4f);p.setColor(0xFFFFDE9D);
            c.drawLine(0,-5,0,82-height,p);}
        p.setShader(null);
        // Animated sand halo at the gathering point.
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.1f);
        p.setColor(0x99EFC588);c.drawArc(-20,69,20,88,-160,progress*320,false,p);
        p.setStyle(Paint.Style.FILL);
        // falling grains: independent phases and positions
        for(int i=0;i<(progress<.995f?26:0);i++){
            float phase=((t*.68f+i*.221f)%1f);
            float y=-12+phase*(90-height);
            float x=(float)Math.sin(i*12.9898+phase*2.0)*Math.min(12,phase*18);
            p.setColor(0xDFF8C985);c.drawCircle(x,y, .9f+i%3*.3f,p);
        }
        c.restore();
        if(running && isShown() && getWindowVisibility()==VISIBLE && AnchorMotion.allowed(getContext()))
            postInvalidateDelayed(AnchorMotion.frameDelay(getContext(),64));
    }
}
