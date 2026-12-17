package ru.moidela;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;

public class ReminderReceiver extends BroadcastReceiver {
 private static final String CHANNEL="task_reminders";
 static void channel(Context c){
  NotificationManager n=c.getSystemService(NotificationManager.class);
  n.createNotificationChannel(new NotificationChannel(CHANNEL,"Напоминания о делах",NotificationManager.IMPORTANCE_HIGH));
 }
 static boolean allowed(Context c){
  return (Build.VERSION.SDK_INT<33||c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED)
   && c.getSystemService(NotificationManager.class).areNotificationsEnabled();
 }
 private static PendingIntent alarm(Context c,String id){
  Intent i=new Intent(c,ReminderReceiver.class).setAction("ru.moidela.REMIND").setData(Uri.parse("moidela://reminder/"+Uri.encode(id))).putExtra("id",id);
  return PendingIntent.getBroadcast(c,0,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 }
 static void cancel(Context c,String id){c.getSystemService(AlarmManager.class).cancel(alarm(c,id));c.getSystemService(NotificationManager.class).cancel(id,1);}
 static void schedule(Context c,TaskStore.Task t){
  AlarmManager am=c.getSystemService(AlarmManager.class);
  am.cancel(alarm(c,t.id));
  if(t.done||t.due==0){c.getSystemService(NotificationManager.class).cancel(t.id,1);return;}
  if(t.notified)return;
  c.getSystemService(NotificationManager.class).cancel(t.id,1);
  long when=Math.max(System.currentTimeMillis()+1000,t.due);
  try{
   if(Build.VERSION.SDK_INT<31||am.canScheduleExactAlarms())am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,alarm(c,t.id));
   else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,alarm(c,t.id));
  }catch(SecurityException e){am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,alarm(c,t.id));}
 }
 static void reschedule(Context c){for(TaskStore.Task t:TaskStore.load(c))schedule(c,t);}
 @Override public void onReceive(Context c,Intent intent){
  if(!"ru.moidela.REMIND".equals(intent.getAction())){reschedule(c);TaskStore.refresh(c);return;}
  TaskStore.Task t=TaskStore.get(c,intent.getStringExtra("id"));if(t==null||t.done||t.due==0||t.notified)return;
  if(t.due>System.currentTimeMillis()+1000){schedule(c,t);return;}
  channel(c);if(!allowed(c))return;
  Intent open=new Intent(c,QuickVoiceActivity.class).setData(Uri.parse("moidela://edit/"+Uri.encode(t.id))).putExtra("editId",t.id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
  PendingIntent pi=PendingIntent.getActivity(c,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  Notification.Builder b=new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_reminder).setContentTitle("Мои дела")
   .setContentText(t.text).setStyle(new Notification.BigTextStyle().bigText(t.text)).setContentIntent(pi).setAutoCancel(true).setCategory(Notification.CATEGORY_REMINDER);
  try{c.getSystemService(NotificationManager.class).notify(t.id,1,b.build());TaskStore.delivered(c,t.id);}catch(SecurityException ignored){}
 }
}
