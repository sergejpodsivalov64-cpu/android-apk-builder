package ru.moidela;
import android.appwidget.*;
import android.content.*;
import java.util.Calendar;
public class CalendarWidgetActions extends BroadcastReceiver {
 static String monthKey(int id){return "calendarMonth_"+id;}
 static String dateKey(int id){return "calendarDay_"+id;}
 @Override public void onReceive(Context c,Intent i){
  int id=i.getIntExtra("widgetId",AppWidgetManager.INVALID_APPWIDGET_ID);if(id==AppWidgetManager.INVALID_APPWIDGET_ID)return;
  String action=i.getAction();SharedPreferences p=TaskStore.prefs(c);SharedPreferences.Editor e=p.edit();
  long month=p.getLong(monthKey(id),CalendarData.monthStart(System.currentTimeMillis()).getTimeInMillis());
  Calendar cal=CalendarData.monthStart(month);
  if("ru.moidela.PREV_MONTH".equals(action)||"ru.moidela.NEXT_MONTH".equals(action)){
   cal.add(Calendar.MONTH,"ru.moidela.PREV_MONTH".equals(action)?-1:1);e.putLong(monthKey(id),cal.getTimeInMillis()).putString(dateKey(id),"");
  }else if("ru.moidela.TODAY".equals(action)){
   e.putLong(monthKey(id),CalendarData.monthStart(System.currentTimeMillis()).getTimeInMillis()).putString(dateKey(id),CalendarData.key(System.currentTimeMillis()));
  }else if("ru.moidela.ALL".equals(action)){e.putString(dateKey(id),"");}
  else if("ru.moidela.DAY".equals(action)){
   String date=i.getStringExtra("day");long ms=CalendarData.date(date);if(ms==0)return;
   e.putString(dateKey(id),date).putLong(monthKey(id),CalendarData.monthStart(ms).getTimeInMillis());
  }
  e.apply();AppWidgetManager m=AppWidgetManager.getInstance(c);new TaskWidget().onUpdate(c,m,new int[]{id});
 }
}
