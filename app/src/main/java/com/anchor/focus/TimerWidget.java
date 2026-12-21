package com.anchor.focus;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.view.View;
import android.widget.RemoteViews;
import java.util.Locale;

/** Native widget chronometer animates under launcher control without a battery-draining loop. */
public final class TimerWidget extends AppWidgetProvider {
    public static final String ACTION_START="com.anchor.focus.TIMER_WIDGET_START";
    public static final String ACTION_TOGGLE="com.anchor.focus.TIMER_WIDGET_TOGGLE";
    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){for(int id:ids)update(c,m,id);}
    public static void refresh(Context c){AppWidgetManager m=AppWidgetManager.getInstance(c);
        for(int id:m.getAppWidgetIds(new ComponentName(c,TimerWidget.class)))update(c,m,id);
    }
    private static PendingIntent broadcast(Context c,String action,int request){
        Intent i=new Intent(c,TimerWidgetActions.class).setAction(action);
        return PendingIntent.getBroadcast(c,request,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    private static void update(Context c,AppWidgetManager m,int id){
        RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_timer);
        boolean run=TimerStore.running(c),stopwatch=TimerStore.STOPWATCH.equals(TimerStore.type(c));
        long time=stopwatch?TimerStore.elapsed(c):TimerStore.remaining(c);
        long secs=(time+(!stopwatch?999:0))/1000;
        v.setTextViewText(R.id.timer_widget_status,(run?"RUNNING":"PAUSED / READY")+(stopwatch?" · STOPWATCH":" · COUNTDOWN"));
        v.setViewVisibility(R.id.timer_widget_live,run?View.VISIBLE:View.GONE);
        v.setViewVisibility(R.id.timer_widget_static,run?View.GONE:View.VISIBLE);
        v.setTextViewText(R.id.timer_widget_static,String.format(Locale.US,"%02d:%02d",secs/60,secs%60));
        if(run){v.setChronometer(R.id.timer_widget_live,
            SystemClock.elapsedRealtime()+(stopwatch?-time:time),null,true);
            v.setChronometerCountDown(R.id.timer_widget_live,!stopwatch);}
        v.setTextViewText(R.id.timer_widget_start,run?"Ⅱ  PAUSE":"▶  START / RESUME");
        v.setOnClickPendingIntent(R.id.timer_widget_start,broadcast(c,run||stopwatch||time>0?ACTION_TOGGLE:ACTION_START,id*7+1));
        Intent open=new Intent(c,TimerActivity.class);
        v.setOnClickPendingIntent(R.id.timer_widget_open,PendingIntent.getActivity(c,id*7+2,open,
            PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
        v.setOnClickPendingIntent(R.id.timer_widget_title,PendingIntent.getActivity(c,id*7+3,open,
            PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
        m.updateAppWidget(id,v);
    }
}
