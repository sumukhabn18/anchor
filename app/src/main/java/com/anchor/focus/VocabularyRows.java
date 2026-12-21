package com.anchor.focus;

import android.content.Context;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CursorAdapter;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/** Recycled cards bind their actions to the current entry, even after a search or scroll. */
final class VocabularyRows extends CursorAdapter {
    interface Actions {
        void menu(VocabularyStore.Entry entry);
        void retry(VocabularyStore.Entry entry);
        void context(VocabularyStore.Entry entry);
    }
    private final Actions actions;
    private String newEntry="";
    VocabularyRows(Context c,Actions actions){ super(c,null,0);this.actions=actions; }
    private String highlighted="";
    private long highlightUntil;
    void highlight(String id){
        highlighted=id;highlightUntil=android.os.SystemClock.uptimeMillis()+2000;notifyDataSetChanged();
    }
    void animateEntry(String id){newEntry=id;}
    @Override public View newView(Context c,Cursor cursor,ViewGroup parent){return new Row(c,actions);}
    @Override public void bindView(View view,Context context,Cursor cursor){
        VocabularyStore.Entry e=VocabularyStore.readEntry(cursor);
        Row row=(Row)view;
        row.bind(e,cursor.getPosition()+1);
        if(row.glow!=null)row.glow.cancel();
        GradientDrawable background=(GradientDrawable)row.getChildAt(0).getBackground();
        background.setColor(0xFF193630);
        long remaining=highlightUntil-android.os.SystemClock.uptimeMillis();
        if(e.id.equals(highlighted) && remaining>0){
            row.glow=android.animation.ValueAnimator.ofArgb(0xFF446E55,0xFF193630);
            row.glow.setDuration(remaining);
            row.glow.addUpdateListener(a->background.setColor((int)a.getAnimatedValue()));
            row.glow.start();
        }
        if(e.id.equals(newEntry)){
            newEntry="";
            if(android.animation.ValueAnimator.areAnimatorsEnabled()){
                row.setAlpha(.45f);row.setTranslationY(row.dp(4));
                row.animate().alpha(1f).translationY(0).setDuration(150).start();
            }
        }
    }

    private static final class Row extends LinearLayout{
        final TextView term,meaning,usage,note,example,source,action;
        android.animation.ValueAnimator glow;
        final ProgressBar progress;
        VocabularyStore.Entry bound;
        int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
        GradientDrawable rounded(int color,int radius){
            GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;
        }
        TextView label(LinearLayout parent,int size,int color,int top){
            TextView t=new TextView(getContext());t.setTextSize(size);t.setTextColor(color);
            t.setIncludeFontPadding(false);
            LayoutParams lp=new LayoutParams(-1,-2);lp.topMargin=dp(top);parent.addView(t,lp);return t;
        }
        Row(Context c,Actions actions){
            super(c);setOrientation(VERTICAL);setPadding(dp(2),dp(4),dp(2),dp(4));
            LinearLayout card=new LinearLayout(c);card.setOrientation(VERTICAL);
            card.setPadding(dp(15),dp(13),dp(15),dp(13));card.setBackground(rounded(0xFF193630,14));addView(card);
            LinearLayout heading=new LinearLayout(c);heading.setGravity(Gravity.CENTER_VERTICAL);card.addView(heading);
            term=new TextView(c);term.setTextSize(17);term.setTextColor(0xFFF0F7F3);term.setTypeface(null,Typeface.BOLD);
            heading.addView(term,new LayoutParams(0,-2,1));
            progress=new ProgressBar(c,null,android.R.attr.progressBarStyleSmall);
            progress.setIndeterminateTintList(ColorStateList.valueOf(0xFF9BEFBC));heading.addView(progress,new LayoutParams(dp(18),dp(18)));
            usage=label(card,13,0xFFBCD2C7,6);usage.setTypeface(null,Typeface.ITALIC);
            meaning=label(card,16,0xFFC3F2D4,7);meaning.setLineSpacing(dp(2),1.02f);
            note=label(card,14,0xFFCBDED4,6);
            example=label(card,14,0xFFB2C9BE,6);example.setTypeface(null,Typeface.ITALIC);
            source=label(card,11,0xFF9CBCAF,9);
            action=new TextView(c);action.setTextSize(14);action.setTextColor(0xFFACF3CA);
            action.setGravity(Gravity.CENTER);action.setMinHeight(dp(44));action.setPadding(dp(14),0,dp(14),0);
            action.setBackground(rounded(0xFF26483E,10));LayoutParams ap=new LayoutParams(-2,-2);ap.topMargin=dp(8);card.addView(action,ap);
            card.setOnLongClickListener(v->{actions.menu(bound);return true;});
            action.setOnClickListener(v->{if("needs_context".equals(bound.status))actions.context(bound);else actions.retry(bound);});
        }
        void optional(TextView t,String value){t.setText(value);t.setVisibility(value.isEmpty()?GONE:VISIBLE);}
        void bind(VocabularyStore.Entry e,int index){
            animate().cancel();setAlpha(1);setTranslationY(0);bound=e;
            boolean pending="pending".equals(e.status)||VocabularyStore.FREE_PENDING.equals(e.status);
            boolean needs="needs_context".equals(e.status), failed="unknown".equals(e.status);
            term.setText(index+".  "+e.term);
            progress.setVisibility(pending?VISIBLE:GONE);
            meaning.setText(pending?"Finding a meaning…":e.meaning);
            meaning.setTextColor(pending||failed||needs?0xFFD0DFD8:0xFFC3F2D4);
            optional(usage,e.usage.isEmpty()?"":"“"+e.usage+"”");
            optional(note,e.context);
            optional(example,e.example.isEmpty()?"":"Example: "+e.example);
            String[] origin=e.source.split("\\n",2);
            String credit=origin[0];
            String caption=e.tone.isEmpty()?credit:credit.isEmpty()?e.tone:e.tone+" · "+credit;
            optional(source,caption);
            source.setMovementMethod(null);
            if(origin.length==2 && origin[1].startsWith("https://")){
                android.text.SpannableString link=new android.text.SpannableString(caption);
                link.setSpan(new android.text.style.URLSpan(origin[1]),caption.length()-credit.length(),caption.length(),0);
                source.setText(link);source.setLinkTextColor(0xFF9CBCAF);
                source.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
            }
            action.setVisibility(needs||failed?VISIBLE:GONE);
            action.setText(needs?"Add context":"Retry");
            action.setContentDescription((needs?"Add a sentence for ":"Retry definition for ")+e.term);
        }
    }
}
