package ru.moidela;
import java.time.*;
import java.time.temporal.ChronoUnit;

final class RepeatRule {
 static final int NONE=0, DAILY=1, WEEKDAYS=2, WEEKLY=3, MONTHLY=4;
 static final String[] LABELS={"Без повтора","Каждый день","По будням","Каждую неделю","Каждый месяц"};
 static int valid(int r){return Math.max(NONE,Math.min(MONTHLY,r));}
 static String label(int r){return LABELS[valid(r)];}
 static boolean weekend(LocalDate d){return d.getDayOfWeek()==DayOfWeek.SATURDAY||d.getDayOfWeek()==DayOfWeek.SUNDAY;}
 static long first(long due,long now,int r){
  if(r==NONE)return due;
  ZoneId zone=ZoneId.systemDefault();ZonedDateTime ref=Instant.ofEpochMilli(now).atZone(zone);
  ZonedDateTime z=due>0?Instant.ofEpochMilli(due).atZone(zone):ref.toLocalDate().atTime(9,0).atZone(zone);
  if(due==0&&!z.isAfter(ref))z=z.plusDays(1);
  if(r==WEEKDAYS)while(weekend(z.toLocalDate()))z=z.plusDays(1);
  if(!z.isAfter(ref))return next(z.toInstant().toEpochMilli(),now,r);
  return z.toInstant().toEpochMilli();
 }
 /** First occurrence strictly after both the original anchor and the completion time. */
 static long next(long anchor,long after,int rule){
  if(anchor<=0||rule==NONE)return 0;
  ZoneId zone=ZoneId.systemDefault();ZonedDateTime a=Instant.ofEpochMilli(anchor).atZone(zone);
  ZonedDateTime ref=Instant.ofEpochMilli(Math.max(after,anchor)).atZone(zone);
  long offset;
  if(rule==MONTHLY){long m=ChronoUnit.MONTHS.between(YearMonth.from(a),YearMonth.from(ref));offset=Math.max(1,m);}
  else{long days=ChronoUnit.DAYS.between(a.toLocalDate(),ref.toLocalDate());offset=Math.max(1,rule==WEEKLY?days/7:days);}
  for(int j=0;j<20;j++,offset++){
   LocalDate d;
   if(rule==MONTHLY){YearMonth m=YearMonth.from(a).plusMonths(offset);d=m.atDay(Math.min(a.getDayOfMonth(),m.lengthOfMonth()));}
   else d=a.toLocalDate().plusDays(rule==WEEKLY?offset*7:offset);
   if(rule==WEEKDAYS&&weekend(d))continue;
   ZonedDateTime z=d.atTime(a.toLocalTime()).atZone(zone);
   if(z.isAfter(ref))return z.toInstant().toEpochMilli();
  }
  throw new IllegalStateException("Нет следующей даты");
 }
}
