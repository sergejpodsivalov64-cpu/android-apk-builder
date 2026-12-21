package ru.moidela;

import java.util.*;
import java.util.regex.*;
import java.time.*;
import java.time.temporal.TemporalAdjusters;

final class VoiceParser {
 static final int FLAGS=Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE;
 static final String ONE="(?:нол[ьяь]|нуль|один|одна|одну|одно|одного|два|две|двух|три|тр[её]х|четыре|четыр[её]х|пять|пяти|шесть|шести|семь|семи|восемь|восьми|девять|девяти)";
 static final String TEEN="(?:десять|десяти|одиннадцать|одиннадцати|двенадцать|двенадцати|тринадцать|тринадцати|четырнадцать|четырнадцати|пятнадцать|пятнадцати|шестнадцать|шестнадцати|семнадцать|семнадцати|восемнадцать|восемнадцати|девятнадцать|девятнадцати)";
 static final String TENS="(?:двадцать|двадцати|тридцать|тридцати|сорок|сорока|пятьдесят|пятидесяти|шестьдесят|шестидесяти|семьдесят|семидесяти|восемьдесят|восьмидесяти|девяносто|девяноста)";
 static final String NUM="(?:\\d{1,6}|"+TENS+"(?:\\s+"+ONE+")?|"+TEEN+"|"+ONE+")";
 static final String MIN="(?:(?:ноль|нуль|0)\\s+"+ONE+"|"+NUM+")";
 static final String ORD_ONE="(?:первого|первое|первый|второго|второе|второй|третьего|третье|третий|четв[её]ртого|четв[её]ртое|четв[её]ртый|пятого|пятое|пятый|шестого|шестое|шестой|седьмого|седьмое|седьмой|восьмого|восьмое|восьмой|девятого|девятое|девятый)";
 static final String ORD="(?:(?:двадцать|тридцать)\\s+"+ORD_ONE+"|"+ORD_ONE+"|десятого|десятое|одиннадцатого|одиннадцатое|двенадцатого|двенадцатое|тринадцатого|тринадцатое|четырнадцатого|четырнадцатое|пятнадцатого|пятнадцатое|шестнадцатого|шестнадцатое|семнадцатого|семнадцатое|восемнадцатого|восемнадцатое|девятнадцатого|девятнадцатое|двадцатого|двадцатое|тридцатого|тридцатое)";
 static final String MONTH="(января|январь|февраля|февраль|марта|март|апреля|апрель|мая|май|июня|июнь|июля|июль|августа|август|сентября|сентябрь|октября|октябрь|ноября|ноябрь|декабря|декабрь)";
 static final String WORD_BOUND="(?=$|[\\s,.:;!?—–-])";
 static final Pattern SPLIT_HARD=Pattern.compile("[;]+|(?:^|\\s|[,.])(?:следующая задача|ещ[её] задача|новая задача)\\s*[:.,-]?\\s*",FLAGS);
 static final Pattern PREFIX=Pattern.compile("^(?:напомни(?:\\s+мне)?|напоминание)\\s*[:,]?\\s*",FLAGS);
 static final Pattern SEPARATORS=Pattern.compile("^[\\s,.:;—–-]+");
 static final Pattern DAY_REL=Pattern.compile("^через\\s+(?:("+NUM+")\\s+)?(день|дня|дней|сутки|суток)"+WORD_BOUND,FLAGS);
 static final Pattern SIMPLE_DAY=Pattern.compile("^(сегодня|завтра|послезавтра)"+WORD_BOUND,FLAGS);
 static final Pattern WEEK=Pattern.compile("^(?:(?:в|во|на)\\s+)?(?:(следующ(?:ий|ую|ее|ую|ей|ем))\\s+)?(понедельник|вторник|среду|среда|четверг|пятницу|пятница|субботу|суббота|воскресенье)"+WORD_BOUND,FLAGS);
 static final Pattern NUM_DATE=Pattern.compile("^(\\d{1,2})[./-](\\d{1,2})(?:[./-](\\d{4}|\\d{2}))?"+WORD_BOUND,FLAGS);
 static final Pattern MONTH_DATE=Pattern.compile("^(?:(?:на)\\s+)?("+ORD+"|\\d{1,2}(?:\\s*[-–]?\\s*(?:го|ого|ое|е))?)(?:\\s+числа)?\\s+"+MONTH+"(?:\\s+(\\d{4})(?:\\s+года)?)?"+WORD_BOUND,FLAGS);
 static final Pattern DAY_ORD=Pattern.compile("^(?:(?:на)\\s+)?("+ORD+"|\\d{1,2}\\s*[-–]?\\s*(?:го|ого|ое|е)|\\d{1,2}(?=\\s+числ[ао]))(?:\\s+числ[ао])?"+WORD_BOUND,FLAGS);
 static final Pattern DAY_NUM=Pattern.compile("^(\\d{1,2})(?=\\s*[,.:—–-]?\\s+(?:в|к)\\s+)",FLAGS);
 static final Pattern RELATIVE=Pattern.compile("^через\\s+(?:("+NUM+"|полтора|полторы)\\s+)?(полчаса|секунд[а-яё]*|сек\\.?|минут[а-яё]*|мин\\.?|час[а-яё]*)"+WORD_BOUND,FLAGS);
 static final Pattern CLOCK=Pattern.compile("^(?:(?:в|к)\\s+)?("+NUM+")(?:\\s*[:.]\\s*("+MIN+")|\\s+час(?:а|ов)?(?:\\s+("+MIN+")\\s*минут[а-яё]*)?|\\s+("+MIN+")(?:\\s*минут[а-яё]*)?)?(?:\\s+(утра|вечера|дня|ночи|утром|вечером))?"+WORD_BOUND,FLAGS);
 static final String[] SMALL={"ноль","один","два","три","четыре","пять","шесть","семь","восемь","девять","десять","одиннадцать","двенадцать","тринадцать","четырнадцать","пятнадцать","шестнадцать","семнадцать","восемнадцать","девятнадцать"};
 static final String[] SMALL_G={"ноля","одного","двух","трех","четырех","пяти","шести","семи","восьми","девяти","десяти","одиннадцати","двенадцати","тринадцати","четырнадцати","пятнадцати","шестнадцати","семнадцати","восемнадцати","девятнадцати"};
 static final String[] TENS_A={"двадцать","тридцать","сорок","пятьдесят","шестьдесят","семьдесят","восемьдесят","девяносто"};
 static final String[] TENS_G={"двадцати","тридцати","сорока","пятидесяти","шестидесяти","семидесяти","восьмидесяти","девяноста"};
 static final String[] ORD_G={"","первого","второго","третьего","четвертого","пятого","шестого","седьмого","восьмого","девятого","десятого","одиннадцатого","двенадцатого","тринадцатого","четырнадцатого","пятнадцатого","шестнадцатого","семнадцатого","восемнадцатого","девятнадцатого","двадцатого"};
 static final String[] ORD_N={"","первое","второе","третье","четвертое","пятое","шестое","седьмое","восьмое","девятое","десятое","одиннадцатое","двенадцатое","тринадцатое","четырнадцатое","пятнадцатое","шестнадцатое","семнадцатое","восемнадцатое","девятнадцатое","двадцатое"};
 // Speech engines and keyboards can emit non-breaking spaces, invisible marks or line breaks.
 static String cleanInput(String x){
  return x.replaceAll("[\\p{Cf}]", "").replaceAll("[\\p{Zs}\\t\\x0B\\f]+"," ").replace("\r\n","\n").replace('\r','\n').replace('\u2028','\n').replace('\u2029','\n');
 }
 static final Pattern DATE_WORD=Pattern.compile("^числ[ао]"+WORD_BOUND,FLAGS);
 static final Pattern EXPLICIT_CLOCK=Pattern.compile("(?:^|\\s)(?:в|к)\\s*\\d{1,2}\\s*[:.]\\s*\\d{1,2}"+WORD_BOUND,FLAGS);
 static String norm(String x){return x==null?"":x.toLowerCase(Locale.ROOT).replace('ё','е').trim();}
 static String strip(String x){return SEPARATORS.matcher(x).replaceFirst("").trim();}
 static int number(String src){
  if(src==null)return -1;String s=norm(src);try{return Integer.parseInt(s);}catch(NumberFormatException ignored){}
  int sum=0;for(String w:s.split("\\s+")){int v=-1;
   if("нуль".equals(w)||"ноль".equals(w))v=0;else if("одна".equals(w)||"одну".equals(w)||"одно".equals(w))v=1;else if("две".equals(w))v=2;
   else {for(int j=0;j<SMALL.length;j++)if(w.equals(SMALL[j])||w.equals(SMALL_G[j])){v=j;break;}if(v<0)for(int j=0;j<TENS_A.length;j++)if(w.equals(TENS_A[j])||w.equals(TENS_G[j])){v=(j+2)*10;break;}}
   if(v<0)return -1;sum+=v;
  }return sum;
 }
 static int ordinal(String raw){
  String s=norm(raw);Matcher digits=Pattern.compile("^\\d{1,2}").matcher(s);if(digits.find())return Integer.parseInt(digits.group());
  if(s.startsWith("двадцать "))return 20+ordinal(s.substring(9));if(s.startsWith("тридцать "))return 30+ordinal(s.substring(9));
  if(s.equals("тридцатого")||s.equals("тридцатое"))return 30;
  String[] masc={"","первый","второй","третий","четвертый","пятый","шестой","седьмой","восьмой","девятый"};
  for(int j=1;j<ORD_G.length;j++)if(s.equals(ORD_G[j])||s.equals(ORD_N[j])||(j<masc.length&&s.equals(masc[j])))return j;return -1;
 }
 static int month(String s){String m=norm(s);String[] stems={"январ","феврал","март","апрел","ма","июн","июл","август","сентябр","октябр","ноябр","декабр"};for(int j=0;j<stems.length;j++)if(m.startsWith(stems[j]))return j+1;return 0;}
 static DayOfWeek weekday(String s){String w=norm(s);if(w.startsWith("понедель"))return DayOfWeek.MONDAY;if(w.startsWith("втор"))return DayOfWeek.TUESDAY;if(w.startsWith("сред"))return DayOfWeek.WEDNESDAY;if(w.startsWith("четвер"))return DayOfWeek.THURSDAY;if(w.startsWith("пятниц"))return DayOfWeek.FRIDAY;if(w.startsWith("суббот"))return DayOfWeek.SATURDAY;return DayOfWeek.SUNDAY;}
 static final class DateSpec{
  int day,month,year,days;DayOfWeek week;boolean nextWeek;int end;
  LocalDate resolve(ZonedDateTime now,LocalTime clock){
   LocalDate today=now.toLocalDate();
   if(week!=null){LocalDate d=nextWeek?today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusWeeks(1).with(TemporalAdjusters.nextOrSame(week)):today.with(TemporalAdjusters.nextOrSame(week));if(!nextWeek&&!d.atTime(clock).isAfter(now.toLocalDateTime()))d=d.plusWeeks(1);return d;}
   if(day==0)return today.plusDays(days);
   if(day<1||day>31||month<0||month>12)return null;
   if(year>0){try{LocalDate d=LocalDate.of(year,month,day);return d;}catch(DateTimeException e){return null;}}
   if(month>0){for(int y=today.getYear();y<=today.getYear()+8;y++){try{LocalDate d=LocalDate.of(y,month,day);if(d.atTime(clock).isAfter(now.toLocalDateTime()))return d;}catch(DateTimeException ignored){}}return null;}
   YearMonth ym=YearMonth.from(today);for(int j=0;j<12;j++){YearMonth m=ym.plusMonths(j);if(day<=m.lengthOfMonth()){LocalDate d=m.atDay(day);if(d.atTime(clock).isAfter(now.toLocalDateTime()))return d;}}return null;
  }
 }
 static DateSpec datePrefix(String s){
  DateSpec d=new DateSpec();Matcher m=DAY_REL.matcher(s);if(m.find()){int n=m.group(1)==null?1:number(m.group(1));if(n<=0||n>366)return null;d.days=n;d.end=m.end();return d;}
  m=SIMPLE_DAY.matcher(s);if(m.find()){String w=norm(m.group(1));d.days=w.equals("сегодня")?0:w.equals("завтра")?1:2;d.end=m.end();return d;}
  m=WEEK.matcher(s);if(m.find()){d.week=weekday(m.group(2));d.nextWeek=m.group(1)!=null;d.end=m.end();return d;}
  m=NUM_DATE.matcher(s);if(m.find()){d.day=Integer.parseInt(m.group(1));d.month=Integer.parseInt(m.group(2));if(d.month<1||d.month>12){d.day=-1;}if(m.group(3)!=null){d.year=Integer.parseInt(m.group(3));if(d.year<100)d.year+=2000;}d.end=m.end();return d;}
  m=MONTH_DATE.matcher(s);if(m.find()){d.day=ordinal(m.group(1));d.month=month(m.group(2));if(m.group(3)!=null)d.year=Integer.parseInt(m.group(3));d.end=m.end();return d;}
  m=DAY_ORD.matcher(s);if(m.find()){d.day=ordinal(m.group(1));d.end=m.end();return d;}
  m=DAY_NUM.matcher(s);if(m.find()){d.day=ordinal(m.group(1));d.end=m.end();return d;}return null;
 }
 static final class Schedule {long due;String rest;Schedule(long d,String s){due=d;rest=s;}}
 static Schedule schedule(String input,ZonedDateTime now){
  String s=strip(cleanInput(input).replace('\n',' '));if(s.isEmpty())return null;
  Matcher rel=RELATIVE.matcher(s);if(rel.find()){
   String unit=norm(rel.group(2));double n=rel.group(1)==null?1:(norm(rel.group(1)).equals("полтора")||norm(rel.group(1)).equals("полторы"))?1.5:number(rel.group(1));
   long scale=unit.startsWith("полчаса")?1800000L:unit.startsWith("сек")?1000L:unit.startsWith("мин")?60000L:3600000L;
   long delta=(long)(n*scale);if(delta>0&&delta<=31L*86400000L)return new Schedule(now.toInstant().toEpochMilli()+delta,strip(s.substring(rel.end())));
  }
  DateSpec ds=datePrefix(s);String tail=ds==null?s:strip(s.substring(ds.end));
  // Also consume a day marker separated by punctuation, e.g. "пятнадцатого, числа".
  if(ds!=null&&ds.day>0)tail=strip(DATE_WORD.matcher(tail).replaceFirst(""));
  Matcher clock=CLOCK.matcher(tail);
  boolean hasClock=clock.find()&&(ds!=null||norm(tail).startsWith("в ")||norm(tail).startsWith("к "));
  if(ds==null&&!hasClock)return null;
  LocalTime at=LocalTime.of(9,0);String rest=tail;
  if(hasClock){int hour=number(clock.group(1));String raw=clock.group(2)!=null?clock.group(2):clock.group(3)!=null?clock.group(3):clock.group(4);int min=raw==null?0:number(raw);String part=norm(clock.group(5));
   if((part.equals("вечера")||part.equals("вечером")||part.equals("дня"))&&hour<12)hour+=12;
   if((part.equals("утра")||part.equals("ночи")||part.equals("утром"))&&hour==12)hour=0;
   if(hour<0||hour>23||min<0||min>59)return null;at=LocalTime.of(hour,min);rest=strip(tail.substring(clock.end()));
  }else if(Pattern.compile("^(?:в|к)\\s+"+NUM+WORD_BOUND,FLAGS).matcher(tail).find())return null;
  LocalDate day;
  if(ds==null){day=now.toLocalDate();if(!day.atTime(at).isAfter(now.toLocalDateTime()))day=day.plusDays(1);}
  else{day=ds.resolve(now,hasClock?at:LocalTime.MAX);if(day==null)return null;if(!hasClock&&day.equals(now.toLocalDate())&&!day.atTime(at).isAfter(now.toLocalDateTime())){LocalDateTime later=now.toLocalDateTime().plusHours(1).withMinute(0).withSecond(0).withNano(0);day=later.toLocalDate();at=later.toLocalTime();}}
  long due=day.atTime(at).atZone(now.getZone()).toInstant().toEpochMilli();return new Schedule(due,rest);
 }
 static final Pattern REPEAT=Pattern.compile("^(каждый день|ежедневно|каждое утро|по будням|по рабочим дням|каждый рабочий день|каждую неделю|еженедельно|каждый месяц|каждого месяца|ежемесячно|каждый понедельник|каждый вторник|каждую среду|каждый четверг|каждую пятницу|каждую субботу|каждое воскресенье)"+WORD_BOUND,FLAGS);
 static final Pattern MONTHLY_DATE_FIRST=Pattern.compile("^(?:(?:на)\\s+)?("+ORD+"|\\d{1,2}(?:\\s*[-–]?\\s*(?:го|ого|ое|е))?)(?:\\s+числ[ао])?\\s+(?:каждого месяца|каждый месяц|ежемесячно)"+WORD_BOUND,FLAGS);
 static int repeatRule(String word){String w=norm(word);if(w.contains("будням")||w.contains("рабоч"))return RepeatRule.WEEKDAYS;if(w.contains("месяц")||w.contains("месяч"))return RepeatRule.MONTHLY;if(w.contains("недел")||w.contains("понедельник")||w.contains("вторник")||w.contains("среду")||w.contains("четверг")||w.contains("пятницу")||w.contains("субботу")||w.contains("воскресенье"))return RepeatRule.WEEKLY;return RepeatRule.DAILY;}
 // A new line is normally a new task, except when the previous line is just
 // a reminder prefix, recurrence, or date/time waiting for a task title.
 static boolean waitingForTitle(String raw,ZonedDateTime now){
  String spoken=strip(PREFIX.matcher(strip(raw)).replaceFirst(""));
  if(spoken.isEmpty())return true;
  Matcher d=MONTHLY_DATE_FIRST.matcher(spoken);
  if(d.find())spoken=d.group(1)+" числа "+strip(spoken.substring(d.end()));
  Matcher r=REPEAT.matcher(spoken);
  if(r.find()){
   String words=r.group(1), after=strip(spoken.substring(r.end()));
   if(repeatRule(words)==RepeatRule.WEEKLY&&!norm(words).contains("недел"))spoken="в "+words.substring(words.lastIndexOf(' ')+1)+" "+after;
   else spoken=after;
  }
  if(spoken.isEmpty())return true;
  Schedule plan=schedule(spoken,now);
  return plan!=null&&plan.rest.isEmpty();
 }
 static ArrayList<String> logicalTasks(String text,ZonedDateTime now){
  ArrayList<String> lines=new ArrayList<>();
  // Explicit separators always start a different task.
  for(String block:SPLIT_HARD.split(cleanInput(text))){
   String pending="";
   for(String line:block.split("\n+")){
    line=strip(line);if(line.isEmpty())continue;
    if(pending.isEmpty())pending=line;
    else if(waitingForTitle(pending,now)&&!PREFIX.matcher(line).find()&&!REPEAT.matcher(line).find())pending+=" "+line;
    else{lines.add(pending);pending=line;}
   }
   if(!pending.isEmpty())lines.add(pending);
  }
  return lines;
 }
 static ArrayList<TaskStore.Task> parse(String text,String defaultCategory){return parseAt(text,defaultCategory,System.currentTimeMillis());}
 static ArrayList<TaskStore.Task> parseAt(String text,String defaultCategory,long nowMillis){
  ZonedDateTime now=Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault());ArrayList<TaskStore.Task> out=new ArrayList<>();
  for(String raw:logicalTasks(text,now)){String s=strip(raw);if(s.isEmpty())continue;TaskStore.Task t=new TaskStore.Task();t.category=defaultCategory;
   boolean changed=true;while(changed){changed=false;String low=norm(s);
    String[] prefixes={"срочно","важно","работа","личное"};for(String p:prefixes)if(low.startsWith(p+" ")||low.startsWith(p+":")||low.startsWith(p+",")){
     if(p.equals("срочно"))t.priority=2;else if(p.equals("важно"))t.priority=1;else t.category=p.equals("работа")?TaskStore.WORK:TaskStore.PERSONAL;
     s=strip(s.substring(p.length()));changed=true;break;}}
   String spoken=PREFIX.matcher(s).replaceFirst("").trim();
   Matcher dateFirst=MONTHLY_DATE_FIRST.matcher(spoken);
   if(dateFirst.find()){
    t.repeat=RepeatRule.MONTHLY;spoken=dateFirst.group(1)+" числа "+strip(spoken.substring(dateFirst.end()));s=spoken;
   }
   Matcher recurrence=REPEAT.matcher(spoken);if(recurrence.find()){
    String repeatWords=recurrence.group(1);t.repeat=repeatRule(repeatWords);String after=strip(spoken.substring(recurrence.end()));
    String dayWord=repeatWords.substring(repeatWords.lastIndexOf(' ')+1);
    if(t.repeat==RepeatRule.WEEKLY&&!norm(repeatWords).contains("недел"))spoken="в "+dayWord+" "+after;else spoken=after;
    s=spoken;
   }
   Schedule plan=schedule(spoken,now);if(plan!=null&&!plan.rest.isEmpty()){t.due=plan.due;s=plan.rest;}
   else{
    // Date/time at the end of a natural phrase, e.g. "ТО двадцатого в десять".
    Matcher boundary=Pattern.compile("\\s+").matcher(spoken);while(boundary.find()){int pos=boundary.end();Schedule suffix=schedule(spoken.substring(pos),now);if(suffix!=null&&suffix.rest.replaceAll("[.!?.,;\\s]","").isEmpty()){
     String task=spoken.substring(0,boundary.start()).trim();if(!task.isEmpty()){t.due=suffix.due;s=task;break;}}}
   }
   boolean explicitReminder=PREFIX.matcher(strip(raw)).find()||t.repeat!=0;
   if(explicitReminder&&EXPLICIT_CLOCK.matcher(s).find()){
    t.parseWarning="Время не удалось разобрать. Уточни его, например: в 18:00.";
    t.due=0;
   }
   if(t.repeat!=0&&t.parseWarning.isEmpty()){
    t.due=RepeatRule.first(t.due,nowMillis,t.repeat);t.repeatAnchor=t.due;
   }
   if(!s.isEmpty()){t.text=s;out.add(t);}
  }return out;
 }
}
