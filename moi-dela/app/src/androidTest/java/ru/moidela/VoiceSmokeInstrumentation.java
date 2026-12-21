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
 private View exactText(View v,String value){
  if(v instanceof TextView&&value.contentEquals(((TextView)v).getText()))return v;
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int j=0;j<g.getChildCount();j++){View match=exactText(g.getChildAt(j),value);if(match!=null)return match;}}
  return null;
 }
 private View described(View v,String desc){
  if(desc.contentEquals(v.getContentDescription()==null?"":v.getContentDescription()))return v;
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int j=0;j<g.getChildCount();j++){View match=described(g.getChildAt(j),desc);if(match!=null)return match;}}
  return null;
 }
 private static boolean hasId(java.util.List<TaskStore.Task> list,String id){for(TaskStore.Task t:list)if(t.id.equals(id))return true;return false;}
 private static void dateTest(long now,String command,String title,int y,int m,int d,int h,int min){
  java.util.ArrayList<TaskStore.Task> tasks=VoiceParser.parseAt(command,TaskStore.WORK,now);
  require(tasks.size()==1,"single parsed task "+command);TaskStore.Task task=tasks.get(0);
  java.util.Calendar cal=java.util.Calendar.getInstance();cal.clear();cal.set(y,m-1,d,h,min,0);
  require(task.text.equals(title),"parsed text "+task.text+" / "+command);
  require(task.due==cal.getTimeInMillis(),"parsed date "+new java.util.Date(task.due)+" / "+command);
 }
 // Capture the actual composed native dashboard (synthetic test data only) for visual QA.
 private void captureNova(Activity home){
  ui(()->{
   View root=home.getWindow().getDecorView();int w=root.getWidth(),h=root.getHeight();require(w>0&&h>0,"Nova native layout measured");
   android.graphics.Bitmap image=android.graphics.Bitmap.createBitmap(w,h,android.graphics.Bitmap.Config.ARGB_8888);
   root.draw(new android.graphics.Canvas(image));
   int width=Math.min(w,480),height=Math.max(1,Math.round(h*(width/(float)w)));
   android.graphics.Bitmap scaled=android.graphics.Bitmap.createScaledBitmap(image,width,height,true);
   java.io.ByteArrayOutputStream data=new java.io.ByteArrayOutputStream();scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG,82,data);
   String b64=android.util.Base64.encodeToString(data.toByteArray(),android.util.Base64.NO_WRAP);
   for(int i=0;i<b64.length();i+=2300)android.util.Log.i("MoiDelaSmoke","NOVA_IMAGE:"+i+":"+b64.substring(i,Math.min(i+2300,b64.length())));
   if(scaled!=image)scaled.recycle();image.recycle();
  });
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
   dateTest(now,"Напомни каждый месяц Пятнадцатого числа в 18:00 Передать показания","Передать показания",2027,1,15,18,0);
   dateTest(now,"Напомни каждый месяц Пятнадцатого числа в 18:00 передачу показаний","передачу показаний",2027,1,15,18,0);
   dateTest(now,"Напомни каждый месяц\nПятнадцатого числа в 18:00\nпередачу показаний","передачу показаний",2027,1,15,18,0);
   dateTest(now,"Напомни каждый месяц Пятнадцатого\u00a0числа\u202fв\u00a018:00 передачу показаний","передачу показаний",2027,1,15,18,0);
   dateTest(now,"Напомни каждый месяц Пятнадцатого, числа, в 18:00 передачу показаний","передачу показаний",2027,1,15,18,0);
   dateTest(now,"Напомни каждый месяц 15-го числа в 18:00 Передать показания","Передать показания",2027,1,15,18,0);
   dateTest(now,"Напомни 15 числа каждого месяца в 18:00 Передать показания","Передать показания",2027,1,15,18,0);
   TaskStore.Task monthly=VoiceParser.parseAt("Ежемесячно пятнадцатого числа в шесть вечера Передать показания",TaskStore.PERSONAL,now).get(0);
   require(monthly.repeat==RepeatRule.MONTHLY&&monthly.text.equals("Передать показания"),"monthly phrase rule and task");
   java.util.Calendar feb=java.util.Calendar.getInstance();feb.clear();feb.set(2027,1,15,18,0,0);
   require(RepeatRule.next(monthly.repeatAnchor,monthly.due,monthly.repeat)==feb.getTimeInMillis(),"monthly anchor exact time");
   stage("manual launch");Activity a=launch();stage("manual editor launched");ui(()->{
    EditText e=findEdit(a.getWindow().getDecorView());require(e!=null,"editor");
    e.setText("Напомни завтра в десять ноль ноль ТО");
    require(containsText(a.getWindow().getDecorView(),"Задача: ТО"),"voice preview parsed title");
    require(containsText(a.getWindow().getDecorView(),"в 10:00"),"voice preview parsed time");
    e.setText("Напомни каждый месяц Пятнадцатого числа в 18:00 Передать показания");
    require(containsText(a.getWindow().getDecorView(),"Задача: Передать показания"),"monthly preview exact title");
    require(containsText(a.getWindow().getDecorView(),"в 18:00"),"monthly preview exact time");
    require(containsText(a.getWindow().getDecorView(),"Повтор: Каждый месяц"),"monthly preview rule");
    require(containsText(a.getWindow().getDecorView(),"v8.0"),"visible app version");
    e.setText("Напомни каждый месяц пятнадцатого числа в 25:00 передать показания");
    require(!findSave(a.getWindow().getDecorView()).isEnabled(),"invalid explicit time blocks save");
    e.setText("Напомни каждый месяц\nПятнадцатого числа в 18:00\nпередачу показаний");
    require(containsText(a.getWindow().getDecorView(),"Задача: передачу показаний"),"multiline title");
    require(containsText(a.getWindow().getDecorView(),"в 18:00"),"multiline time");
    require(findSave(a.getWindow().getDecorView()).isEnabled(),"corrected time enables save");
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
   stage("monthly user phrase saved");
   Activity monthEditor=launch();ui(()->{findEdit(monthEditor.getWindow().getDecorView()).setText("Напомни каждый месяц\nПятнадцатого\u00a0числа в 18:00\nпередачу показаний");findSave(monthEditor.getWindow().getDecorView()).performClick();});waitForIdleSync();
   boolean storedMonthly=false;for(TaskStore.Task task:TaskStore.load(c))if(task.text.equals("передачу показаний")){
    java.util.Calendar dueCal=java.util.Calendar.getInstance();dueCal.setTimeInMillis(task.due);
    if(task.repeat==RepeatRule.MONTHLY&&dueCal.get(java.util.Calendar.DAY_OF_MONTH)==15&&dueCal.get(java.util.Calendar.HOUR_OF_DAY)==18&&dueCal.get(java.util.Calendar.MINUTE)==0)storedMonthly=true;
   }
   require(storedMonthly,"monthly reminder actually saved at 18:00");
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
   stage("repeat rules and voice commands");
   java.util.Calendar date=java.util.Calendar.getInstance();date.clear();date.set(2027,0,31,9,0,0);long jan31=date.getTimeInMillis();date.set(2027,1,28,9,0,0);long feb28=date.getTimeInMillis();date.set(2027,2,31,9,0,0);long mar31=date.getTimeInMillis();
   require(RepeatRule.next(jan31,jan31,RepeatRule.MONTHLY)==feb28,"short month");
   require(RepeatRule.next(jan31,feb28,RepeatRule.MONTHLY)==mar31,"month anchor preserved");
   date.clear();date.set(2026,11,18,9,0,0);long friday=date.getTimeInMillis();date.set(2026,11,21,9,0,0);require(RepeatRule.next(friday,friday,RepeatRule.WEEKDAYS)==date.getTimeInMillis(),"weekdays skip weekend");
   TaskStore.Task repeated=VoiceParser.parseAt("Напомни каждый день в 9 проверить камеры",TaskStore.WORK,now).get(0);
   require(repeated.repeat==RepeatRule.DAILY&&repeated.text.equals("проверить камеры"),"daily voice parser");
   TaskStore.Task weekly=VoiceParser.parseAt("Каждую среду в 10 позвонить",TaskStore.WORK,now).get(0);
   require(weekly.repeat==RepeatRule.WEEKLY&&weekly.text.equals("позвонить"),"weekly voice parser");
   date.clear();date.set(2026,11,23,10,0,0);require(weekly.due==date.getTimeInMillis(),"weekly first Wednesday");
   TaskStore.Task recurring=new TaskStore.Task();recurring.text="Повторяемый тест";recurring.due=System.currentTimeMillis()+3600000;recurring.repeat=RepeatRule.DAILY;recurring.repeatAnchor=recurring.due;recurring.subtasks.add(new TaskStore.Subtask("Ключи",true));long oldDue=recurring.due;
   ui(()->{TaskStore.put(c,recurring);TaskStore.complete(c,recurring.id,true);});
   TaskStore.Task next=TaskStore.get(c,recurring.id);require(!next.done&&next.due>oldDue&&!next.subtasks.get(0).done,"next daily occurrence and reset subtasks");
   boolean archived=false;for(TaskStore.Task task:TaskStore.load(c))if(task.done&&task.text.equals(recurring.text)&&task.subtasks.size()==1&&task.subtasks.get(0).done)archived=true;require(archived,"archived occurrence checklist");
   SmartCommand purchases=SmartCommand.parse("Добавь в список покупок молоко и яблоки",TaskStore.load(c),now);require(purchases!=null&&purchases.valid()&&purchases.items.size()==2,"shopping voice command");int oldCount=ShoppingStore.load(c).size();purchases.apply(c);require(ShoppingStore.load(c).size()==oldCount+2,"voice purchases persisted");
   SmartCommand sub=SmartCommand.parse("Добавь подзадачу взять кабель к задаче Повторяемый тест",TaskStore.load(c),now);require(sub!=null&&sub.valid(),"subtask voice command");ui(()->sub.apply(c));require(TaskStore.get(c,recurring.id).subtasks.size()==2,"voice checklist persisted");
   SmartCommand move=SmartCommand.parse("Перенеси Повторяемый тест на завтра в десять",TaskStore.load(c),System.currentTimeMillis());require(move!=null&&move.valid(),"move voice command");ui(()->move.apply(c));require(TaskStore.get(c,recurring.id).due==move.due,"voice move persisted");
   SmartCommand missing=SmartCommand.parse("Перенеси несуществующую задачу на завтра",TaskStore.load(c),now);require(missing!=null&&!missing.valid(),"missing task safe");
   stage("repeat separation and protected completion");
   long current=System.currentTimeMillis();java.util.Calendar nextDay=CalendarData.day(current);nextDay.add(java.util.Calendar.DATE,1);nextDay.set(java.util.Calendar.HOUR_OF_DAY,18);
   TaskStore.Task later=new TaskStore.Task();later.text="Постоянное дело завтра";later.due=nextDay.getTimeInMillis();later.repeat=RepeatRule.MONTHLY;later.repeatAnchor=later.due;
   TaskStore.Task todayRepeat=new TaskStore.Task();todayRepeat.text="Повтор на сегодня";todayRepeat.due=CalendarData.day(current).getTimeInMillis()+9*3600000L;todayRepeat.repeat=RepeatRule.DAILY;todayRepeat.repeatAnchor=todayRepeat.due;todayRepeat.notified=true;
   TaskStore.Task ordinary=new TaskStore.Task();ordinary.text="Обычное будущее дело";ordinary.due=later.due;
   ui(()->TaskStore.upsert(c,java.util.Arrays.asList(later,todayRepeat,ordinary)));
   require(!hasId(TaskStore.activeVisible(c,"Все",current),later.id),"future repeat hidden");
   require(hasId(TaskStore.activeVisible(c,"Все",current),todayRepeat.id),"today repeat visible");
   require(hasId(TaskStore.activeVisible(c,"Все",current),ordinary.id),"ordinary future task remains visible");
   require(hasId(TaskStore.repeatingVisible(c,"Все"),later.id),"future repeat in repeat section");
   require(hasId(TaskStore.activeVisible(c,"Все",later.due),later.id),"future repeat appears on due date");
   java.util.List<TaskStore.Task> allTasks=TaskStore.visible(c,false,"Все");
   require(!hasId(TaskWidget.tasksForDay(allTasks,"",current),later.id),"default widget hides future repeat");
   require(hasId(TaskWidget.tasksForDay(allTasks,CalendarData.key(later.due),current),later.id),"future date still on calendar");
   ui(()->{
    require(!TaskStore.completeFromList(c,later.id,later.due),"future repeat completion blocked");
    new WidgetActionReceiver().onReceive(c,new Intent("ru.moidela.DONE").putExtra("id",later.id).putExtra("due",later.due));
   });
   require(TaskStore.get(c,later.id).due==later.due&&!TaskStore.get(c,later.id).done,"stale widget preserves future reminder");
   Activity home=startActivitySync(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();captureNova(home);
   ui(()->{
    View root=home.getWindow().getDecorView();
    require(exactText(root,later.text)==null,"future repeat not in active list");
    require(exactText(root,todayRepeat.text)!=null,"today repeat in active list");
    require(described(root,"Выполнить: "+todayRepeat.text)!=null,"today repeat checkbox");
    View workTile=described(root,"Работа: "+TaskStore.activeVisible(c,TaskStore.WORK,System.currentTimeMillis()).size());
    require(workTile!=null&&workTile.isClickable(),"Nova work tile");
    require(described(root,"Список покупок: "+ShoppingStore.remaining(c))!=null,"Nova purchase tile");
    require(described(root,"Надиктовать задачу")!=null&&described(root,"Новая задача")!=null,"Nova fixed actions");
    View repeatTab=exactText(root,"Повторные");require(repeatTab!=null,"repeating tile");
    View clickable=repeatTab;while(!clickable.isClickable()&&clickable.getParent() instanceof View)clickable=(View)clickable.getParent();
    require(clickable.performClick(),"Nova repeat tile action");
    require(exactText(root,later.text)!=null,"future repeat shown in repeating tab");
    require(exactText(root,ordinary.text)==null,"ordinary task not in repeating tab");
    require(described(root,"Выполнить: "+later.text)==null,"no checkbox on future repeat");
    require(described(root,"Выполнить: "+todayRepeat.text)==null,"repeat section is schedule-only");
    exactText(root,"Активные").performClick();
    require(exactText(root,later.text)==null,"switch back hides future repeat");
    described(root,"Выполнить: "+todayRepeat.text).performClick();
   });waitForIdleSync();
   require(TaskStore.get(c,todayRepeat.id).due==todayRepeat.due,"main tap needs confirmation");
   ui(()->{home.finish();require(TaskStore.completeFromList(c,todayRepeat.id,todayRepeat.due),"authorized today completion");});
   TaskStore.Task nextToday=TaskStore.get(c,todayRepeat.id);require(nextToday.due>todayRepeat.due&&!nextToday.done,"next occurrence preserved");
   require(!hasId(TaskStore.activeVisible(c,"Все",current),todayRepeat.id),"completed recurring task hidden until next date");
   ui(()->require(!TaskStore.completeFromList(c,todayRepeat.id,todayRepeat.due),"stale occurrence cannot skip next"));
   waitForIdleSync();
   stage("location registration, saved configuration and entering event");
   require(PlaceReminder.ready(c),"location permissions");
   TaskStore.Task near=new TaskStore.Task();near.text="Зайти в магазин";near.place=new PlaceReminder.Place("Тестовая точка",55.75,37.62,200);
   Activity placeScreen=startActivitySync(new Intent(c,PlacePickerActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();
   ui(()->{require(containsText(placeScreen.getWindow().getDecorView(),"Напоминание по месту"),"location picker displayed");TaskStore.put(c,near);require(PlaceReminder.sync(c,near),"location alert registered");});
   TaskStore.Task loadedNear=TaskStore.get(c,near.id);require(loadedNear.place!=null&&loadedNear.place.radius==200&&loadedNear.due==0,"location config persisted");
   ui(()->new PlaceReminder().onReceive(c,new Intent(PlaceReminder.ENTER).putExtra("id",near.id).putExtra(android.location.LocationManager.KEY_PROXIMITY_ENTERING,true)));
   boolean[] placeActive={false};for(int j=0;j<20&&!placeActive[0];j++){SystemClock.sleep(300);ui(()->placeActive[0]=AlarmSoundService.active(near.id));}
   require(placeActive[0],"synthetic location entry starts reminder");
   ui(()->ReminderReceiver.decide(c,near.id,ReminderReceiver.STOP));require(TaskStore.get(c,near.id).notified,"location acknowledgement stored");
   ui(()->placeScreen.finish());waitForIdleSync();
   stage("all 8.0 smoke checks passed");
   results.putString("stream","\nVOICE_WIDGET_SMOKE_PASS\n");finish(Activity.RESULT_OK,results);
  }catch(Throwable e){android.util.Log.e("MoiDelaSmoke","FAILED",e);results.putString("stream","\nVOICE_WIDGET_SMOKE_FAIL: "+android.util.Log.getStackTraceString(e)+"\n");finish(Activity.RESULT_CANCELED,results);}
 }
}
