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
 static final int[] WEEKS={R.id.week0,R.id.week1,R.id.week2,R.id.week3,R.id.week4,R.id.week5};
 static final int[] WEEKDAYS={R.id.wd0,R.id.wd1,R.id.wd2,R.id.wd3,R.id.wd4,R.id.wd5,R.id.wd6};
 static final int[] DAYS={R.id.day0,R.id.day1,R.id.day2,R.id.day3,R.id.day4,R.id.day5,R.id.day6,
  R.id.day7,R.id.day8,R.id.day9,R.id.day10,R.id.day11,R.id.day12,R.id.day13,R.id.day14,R.id.day15,R.id.day16,R.id.day17,R.id.day18,R.id.day19,R.id.day20,
  R.id.day21,R.id.day22,R.id.day23,R.id.day24,R.id.day25,R.id.day26,R.id.day27,R.id.day28,R.id.day29,R.id.day30,R.id.day31,R.id.day32,R.id.day33,R.id.day34,R.id.day35,R.id.day36,R.id.day37,R.id.day38,R.id.day39,R.id.day40,R.id.day41};
 static final int[][] BG={
  {R.drawable.widget_bg_0_0,R.drawable.widget_bg_0_1,R.drawable.widget_bg_0_2,R.drawable.widget_bg_0_3},
  {R.drawable.widget_bg_1_0,R.drawable.widget_bg_1_1,R.drawable.widget_bg_1_2,R.drawable.widget_bg_1_3},
  {R.drawable.widget_bg_2_0,R.drawable.widget_bg_2_1,R.drawable.widget_bg_2_2,R.drawable.widget_bg_2_3},
  {R.drawable.widget_bg_3_0,R.drawable.widget_bg_3_1,R.drawable.widget_bg_3_2,R.drawable.widget_bg_3_3}
 };
 static ArrayList<TaskStore.Task> tasksForDay(List<TaskStore.Task> allTasks,String chosen,long now){
  ArrayList<TaskStore.Task> tasks=new ArrayList<>();
  for(TaskStore.Task t:allTasks)if(chosen.isEmpty()?TaskStore.activeOn(t,now):!t.done&&t.due>0&&chosen.equals(CalendarData.key(t.due)))tasks.add(t);
  return tasks;
 }
 private PendingIntent quick(Context c,String kind,String taskId,String date,int wid){
  Intent i=new Intent(c,"voice".equals(kind)?VoiceInputActivity.class:QuickVoiceActivity.class).setData(Uri.parse("moidela://"+kind+"/"+wid+"/"+(taskId==null?"-":Uri.encode(taskId))+"/"+(date==null?"-":date))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
  if("voice".equals(kind))i.putExtra("autoDictate",true);if("manual".equals(kind))i.putExtra("manual",true);if(taskId!=null)i.putExtra("editId",taskId);
  if(date!=null&&!date.isEmpty())i.putExtra("selectedDay",date);
  if("events".equals(kind))i.putExtra("showDay",true);
  i.putExtra("category",TaskStore.prefs(c).getString("widgetCategory","Все"));
  return PendingIntent.getActivity(c,0,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 }
 private PendingIntent action(Context c,String type,int id,String date){
  Intent i=new Intent(c,CalendarWidgetActions.class).setAction("ru.moidela."+type).setData(Uri.parse("moidela://calendar/"+id+"/"+type+"/"+(date==null?"-":date))).putExtra("widgetId",id);
  if(date!=null)i.putExtra("day",date);
  return PendingIntent.getBroadcast(c,0,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 }
 @Override public void onReceive(Context c,Intent i){
  super.onReceive(c,i);String a=i.getAction();
  if(Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)||Intent.ACTION_DATE_CHANGED.equals(a)||Intent.ACTION_TIMEZONE_CHANGED.equals(a)||Intent.ACTION_TIME_CHANGED.equals(a))TaskStore.refresh(c);
 }
 @Override public void onDeleted(Context c,int[] ids){
  SharedPreferences.Editor e=TaskStore.prefs(c).edit();for(int id:ids)e.remove(CalendarWidgetActions.monthKey(id)).remove(CalendarWidgetActions.dateKey(id));e.apply();
 }
 @Override public void onAppWidgetOptionsChanged(Context c,AppWidgetManager m,int id,Bundle options){onUpdate(c,m,new int[]{id});}
 @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){
  SharedPreferences p=TaskStore.prefs(c);String category=p.getString("widgetCategory","Все");
  List<TaskStore.Task> allTasks=TaskStore.visible(c,false,category);
  int color=Math.max(0,Math.min(3,p.getInt("widgetColor",0))),alpha=Math.max(0,Math.min(3,p.getInt("opacity",3)));
  int fg=color==3?0xff15243b:Color.WHITE,muted=color==3?0xff53657d:0xffbbcae0,marked=color==3?0xff2759be:0xff96c2ff;
  int size=Math.max(14,Math.min(24,p.getInt("size",18)));
  long now=System.currentTimeMillis();String today=CalendarData.key(now);
  HashSet<String> dueDays=new HashSet<>();for(TaskStore.Task t:allTasks)if(t.due>0)dueDays.add(CalendarData.key(t.due));
  for(int id:ids){
   RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget);
   Bundle opts=m.getAppWidgetOptions(id);int h=opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,420);
   boolean compact=h<320;String chosen=p.getString(CalendarWidgetActions.dateKey(id),"");
   long month=p.getLong(CalendarWidgetActions.monthKey(id),CalendarData.monthStart(System.currentTimeMillis()).getTimeInMillis());
   Calendar first=CalendarData.monthStart(month);int displayedMonth=first.get(Calendar.MONTH);
   Calendar grid=CalendarData.weekStart(first);
   int offset=(first.get(Calendar.DAY_OF_WEEK)+5)%7;int weeks=(offset+first.getActualMaximum(Calendar.DAY_OF_MONTH)+6)/7;
   int calendarTarget=compact?104:Math.round(h*0.66f);int cellHeight=compact?34:Math.max(28,Math.min(56,(calendarTarget-62)/weeks));
   if(compact){
    long selected=CalendarData.date(chosen);
    if(selected!=0&&CalendarData.monthStart(selected).getTimeInMillis()==first.getTimeInMillis())grid=CalendarData.weekStart(CalendarData.day(selected));
    else if(CalendarData.monthStart(System.currentTimeMillis()).getTimeInMillis()==first.getTimeInMillis())grid=CalendarData.weekStart(CalendarData.day(System.currentTimeMillis()));
   }
   Calendar end=(Calendar)grid.clone();end.add(Calendar.DATE,compact?7:weeks*7);
   Map<String,List<CalendarData.Event>> events=CalendarData.events(c,grid.getTimeInMillis(),end.getTimeInMillis());
   v.setInt(R.id.widget_root,"setBackgroundResource",BG[color][alpha]);
   v.setTextViewText(R.id.month_title,CalendarData.month(month));v.setTextColor(R.id.month_title,fg);
   v.setTextColor(R.id.prev_month,fg);v.setTextColor(R.id.next_month,fg);v.setTextColor(R.id.today,muted);
   v.setOnClickPendingIntent(R.id.prev_month,action(c,"PREV_MONTH",id,null));v.setOnClickPendingIntent(R.id.next_month,action(c,"NEXT_MONTH",id,null));v.setOnClickPendingIntent(R.id.today,action(c,"TODAY",id,null));
   for(int wd:WEEKDAYS)v.setTextColor(wd,muted);
   for(int w=0;w<WEEKS.length;w++){
    v.setViewVisibility(WEEKS[w],w>=(compact?1:weeks)?View.GONE:View.VISIBLE);
    if(android.os.Build.VERSION.SDK_INT>=31)v.setViewLayoutHeight(WEEKS[w],cellHeight,TypedValue.COMPLEX_UNIT_DIP);
   }
   Calendar d=(Calendar)grid.clone();
   for(int j=0;j<(compact?7:weeks*7);j++){
    String key=CalendarData.key(d.getTimeInMillis());boolean selected=key.equals(chosen),isToday=key.equals(today),dot=dueDays.contains(key)||events.containsKey(key),same=d.get(Calendar.MONTH)==displayedMonth;
    v.setTextViewText(DAYS[j],""+d.get(Calendar.DAY_OF_MONTH)+(dot?"·":""));
    v.setTextViewTextSize(DAYS[j],TypedValue.COMPLEX_UNIT_SP,cellHeight>=43?19:cellHeight>=34?17:15);
    v.setTextColor(DAYS[j],selected?Color.WHITE:!same?muted:dot?marked:fg);
    v.setInt(DAYS[j],"setBackgroundResource",selected?R.drawable.calendar_selected:isToday?R.drawable.calendar_today:0);
    v.setOnClickPendingIntent(DAYS[j],action(c,"DAY",id,key));d.add(Calendar.DATE,1);
   }
   ArrayList<TaskStore.Task> tasks=tasksForDay(allTasks,chosen,now);
   long selectedMs=CalendarData.date(chosen);v.setTextViewText(R.id.title,chosen.isEmpty()?("Все".equals(category)?"Мои дела":category):CalendarData.label(selectedMs));
   v.setTextViewText(R.id.count,tasks.size()+" дел");v.setTextColor(R.id.title,fg);v.setTextColor(R.id.count,muted);v.setTextColor(R.id.empty,muted);v.setTextColor(R.id.all_tasks,marked);
   v.setViewVisibility(R.id.all_tasks,chosen.isEmpty()?View.GONE:View.VISIBLE);
   v.setOnClickPendingIntent(R.id.all_tasks,action(c,"ALL",id,null));
   List<CalendarData.Event> onDay=events.get(chosen);boolean hasEvents=onDay!=null&&!onDay.isEmpty();
   v.setViewVisibility(R.id.cal_events,hasEvents?View.VISIBLE:View.GONE);v.setTextColor(R.id.cal_events,muted);
   if(hasEvents){String info="Календарь: "+onDay.get(0).label();if(onDay.size()>1)info+="  +"+(onDay.size()-1);v.setTextViewText(R.id.cal_events,info);v.setOnClickPendingIntent(R.id.cal_events,quick(c,"events",null,chosen,id));}
   // Preserve the month display and input buttons on smaller launcher grids.
   int baseline=62+cellHeight*(compact?1:weeks)+105+(hasEvents?26:0),rowHeight=size>=20?54:40;
   int capacity=Math.max(0,Math.min(p.getInt("rows",5),Math.max(1,(h-baseline)/rowHeight)));
   v.setViewVisibility(R.id.empty,tasks.isEmpty()?View.VISIBLE:View.GONE);
   v.setTextViewText(R.id.empty,chosen.isEmpty()?"Нет активных задач":"Нет дел на эту дату");
   Intent app=new Intent(c,MainActivity.class).setData(Uri.parse("moidela://main"));
   v.setOnClickPendingIntent(R.id.title,PendingIntent.getActivity(c,0,app,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
   v.setOnClickPendingIntent(R.id.mic,quick(c,"voice",null,chosen,id));v.setOnClickPendingIntent(R.id.shopping,PendingIntent.getActivity(c,id,new Intent(c,ShoppingActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
   v.setOnClickPendingIntent(R.id.add,quick(c,"manual",null,chosen,id));
   for(int j=0;j<5;j++){
    if(j>=tasks.size()||j>=capacity){v.setViewVisibility(ROWS[j],View.GONE);continue;}
    TaskStore.Task t=tasks.get(j);v.setViewVisibility(ROWS[j],View.VISIBLE);
    String marker=t.priority==2?"!  ":t.priority==1?"•  ":"";String time=t.due>0?(chosen.isEmpty()?CalendarData.label(t.due)+" · ":CalendarData.time(t.due)+" · "):"";
    v.setTextViewText(TEXTS[j],marker+(t.repeat!=0?"↻ ":"")+(t.place!=null?"📍 ":"")+time+t.text+(t.subtasks.isEmpty()?"":"  "+t.subDone()+"/"+t.subtasks.size()));v.setTextViewTextSize(TEXTS[j],TypedValue.COMPLEX_UNIT_SP,size);
    v.setTextColor(TEXTS[j],t.priority==2?(color==3?0xffb45309:0xfffbbf83):fg);v.setTextColor(CHECKS[j],muted);
    boolean future=TaskStore.futureRepeat(t,now);
    v.setTextViewText(CHECKS[j],future?"›":"□");
    v.setContentDescription(CHECKS[j],future?"Редактировать повторное дело":"Отметить выполненным");
    if(future)v.setOnClickPendingIntent(CHECKS[j],quick(c,"edit",t.id,chosen,id));
    else{
     // Include the occurrence in the identity so an old launcher row cannot finish a later one.
     Intent complete=new Intent(c,WidgetActionReceiver.class).setAction("ru.moidela.DONE").setData(Uri.parse("moidela://done/"+Uri.encode(t.id)+"/"+t.due)).putExtra("id",t.id).putExtra("due",t.due);
     v.setOnClickPendingIntent(CHECKS[j],PendingIntent.getBroadcast(c,0,complete,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
    }
    v.setOnClickPendingIntent(TEXTS[j],quick(c,"edit",t.id,chosen,id));
   }
   m.updateAppWidget(id,v);
  }
 }
}
