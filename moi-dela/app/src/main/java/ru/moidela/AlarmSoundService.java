package ru.moidela;

import android.app.*;
import android.content.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import java.util.*;

public class AlarmSoundService extends Service {
 static final String CHANNEL="audible_reminders_v6", FALLBACK_CHANNEL="reminder_fallback_v6", TEST="__test__";
 static final int NOTICE=6150;
 private static AlarmSoundService current;
 private final LinkedHashMap<String,String> waiting=new LinkedHashMap<>();
 private MediaPlayer player; private Vibrator vibrator; private ToneGenerator fallback;
 private final Handler timer=new Handler(Looper.getMainLooper());
 private final Runnable beep=new Runnable(){public void run(){if(fallback!=null&&!waiting.isEmpty()){fallback.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD,950);timer.postDelayed(this,1700);}}};
 private String first(){return waiting.keySet().iterator().next();}
 static void channel(Context c){
  NotificationChannel ch=new NotificationChannel(CHANNEL,"Звуковые напоминания",NotificationManager.IMPORTANCE_HIGH);
  ch.setSound(null,null);ch.enableVibration(false);ch.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
  NotificationManager nm=c.getSystemService(NotificationManager.class);nm.createNotificationChannel(ch);
  NotificationChannel fallbackChannel=new NotificationChannel(FALLBACK_CHANNEL,"Резервные уведомления",NotificationManager.IMPORTANCE_HIGH);
  fallbackChannel.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());fallbackChannel.enableVibration(true);nm.createNotificationChannel(fallbackChannel);
 }
 static boolean active(String id){return current!=null&&current.waiting.containsKey(id);}
 static void dismiss(Context c,String id){if(current!=null)current.remove(id);}
 static void dismissAll(Context c){if(current!=null){for(String id:new ArrayList<>(current.waiting.keySet()))ReminderReceiver.decide(c,id,ReminderReceiver.STOP);}}
 static void start(Context c,String id,String title){Intent i=new Intent(c,AlarmSoundService.class).putExtra("id",id).putExtra("title",title);c.startForegroundService(i);}
 static PendingIntent action(Context c,String id,String a){
  Intent i=new Intent(c,ReminderReceiver.class).setAction(a).setData(Uri.parse("moidela://alarm-action/"+Uri.encode(id)+"/"+Uri.encode(a))).putExtra("id",id);
  return PendingIntent.getBroadcast(c,0,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 }
 static PendingIntent screen(Context c,String id){
  Intent i=new Intent(c,AlarmActivity.class).setData(Uri.parse("moidela://alarm-screen/"+Uri.encode(id))).putExtra("id",id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
  return PendingIntent.getActivity(c,0,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 }
 static Notification notification(Context c,String id,String title,int count,boolean fullScreen){return makeNotification(c,id,title,count,fullScreen,CHANNEL);}
 static Notification fallback(Context c,String id,String title){return makeNotification(c,id,title,1,false,FALLBACK_CHANNEL);}
 private static Notification makeNotification(Context c,String id,String title,int count,boolean fullScreen,String channel){
  PendingIntent open=screen(c,id);Notification.Builder b=new Notification.Builder(c,channel)
   .setSmallIcon(R.drawable.ic_reminder).setContentTitle("Напоминание • Мои дела")
   .setContentText(title).setStyle(new Notification.BigTextStyle().bigText(title+(count>1?"\nЕщё напоминаний: "+(count-1):"")))
   .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).setCategory(Notification.CATEGORY_ALARM).setVisibility(Notification.VISIBILITY_PRIVATE);
  if(!TEST.equals(id)){b.addAction(new Notification.Action.Builder(null,"Выполнено",action(c,id,ReminderReceiver.DONE)).build());b.addAction(new Notification.Action.Builder(null,"+10 мин",action(c,id,ReminderReceiver.SNOOZE)).build());}
  b.addAction(new Notification.Action.Builder(null,"Отключить",action(c,id,ReminderReceiver.STOP)).build());
  if(fullScreen)b.setFullScreenIntent(open,true);
  return b.build();
 }
 @Override public void onCreate(){super.onCreate();current=this;channel(this);}
 @Override public int onStartCommand(Intent i,int flags,int startId){
  if(i==null){stopSelf();return START_NOT_STICKY;}
  String id=i.getStringExtra("id"), title=i.getStringExtra("title");
  if(id==null||title==null){if(waiting.isEmpty())stopSelf();return START_NOT_STICKY;}
  if(!TEST.equals(id)){
   TaskStore.Task t=TaskStore.get(this,id);
   if(t==null||t.done||t.notified||(t.place==null&&(t.due<=0||t.due>System.currentTimeMillis()+1000))){if(waiting.isEmpty())stopSelf();return START_NOT_STICKY;}
  }
  boolean fresh=waiting.isEmpty();waiting.put(id,title);String f=first();
  startForeground(NOTICE,notification(this,f,waiting.get(f),waiting.size(),fresh));
  if(fresh)play();
  return START_REDELIVER_INTENT;
 }
 private void remove(String id){
  if(waiting.remove(id)==null)return;
  if(waiting.isEmpty()){silence();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
  else{String f=first();getSystemService(NotificationManager.class).notify(NOTICE,notification(this,f,waiting.get(f),waiting.size(),false));}
 }
 private MediaPlayer create(Uri uri,int volume)throws Exception{
  MediaPlayer p=new MediaPlayer();try{
   p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
   p.setDataSource(this,uri);p.setLooping(true);p.setVolume(volume/100f,volume/100f);p.setWakeMode(this,PowerManager.PARTIAL_WAKE_LOCK);p.prepare();p.start();return p;
  }catch(Exception e){p.release();throw e;}
 }
 private void play(){
  SharedPreferences p=TaskStore.prefs(this);int level=Math.max(10,Math.min(100,p.getInt("alarmVolume",100)));String tone=p.getString("alarmTone","");Uri uri=tone.isEmpty()?RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM):Uri.parse(tone);
  try{player=create(uri,level);}catch(Exception ex){
   try{player=create(Uri.parse("android.resource://"+getPackageName()+"/"+R.raw.reminder_alarm),level);}catch(Exception ignored){try{fallback=new ToneGenerator(AudioManager.STREAM_ALARM,level);timer.post(beep);}catch(Exception unused){}}
  }
  if(p.getBoolean("alarmVibrate",true)){try{vibrator=(Vibrator)getSystemService(VIBRATOR_SERVICE);if(vibrator!=null&&vibrator.hasVibrator())vibrator.vibrate(VibrationEffect.createWaveform(new long[]{0,450,700,450,2000},0),new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());}catch(Exception ignored){}}
 }
 private void silence(){
  timer.removeCallbacks(beep);if(fallback!=null){fallback.stopTone();fallback.release();fallback=null;}
  if(player!=null){try{player.stop();}catch(Exception ignored){}player.release();player=null;}
  if(vibrator!=null){vibrator.cancel();vibrator=null;}
 }
 @Override public void onDestroy(){silence();waiting.clear();if(current==this)current=null;super.onDestroy();}
 @Override public IBinder onBind(Intent i){return null;}
}
