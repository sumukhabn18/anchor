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
import android.os.SystemClock;

/** Eleven original animated, GPU-friendly Canvas themes. Each mode has distinct motion.
 * Overlay must sit BETWEEN the existing background and the touchable UI.
 */
public final class AnchorThemeView extends View {
    public static final String[] NAMES={"Symbiote","Snow Globe","Mercury","Dot Matrix", "Boulder Run",
        "Tide","Neon Sign","Arc Reactor","Origami","Eclipse","Sleepy Blob"};
    private static long plusCheckedAt;private static boolean plusAllowed=true;
    /** Plus themes (index 3+) fall back to the default backdrop if Plus has lapsed; the saved choice is kept for renewal. */
    public static int current(Context c){int v=c.getSharedPreferences("anchor_themes",0).getInt("theme",-1);
        if(v>=3&&Commerce.enabled()){long now=android.os.SystemClock.elapsedRealtime();
            // The entitlement check verifies an RSA signature, so cache it rather than re-running it per frame.
            if(plusCheckedAt==0||now-plusCheckedAt>60000){plusAllowed=!Commerce.restricted(c);plusCheckedAt=now;}
            if(!plusAllowed)return -1;}
        return v;}
    public static void choose(Context c,int index){plusCheckedAt=0;c.getSharedPreferences("anchor_themes",0).edit().putInt("theme",index).apply();}
    private final Paint p=new Paint(3); private final Path path=new Path();
    private boolean active; private long lastFrame; private int mode=-2;
    private Integer previewMode;
    /** Visual preview without altering user's saved theme or premium entitlement. */
    public void setPreviewMode(int value){previewMode=value;lastFrame=0;invalidate();}
    public AnchorThemeView(Context c){super(c);setClickable(false);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();active=true;postInvalidateOnAnimation();}
    @Override protected void onDetachedFromWindow(){active=false;super.onDetachedFromWindow();}
    @Override protected void onWindowVisibilityChanged(int visibility){super.onWindowVisibilityChanged(visibility);if(visibility==VISIBLE)invalidate();}
    private void fill(Canvas c,int color){p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(color);c.drawRect(0,0,getWidth(),getHeight(),p);}
    private void circle(Canvas c,float x,float y,float radius,int color){p.setShader(null);p.setColor(color);p.setStyle(Paint.Style.FILL);c.drawCircle(x,y,radius,p);}
    private void line(Canvas c,float x,float y,float x2,float y2,int color,float stroke){p.setShader(null);p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(stroke);c.drawLine(x,y,x2,y2,p);p.setStyle(Paint.Style.FILL);}
    private static int argb(int a,int r,int g,int b){return Color.argb(a,r,g,b);}
    @Override protected void onDraw(Canvas real){super.onDraw(real);
        int m=previewMode==null?current(getContext()):previewMode;if(m<0)return;
        // 24-30 FPS cap to reduce battery drain, rather than unbounded animation.
        long now=SystemClock.uptimeMillis();if(now-lastFrame<34){if(active&&isShown()&&getWindowVisibility()==VISIBLE&&AnchorMotion.allowed(getContext()))postInvalidateDelayed(AnchorMotion.frameDelay(getContext(),34));return;}
        lastFrame=now;mode=m;float w=getWidth(),h=getHeight();if(w<1||h<1)return;
        Canvas c=real;float t=now/1000f;float sc=w/390f;
        switch(m){
            case 0: // symbiote: crawling tapered veins and drifting droplets
                for(int i=0;i<14;i++){float sx=w*(i+.3f)/14f;path.reset();path.moveTo(sx,h);
                    for(int j=0;j<=24;j++){float v=j/24f,y=h-v*h*.88f;
                        path.lineTo(sx+(float)Math.sin(v*7+t*.38+i)*w*(.025f+.07f*v),y);}
                    p.setShader(null);p.setColor(argb(42+i%4*9,41,181,137));p.setStyle(Paint.Style.STROKE);p.setStrokeWidth((4+i%3)*sc);c.drawPath(path,p);p.setStyle(Paint.Style.FILL);
                    circle(c,sx+(float)Math.sin(t*.45+i*1.5)*w*.11f,(float)((t*27+i*107)%h),4*sc,argb(100,105,231,186));}
                break;
            case 1: // snow globe: snow layers + swaying winds
                circle(c,w*.5f,h*.65f,w*.46f,argb(15,155,211,253));
                for(int i=0;i<85;i++){float y=(float)((i*71+t*(9+i%7*2))%h);
                    float x=(float)((i*197+t*(11+i%5*3)+Math.sin(y*.03+t)*26)%w);
                    circle(c,x,y,(1+i%3)*sc,argb(65+i%3*25,214,238,255));}break;
            case 2: // mercury: metallic moving reflective blobs
                for(int i=0;i<8;i++){float x=w*(.1f+i*.12f)+(float)Math.sin(t*.2+i)*w*.12f;
                    float y=h*(.2f+.1f*(i%5))+(float)Math.cos(t*.32+i*2)*h*.09f;
                    float r=(26+i%4*19)*sc;
                    p.setShader(new RadialGradient(x-r*.3f,y-r*.35f,r*1.5f,
                        new int[]{argb(115,223,245,250),argb(67,71,132,159),argb(3,10,33,49)},null,Shader.TileMode.CLAMP));
                    c.drawCircle(x,y,r,p);p.setShader(null);}
                break;
            case 3: // dot matrix: scanning wave across a grid
                for(int iy=0;iy<32;iy++)for(int ix=0;ix<15;ix++){
                    float x=(ix+.5f)*w/15f,y=(iy+.5f)*h/32f;
                    float phase=(float)Math.sin(ix*.61+iy*.19-t*1.6);
                    float r=(1.1f+Math.max(0,phase)*1.6f)*sc;
                    circle(c,x,y,r,argb((int)(40+Math.max(0,phase)*105),91,238,189));}break;
            case 4: // boulder run: staggered tumbling polygon silhouettes
                for(int i=0;i<14;i++){float x=((i*77+t*(19+i%5*11))%(w+90))-45;
                    float y=(float)((i*163+t*(30+i%3*8))%(h+100))-50;
                    float r=(12+i%4*5)*sc;path.reset();for(int j=0;j<7;j++){
                        float a=j*6.28318f/7+t*.32f*(i%2==0?1:-1);
                        float px=x+(float)Math.cos(a)*r,py=y+(float)Math.sin(a)*r;
                        if(j==0)path.moveTo(px,py);else path.lineTo(px,py);}path.close();
                    p.setColor(argb(60,149,175,172));c.drawPath(path,p);}
                break;
            case 5: // tide: three independently flowing sinusoidal water surfaces
                for(int layer=0;layer<4;layer++){float base=h*(.66f+layer*.065f);
                    path.reset();path.moveTo(0,h);path.lineTo(0,base);
                    for(int x=0;x<=getWidth()+8;x+=8){float y=base+(float)Math.sin(x*.019+t*(.4f+layer*.15f)+layer*2)*15*sc;
                        path.lineTo(x,y);}path.lineTo(w,h);path.close();
                    p.setColor(argb(11+layer*8,59,193,215));c.drawPath(path,p);}break;
            case 6: // neon sign: moving circuit outlines and pulses
                for(int i=0;i<9;i++){float y=h*(i+.8f)/10f;
                    p.setStyle(Paint.Style.STROKE);p.setStrokeWidth((1+i%2)*sc);
                    p.setColor(argb((int)(60+50*Math.sin(t*1.4+i)),i%2==0?250:88, i%2==0?115:218,215));
                    path.reset();path.moveTo(0,y);path.lineTo(w*.35f,y);path.lineTo(w*.5f,y-30*sc);
                    path.lineTo(w*.68f,y+16*sc);path.lineTo(w,y+16*sc);c.drawPath(path,p);p.setStyle(Paint.Style.FILL);
                    circle(c,(float)((t*35+i*77)%w),y,3*sc,argb(150,127,243,225));}break;
            case 7: // arc reactor: rotating concentric ring segments
                float cx=w*.5f,cy=h*.55f;
                for(int j=0;j<5;j++){float radius=w*(.11f+j*.035f);
                    p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth((1.5f+j%2)*sc);
                    p.setColor(argb(55+j*7,78,220,238));
                    for(int seg=0;seg<8;seg++)c.drawArc(cx-radius,cy-radius,cx+radius,cy+radius,
                        seg*45+t*(j%2==0?27:-22),21,false,p);
                    p.setStyle(Paint.Style.FILL);}circle(c,cx,cy,w*.065f,argb(38,118,224,240));break;
            case 8: // origami: independently folding triangular planes
                for(int i=0;i<22;i++){float x=w*((i*73%100)/100f),y=h*((i*39%100)/100f);
                    float size=(13+i%6*5)*sc,fold=(float)Math.sin(t*.52+i)*size;
                    path.reset();path.moveTo(x,y-fold);path.lineTo(x+size,y+size*.5f);
                    path.lineTo(x-size,y+size*.42f);path.close();
                    p.setColor(argb(43+i%3*16,155,222,201));c.drawPath(path,p);
                    line(c,x,y-fold,x+size,y+size*.5f,argb(50,201,247,224),1*sc);}break;
            case 9: // eclipse: moving corona and orbiting dust
                float ex=w*.5f,ey=h*.38f,er=w*.24f;
                for(int j=10;j>=1;j--)circle(c,ex,ey,er*(1+j*.037f),argb(4,170,207,236));
                circle(c,ex,ey,er,argb(155,8,13,26));
                for(int i=0;i<70;i++){float a=(float)(i*2.399963+t*.08);float rr=er*(1.13f+i%6*.16f);
                    circle(c,ex+(float)Math.cos(a)*rr,ey+(float)Math.sin(a)*rr,1.2f*sc,argb(36+i%3*12,254,212,169));}break;
            default: // sleepy blob: breathing soft organic body and tiny sleeping bubbles
                float br=1f+(float)Math.sin(t*.8f)*.055f;float bx=w*.49f,by=h*.55f,rad=w*.28f*br;
                path.reset();for(int j=0;j<=80;j++){float a=j*6.283185f/80f;
                    float rr=rad*(1+(float)Math.sin(a*5+t*.32f)*.06f);
                    float x=bx+(float)Math.cos(a)*rr,y=by+(float)Math.sin(a)*rr*.8f;
                    if(j==0)path.moveTo(x,y);else path.lineTo(x,y);}path.close();
                p.setShader(new RadialGradient(bx-rad*.4f,by-rad*.3f,rad*2f,
                    new int[]{argb(100,186,167,232),argb(32,112,160,194),argb(0,17,35,56)},null,Shader.TileMode.CLAMP));
                c.drawPath(path,p);p.setShader(null);
                for(int i=0;i<9;i++){float yy=(float)((h-i*98-t*13)%h);if(yy<0)yy+=h;
                    circle(c,bx+(float)Math.sin(t*.3f+i)*rad*1.5f,yy,2.8f*sc,argb(75,198,193,255));}
                break;
        }
        p.setStyle(Paint.Style.FILL);p.setShader(null);
        if(active&&isShown()&&getWindowVisibility()==VISIBLE&&AnchorMotion.allowed(getContext()))postInvalidateDelayed(AnchorMotion.frameDelay(getContext(),34));
    }
}
