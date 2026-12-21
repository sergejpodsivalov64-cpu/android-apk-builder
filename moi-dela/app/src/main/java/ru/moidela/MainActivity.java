package ru.moidela;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.speech.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;

public class MainActivity extends Activity {
 static final int NOTIFY=43, BACKUP=44, RESTORE=45, CALENDAR_PERMISSION=46, ALARM_TONE=47, PLACE=48;
 static final int BLUE=0xff3867da;
 private LinearLayout root,list,categoryBar,tabBar;
 private TextView summary, shoppingLink;
 private String filter="Все";
 private static final int ACTIVE=0, REPEATING=1, ARCHIVE=2;
 private int section=ACTIVE;
 private boolean dark=false, permissionPending=false;
 private final Handler dayHandler=new Handler(Looper.getMainLooper());
 private final Runnable dayRefresh=new Runnable(){public void run(){if(!quickMode()&&list!=null){refresh();scheduleDayRefresh();}}};
 private void scheduleDayRefresh(){
  dayHandler.removeCallbacks(dayRefresh);
  Calendar tomorrow=CalendarData.day(System.currentTimeMillis());tomorrow.add(Calendar.DATE,1);
  dayHandler.postDelayed(dayRefresh,Math.max(1000,tomorrow.getTimeInMillis()-System.currentTimeMillis()+1000));
 }
 @Override protected void onPause(){super.onPause();dayHandler.removeCallbacks(dayRefresh);}
 private int bg,fg,muted,card;
 private boolean lastNotificationAllowed=false, lastExactAllowed=false;
 private String selectedDay="";
 private TextView toneName;
 private java.util.function.Consumer<PlaceReminder.Place> placeCallback;
 protected boolean quickMode(){return false;}
 private SharedPreferences prefs(){return TaskStore.prefs(this);}
 private int dp(float x){return (int)(getResources().getDisplayMetrics().density*x+.5f);}
 private void colors(){dark=prefs().getBoolean("dark",false);bg=dark?0xff0f1728:0xfff4f6fb;fg=dark?0xfff5f7fc:0xff15243b;muted=dark?0xffaebcd1:0xff63748d;card=dark?0xff1a273d:Color.WHITE;}
 @Override public void onCreate(Bundle b){
  super.onCreate(b);ReminderReceiver.channel(this);lastNotificationAllowed=ReminderReceiver.allowed(this);lastExactAllowed=Build.VERSION.SDK_INT<31||getSystemService(AlarmManager.class).canScheduleExactAlarms();colors();
  if(quickMode()){openQuick(getIntent());return;}
  if(getIntent().getBooleanExtra("voice",false)){startActivity(new Intent(this,VoiceInputActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));finish();return;}
  if(b!=null){section=b.getInt("section",ACTIVE);filter=b.getString("filter","Все");}
  showMain();ReminderReceiver.reschedule(this);
 }
 @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);if(quickMode())openQuick(i);}
 private void openQuick(Intent i){
  selectedDay=i.getStringExtra("selectedDay");if(selectedDay==null)selectedDay="";
  String kind=i.getStringExtra("category");if(TaskStore.WORK.equals(kind)||TaskStore.PERSONAL.equals(kind))filter=kind;
  String id=i.getStringExtra("editId");
  if(id!=null){TaskStore.Task t=TaskStore.get(this,id);if(t==null){toast("Задача уже удалена");finishQuick();}else editTask(t);}
  else if(i.getBooleanExtra("showDay",false))showDayDetails();
  else if(i.getBooleanExtra("manual",false))editTask(null);
  else showVoice();
 }
 private long defaultDue(){
  long date=CalendarData.date(selectedDay);if(date==0||date<CalendarData.day(System.currentTimeMillis()).getTimeInMillis())return 0;
  Calendar c=CalendarData.day(date);c.set(Calendar.HOUR_OF_DAY,9);
  if(c.getTimeInMillis()<=System.currentTimeMillis()){c=Calendar.getInstance();c.add(Calendar.HOUR_OF_DAY,1);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);if(!selectedDay.equals(CalendarData.key(c.getTimeInMillis())))return 0;}
  return c.getTimeInMillis();
 }
 private void showDayDetails(){
  long from=CalendarData.date(selectedDay);if(from==0){finishQuick();return;}
  Calendar end=CalendarData.day(from);end.add(Calendar.DATE,1);
  List<CalendarData.Event> events=CalendarData.events(this,from,end.getTimeInMillis()).get(selectedDay);
  StringBuilder info=new StringBuilder();if(events!=null)for(CalendarData.Event e:events){if(info.length()>0)info.append("\n\n");info.append(e.label());}
  if(info.length()==0)info.append("Нет событий календаря телефона.");
  AlertDialog d=new AlertDialog.Builder(this).setTitle(CalendarData.label(from)).setMessage(info.toString())
   .setPositiveButton("Закрыть",(x,w)->finishQuick()).setNeutralButton("Добавить дело",(x,w)->editTask(null)).create();
  d.setOnCancelListener(x->finishQuick());d.show();
 }
 @Override protected void onResume(){super.onResume();boolean now=ReminderReceiver.allowed(this);boolean exact=Build.VERSION.SDK_INT<31||getSystemService(AlarmManager.class).canScheduleExactAlarms();if((now&&!lastNotificationAllowed)||(exact&&!lastExactAllowed))ReminderReceiver.reschedule(this);lastNotificationAllowed=now;lastExactAllowed=exact;PlaceReminder.syncAll(this);if(!quickMode()&&list!=null){refresh();scheduleDayRefresh();}}
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("section",section);b.putString("filter",filter);}
 private void toast(String message){Toast.makeText(this,message,Toast.LENGTH_SHORT).show();}
 private GradientDrawable rounded(int c,float radius){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(radius));return d;}
 private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
 private LinearLayout horizontal(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 private TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);return t;}
 private TextView label(String s){TextView t=text(s,13,0xff64748b);t.setPadding(0,dp(12),0,dp(4));t.setTypeface(null,Typeface.BOLD);return t;}
 private Button button(String s){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(15);return b;}
 private TextView action(String s,int color,int textColor, View.OnClickListener click){
  TextView t=text(s,15,textColor);t.setGravity(Gravity.CENTER);t.setTypeface(null,Typeface.BOLD);t.setPadding(dp(13),dp(13),dp(13),dp(13));
  t.setBackground(rounded(color,13));t.setClickable(true);t.setFocusable(true);t.setOnClickListener(click);return t;
 }
 private void gap(LinearLayout l,int n){View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(1,dp(n)));}
 private void showMain(){
  colors();
  if(Build.VERSION.SDK_INT>=21){getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);}
  root=vertical();root.setBackgroundColor(bg);root.setPadding(dp(18),dp(18),dp(18),dp(12));setContentView(root);
  LinearLayout header=horizontal();TextView title=text("Мои дела",30,fg);title.setTypeface(null,Typeface.BOLD);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
  header.addView(action("⚙",card,fg,v->showSettings()),new LinearLayout.LayoutParams(dp(48),dp(48)));root.addView(header);
  summary=text("",14,muted);summary.setPadding(0,dp(6),0,dp(14));root.addView(summary);
  LinearLayout actions=horizontal();
  actions.addView(action("🎙  Надиктовать",BLUE,Color.WHITE,v->showVoice()),new LinearLayout.LayoutParams(0,dp(52),1));
  LinearLayout.LayoutParams right=new LinearLayout.LayoutParams(0,dp(52),1);right.leftMargin=dp(8);
  actions.addView(action("+  Новая задача",card,fg,v->editTask(null)),right);root.addView(actions);gap(root,8);
  shoppingLink=action("🛒  Список покупок",card,fg,v->startActivity(new Intent(this,ShoppingActivity.class)));
  root.addView(shoppingLink,new LinearLayout.LayoutParams(-1,dp(48)));gap(root,12);
  tabBar=horizontal();root.addView(tabBar);gap(root,8);
  categoryBar=horizontal();root.addView(categoryBar);gap(root,10);
  ScrollView sc=new ScrollView(this);sc.setFillViewport(true);list=vertical();sc.addView(list,new ScrollView.LayoutParams(-1,-2));root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
  refresh();
 }
 private void drawTabs(){
  tabBar.removeAllViews();String[] tabs={"Активные","Повторные","Архив"};for(int i=0;i<tabs.length;i++){
   final int choice=i;boolean selected=section==choice;
   TextView t=action(tabs[i],selected?BLUE:card,selected?Color.WHITE:muted,v->{section=choice;refresh();});
   t.setTextSize(13);t.setPadding(dp(4),dp(8),dp(4),dp(8));t.setSingleLine(true);
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(43),1);if(i>0)p.leftMargin=dp(7);tabBar.addView(t,p);
  }
  categoryBar.removeAllViews();String[] cats={"Все",TaskStore.WORK,TaskStore.PERSONAL};for(String c:cats){
   boolean selected=c.equals(filter);
   TextView t=action(c,selected?(dark?0xff2a3e61:0xffdce7ff):card,selected?(dark?Color.WHITE:0xff2b55a5):muted,v->{filter=c;refresh();});
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(42),1);if(categoryBar.getChildCount()>0)p.leftMargin=dp(6);categoryBar.addView(t,p);
  }
 }
 private void refresh(){
  if(list==null)return;if(shoppingLink!=null)shoppingLink.setText("🛒  Список покупок  •  "+ShoppingStore.remaining(this));drawTabs();list.removeAllViews();ArrayList<TaskStore.Task> all=TaskStore.load(this);int open=0,work=0,personal=0;
  long now=System.currentTimeMillis();boolean archive=section==ARCHIVE, repeating=section==REPEATING;
  for(TaskStore.Task t:all)if(repeating?!t.done&&t.repeat!=RepeatRule.NONE:TaskStore.activeOn(t,now)){open++;if(TaskStore.WORK.equals(t.category))work++;else personal++;}
  summary.setText((repeating?"Повторных: ":"Осталось: ")+open+"  •  Работа: "+work+"  •  Личное: "+personal);
  ArrayList<TaskStore.Task> shown=archive?TaskStore.visible(this,true,filter):repeating?TaskStore.repeatingVisible(this,filter):TaskStore.activeVisible(this,filter,now);
  if(repeating){
   TextView hint=text("Повторные дела появляются в активных в день напоминания. Здесь можно изменить расписание.",13,muted);
   hint.setPadding(dp(3),dp(2),dp(3),dp(12));list.addView(hint);
  }
  if(shown.isEmpty()){
   TextView empty=text(archive?"Архив пуст":repeating?"Нет повторных задач":"Здесь пока нет дел",17,muted);empty.setGravity(Gravity.CENTER);empty.setPadding(0,dp(32),0,dp(32));list.addView(empty);return;
  }
  for(TaskStore.Task t:shown){
   LinearLayout row=horizontal();row.setBackground(rounded(card,15));row.setPadding(dp(10),dp(10),dp(12),dp(10));
   if(!archive&&!repeating){
    TextView check=text("□",27,BLUE);check.setGravity(Gravity.CENTER);check.setContentDescription("Выполнить: "+t.text);
    check.setOnClickListener(v->completeInList(t));row.addView(check,new LinearLayout.LayoutParams(dp(43),dp(48)));
   }else if(repeating){
    TextView loop=text("↻",24,BLUE);loop.setGravity(Gravity.CENTER);loop.setContentDescription("Повторная задача");row.addView(loop,new LinearLayout.LayoutParams(dp(43),dp(48)));
   }
   LinearLayout detail=vertical();detail.setPadding(dp(6),0,dp(6),0);
   TextView title=text(t.text,Math.max(14,Math.min(24,prefs().getInt("size",18))),fg);title.setTypeface(null,Typeface.BOLD);
   if(archive)title.setPaintFlags(title.getPaintFlags()|android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
   detail.addView(title);
   String meta=t.category+(t.priority==2?"  •  Срочно":t.priority==1?"  •  Важно":"");
   if(t.due>0)meta+="  •  "+(repeating?"Следующее: ":"")+format(t.due);
   if(t.repeat!=0)meta+="  •  ↻ "+RepeatRule.label(t.repeat);
   if(!t.subtasks.isEmpty())meta+="  •  "+t.subDone()+"/"+t.subtasks.size()+" пунктов";
   if(t.place!=null)meta+="  •  📍 "+t.place.display()+(t.notified?" (сигнал завершён)":PlaceReminder.ready(this)&&PlaceReminder.enabled(this)?"":" ("+PlaceReminder.status(this)+")");
   if(archive&&t.doneAt>0)meta+="  •  Выполнено "+format(t.doneAt);
   TextView extra=text(meta,12,t.priority==2?(dark?0xfffbbf83:0xffb45309):muted);extra.setPadding(0,dp(5),0,0);detail.addView(extra);row.addView(detail,new LinearLayout.LayoutParams(0,-2,1));
   detail.setOnClickListener(v->editTask(t));
   TextView more=text(archive?"↶":"›",24,muted);more.setGravity(Gravity.CENTER);more.setContentDescription(archive?"Восстановить":"Редактировать");
   more.setOnClickListener(v->{if(archive){TaskStore.complete(this,t.id,false);refresh();toast("Задача восстановлена");}else editTask(t);});row.addView(more,new LinearLayout.LayoutParams(dp(36),dp(45)));
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(9);list.addView(row,p);
  }
 }
 private void completeInList(TaskStore.Task t){
  Runnable finish=()->{boolean done=TaskStore.completeFromList(this,t.id,t.due);refresh();toast(done?"Дело выполнено":"Задача уже перенесена или недоступна");};
  if(t.repeat==RepeatRule.NONE){finish.run();return;}
  if(TaskStore.futureRepeat(t,System.currentTimeMillis())){refresh();toast("Повторное дело ещё не наступило");return;}
  new AlertDialog.Builder(this).setTitle("Выполнить этот повтор?")
   .setMessage(t.text+"\nСледующая дата будет назначена автоматически.")
   .setNegativeButton("Отмена",null).setPositiveButton("Выполнить",(d,w)->finish.run()).show();
 }
 private String format(long ms){return new SimpleDateFormat("dd.MM.yyyy 'в' HH:mm",new Locale("ru","RU")).format(new Date(ms));}
 private String defaultCategory(){return TaskStore.WORK.equals(filter)||TaskStore.PERSONAL.equals(filter)?filter:prefs().getString("defaultCategory",TaskStore.WORK);}
 private Spinner spinner(String[] options,int pos){
  Spinner s=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,options);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);s.setSelection(Math.max(0,Math.min(options.length-1,pos)));return s;
 }
 private LinearLayout dialogBox(){LinearLayout b=vertical();b.setPadding(dp(22),dp(6),dp(22),dp(8));return b;}
 private ScrollView scroll(LinearLayout b){ScrollView sc=new ScrollView(this);sc.setFillViewport(false);sc.addView(b);return sc;}
 private void finishQuick(){if(quickMode()&&!permissionPending&&!isFinishing())finish();}
 private void requestNotificationIfNeeded(){
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
   permissionPending=true;requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},NOTIFY);
  }else if(!ReminderReceiver.allowed(this))toast("Разреши уведомления в настройках телефона");
 }
 private void renderSubtasks(LinearLayout list,ArrayList<TaskStore.Subtask> values){
  list.removeAllViews();
  for(TaskStore.Subtask item:new ArrayList<>(values)){
   LinearLayout r=horizontal();CheckBox c=new CheckBox(this);c.setText(item.text);c.setTextSize(15);c.setChecked(item.done);c.setOnCheckedChangeListener((btn,on)->item.done=on);r.addView(c,new LinearLayout.LayoutParams(0,-2,1));
   Button remove=button("×");remove.setContentDescription("Удалить пункт "+item.text);remove.setOnClickListener(v->{values.remove(item);renderSubtasks(list,values);});r.addView(remove,new LinearLayout.LayoutParams(dp(48),dp(48)));list.addView(r);
  }
 }
 private void editTask(TaskStore.Task existing){
  final TaskStore.Task t=existing==null?new TaskStore.Task():existing;
  if(existing==null){t.category=defaultCategory();t.due=defaultDue();}
  LinearLayout b=dialogBox();EditText input=new EditText(this);input.setHint("Что нужно сделать?");input.setText(t.text);
  input.setTextSize(18);input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);input.setMinLines(2);b.addView(input);
  b.addView(label("Категория"));Spinner cat=spinner(new String[]{TaskStore.WORK,TaskStore.PERSONAL},TaskStore.PERSONAL.equals(t.category)?1:0);b.addView(cat);
  b.addView(label("Приоритет"));Spinner pr=spinner(new String[]{"Обычный","Важно","Срочно"},t.priority);b.addView(pr);
  b.addView(label("Подзадачи"));ArrayList<TaskStore.Subtask> sub=new ArrayList<>();for(TaskStore.Subtask item:t.subtasks)sub.add(new TaskStore.Subtask(item.text,item.done));
  LinearLayout subList=vertical();b.addView(subList);renderSubtasks(subList,sub);
  LinearLayout subInput=horizontal();EditText subText=new EditText(this);subText.setSingleLine(true);subText.setHint("Новый пункт");subInput.addView(subText,new LinearLayout.LayoutParams(0,-2,1));Button subAdd=button("+");subAdd.setContentDescription("Добавить подзадачу");subInput.addView(subAdd,new LinearLayout.LayoutParams(dp(48),dp(48)));b.addView(subInput);
  subAdd.setOnClickListener(v->{String st=subText.getText().toString().trim();if(st.isEmpty()){subText.setError("Введи пункт");return;}if(sub.size()>=200){toast("Максимум 200 пунктов");return;}sub.add(new TaskStore.Subtask(st,false));subText.setText("");renderSubtasks(subList,sub);});
  b.addView(label("Повторение"));Spinner repeating=spinner(RepeatRule.LABELS,t.repeat);b.addView(repeating);
  TextView repeatHint=text("После выполнения будет создано следующее дело; без даты — в 09:00.",12,0xff53657d);b.addView(repeatHint);
  final PlaceReminder.Place[] place={t.place};
  b.addView(label("Напоминание"));final long[] due={t.due};Button reminder=button(due[0]==0?"Выбрать дату и время":format(due[0]));b.addView(reminder);
  Button clear=button("Без напоминания");clear.setVisibility(due[0]>0?View.VISIBLE:View.GONE);b.addView(clear);
  clear.setOnClickListener(v->{due[0]=0;reminder.setText("Выбрать дату и время");clear.setVisibility(View.GONE);});
  b.addView(label("Или напоминание при приближении"));Button placeButton=button(place[0]==null?"Выбрать место":place[0].display());b.addView(placeButton);Button clearPlace=button("Удалить место");clearPlace.setVisibility(place[0]==null?View.GONE:View.VISIBLE);b.addView(clearPlace);
  clearPlace.setOnClickListener(v->{place[0]=null;placeButton.setText("Выбрать место");clearPlace.setVisibility(View.GONE);repeating.setEnabled(true);});
  repeating.setEnabled(place[0]==null);
  placeButton.setOnClickListener(v->{placeCallback=p->{place[0]=p;placeButton.setText(p.display());clearPlace.setVisibility(View.VISIBLE);due[0]=0;reminder.setText("Выбрать дату и время");clear.setVisibility(View.GONE);repeating.setSelection(0);repeating.setEnabled(false);};Intent i=new Intent(this,PlacePickerActivity.class);try{if(place[0]!=null)i.putExtra("place",place[0].json().toString());startActivityForResult(i,PLACE);}catch(Exception e){toast("Не удалось открыть выбор места");}});
  reminder.setOnClickListener(v->{
   Calendar start=Calendar.getInstance();if(due[0]>0)start.setTimeInMillis(due[0]);
   DatePickerDialog date=new DatePickerDialog(this,(picker,y,m,d)->{
    Calendar selected=Calendar.getInstance();selected.set(y,m,d);selected.set(Calendar.SECOND,0);selected.set(Calendar.MILLISECOND,0);
    new TimePickerDialog(this,(picker2,h,min)->{
     selected.set(Calendar.HOUR_OF_DAY,h);selected.set(Calendar.MINUTE,min);
     if(selected.getTimeInMillis()<System.currentTimeMillis()){toast("Выбери время в будущем");return;}
     due[0]=selected.getTimeInMillis();reminder.setText(format(due[0]));clear.setVisibility(View.VISIBLE);place[0]=null;placeButton.setText("Выбрать место");clearPlace.setVisibility(View.GONE);repeating.setEnabled(true);
    },start.get(Calendar.HOUR_OF_DAY),start.get(Calendar.MINUTE),true).show();
   },start.get(Calendar.YEAR),start.get(Calendar.MONTH),start.get(Calendar.DAY_OF_MONTH));
   date.getDatePicker().setMinDate(System.currentTimeMillis()-1000);date.show();
  });
  AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle(existing==null?"Новая задача":"Редактирование")
   .setView(scroll(b)).setPositiveButton("Сохранить",null).setNegativeButton("Отмена",null);
  if(existing!=null)builder.setNeutralButton("Удалить",null);
  AlertDialog d=builder.create();
  if(existing!=null&&existing.done){Button restore=button("Вернуть в активные");b.addView(restore);restore.setOnClickListener(v->{TaskStore.complete(this,t.id,false);d.dismiss();refresh();toast("Задача восстановлена");});}
  d.setOnDismissListener(x->{placeCallback=null;finishQuick();});
  d.setOnShowListener(x->{
   d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
    String s=input.getText().toString().trim();if(s.isEmpty()){input.setError("Введи задачу");return;}
    String pending=subText.getText().toString().trim();if(!pending.isEmpty()&&sub.size()<200)sub.add(new TaskStore.Subtask(pending,false));
    int rule=place[0]==null?repeating.getSelectedItemPosition():0;
    long next=place[0]==null?due[0]:0;
    boolean changedRule=rule!=t.repeat;
    if(rule!=0&&(next<=0||changedRule||next!=t.due))next=RepeatRule.first(next,System.currentTimeMillis(),rule);
    boolean dueChanged=t.due!=next||!PlaceReminder.same(t.place,place[0]);
    if(rule==0)t.repeatAnchor=0;else if(changedRule||dueChanged||t.repeatAnchor==0)t.repeatAnchor=next;
    t.text=s;t.category=cat.getSelectedItem().toString();t.priority=pr.getSelectedItemPosition();t.due=next;t.repeat=rule;t.place=place[0];t.subtasks=sub;
    if(dueChanged)t.notified=false;try{TaskStore.put(this,t);}catch(Exception ex){toast("Не удалось сохранить задачу");return;}
    if(t.hasReminder()&&!t.done&&!t.notified)requestNotificationIfNeeded();
    refresh();if(t.place!=null&&!PlaceReminder.ready(this))toast("Место сохранено. Разреши геолокацию всегда.");else if(t.place!=null&&!PlaceReminder.enabled(this))toast("Место сохранено. Включи геолокацию.");else toast("Задача сохранена");d.dismiss();finishQuick();
   });
   if(existing!=null)d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Удалить задачу?")
    .setMessage(t.text).setNegativeButton("Отмена",null).setPositiveButton("Удалить",(dd,w)->{TaskStore.delete(this,t.id);refresh();d.dismiss();finishQuick();toast("Задача удалена");}).show());
  });
  d.show();
  if(existing==null){input.requestFocus();if(d.getWindow()!=null)d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);}
 }
 private String alarmToneLabel(){String uri=prefs().getString("alarmTone","");if(uri.isEmpty())return "Мелодия: системный будильник";try{android.media.Ringtone r=android.media.RingtoneManager.getRingtone(this,Uri.parse(uri));return "Мелодия: "+(r==null?"будильник":r.getTitle(this));}catch(Exception e){return "Мелодия: системный будильник";}}
 private void showSettings(){
  LinearLayout b=dialogBox();Switch night=new Switch(this);night.setText("Тёмная тема приложения");night.setChecked(dark);b.addView(night);
  b.addView(label("Цвет виджета"));Spinner color=spinner(new String[]{"Тёмно-синий","Графит","Синий","Светлый"},prefs().getInt("widgetColor",0));b.addView(color);
  b.addView(label("Непрозрачность фона"));Spinner opacity=spinner(new String[]{"40%","60%","80%","100%"},prefs().getInt("opacity",3));b.addView(opacity);
  b.addView(label("Размер текста"));TextView sizeText=text("",16,0xff15243b);b.addView(sizeText);SeekBar size=new SeekBar(this);size.setMax(10);size.setProgress(Math.max(0,Math.min(10,prefs().getInt("size",18)-14)));sizeText.setText((size.getProgress()+14)+" sp");b.addView(size);
  size.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}public void onProgressChanged(SeekBar s,int val,boolean user){sizeText.setText((val+14)+" sp");}});
  b.addView(label("Максимум строк виджета"));Spinner rows=spinner(new String[]{"1","2","3","4","5"},prefs().getInt("rows",5)-1);b.addView(rows);
  b.addView(label("Показывать на виджете"));String wc=prefs().getString("widgetCategory","Все");Spinner scope=spinner(new String[]{"Все",TaskStore.WORK,TaskStore.PERSONAL},TaskStore.WORK.equals(wc)?1:TaskStore.PERSONAL.equals(wc)?2:0);b.addView(scope);
  b.addView(label("Категория новой задачи"));Spinner defaultCat=spinner(new String[]{TaskStore.WORK,TaskStore.PERSONAL},TaskStore.PERSONAL.equals(prefs().getString("defaultCategory",TaskStore.WORK))?1:0);b.addView(defaultCat);
  b.addView(label("Календарь телефона"));Switch calendarSync=new Switch(this);calendarSync.setText("Показывать события календаря");calendarSync.setChecked(prefs().getBoolean("systemCalendar",false));b.addView(calendarSync);
  b.addView(text("События читаются только на телефоне. Доступ можно отключить в любой момент.",13,0xff53657d));
  b.addView(label("Звуковые напоминания"));
  toneName=text(alarmToneLabel(),15,0xff15243b);b.addView(toneName);
  Button chooseTone=button("Выбрать мелодию");b.addView(chooseTone);chooseTone.setOnClickListener(v->{
   Intent picker=new Intent(android.media.RingtoneManager.ACTION_RINGTONE_PICKER);
   String uri=prefs().getString("alarmTone","");
   picker.putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_TYPE,android.media.RingtoneManager.TYPE_ALARM)
    .putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT,true).putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT,false)
    .putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI,android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM))
    .putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,uri.isEmpty()?android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM):Uri.parse(uri));
   try{startActivityForResult(picker,ALARM_TONE);}catch(Exception e){toast("Используется системный звук будильника");}
  });
  TextView volText=text("Громкость приложения: "+prefs().getInt("alarmVolume",100)+"%",14,0xff53657d);b.addView(volText);SeekBar alarmVolume=new SeekBar(this);alarmVolume.setMax(90);alarmVolume.setProgress(prefs().getInt("alarmVolume",100)-10);b.addView(alarmVolume);
  alarmVolume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}public void onProgressChanged(SeekBar s,int val,boolean user){volText.setText("Громкость приложения: "+(val+10)+"%");if(user)prefs().edit().putInt("alarmVolume",val+10).apply();}});
  Switch vibrate=new Switch(this);vibrate.setText("Вибрация до отключения");vibrate.setChecked(prefs().getBoolean("alarmVibrate",true));b.addView(vibrate);vibrate.setOnCheckedChangeListener((btn,checked)->prefs().edit().putBoolean("alarmVibrate",checked).apply());
  b.addView(text("Мелодия повторяется до отключения. Фактическая громкость зависит от системной громкости будильника.",13,0xff53657d));
  Button test=button("Проверить сигнал сейчас");b.addView(test);test.setOnClickListener(v->{
   if(!ReminderReceiver.allowed(this)){requestNotificationIfNeeded();return;}
   try{AlarmSoundService.start(this,AlarmSoundService.TEST,"Проверка звука");startActivity(new Intent(this,AlarmActivity.class).putExtra("id",AlarmSoundService.TEST));}catch(Exception e){toast("Не удалось запустить звук");}
  });
  Button stopAll=button("Отключить все сигналы");b.addView(stopAll);stopAll.setOnClickListener(v->{AlarmSoundService.dismissAll(this);toast("Сигналы отключены");});
  if(Build.VERSION.SDK_INT>=34&&!getSystemService(NotificationManager.class).canUseFullScreenIntent()){
   Button full=button("Разрешить экран будильника");b.addView(full);full.setOnClickListener(v->{try{startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,Uri.parse("package:"+getPackageName())));}catch(Exception e){toast("Настрой разрешение полноэкранных уведомлений в Android");}});
  }
  TextView note=text("Разреши уведомления. Без разрешения на точные будильники Android может доставлять напоминания с задержкой.",13,0xff53657d);b.addView(note);
  Button permission=button("Разрешения уведомлений");b.addView(permission);permission.setOnClickListener(v->startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName())));
  if(Build.VERSION.SDK_INT>=31&&!getSystemService(AlarmManager.class).canScheduleExactAlarms()){
   Button exact=button("Разрешить точные напоминания");b.addView(exact);exact.setOnClickListener(v->{try{startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));}catch(Exception e){toast("Открой настройки телефона");}});
  }
  b.addView(label("Местоположение"));b.addView(text("Напоминания по месту: "+PlaceReminder.status(this)+". Для фоновой работы нужен точный доступ «Всегда».",13,0xff53657d));
  Button locationSettings=button("Настройки геолокации");b.addView(locationSettings);locationSettings.setOnClickListener(v->{try{startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}catch(Exception e){toast("Открой настройки телефона");}});
  b.addView(label("Резервное копирование"));b.addView(text("Перед переустановкой сохрани копию. Восстановление добавит отсутствующие задачи из файла.",13,0xff53657d));
  Button export=button("Сохранить резервную копию");b.addView(export);export.setOnClickListener(v->{
   Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE,"MoiDela-backup.json");
   try{startActivityForResult(i,BACKUP);}catch(Exception e){toast("Не удалось открыть хранилище");}
  });
  Button imp=button("Восстановить из файла");b.addView(imp);imp.setOnClickListener(v->{try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),RESTORE);}catch(Exception e){toast("Не удалось открыть хранилище");}});
  new AlertDialog.Builder(this).setTitle("Настройки").setView(scroll(b)).setNegativeButton("Отмена",null).setPositiveButton("Сохранить",(d,w)->{
   prefs().edit().putBoolean("dark",night.isChecked()).putInt("widgetColor",color.getSelectedItemPosition()).putInt("opacity",opacity.getSelectedItemPosition()).putInt("size",size.getProgress()+14).putInt("rows",rows.getSelectedItemPosition()+1).putString("widgetCategory",scope.getSelectedItem().toString()).putString("defaultCategory",defaultCat.getSelectedItem().toString()).putBoolean("systemCalendar",calendarSync.isChecked()).apply();
   TaskStore.refresh(this);showMain();
   if(calendarSync.isChecked()&&checkSelfPermission(android.Manifest.permission.READ_CALENDAR)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.READ_CALENDAR},CALENDAR_PERMISSION);
  }).show();
 }
 private void showVoice(){
  Intent i=new Intent(this,VoiceInputActivity.class).putExtra("category",defaultCategory()).putExtra("selectedDay",selectedDay).putExtra("autoDictate",true);
  if(quickMode()){i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);startActivity(i);finish();}else startActivity(i);
 }
 @Override public void onRequestPermissionsResult(int code,String[] p,int[] result){
  super.onRequestPermissionsResult(code,p,result);permissionPending=false;
  boolean granted=result.length>0&&result[0]==PackageManager.PERMISSION_GRANTED;
  if(code==NOTIFY){if(granted)ReminderReceiver.reschedule(this);else toast("Напоминания требуют разрешения на уведомления");finishQuick();}
  else if(code==CALENDAR_PERMISSION){if(!granted)toast("События телефона недоступны без разрешения");TaskStore.refresh(this);}
 }
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request==PLACE){
   java.util.function.Consumer<PlaceReminder.Place> callback=placeCallback;placeCallback=null;
   if(result==RESULT_OK&&data!=null&&callback!=null)try{PlaceReminder.Place p=PlaceReminder.Place.from(new JSONObject(data.getStringExtra("place")));if(p!=null)callback.accept(p);}catch(Exception e){toast("Не удалось получить место");}
   return;
  }
  if(result!=RESULT_OK||data==null)return;
  if(request==ALARM_TONE){Uri picked=data.getParcelableExtra(android.media.RingtoneManager.EXTRA_RINGTONE_PICKED_URI);prefs().edit().putString("alarmTone",picked==null?"":picked.toString()).apply();if(toneName!=null)toneName.setText(alarmToneLabel());return;}
  if(data.getData()==null)return;
  Uri uri=data.getData();
  try{
   if(request==BACKUP){try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new IOException();out.write(TaskStore.backup(this).toString(2).getBytes(StandardCharsets.UTF_8));}toast("Резервная копия сохранена");}
   else if(request==RESTORE){ByteArrayOutputStream out=new ByteArrayOutputStream();try(InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new IOException();byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>5_000_000)throw new IOException("Слишком большой файл");out.write(buf,0,n);}}
    int count=TaskStore.restore(this,new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8)));showMain();toast("Восстановлено задач: "+count);boolean hasReminder=false;for(TaskStore.Task t:TaskStore.load(this))if(!t.done&&!t.notified&&t.hasReminder())hasReminder=true;if(hasReminder)requestNotificationIfNeeded();
   }
  }catch(Exception e){toast(request==RESTORE?"Не удалось восстановить: проверь файл":"Не удалось сохранить копию");}
 }
}
