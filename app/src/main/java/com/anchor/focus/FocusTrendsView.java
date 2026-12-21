package com.anchor.focus;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** Data-first chart with a readable hour axis, one selected day and missing-data markers. */
final class FocusTrendsView extends View {
    interface Selection {void changed(int day);}
    private final int[] values, secondary;
    private final String[] labels;
    private final int accent;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private float reveal=1f;
    private int selected=6;
    private final Selection listener;
    private ValueAnimator animator;
    FocusTrendsView(Context ctx,int[] values,int[] secondary,String[] labels,int accent,int selected,boolean animate,Selection listener){
        super(ctx);this.values=values.clone();this.secondary=secondary==null?null:secondary.clone();this.labels=labels.clone();this.accent=accent;this.selected=selected;this.listener=listener;
        setContentDescription("Weekly time chart. Tap a day to see its duration.");setClickable(true);
        if(animate){reveal=0f;animator=ValueAnimator.ofFloat(0f,1f);animator.setDuration(620);animator.setInterpolator(new DecelerateInterpolator());animator.addUpdateListener(a->{reveal=(float)a.getAnimatedValue();invalidate();});}
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();if(animator!=null)animator.start();}
    @Override protected void onDetachedFromWindow(){if(animator!=null)animator.cancel();super.onDetachedFromWindow();}
    private float dp(float v){return v*getResources().getDisplayMetrics().density;}
    @Override protected void onMeasure(int w,int h){setMeasuredDimension(MeasureSpec.getSize(w),Math.round(dp(220)));}
    private float left(){return dp(34);}
    private float right(){return getWidth()-dp(6);}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);float left=left(),right=right(),top=dp(27),bottom=getHeight()-dp(31);if(right<=left||bottom<=top)return;
        int max=0;for(int i=0;i<values.length;i++)max=Math.max(max,values[i]+(secondary==null?0:Math.max(0,secondary[i])));
        int step=30;for(int x:new int[]{30,60,120,180,240,360,480,720,1440}){step=x;if(max<=4*x)break;}
        int scale=step*4;float span=(right-left)/values.length,bw=Math.min(dp(32),span*.57f);
        p.setTypeface(Typeface.create("sans-serif-medium",0));p.setTextSize(dp(10));p.setStrokeWidth(dp(1));
        for(int j=0;j<=4;j++){float y=bottom-(bottom-top)*j/4f;p.setColor(0x284F777A);c.drawLine(left,y,right,y,p);p.setColor(0xFFA0B5B9);p.setTextAlign(Paint.Align.RIGHT);c.drawText(DurationLabel.chart((long)j*step),left-dp(6),y+dp(3),p);}
        for(int i=0;i<values.length;i++){
            float cx=left+span*(i+.5f);if(i==selected){p.setColor(0x1859C9B5);c.drawRoundRect(new RectF(cx-span*.47f,top-dp(11),cx+span*.47f,bottom+dp(5)),dp(10),dp(10),p);}
            int a=values[i],b=secondary==null?0:Math.max(0,secondary[i]);float ha=(bottom-top)*Math.max(0,a)/(float)scale*reveal,hb=(bottom-top)*b/(float)scale*reveal;
            float y=bottom-ha-hb;
            if(a<0){p.setColor(0xFF81969D);p.setTextAlign(Paint.Align.CENTER);c.drawText("—",cx,bottom-dp(5),p);}
            else if(a+b==0){p.setColor(accent);c.drawCircle(cx,bottom-dp(2),dp(2),p);}
            else{
                if(ha>0){p.setColor(accent);c.drawRoundRect(new RectF(cx-bw/2,bottom-ha,cx+bw/2,bottom),dp(5),dp(5),p);}
                if(hb>0){p.setColor(0xFFF1BD86);c.drawRoundRect(new RectF(cx-bw/2,y,cx+bw/2,bottom-ha),dp(5),dp(5),p);}
                if(i==selected&&reveal>.95f){p.setTextSize(dp(11));p.setTextAlign(Paint.Align.CENTER);p.setColor(0xFFEAF6EF);String value=DurationLabel.chart(values[i]);if(secondary!=null)value=DurationLabel.chart(a+b);c.drawText(value,cx,Math.max(dp(12),y-dp(6)),p);p.setTextSize(dp(10));}
            }
            p.setColor(i==selected?0xFFEAF6EF:0xFFA0B5B9);p.setTextAlign(Paint.Align.CENTER);c.drawText(labels[i],cx,getHeight()-dp(10),p);
        }
    }
    @Override public boolean onTouchEvent(MotionEvent e){if(e.getAction()==MotionEvent.ACTION_DOWN)return true;if(e.getAction()==MotionEvent.ACTION_UP){int i=Math.max(0,Math.min(values.length-1,(int)((e.getX()-left())/(right()-left())*values.length)));selected=i;invalidate();if(listener!=null)listener.changed(i);performClick();return true;}return true;}
    @Override public boolean performClick(){super.performClick();return true;}
}
