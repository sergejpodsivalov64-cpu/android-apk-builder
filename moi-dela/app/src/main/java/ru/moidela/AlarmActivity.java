package ru.moidela;
import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.*;

public class AlarmActivity extends Activity {
 String id;
 int dp(float x){return (int)(getResources().getDisplayMetrics().density*x+.5f);}
 @Override public void onCreate(Bundle b){super.onCreate(b);if(android.os.Build.VERSION.SDK_INT>=27){setShowWhenLocked(true);setTurnScreenOn(true);}else getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED|WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);display(getIntent());}
 @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);display(i);}
 void display(Intent i){id=i.getStringExtra("id");if(id==null){finish();return;}boolean test=AlarmSoundService.TEST.equals(id);TaskStore.Task t=TaskStore.get(this,id);
  if(!test&&(t==null||t.done)){finish();return;}
  LinearLayout layout=new LinearLayout(this);layout.setOrientation(1);layout.setGravity(Gravity.CENTER);layout.setPadding(dp(24),dp(24),dp(24),dp(24));layout.setBackgroundColor(0xff15243b);
  TextView head=new TextView(this);head.setText("НАПОМИНАНИЕ");head.setTextColor(0xffb7c8f7);head.setTextSize(17);head.setGravity(Gravity.CENTER);layout.addView(head);
  TextView title=new TextView(this);title.setText(test?"Проверка звука":t.text);title.setTextColor(Color.WHITE);title.setTextSize(28);title.setTypeface(null,Typeface.BOLD);title.setGravity(Gravity.CENTER);title.setPadding(0,dp(22),0,dp(30));layout.addView(title);
  if(!test){add(layout,"Выполнено",()->finishAction(ReminderReceiver.DONE));add(layout,"Отложить на 10 минут",()->finishAction(ReminderReceiver.SNOOZE));add(layout,"Перенести",()->reschedule(t));}
  add(layout,"Отключить звук",()->finishAction(ReminderReceiver.STOP));ScrollView sc=new ScrollView(this);sc.setFillViewport(true);sc.addView(layout);setContentView(sc);
 }
 void add(LinearLayout l,String text,Runnable run){Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setTextSize(19);b.setOnClickListener(v->run.run());LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(64));p.bottomMargin=dp(8);l.addView(b,p);}
 void finishAction(String action){ReminderReceiver.decide(this,id,action);finish();}
 void reschedule(TaskStore.Task t){Calendar start=Calendar.getInstance();start.add(Calendar.MINUTE,10);
  DatePickerDialog date=new DatePickerDialog(this,(d,y,m,day)->new TimePickerDialog(this,(p,h,min)->{
   Calendar c=Calendar.getInstance();c.set(y,m,day,h,min,0);c.set(Calendar.MILLISECOND,0);if(c.getTimeInMillis()<=System.currentTimeMillis()){Toast.makeText(this,"Выбери время в будущем",Toast.LENGTH_SHORT).show();return;}
   ReminderReceiver.decide(this,id,ReminderReceiver.STOP);TaskStore.Task fresh=TaskStore.get(this,t.id);if(fresh!=null&&!fresh.done){fresh.place=null;fresh.due=c.getTimeInMillis();if(fresh.repeat!=0)fresh.repeatAnchor=fresh.due;fresh.notified=false;TaskStore.put(this,fresh);}finish();
  },start.get(Calendar.HOUR_OF_DAY),start.get(Calendar.MINUTE),true).show(),start.get(Calendar.YEAR),start.get(Calendar.MONTH),start.get(Calendar.DAY_OF_MONTH));date.getDatePicker().setMinDate(System.currentTimeMillis()-1000);date.show();
 }
}
