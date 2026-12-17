package ru.moidela;

import java.util.*;
import java.util.regex.*;

final class VoiceParser {
 static final Pattern TIME=Pattern.compile("^(?:(?:напомни(?: мне)?|напоминание)\\s*[:,]?\\s*)?(?:(послезавтра|завтра|сегодня)\\s+)?в\\s+(\\d{1,2})(?:[:.](\\d{2})|\\s+(\\d{2})\\s*минут(?:ы)?)?(?:\\s+(утра|вечера|дня|ночи))?\\s*[,.:—-]?\\s+(.+)$",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
 static final Pattern REL=Pattern.compile("^(?:напомни(?: мне)?\\s*)?через\\s+(\\d+)\\s+(минут[а-яё]*|час[а-яё]*)\\s*[,.:—-]?\\s+(.+)$",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
 static final Pattern SPLIT=Pattern.compile("[;\\n]+|(?:^|\\s|[,.])(?:следующая задача|ещ[её] задача|новая задача)\\s*[:.,-]?\\s*",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
 static ArrayList<TaskStore.Task> parse(String text,String defaultCategory){
  ArrayList<TaskStore.Task> out=new ArrayList<>();
  String[] pieces=SPLIT.split(text);
  for(String raw:pieces){String s=raw.trim().replaceFirst("^[,.:;—-]+\\s*","");if(s.isEmpty())continue;
   TaskStore.Task t=new TaskStore.Task();t.category=defaultCategory;
   boolean changed=true;while(changed){changed=false;String low=s.toLowerCase(Locale.ROOT);
    String[] prefixes={"срочно","важно","работа","личное"};
    for(String p:prefixes)if(low.startsWith(p+" ")||low.startsWith(p+":")||low.startsWith(p+",")){
     if("срочно".equals(p))t.priority=2;else if("важно".equals(p))t.priority=1;else t.category="работа".equals(p)?TaskStore.WORK:TaskStore.PERSONAL;
     s=s.substring(p.length()).replaceFirst("^[\\s:,.—-]+","");changed=true;break;
    }
   }
   Matcher rel=REL.matcher(s),m=TIME.matcher(s);
   try{
    if(rel.matches()){
     long n=Long.parseLong(rel.group(1)),unit=rel.group(2).toLowerCase(Locale.ROOT).startsWith("час")?3600000L:60000L;
     if(n>0&&n<=10080){t.due=System.currentTimeMillis()+n*unit;s=rel.group(3).trim();}
    }else if(m.matches()){
     int h=Integer.parseInt(m.group(2)),minute=m.group(3)!=null?Integer.parseInt(m.group(3)):m.group(4)!=null?Integer.parseInt(m.group(4)):0;
     String part=m.group(5);if(part!=null&&(part.equalsIgnoreCase("вечера")||part.equalsIgnoreCase("дня"))&&h<12)h+=12;
     if(part!=null&&(part.equalsIgnoreCase("ночи")||part.equalsIgnoreCase("утра"))&&h==12)h=0;
     if(h>=0&&h<24&&minute<60){
      Calendar cal=Calendar.getInstance();String day=m.group(1);
      if("завтра".equalsIgnoreCase(day))cal.add(Calendar.DATE,1);else if("послезавтра".equalsIgnoreCase(day))cal.add(Calendar.DATE,2);
      cal.set(Calendar.HOUR_OF_DAY,h);cal.set(Calendar.MINUTE,minute);cal.set(Calendar.SECOND,0);cal.set(Calendar.MILLISECOND,0);
      if(day==null&&cal.getTimeInMillis()<System.currentTimeMillis())cal.add(Calendar.DATE,1);
      t.due=cal.getTimeInMillis();s=m.group(6).trim();
     }
    }
   }catch(NumberFormatException ignored){}
   if(!s.isEmpty()){t.text=s;out.add(t);}
  }return out;
 }
}
