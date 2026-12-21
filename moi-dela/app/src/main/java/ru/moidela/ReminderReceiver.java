package ru.moidela;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;

public class ReminderReceiver extends BroadcastReceiver {
 static final String REMIND="ru.moidela.REMIND",STOP="ru.moidela.ALARM_STOP",DONE="ru.moidela.ALARM_DONE",SNOOZE="ru.moidela.ALARM_SNOOZE";
 static void channel(Context c){AlarmSoundService.channel(c);}
 static boolean allowed(Context c){
  return (Build.VERSION.SDK_INT<33||c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED)
   && c.getSystemService(NotificationManager.class).areNotificationsEnabled();
 }
 private static PendingIntent alarm(Context c,String id){
  Intent i=new Intent(c,ReminderReceiver.class).setAction(REMIND).setData(Uri.parse("moidela://reminder/"+Uri.encode(id))).putExtra("id",id);
  return PendingIntent.getBroadcast(c,0,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 }
 static void cancel(Context c,String id){if(id==null)return;c.getSystemService(AlarmManager.class).cancel(alarm(c,id));c.getSystemService(NotificationManager.class).cancel(id,1);AlarmSoundService.dismiss(c,id);PlaceReminder.cancel(c,id);}
 static void schedule(Context c,TaskStore.Task t){
  AlarmManager am=c.getSystemService(AlarmManager.class);
  if(t.place!=null&&!t.done&&!t.notified){am.cancel(alarm(c,t.id));if(!AlarmSoundService.active(t.id))PlaceReminder.sync(c,t);return;}
  PlaceReminder.cancel(c,t.id);
  if(t.done||t.due==0){cancel(c,t.id);return;}
  if(t.notified){cancel(c,t.id);return;}
  if(AlarmSoundService.active(t.id)&&t.due<=System.currentTimeMillis()+1000)return;
  am.cancel(alarm(c,t.id));AlarmSoundService.dismiss(c,t.id);c.getSystemService(NotificationManager.class).cancel(t.id,1);
  long when=Math.max(System.currentTimeMillis()+1000,t.due);
  try{
   if(Build.VERSION.SDK_INT<31||am.canScheduleExactAlarms())am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,alarm(c,t.id));
   else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,alarm(c,t.id));
  }catch(SecurityException e){am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,alarm(c,t.id));}
 }
 static void reschedule(Context c){for(TaskStore.Task t:TaskStore.load(c))schedule(c,t);}
 static void decide(Context c,String id,String a){
  if(id==null)return;cancel(c,id);
  if(AlarmSoundService.TEST.equals(id))return;
  TaskStore.Task t=TaskStore.get(c,id);if(t==null||t.done)return;
  if(DONE.equals(a))TaskStore.complete(c,id,true);
  else if(SNOOZE.equals(a)){t.place=null;t.due=System.currentTimeMillis()+600000;t.notified=false;TaskStore.put(c,t);}
  else TaskStore.delivered(c,id);
 }
 @Override public void onReceive(Context c,Intent intent){
  String a=intent.getAction(),id=intent.getStringExtra("id");
  if(STOP.equals(a)||DONE.equals(a)||SNOOZE.equals(a)){decide(c,id,a);return;}
  if(!REMIND.equals(a)){reschedule(c);TaskStore.refresh(c);return;}
  TaskStore.Task t=TaskStore.get(c,id);if(t==null||t.done||t.due==0||t.notified)return;
  if(t.due>System.currentTimeMillis()+1000){schedule(c,t);return;}
  if(t.repeat!=RepeatRule.NONE)TaskStore.refresh(c);
  ring(c,t);
 }
 static void ring(Context c,TaskStore.Task t){
  if(AlarmSoundService.active(t.id))return;
  channel(c);if(!allowed(c)){if(t.place!=null)PlaceReminder.cancel(c,t.id);return;}
  try{AlarmSoundService.start(c,t.id,t.text+(t.place!=null?" · "+t.place.label:""));}
  catch(RuntimeException e){
   Notification n=AlarmSoundService.fallback(c,t.id,t.text);
   try{c.getSystemService(NotificationManager.class).notify(t.id,1,n);TaskStore.delivered(c,t.id);PlaceReminder.cancel(c,t.id);}catch(SecurityException ignored){}
  }
 }
}
