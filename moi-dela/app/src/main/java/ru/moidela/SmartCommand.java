package ru.moidela;

import android.content.Context;
import java.time.*;
import java.util.*;
import java.util.regex.*;

final class SmartCommand {
 static final int SHOP=1,MOVE=2,DONE=3,SUB=4;
 static final int FLAGS=Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE;
 static final Pattern SHOPPING=Pattern.compile("^(?:добавь|запиши|внеси)\\s+(?:в\\s+список\\s+покупок|покупк[уи])(?:\\s*[:,—–-]\\s*|\\s+|$)(.*)$",FLAGS|Pattern.DOTALL);
 static final Pattern MOVING=Pattern.compile("^перенеси(?:\\s+задачу)?(?:\\s+|$)(.*)$",FLAGS|Pattern.DOTALL);
 static final Pattern FINISH=Pattern.compile("^(?:выполни(?:\\s+задачу)?|отметь\\s+(?:задачу\\s+)?выполненной)(?:\\s+|$)(.*)$",FLAGS|Pattern.DOTALL);
 static final Pattern SUBTASK=Pattern.compile("^добавь\\s+подзадачу(?:\\s+|$)(.*)$",FLAGS|Pattern.DOTALL);
 int kind;String error="",id="",title="",subtask="";long due;ArrayList<String> items=new ArrayList<>();
 boolean valid(){return error.isEmpty();}
 static String normalized(String s){return VoiceParser.norm(s).replaceAll("[«»\".,!?;:]+","").replaceAll("\\s+"," ").trim();}
 static TaskStore.Task match(List<TaskStore.Task> tasks,String name,SmartCommand cmd){
  String key=normalized(name);if(key.isEmpty()){cmd.error="Назови задачу.";return null;}
  ArrayList<TaskStore.Task> exact=new ArrayList<>(),partial=new ArrayList<>();
  for(TaskStore.Task t:tasks)if(!t.done){String k=normalized(t.text);if(k.equals(key))exact.add(t);else if(k.contains(key))partial.add(t);}
  ArrayList<TaskStore.Task> hits=exact.isEmpty()?partial:exact;
  if(hits.size()!=1){cmd.error=hits.isEmpty()?"Такая активная задача не найдена.":"Найдено несколько задач. Назови точное название.";return null;}
  TaskStore.Task t=hits.get(0);cmd.id=t.id;cmd.title=t.text;return t;
 }
 static SmartCommand parse(String input,List<TaskStore.Task> tasks,long nowMillis){
  String s=input.trim();Matcher m=SHOPPING.matcher(s);SmartCommand c=new SmartCommand();
  if(m.matches()){c.kind=SHOP;String list=m.group(1).trim();for(String part:list.split("(?i)[,;\\n]+|\\s+и\\s+")){String p=part.trim();if(!p.isEmpty())c.items.add(p);}if(c.items.isEmpty())c.error="Назови покупки через запятую.";return c;}
  m=MOVING.matcher(s);if(m.matches()){
   c.kind=MOVE;String body=m.group(1).trim();ZonedDateTime now=Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault());
   Matcher spaces=Pattern.compile("\\s+").matcher(body);
   while(spaces.find()){
    String name=body.substring(0,spaces.start()).trim();String tail=body.substring(spaces.end()).replaceFirst("(?iu)^на\\s+","");
    VoiceParser.Schedule plan=VoiceParser.schedule(tail,now);
    if(plan!=null&&plan.rest.replaceAll("[.!?,;\\s]","").isEmpty()&&plan.due>nowMillis){
     SmartCommand candidate=new SmartCommand();candidate.kind=MOVE;candidate.due=plan.due;
     if(match(tasks,name,candidate)!=null)return candidate;
     if(c.error.isEmpty())c.error=candidate.error;
    }
   }
   if(c.error.isEmpty())c.error="Скажи: «Перенеси ТО на завтра в десять».";return c;
  }
  m=FINISH.matcher(s);if(m.matches()){c.kind=DONE;match(tasks,m.group(1),c);return c;}
  m=SUBTASK.matcher(s);if(m.matches()){
   c.kind=SUB;String body=m.group(1);Matcher connector=Pattern.compile("\\s+к\\s+задаче\\s+",FLAGS).matcher(body);
   if(!connector.find()){c.error="Скажи: «Добавь подзадачу взять ключи к задаче монтаж».";return c;}
   c.subtask=body.substring(0,connector.start()).trim();if(c.subtask.isEmpty()){c.error="Назови подзадачу.";return c;}
   TaskStore.Task t=match(tasks,body.substring(connector.end()),c);if(t!=null&&t.subtasks.size()>=200)c.error="В задаче уже 200 подзадач.";return c;
  }
  return null;
 }
 String preview(){
  if(!valid())return error;
  if(kind==SHOP)return "Добавить в список покупок:\n• "+String.join("\n• ",items);
  if(kind==MOVE)return "Перенести: "+title+"\nНа "+new java.text.SimpleDateFormat("EEEE, dd.MM.yyyy 'в' HH:mm",new Locale("ru","RU")).format(new Date(due));
  if(kind==DONE)return "Отметить выполненной: "+title;
  return "Добавить пункт «"+subtask+"»\nК задаче: "+title;
 }
 boolean apply(Context context){
  if(!valid())throw new IllegalStateException(error);
  if(kind==SHOP){ArrayList<ShoppingStore.Item> list=ShoppingStore.load(context);for(String s:items){ShoppingStore.Item item=new ShoppingStore.Item();item.name=s;list.add(item);}ShoppingStore.save(context,list);return false;}
  TaskStore.Task t=TaskStore.get(context,id);if(t==null||t.done)throw new IllegalStateException("Задача уже изменена");
  if(kind==DONE){TaskStore.complete(context,id,true);return false;}
  if(kind==MOVE){t.place=null;t.due=due;t.notified=false;if(t.repeat!=0)t.repeatAnchor=due;TaskStore.put(context,t);return true;}
  if(t.subtasks.size()>=200)throw new IllegalStateException("Слишком много подзадач");
  t.subtasks.add(new TaskStore.Subtask(subtask,false));TaskStore.put(context,t);return false;
 }
}
