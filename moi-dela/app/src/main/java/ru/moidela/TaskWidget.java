package ru.moidela;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.*;
import java.util.*;

public class TaskWidget extends AppWidgetProvider {
 static final int[] ROWS={R.id.row0,R.id.row1,R.id.row2,R.id.row3,R.id.row4};
 static final int[] CHECKS={R.id.check0,R.id.check1,R.id.check2,R.id.check3,R.id.check4};
 static final int[] TEXTS={R.id.task0,R.id.task1,R.id.task2,R.id.task3,R.id.task4};
 static final int[][] BG={
  {R.drawable.widget_bg_0_0,R.drawable.widget_bg_0_1,R.drawable.widget_bg_0_2,R.drawable.widget_bg_0_3},
  {R.drawable.widget_bg_1_0,R.drawable.widget_bg_1_1,R.drawable.widget_bg_1_2,R.drawable.widget_bg_1_3},
  {R.drawable.widget_bg_2_0,R.drawable.widget_bg_2_1,R.drawable.widget_bg_2_2,R.drawable.widget_bg_2_3},
  {R.drawable.widget_bg_3_0,R.drawable.widget_bg_3_1,R.drawable.widget_bg_3_2,R.drawable.widget_bg_3_3}
 };
 private PendingIntent quick(Context c,String kind,String id){
  Intent i=new Intent(c,QuickVoiceActivity.class).setData(Uri.parse("moidela://"+kind+(id==null?"":"/"+Uri.encode(id)))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
  if("manual".equals(kind))i.putExtra("manual",true);if(id!=null)i.putExtra("editId",id);
  i.putExtra("category",TaskStore.prefs(c).getString("widgetCategory","Все"));
  return PendingIntent.getActivity(c,0,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 }
 @Override public void onReceive(Context c,Intent i){
  super.onReceive(c,i);
  if(Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction()))TaskStore.refresh(c);
 }
 @Override public void onAppWidgetOptionsChanged(Context c,AppWidgetManager m,int id,Bundle options){onUpdate(c,m,new int[]{id});}
 @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){
  SharedPreferences p=TaskStore.prefs(c);String category=p.getString("widgetCategory","Все");
  List<TaskStore.Task> tasks=TaskStore.visible(c,false,category);
  int color=Math.max(0,Math.min(3,p.getInt("widgetColor",0))),alpha=Math.max(0,Math.min(3,p.getInt("opacity",3)));
  int fg=color==3?0xff15243b:Color.WHITE,muted=color==3?0xff53657d:0xffbbcae0;
  int size=Math.max(14,Math.min(24,p.getInt("size",18)));
  for(int id:ids){
   RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget);
   Bundle opts=m.getAppWidgetOptions(id);
   int h=opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,250);
   int capacity=Math.max(0,Math.min(p.getInt("rows",5),Math.max(0,(h-100)/(size>=20?64:48))));
   v.setInt(R.id.widget_root,"setBackgroundResource",BG[color][alpha]);
   v.setTextViewText(R.id.title,"Все".equals(category)?"Мои дела":category);
   v.setTextViewText(R.id.count,tasks.size()+" дел");
   v.setTextColor(R.id.title,fg);v.setTextColor(R.id.count,muted);v.setTextColor(R.id.empty,muted);
   v.setViewVisibility(R.id.empty,tasks.isEmpty()?View.VISIBLE:View.GONE);
   Intent app=new Intent(c,MainActivity.class).setData(Uri.parse("moidela://main"));
   v.setOnClickPendingIntent(R.id.title,PendingIntent.getActivity(c,0,app,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
   v.setOnClickPendingIntent(R.id.mic,quick(c,"voice",null));v.setOnClickPendingIntent(R.id.add,quick(c,"manual",null));
   for(int j=0;j<5;j++){
    if(j>=tasks.size()||j>=capacity){v.setViewVisibility(ROWS[j],View.GONE);continue;}
    TaskStore.Task t=tasks.get(j);
    v.setViewVisibility(ROWS[j],View.VISIBLE);
    String marker=t.priority==2?"!  ":t.priority==1?"•  ":"";
    v.setTextViewText(TEXTS[j],marker+t.text);
    v.setTextViewTextSize(TEXTS[j],TypedValue.COMPLEX_UNIT_SP,size);
    v.setTextColor(TEXTS[j],t.priority==2?(color==3?0xffb45309:0xfffbbf83):fg);
    v.setTextColor(CHECKS[j],muted);
    Intent complete=new Intent(c,WidgetActionReceiver.class).setAction("ru.moidela.DONE")
     .setData(Uri.parse("moidela://done/"+Uri.encode(t.id))).putExtra("id",t.id);
    v.setOnClickPendingIntent(CHECKS[j],PendingIntent.getBroadcast(c,0,complete,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
    v.setOnClickPendingIntent(TEXTS[j],quick(c,"edit",t.id));
   }
   m.updateAppWidget(id,v);
  }
 }
}
