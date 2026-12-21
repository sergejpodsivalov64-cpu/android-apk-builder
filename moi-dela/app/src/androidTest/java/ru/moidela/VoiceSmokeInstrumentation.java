package ru.moidela;

import android.app.*;
import android.content.*;
import android.os.*;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import java.lang.reflect.Method;

/** Device smoke test for the real editor, persistence, draft restore and widget layout. */
public class VoiceSmokeInstrumentation extends Instrumentation {
 @Override public void onCreate(Bundle args){super.onCreate(args);start();}
 private static void require(boolean condition,String name){if(!condition)throw new AssertionError(name);}
 private EditText findEdit(View v){
  if(v instanceof EditText)return (EditText)v;
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int j=0;j<g.getChildCount();j++){EditText found=findEdit(g.getChildAt(j));if(found!=null)return found;}}
  return null;
 }
 private Button findSave(View v){
  if(v instanceof Button&&"Сохранить задачу".contentEquals(((Button)v).getText()))return (Button)v;
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int j=0;j<g.getChildCount();j++){Button found=findSave(g.getChildAt(j));if(found!=null)return found;}}
  return null;
 }
 private boolean containsText(View v,String value){
  if(v instanceof TextView&&((TextView)v).getText().toString().contains(value))return true;
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int j=0;j<g.getChildCount();j++)if(containsText(g.getChildAt(j),value))return true;}
  return false;
 }
 private static void dateTest(long now,String command,String title,int y,int m,int d,int h,int min){
  java.util.ArrayList<TaskStore.Task> tasks=VoiceParser.parseAt(command,TaskStore.WORK,now);
  require(tasks.size()==1,"single parsed task "+command);TaskStore.Task task=tasks.get(0);
  java.util.Calendar cal=java.util.Calendar.getInstance();cal.clear();cal.set(y,m-1,d,h,min,0);
  require(task.text.equals(title),"parsed text "+task.text+" / "+command);
  require(task.due==cal.getTimeInMillis(),"parsed date "+new java.util.Date(task.due)+" / "+command);
 }
 private void stage(String name){android.util.Log.i("MoiDelaSmoke",name);}
 private void ui(Runnable r){java.util.concurrent.atomic.AtomicReference<Throwable> error=new java.util.concurrent.atomic.AtomicReference<>();runOnMainSync(()->{try{r.run();}catch(Throwable e){error.set(e);}});if(error.get()!=null)throw new AssertionError("UI action",error.get());}
 private Activity launch(){
  Intent i=new Intent(getTargetContext(),VoiceInputActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
  Activity a=startActivitySync(i);waitForIdleSync();return a;
 }
 @Override public void onStart(){
  Bundle results=new Bundle();
  try{
   Context c=getTargetContext();SharedPreferences p=c.getSharedPreferences("tasks",Context.MODE_PRIVATE);p.edit().clear().commit();
   stage("android voice parser");require(VoiceParser.parse("Через 15 минут проверить камеры",TaskStore.WORK).get(0).due>System.currentTimeMillis(),"relative command");require(VoiceParser.parse("Купить ключи. Следующая задача позвонить Саше",TaskStore.WORK).size()==2,"multiple tasks");
   java.util.Calendar fixed=java.util.Calendar.getInstance();fixed.clear();fixed.set(2026,11,18,10,0,0);long now=fixed.getTimeInMillis();
   dateTest(now,"Напомни двадцатого в десять ноль ноль ТО","ТО",2026,12,20,10,0);
   dateTest(now,"Напомни завтра девяти ноль ноль на ТО","на ТО",2026,12,19,9,0);
   dateTest(now,"20 декабря в 10:30 ТО","ТО",2026,12,20,10,30);
   dateTest(now,"20.12 в 10:30 ТО","ТО",2026,12,20,10,30);
   dateTest(now,"В понедельник в 9 утра позвонить","позвонить",2026,12,21,9,0);
   dateTest(now,"5-го в 10 купить ключи","купить ключи",2027,1,5,10,0);
   dateTest(now,"ТО двадцатого в десять","ТО",2026,12,20,10,0);
   dateTest(now,"Проверить камеры через две минуты","Проверить камеры",2026,12,18,10,2);
   stage("manual launch");Activity a=launch();stage("manual editor launched");ui(()->{
    EditText e=findEdit(a.getWindow().getDecorView());require(e!=null,"editor");
    e.setText("Напомни завтра в десять ноль ноль ТО");
    require(containsText(a.getWindow().getDecorView(),"Задача: ТО"),"voice preview parsed title");
    require(containsText(a.getWindow().getDecorView(),"в 10:00"),"voice preview parsed time");
    e.setText("Проверить камеры");Button b=findSave(a.getWindow().getDecorView());require(b!=null,"save button");b.performClick();
   });waitForIdleSync();require(p.getString("items","").contains("Проверить камеры"),"manual task persisted");
   stage("manual task stored; voice launch");Activity v=launch();stage("voice editor launched");ui(()->{
    try{Method m=VoiceInputActivity.class.getDeclaredMethod("onActivityResult",int.class,int.class,Intent.class);m.setAccessible(true);Intent data=new Intent().putStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS,new java.util.ArrayList<>(java.util.Arrays.asList("Напомни завтра в десять ноль ноль Позвонить Саше")));m.invoke(v,VoiceInputActivity.SYSTEM,Activity.RESULT_OK,data);}
    catch(Exception e){throw new AssertionError("insert recognized text",e);}
    EditText e=findEdit(v.getWindow().getDecorView());require(e.getText().toString().contains("Позвонить Саше"),"recognized text displayed");
    require(containsText(v.getWindow().getDecorView(),"Задача: Позвонить Саше"),"recognized task preview");
    require(containsText(v.getWindow().getDecorView(),"в 10:00"),"recognized time preview");
    findSave(v.getWindow().getDecorView()).performClick();
   });waitForIdleSync();require(p.getString("items","").contains("Позвонить Саше"),"recognized task persisted");
   java.util.Calendar tomorrow=java.util.Calendar.getInstance();tomorrow.add(java.util.Calendar.DATE,1);tomorrow.set(java.util.Calendar.HOUR_OF_DAY,10);tomorrow.set(java.util.Calendar.MINUTE,0);tomorrow.set(java.util.Calendar.SECOND,0);tomorrow.set(java.util.Calendar.MILLISECOND,0);
   boolean dueStored=false;for(TaskStore.Task t:TaskStore.load(c))if(t.text.equals("Позвонить Саше")&&t.due==tomorrow.getTimeInMillis())dueStored=true;
   require(dueStored,"recognized date and task persisted");
   stage("voice task stored; draft launch");Activity draft=launch();ui(()->{findEdit(draft.getWindow().getDecorView()).setText("Черновик");draft.finish();});waitForIdleSync();
   stage("draft written; restore");Activity restored=launch();ui(()->{require(findEdit(restored.getWindow().getDecorView()).getText().toString().equals("Черновик"),"draft restored");restored.finish();});waitForIdleSync();
   stage("calendar apply");ui(()->{
    RemoteViews views=new RemoteViews(c.getPackageName(),R.layout.widget);
    views.setTextViewText(R.id.day0,"1");views.setViewLayoutHeight(R.id.week0,48,TypedValue.COMPLEX_UNIT_DIP);
    View w=views.apply(c,new FrameLayout(c));
    require(w.findViewById(R.id.day41)!=null,"calendar grid");require(w.findViewById(R.id.mic)!=null,"mic control");require(w.findViewById(R.id.add)!=null,"manual control");require(w.findViewById(R.id.shopping)!=null,"shopping widget shortcut");
    require(w.findViewById(R.id.week0).getLayoutParams().height>0,"dynamic calendar height");
   });
   stage("shopping UI and persistence");
   Activity shop=startActivitySync(new Intent(c,ShoppingActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();
   ui(()->{ShoppingActivity page=(ShoppingActivity)shop;page.quick.setText("Молоко, Хлеб");page.quickAdd();require(containsText(shop.getWindow().getDecorView(),"Осталось: 2"),"shopping count");});
   require(ShoppingStore.load(c).size()==2,"shopping list persisted");
   ui(()->{ShoppingStore.Item x=ShoppingStore.load(c).get(0);x.bought=true;x.amount="2 л";ShoppingStore.put(c,x);((ShoppingActivity)shop).refresh();require(containsText(shop.getWindow().getDecorView(),"Куплено: 1"),"shopping checked state");shop.finish();});waitForIdleSync();
   require(ShoppingStore.remaining(c)==1,"unchecked item preserved");
   org.json.JSONObject backup=TaskStore.backup(c);p.edit().remove("shopping").commit();TaskStore.restore(c,backup);
   require(ShoppingStore.load(c).size()==2&&ShoppingStore.remaining(c)==1,"shopping restored from backup");
   ShoppingStore.clearBought(c);require(ShoppingStore.load(c).size()==1,"only bought cleared");
   stage("exact alarm loop");
   require(c.getSystemService(AlarmManager.class).canScheduleExactAlarms(),"exact alarm access");
   TaskStore.Task alarm=new TaskStore.Task();alarm.text="Тест напоминания";alarm.due=System.currentTimeMillis()+2500;
   ui(()->TaskStore.put(c,alarm));
   boolean[] active={false};for(int j=0;j<20&&!active[0];j++){SystemClock.sleep(500);ui(()->active[0]=AlarmSoundService.active(alarm.id));}
   require(active[0],"scheduled alarm started service");
   SystemClock.sleep(4000);ui(()->require(AlarmSoundService.active(alarm.id),"alarm stays active"));
   long before=System.currentTimeMillis();
   ui(()->ReminderReceiver.decide(c,alarm.id,ReminderReceiver.SNOOZE));waitForIdleSync();
   TaskStore.Task snoozed=TaskStore.get(c,alarm.id);require(snoozed.due>=before+599000&&!snoozed.notified,"snooze persisted");
   ui(()->require(!AlarmSoundService.active(alarm.id),"snooze stopped sound service"));
   ui(()->ReminderReceiver.decide(c,alarm.id,ReminderReceiver.DONE));require(TaskStore.get(c,alarm.id).done,"done from alarm");
   stage("all 6.0 smoke checks passed");
   results.putString("stream","\nVOICE_WIDGET_SMOKE_PASS\n");finish(Activity.RESULT_OK,results);
  }catch(Throwable e){android.util.Log.e("MoiDelaSmoke","FAILED",e);results.putString("stream","\nVOICE_WIDGET_SMOKE_FAIL: "+android.util.Log.getStackTraceString(e)+"\n");finish(Activity.RESULT_CANCELED,results);}
 }
}
