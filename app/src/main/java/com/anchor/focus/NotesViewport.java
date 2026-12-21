package com.anchor.focus;

import android.app.Activity;
import android.content.Context;
import android.graphics.Insets;
import android.os.Build;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;

/** IME handling scoped to the two notebook screens. */
final class NotesViewport {
    private NotesViewport() {}

    static void attach(Activity activity,View root) {
        Window window=activity.getWindow();
        if(Build.VERSION.SDK_INT<30){
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            return;
        }
        // On edge-to-edge windows the app owns these insets. Apply the larger of IME and navigation.
        window.setDecorFitsSystemWindows(false);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
        final int left=root.getPaddingLeft(),top=root.getPaddingTop(),right=root.getPaddingRight(),bottom=root.getPaddingBottom();
        root.setOnApplyWindowInsetsListener((v,insets)->{
            Insets safe=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            if(v instanceof Layout)((Layout)v).keyboard=insets.isVisible(WindowInsets.Type.ime());
            v.setPadding(left+safe.left,top+safe.top,right+safe.right,bottom+safe.bottom);
            return insets;
        });
        root.requestApplyInsets();
    }

    interface CompactLayout { void apply(boolean compact); }

    /** Reserve a line for the focused editor before Android lays out the shorter IME viewport. */
    static final class Layout extends LinearLayout {
        private int preferredContentHeight;
        private boolean keyboard,compact;
        private View lastFocus;
        private CompactLayout adapt;
        Layout(Context c){super(c);setOrientation(VERTICAL);}
        void fitEditor(int height,CompactLayout callback){preferredContentHeight=height;adapt=callback;}
        @Override protected void onMeasure(int widthSpec,int heightSpec){
            if(adapt!=null){
                if(Build.VERSION.SDK_INT<30 && getRootWindowInsets()!=null){
                    android.graphics.Rect frame=new android.graphics.Rect();
                    getWindowVisibleDisplayFrame(frame);
                    keyboard=getRootView().getHeight()-frame.bottom>getRootWindowInsets().getStableInsetBottom();
                }
                int height=MeasureSpec.getSize(heightSpec)-getPaddingTop()-getPaddingBottom();
                boolean small=keyboard && height<preferredContentHeight;
                View focus=findFocus();
                if(small!=compact || (small && focus!=lastFocus)){
                    compact=small;lastFocus=focus;adapt.apply(small);
                }
            }
            super.onMeasure(widthSpec,heightSpec);
        }
    }
    static void show(boolean visible,View... views){
        for(View v:views)v.setVisibility(visible?View.VISIBLE:View.GONE);
    }

    static final class Editor extends EditText {
        private boolean scheduled;
        private final Runnable reveal=()->{
            scheduled=false;
            if(isFocused() && getLayout()!=null && getSelectionEnd()>=0)bringPointIntoView(getSelectionEnd());
        };
        Editor(Context c){ super(c); }
        private void followSelection(){
            if(reveal!=null && isFocused() && !scheduled){ scheduled=true;postOnAnimation(reveal); }
        }
        @Override protected void onSelectionChanged(int start,int end){super.onSelectionChanged(start,end);followSelection();}
        @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){super.onSizeChanged(w,h,oldW,oldH);followSelection();}
        @Override protected void onDetachedFromWindow(){removeCallbacks(reveal);scheduled=false;super.onDetachedFromWindow();}
    }
}
