package com.anchor.focus;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/** Real-time animated aurora, drifting ribbons, and luminous particles on every screen.
 * This is not an image or a one-off entrance transition. Canvas redraws around 24 fps
 * only when visible, animations are enabled, and battery saver is off.
 */
final class AmbientMotionView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path ribbon = new Path();
    private final Path clip = new Path();
    private long epoch = SystemClock.uptimeMillis();
    private boolean running;
    private int mode;
    AmbientMotionView(Context c) {
        super(c);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    void setMode(int newMode) {mode=newMode;invalidate();}
    void pause() {running=false;}
    void resume() {running=true;invalidate();}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();resume();}
    @Override protected void onDetachedFromWindow(){pause();super.onDetachedFromWindow();}
    private static int argb(int a,int color){return Color.argb(a,Color.red(color),Color.green(color),Color.blue(color));}
    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float width=getWidth(),height=getHeight();
        if(width<1||height<1)return;
        boolean animate=running && AnchorMotion.allowed(getContext());
        float time=animate?(SystemClock.uptimeMillis()-epoch)*.001f:0;
        int aqua=mode==4?0xFFFFCF9D:mode==1?0xFF87C7E9:0xFF8DEFC8;
        int blue=mode==4?0xFFAFB6FF:0xFF63C9E7;
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(0,0,width,height,new int[]{0xFF061016,0xFF0B1C21,0xFF071017},null,Shader.TileMode.CLAMP));
        canvas.drawRect(0,0,width,height,paint);paint.setShader(null);

        // Three drifting coloured fields. Large and deliberately visible, rather than
        // the previous tiny near-black glow hidden behind cards.
        for(int k=0;k<3;k++) {
            float cx=width*(.2f+.33f*k)+width*.18f*(float)Math.sin(time*(.15f+k*.038f)+k*2.1f);
            float cy=height*(.18f+.27f*k)+height*.065f*(float)Math.cos(time*.19f+k*1.4f);
            float radius=Math.max(width,height)*(.38f+(k==1?.11f:0));
            int base=k==1?blue:aqua;
            paint.setShader(new RadialGradient(cx,cy,radius,new int[]{argb(k==1?68:81,base),argb(30,base),argb(0,base)},new float[]{0,.38f,1f},Shader.TileMode.CLAMP));
            canvas.drawCircle(cx,cy,radius,paint);paint.setShader(null);
        }

        // Waving aurora curtains: movement continues even when the user does not tap.
        // Low frequency geometry prevents harsh flashes, and opacity preserves text.
        paint.setStyle(Paint.Style.STROKE);
        for(int band=0;band<3;band++) {
            ribbon.reset();
            float x=width*(.08f+band*.31f);
            for(int step=0;step<=20;step++) {
                float y=height*(step/20f);
                float shift=(float)Math.sin(y/height*6.0f+time*.24f+band*2.1f)*width*.12f;
                float px=x+shift;
                if(step==0)ribbon.moveTo(px,y);else ribbon.lineTo(px,y);
            }
            paint.setStrokeWidth(width*(.11f+band*.028f));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setShader(new LinearGradient(x-width*.2f,0,x+width*.2f,0,
                new int[]{argb(0,aqua),argb(band==1?25:18,aqua),argb(0,blue)},
                null,Shader.TileMode.CLAMP));
            canvas.drawPath(ribbon,paint);paint.setShader(null);
        }
        // Four visible, smoothly travelling light streams. Their movement is deliberately
        // perceptible on all screens without covering text or causing flashing.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        for(int stream=0;stream<4;stream++) {
            float drift=(float)((time*(.032f+stream*.009f)+stream*.29f)%1.6f);
            float x=width*(drift-.27f);
            float y=height*(.13f+stream*.245f)+height*.027f*(float)Math.sin(time*.5f+stream);
            float length=width*(.18f+stream*.035f);
            ribbon.reset();ribbon.moveTo(x-length,y+length*.12f);
            ribbon.quadTo(x-length*.15f,y-length*.11f,x,y);
            paint.setStrokeWidth((3.5f+stream)*getResources().getDisplayMetrics().density);
            paint.setShader(new LinearGradient(x-length,y,x,y,
                new int[]{argb(0,aqua),argb(46,stream%2==0?blue:aqua),argb(0,aqua)},
                null,Shader.TileMode.CLAMP));
            canvas.drawPath(ribbon,paint);paint.setShader(null);
        }

        // Large, soft floating light motes change position and size continuously.
        paint.setStyle(Paint.Style.FILL);
        for(int i=0;i<12;i++) {
            float x=width*(.08f+((i*.271f+time*(.004f+i%3*.003f))% .89f));
            float y=height*(.08f+((i*.167f+time*(.006f+i%4*.002f))% .80f));
            float wave=.5f+.5f*(float)Math.sin(time*.7f+i*1.7f);
            float radius=getResources().getDisplayMetrics().density*(12+15*wave);
            int glow=i%4==0?0xFFFFCF94:i%3==0?blue:aqua;
            paint.setShader(new RadialGradient(x,y,radius,
                new int[]{argb((int)(36+26*wave),glow),argb(0,glow)},
                null,Shader.TileMode.CLAMP));
            canvas.drawCircle(x,y,radius,paint);paint.setShader(null);
        }
        paint.setStyle(Paint.Style.FILL);
        for(int i=0;i<53;i++) {
            float x=(float)((((i*53.73)+31.7)%width)+Math.sin(time*(.22+i%4*.07)+i)*width*.023f);
            float y=(float)((((i*127.31)+21.9)%height)+Math.cos(time*(.19+i%3*.07)+i)*height*.025f);
            float pulse=(float)Math.sin(time*(.80+i%5*.12)+i*1.31);
            paint.setColor(argb((int)(62+48*pulse),i%4==0?0xFFFFD5A4:aqua));
            canvas.drawCircle(x,y,(i%7==0?2.5f:1.35f)*getResources().getDisplayMetrics().density,paint);
        }
        if(animate&&isShown())postInvalidateDelayed(AnchorMotion.frameDelay(getContext(),42));
    }
}
