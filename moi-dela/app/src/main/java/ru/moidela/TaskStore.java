package ru.moidela;

import android.content.*;
import android.appwidget.*;
import org.json.*;
import java.util.*;

final class TaskStore {
 static final String WORK="Работа", PERSONAL="Личное";
 static class Subtask {
  String text="";boolean done=false;
  Subtask(String text,boolean done){this.text=text;this.done=done;}
  JSONObject json()throws JSONException{return new JSONObject().put("text",text).put("done",done);}
 }
 static class Task {
  String id=UUID.randomUUID().toString(), text="", category=WORK;
  int priority=0;
  String parseWarning=""; // transient: never written to stored tasks
  long created=System.currentTimeMillis(), due=0, doneAt=0;
  boolean done=false, notified=false;
  int repeat=RepeatRule.NONE;long repeatAnchor=0;
  ArrayList<Subtask> subtasks=new ArrayList<>();
  PlaceReminder.Place place;
  int subDone(){int n=0;for(Subtask s:subtasks)if(s.done)n++;return n;}
  boolean hasReminder(){return due>0||place!=null;}

  static Task from(JSONObject o) {
   Task t=new Task();
   t.id=o.optString("id",t.id);
   if(t.id.trim().isEmpty())t.id=UUID.randomUUID().toString();
   t.text=o.optString("text","").trim();
   t.category=PERSONAL.equals(o.optString("category"))?PERSONAL:WORK;
   t.priority=Math.max(0,Math.min(2,o.optInt("priority",0)));
   t.created=o.optLong("created",t.created); t.due=Math.max(0,o.optLong("due",0));
   t.done=o.optBoolean("done");t.doneAt=o.optLong("doneAt",0);t.notified=o.optBoolean("notified");
   t.repeat=RepeatRule.valid(o.optInt("repeat",0));t.repeatAnchor=Math.max(0,o.optLong("repeatAnchor",t.due));
   t.place=PlaceReminder.Place.from(o.optJSONObject("place"));
   if(t.place!=null){t.due=0;t.repeat=RepeatRule.NONE;t.repeatAnchor=0;}
   if(t.due<=0){t.repeat=RepeatRule.NONE;t.repeatAnchor=0;}
   JSONArray sub=o.optJSONArray("subtasks");if(sub!=null)for(int j=0;j<Math.min(200,sub.length());j++){JSONObject item=sub.optJSONObject(j);if(item!=null){String title=item.optString("text","").trim();if(!title.isEmpty())t.subtasks.add(new Subtask(title,item.optBoolean("done")));}}
   return t;
  }
  JSONObject json() { JSONObject o=new JSONObject();try{
   o.put("id",id).put("text",text).put("category",category).put("priority",priority)
    .put("created",created).put("due",due).put("done",done).put("doneAt",doneAt).put("notified",notified).put("repeat",repeat).put("repeatAnchor",repeatAnchor);
   JSONArray sub=new JSONArray();for(Subtask item:subtasks)sub.put(item.json());o.put("subtasks",sub);if(place!=null)o.put("place",place.json());
  }catch(JSONException ignored){}return o;}
 }
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("tasks",Context.MODE_PRIVATE);}
 static synchronized ArrayList<Task> load(Context c){
  ArrayList<Task> out=new ArrayList<>();boolean migrate=false;HashSet<String> ids=new HashSet<>();
  try{JSONArray a=new JSONArray(prefs(c).getString("items","[]"));for(int i=0;i<a.length();i++){
   JSONObject o=a.optJSONObject(i);if(o==null)continue;Task t=Task.from(o);if(t.text.isEmpty())continue;
   if(!o.has("id"))migrate=true;
   if(!ids.add(t.id)){t.id=UUID.randomUUID().toString();ids.add(t.id);migrate=true;}
   out.add(t);
  }}catch(JSONException ignored){}
  if(migrate)write(c,out);return out;
 }
 static JSONArray json(List<Task> tasks){JSONArray a=new JSONArray();for(Task t:tasks)a.put(t.json());return a;}
 private static void write(Context c,List<Task> tasks){if(!prefs(c).edit().putString("items",json(tasks).toString()).commit())throw new IllegalStateException("Не удалось записать задачи");}
 static synchronized Task get(Context c,String id){if(id==null)return null;for(Task t:load(c))if(id.equals(t.id))return t;return null;}
 static synchronized void put(Context c,Task t){upsert(c,Collections.singletonList(t));}
 static synchronized void upsert(Context c,List<Task> added){
  ArrayList<Task> a=load(c);for(Task t:added){
   if(t.place!=null){t.due=0;t.repeat=0;t.repeatAnchor=0;}
   else if(t.repeat!=0&&t.due>0&&t.repeatAnchor<=0)t.repeatAnchor=t.due;
   boolean found=false;for(int i=0;i<a.size();i++)if(a.get(i).id.equals(t.id)){
    Task old=a.get(i);if(old.due!=t.due||!PlaceReminder.same(old.place,t.place))t.notified=false;
    a.set(i,t);found=true;break;
   }if(!found)a.add(t);
  }
  write(c,a);for(Task t:added)try{ReminderReceiver.schedule(c,t);}catch(RuntimeException ignored){}try{refresh(c);}catch(RuntimeException ignored){}
 }
 static synchronized void complete(Context c,String id,boolean done){
  Task t=get(c,id);if(t==null||t.done==done)return;
  long now=System.currentTimeMillis();
  if(done&&t.repeat!=RepeatRule.NONE&&t.due>0){
   Task archived=Task.from(t.json());archived.id=UUID.randomUUID().toString();archived.done=true;archived.doneAt=now;archived.repeat=0;archived.repeatAnchor=0;archived.notified=true;
   ReminderReceiver.cancel(c,t.id);
   long anchor=t.repeatAnchor>0?t.repeatAnchor:t.due;
   t.due=RepeatRule.next(anchor,Math.max(now,t.due),t.repeat);t.repeatAnchor=anchor;t.notified=false;t.done=false;t.doneAt=0;
   for(Subtask sub:t.subtasks)sub.done=false;
   upsert(c,Arrays.asList(t,archived));return;
  }
  t.done=done;t.doneAt=done?now:0;
  if(!done&&(t.due>now||t.place!=null))t.notified=false;
  put(c,t);
 }
 static synchronized void delete(Context c,String id){
  ArrayList<Task> a=load(c);a.removeIf(t->id.equals(t.id));write(c,a);ReminderReceiver.cancel(c,id);refresh(c);
 }
 static synchronized void delivered(Context c,String id){Task t=get(c,id);if(t==null)return;t.notified=true;ArrayList<Task>a=load(c);for(int i=0;i<a.size();i++)if(a.get(i).id.equals(id)){a.set(i,t);break;}write(c,a);}
 static void refresh(Context c){AppWidgetManager m=AppWidgetManager.getInstance(c);new TaskWidget().onUpdate(c,m,m.getAppWidgetIds(new ComponentName(c,TaskWidget.class)));}
 // Future occurrences stay in the repeating section and calendar, not the action list.
 static boolean futureRepeat(Task t,long now){
  if(t.repeat==RepeatRule.NONE||t.due<=0)return false;
  Calendar today=CalendarData.day(now);today.add(Calendar.DATE,1);
  return t.due>=today.getTimeInMillis();
 }
 static boolean activeOn(Task t,long now){return !t.done&&!futureRepeat(t,now);}
 static ArrayList<Task> activeVisible(Context c,String category,long now){
  ArrayList<Task> tasks=visible(c,false,category);tasks.removeIf(t->!activeOn(t,now));return tasks;
 }
 static ArrayList<Task> repeatingVisible(Context c,String category){
  ArrayList<Task> tasks=visible(c,false,category);tasks.removeIf(t->t.repeat==RepeatRule.NONE);return tasks;
 }
 // Protect against stale widget rows and taps just after the occurrence advances.
 static synchronized boolean completeFromList(Context c,String id,long expectedDue){
  Task t=get(c,id);
  if(t==null||t.done||!activeOn(t,System.currentTimeMillis()))return false;
  if(t.repeat!=RepeatRule.NONE&&expectedDue!=t.due)return false;
  complete(c,id,true);return true;
 }
 static ArrayList<Task> visible(Context c,boolean archive,String category){
  ArrayList<Task> out=new ArrayList<>();for(Task t:load(c))if(t.done==archive&&("Все".equals(category)||category.equals(t.category)))out.add(t);
  out.sort((a,b)->{
   if(archive)return Long.compare(b.doneAt,a.doneAt);
   int p=Integer.compare(b.priority,a.priority);if(p!=0)return p;
   long da=a.due==0?Long.MAX_VALUE:a.due,db=b.due==0?Long.MAX_VALUE:b.due;
   p=Long.compare(da,db);return p!=0?p:Long.compare(b.created,a.created);
  });return out;
 }
 static JSONObject backup(Context c)throws JSONException {
  JSONObject s=new JSONObject();SharedPreferences p=prefs(c);
  s.put("dark",p.getBoolean("dark",false));s.put("size",p.getInt("size",18));
  s.put("widgetColor",p.getInt("widgetColor",0));s.put("opacity",p.getInt("opacity",3));
  s.put("rows",p.getInt("rows",5));s.put("widgetCategory",p.getString("widgetCategory","Все"));
  s.put("defaultCategory",p.getString("defaultCategory",WORK));s.put("systemCalendar",p.getBoolean("systemCalendar",false));
  s.put("alarmTone",p.getString("alarmTone",""));s.put("alarmVolume",p.getInt("alarmVolume",100));s.put("alarmVibrate",p.getBoolean("alarmVibrate",true));s.put("shoppingKeepScreen",p.getBoolean("shoppingKeepScreen",false));
  return new JSONObject().put("format","moi-dela-backup").put("version",3).put("tasks",json(load(c))).put("settings",s).put("shopping",ShoppingStore.json(ShoppingStore.load(c)));
 }
 static synchronized int restore(Context c,JSONObject data)throws JSONException {
  if(!"moi-dela-backup".equals(data.optString("format")))throw new JSONException("Неизвестный формат");
  JSONArray arr=data.getJSONArray("tasks");if(arr.length()>10000)throw new JSONException("Слишком много задач");
  ArrayList<Task> a=load(c);HashSet<String> ids=new HashSet<>();for(Task t:a)ids.add(t.id);
  int count=0;for(int i=0;i<arr.length();i++){JSONObject o=arr.optJSONObject(i);if(o==null)throw new JSONException("Повреждённая задача");
   Task t=Task.from(o);if(!t.text.isEmpty()&&ids.add(t.id)){if(t.due>0&&t.due<System.currentTimeMillis())t.notified=true;a.add(t);count++;}}
  write(c,a);
  ShoppingStore.merge(c,data.optJSONArray("shopping"));
  JSONObject s=data.optJSONObject("settings");if(s!=null){
   SharedPreferences.Editor e=prefs(c).edit();
   e.putBoolean("dark",s.optBoolean("dark",false)).putInt("size",Math.max(14,Math.min(24,s.optInt("size",18))));
   e.putInt("widgetColor",Math.max(0,Math.min(3,s.optInt("widgetColor",0)))).putInt("opacity",Math.max(0,Math.min(3,s.optInt("opacity",3))));
   e.putInt("rows",Math.max(1,Math.min(5,s.optInt("rows",5))));
   String cat=s.optString("widgetCategory","Все");e.putString("widgetCategory",WORK.equals(cat)||PERSONAL.equals(cat)?cat:"Все");
   e.putString("defaultCategory",PERSONAL.equals(s.optString("defaultCategory"))?PERSONAL:WORK);e.putBoolean("systemCalendar",s.optBoolean("systemCalendar",false));e.putString("alarmTone",s.optString("alarmTone","")).putInt("alarmVolume",Math.max(10,Math.min(100,s.optInt("alarmVolume",100)))).putBoolean("alarmVibrate",s.optBoolean("alarmVibrate",true)).putBoolean("shoppingKeepScreen",s.optBoolean("shoppingKeepScreen",false));e.apply();
  }
  ReminderReceiver.reschedule(c);refresh(c);return count;
 }
}
