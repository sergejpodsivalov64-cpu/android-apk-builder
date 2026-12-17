package ru.moidela;

import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import java.text.SimpleDateFormat;
import java.util.*;

final class CalendarData {
 static final Locale RU=new Locale("ru","RU");
 static boolean enabled(Context c){return TaskStore.prefs(c).getBoolean("systemCalendar",false)&&c.checkSelfPermission(android.Manifest.permission.READ_CALENDAR)==PackageManager.PERMISSION_GRANTED;}
 static Calendar day(long ms){Calendar c=Calendar.getInstance();c.setTimeInMillis(ms);c.set(Calendar.HOUR_OF_DAY,0);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);return c;}
 static String key(long ms){return new SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).format(new Date(ms));}
 static long date(String key){try{SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd",Locale.ROOT);f.setLenient(false);return f.parse(key).getTime();}catch(Exception e){return 0;}}
 static String label(long ms){return new SimpleDateFormat("d MMMM",RU).format(new Date(ms));}
 static String month(long ms){String s=new SimpleDateFormat("LLLL yyyy",RU).format(new Date(ms));return s.substring(0,1).toUpperCase(RU)+s.substring(1);}
 static String time(long ms){return new SimpleDateFormat("HH:mm",RU).format(new Date(ms));}
 static Calendar monthStart(long ms){Calendar c=day(ms);c.set(Calendar.DAY_OF_MONTH,1);return c;}
 static Calendar weekStart(Calendar date){Calendar c=(Calendar)date.clone();int offset=(c.get(Calendar.DAY_OF_WEEK)+5)%7;c.add(Calendar.DATE,-offset);return c;}
 public static class Event {
  String title;long start;boolean allDay;
  Event(String title,long start,boolean allDay){this.title=title==null||title.trim().isEmpty()?"Событие":title;this.start=start;this.allDay=allDay;}
  String label(){return (allDay?"Весь день":time(start))+" · "+title;}
 }
 static Map<String,List<Event>> events(Context c,long from,long until){
  Map<String,List<Event>> map=new HashMap<>();if(!enabled(c))return map;
  Uri.Builder builder=CalendarContract.Instances.CONTENT_URI.buildUpon();ContentUris.appendId(builder,from-86400000L);ContentUris.appendId(builder,until+86400000L);
  String[] projection={CalendarContract.Instances.TITLE,CalendarContract.Instances.BEGIN,CalendarContract.Instances.END,CalendarContract.Instances.ALL_DAY};
  try(Cursor cur=c.getContentResolver().query(builder.build(),projection,null,null,CalendarContract.Instances.BEGIN+" ASC")){
   if(cur==null)return map;int records=0;
   while(cur.moveToNext()&&records++<500){
    String title=cur.getString(0);long begin=cur.getLong(1),end=cur.getLong(2);boolean all=cur.getInt(3)==1;
    Calendar start=day(begin),last=day(Math.max(begin,end-1));
    if(all){
     Calendar utc=Calendar.getInstance(TimeZone.getTimeZone("UTC"));utc.setTimeInMillis(begin);
     start=day(System.currentTimeMillis());start.set(utc.get(Calendar.YEAR),utc.get(Calendar.MONTH),utc.get(Calendar.DAY_OF_MONTH));
     utc.setTimeInMillis(Math.max(begin,end-1));last=day(System.currentTimeMillis());last.set(utc.get(Calendar.YEAR),utc.get(Calendar.MONTH),utc.get(Calendar.DAY_OF_MONTH));
    }
    if(start.getTimeInMillis()<from)start=day(from);
    int days=0;while(start.getTimeInMillis()<=last.getTimeInMillis()&&start.getTimeInMillis()<until&&days++<50){
     String k=key(start.getTimeInMillis());List<Event> list=map.computeIfAbsent(k,z->new ArrayList<>());if(list.size()<20)list.add(new Event(title,begin,all));start.add(Calendar.DATE,1);
    }
   }
  }catch(Exception ignored){}
  return map;
 }
}
