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
 static final int MIC=41, SYSTEM_VOICE=42, NOTIFY=43, BACKUP=44, RESTORE=45, CALENDAR_PERMISSION=46;
 static final int BLUE=0xff3867da;
 private LinearLayout root,list,categoryBar,tabBar;
 private TextView summary;
 private String filter="Все";
 private boolean archive=false, dark=false, transition=false, switchingVoice=false, waitingExternal=false, permissionPending=false;
 private int bg,fg,muted,card;
 private boolean lastNotificationAllowed=false;
 private AlertDialog voiceDialog,reviewDialog;
 private EditText reviewInput;
 private TextView reviewStatus;
 private String selectedDay="";
 private boolean reviewAutoPending=false;
 private SpeechRecognizer recognizer;
 private boolean holding=false,released=false,listening=false;
 private String pendingResult=null;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private Runnable timeout;
 protected boolean quickMode(){return false;}
 private SharedPreferences prefs(){return TaskStore.prefs(this);}
 private int dp(float x){return (int)(getResources().getDisplayMetrics().density*x+.5f);}
 private void colors(){dark=prefs().getBoolean("dark",false);bg=dark?0xff0f1728:0xfff4f6fb;fg=dark?0xfff5f7fc:0xff15243b;muted=dark?0xffaebcd1:0xff63748d;card=dark?0xff1a273d:Color.WHITE;}
 @Override public void onCreate(Bundle b){
  super.onCreate(b);ReminderReceiver.channel(this);lastNotificationAllowed=ReminderReceiver.allowed(this);colors();
  if(b!=null){waitingExternal=b.getBoolean("waitingVoice");selectedDay=b.getString("selectedDay","");}
  if(!quickMode()){
   if(getIntent().getBooleanExtra("voice",false)){startActivity(new Intent(this,QuickVoiceActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));finish();return;}
   showMain();
  }
  if(b!=null&&b.getBoolean("reviewOpen")){
   showReview(b.getString("reviewText",""),waitingExternal?"Ожидаю результат диктовки…":"Проверь текст и сохрани.",false);return;
  }
  if(quickMode()&&!waitingExternal)openQuick(getIntent());
 }
 @Override protected void onSaveInstanceState(Bundle b){
  b.putBoolean("waitingVoice",waitingExternal);b.putString("selectedDay",selectedDay);
  if(reviewDialog!=null&&reviewDialog.isShowing()){b.putBoolean("reviewOpen",true);b.putString("reviewText",reviewInput.getText().toString());}
  super.onSaveInstanceState(b);
 }
 @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);if(quickMode()&&!waitingExternal&&(reviewDialog==null||!reviewDialog.isShowing()))openQuick(i);}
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
 @Override protected void onResume(){super.onResume();boolean now=ReminderReceiver.allowed(this);if(now&&!lastNotificationAllowed)ReminderReceiver.reschedule(this);lastNotificationAllowed=now;if(!quickMode()&&list!=null)refresh();}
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
  actions.addView(action("+  Новая задача",card,fg,v->editTask(null)),right);root.addView(actions);gap(root,14);
  tabBar=horizontal();root.addView(tabBar);gap(root,8);
  categoryBar=horizontal();root.addView(categoryBar);gap(root,10);
  ScrollView sc=new ScrollView(this);sc.setFillViewport(true);list=vertical();sc.addView(list,new ScrollView.LayoutParams(-1,-2));root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
  refresh();
 }
 private void drawTabs(){
  tabBar.removeAllViews();String[] tabs={"Активные","Архив"};for(int i=0;i<2;i++){
   final boolean a=i==1;boolean selected=archive==a;
   TextView t=action(tabs[i],selected?BLUE:card,selected?Color.WHITE:muted,v->{archive=a;refresh();});
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(43),1);if(i>0)p.leftMargin=dp(7);tabBar.addView(t,p);
  }
  categoryBar.removeAllViews();String[] cats={"Все",TaskStore.WORK,TaskStore.PERSONAL};for(String c:cats){
   boolean selected=c.equals(filter);
   TextView t=action(c,selected?(dark?0xff2a3e61:0xffdce7ff):card,selected?(dark?Color.WHITE:0xff2b55a5):muted,v->{filter=c;refresh();});
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(42),1);if(categoryBar.getChildCount()>0)p.leftMargin=dp(6);categoryBar.addView(t,p);
  }
 }
 private void refresh(){
  if(list==null)return;drawTabs();list.removeAllViews();ArrayList<TaskStore.Task> all=TaskStore.load(this);int open=0,work=0,personal=0;
  for(TaskStore.Task t:all)if(!t.done){open++;if(TaskStore.WORK.equals(t.category))work++;else personal++;}
  summary.setText("Осталось: "+open+"  •  Работа: "+work+"  •  Личное: "+personal);
  ArrayList<TaskStore.Task> shown=TaskStore.visible(this,archive,filter);
  if(shown.isEmpty()){
   TextView empty=text(archive?"Архив пуст":"Здесь пока нет дел",17,muted);empty.setGravity(Gravity.CENTER);empty.setPadding(0,dp(32),0,dp(32));list.addView(empty);return;
  }
  for(TaskStore.Task t:shown){
   LinearLayout row=horizontal();row.setBackground(rounded(card,15));row.setPadding(dp(10),dp(10),dp(12),dp(10));
   if(!archive){
    TextView check=text("□",27,BLUE);check.setGravity(Gravity.CENTER);check.setContentDescription("Выполнить: "+t.text);
    check.setOnClickListener(v->{TaskStore.complete(this,t.id,true);refresh();toast("Дело выполнено");});row.addView(check,new LinearLayout.LayoutParams(dp(43),dp(48)));
   }
   LinearLayout detail=vertical();detail.setPadding(dp(6),0,dp(6),0);
   TextView title=text(t.text,Math.max(14,Math.min(24,prefs().getInt("size",18))),fg);title.setTypeface(null,Typeface.BOLD);
   if(archive)title.setPaintFlags(title.getPaintFlags()|android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
   detail.addView(title);
   String meta=t.category+(t.priority==2?"  •  Срочно":t.priority==1?"  •  Важно":"");
   if(t.due>0)meta+="  •  "+format(t.due);
   if(archive&&t.doneAt>0)meta+="  •  Выполнено "+format(t.doneAt);
   TextView extra=text(meta,12,t.priority==2?(dark?0xfffbbf83:0xffb45309):muted);extra.setPadding(0,dp(5),0,0);detail.addView(extra);row.addView(detail,new LinearLayout.LayoutParams(0,-2,1));
   detail.setOnClickListener(v->editTask(t));
   TextView more=text(archive?"↶":"›",24,muted);more.setGravity(Gravity.CENTER);more.setContentDescription(archive?"Восстановить":"Редактировать");
   more.setOnClickListener(v->{if(archive){TaskStore.complete(this,t.id,false);refresh();toast("Задача восстановлена");}else editTask(t);});row.addView(more,new LinearLayout.LayoutParams(dp(36),dp(45)));
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(9);list.addView(row,p);
  }
 }
 private String format(long ms){return new SimpleDateFormat("dd.MM.yyyy 'в' HH:mm",new Locale("ru","RU")).format(new Date(ms));}
 private String defaultCategory(){return TaskStore.WORK.equals(filter)||TaskStore.PERSONAL.equals(filter)?filter:prefs().getString("defaultCategory",TaskStore.WORK);}
 private Spinner spinner(String[] options,int pos){
  Spinner s=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,options);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);s.setSelection(Math.max(0,Math.min(options.length-1,pos)));return s;
 }
 private LinearLayout dialogBox(){LinearLayout b=vertical();b.setPadding(dp(22),dp(6),dp(22),dp(8));return b;}
 private ScrollView scroll(LinearLayout b){ScrollView sc=new ScrollView(this);sc.setFillViewport(false);sc.addView(b);return sc;}
 private void finishQuick(){if(quickMode()&&!transition&&!waitingExternal&&!permissionPending&&!isFinishing())finish();}
 private void requestNotificationIfNeeded(){
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
   permissionPending=true;requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},NOTIFY);
  }else if(!ReminderReceiver.allowed(this))toast("Разреши уведомления в настройках телефона");
 }
 private void editTask(TaskStore.Task existing){
  final TaskStore.Task t=existing==null?new TaskStore.Task():existing;
  if(existing==null){t.category=defaultCategory();t.due=defaultDue();}
  LinearLayout b=dialogBox();EditText input=new EditText(this);input.setHint("Что нужно сделать?");input.setText(t.text);
  input.setTextSize(18);input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);input.setMinLines(2);b.addView(input);
  b.addView(label("Категория"));Spinner cat=spinner(new String[]{TaskStore.WORK,TaskStore.PERSONAL},TaskStore.PERSONAL.equals(t.category)?1:0);b.addView(cat);
  b.addView(label("Приоритет"));Spinner pr=spinner(new String[]{"Обычный","Важно","Срочно"},t.priority);b.addView(pr);
  b.addView(label("Напоминание"));final long[] due={t.due};Button reminder=button(due[0]==0?"Выбрать дату и время":format(due[0]));b.addView(reminder);
  Button clear=button("Без напоминания");clear.setVisibility(due[0]>0?View.VISIBLE:View.GONE);b.addView(clear);
  clear.setOnClickListener(v->{due[0]=0;reminder.setText("Выбрать дату и время");clear.setVisibility(View.GONE);});
  reminder.setOnClickListener(v->{
   Calendar start=Calendar.getInstance();if(due[0]>0)start.setTimeInMillis(due[0]);
   DatePickerDialog date=new DatePickerDialog(this,(picker,y,m,d)->{
    Calendar selected=Calendar.getInstance();selected.set(y,m,d);selected.set(Calendar.SECOND,0);selected.set(Calendar.MILLISECOND,0);
    new TimePickerDialog(this,(picker2,h,min)->{
     selected.set(Calendar.HOUR_OF_DAY,h);selected.set(Calendar.MINUTE,min);
     if(selected.getTimeInMillis()<System.currentTimeMillis()){toast("Выбери время в будущем");return;}
     due[0]=selected.getTimeInMillis();reminder.setText(format(due[0]));clear.setVisibility(View.VISIBLE);
    },start.get(Calendar.HOUR_OF_DAY),start.get(Calendar.MINUTE),true).show();
   },start.get(Calendar.YEAR),start.get(Calendar.MONTH),start.get(Calendar.DAY_OF_MONTH));
   date.getDatePicker().setMinDate(System.currentTimeMillis()-1000);date.show();
  });
  AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle(existing==null?"Новая задача":"Редактирование")
   .setView(scroll(b)).setPositiveButton("Сохранить",null).setNegativeButton("Отмена",null);
  if(existing!=null)builder.setNeutralButton("Удалить",null);
  AlertDialog d=builder.create();
  if(existing!=null&&existing.done){Button restore=button("Вернуть в активные");b.addView(restore);restore.setOnClickListener(v->{TaskStore.complete(this,t.id,false);d.dismiss();refresh();toast("Задача восстановлена");});}
  d.setOnDismissListener(x->finishQuick());
  d.setOnShowListener(x->{
   d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
    String s=input.getText().toString().trim();if(s.isEmpty()){input.setError("Введи задачу");return;}
    boolean dueChanged=t.due!=due[0];t.text=s;t.category=cat.getSelectedItem().toString();t.priority=pr.getSelectedItemPosition();t.due=due[0];
    if(dueChanged)t.notified=false;try{TaskStore.put(this,t);}catch(Exception ex){toast("Не удалось сохранить задачу");return;}
    if(t.due>0&&!t.done&&!t.notified)requestNotificationIfNeeded();refresh();toast("Задача сохранена");d.dismiss();finishQuick();
   });
   if(existing!=null)d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Удалить задачу?")
    .setMessage(t.text).setNegativeButton("Отмена",null).setPositiveButton("Удалить",(dd,w)->{TaskStore.delete(this,t.id);refresh();d.dismiss();finishQuick();toast("Задача удалена");}).show());
  });
  d.show();
  if(existing==null){input.requestFocus();if(d.getWindow()!=null)d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);}
 }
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
  b.addView(label("Напоминания"));
  TextView note=text("Разреши уведомления. Без разрешения на точные будильники Android может доставлять напоминания с задержкой.",13,0xff53657d);b.addView(note);
  Button permission=button("Разрешения уведомлений");b.addView(permission);permission.setOnClickListener(v->startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName())));
  if(Build.VERSION.SDK_INT>=31&&!getSystemService(AlarmManager.class).canScheduleExactAlarms()){
   Button exact=button("Разрешить точные напоминания");b.addView(exact);exact.setOnClickListener(v->{try{startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));}catch(Exception e){toast("Открой настройки телефона");}});
  }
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
 private void showVoice(){showReview("","Нажми «Диктовка» и скажи задачу.",true);}
 private void showReview(String initial,String status,boolean autoLaunch){
  if(reviewDialog!=null&&reviewDialog.isShowing()){
   if(initial!=null&&!initial.isEmpty())reviewInput.setText(initial);reviewStatus.setText(status);return;
  }
  LinearLayout b=dialogBox();reviewStatus=text(status,14,0xff53657d);reviewStatus.setPadding(0,dp(6),0,dp(6));b.addView(reviewStatus);
  if(!selectedDay.isEmpty()&&defaultDue()>0)b.addView(text("Дата задачи: "+CalendarData.label(CalendarData.date(selectedDay)),13,BLUE));
  reviewInput=new EditText(this);reviewInput.setHint("Текст задачи");reviewInput.setText(initial);reviewInput.setTextSize(18);reviewInput.setMinLines(2);
  reviewInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);b.addView(reviewInput);
  Button system=button("🎙  Диктовка");system.setBackgroundTintList(ColorStateList.valueOf(BLUE));system.setTextColor(Color.WHITE);b.addView(system);
  Button nativeButton=button("Встроенный микрофон");b.addView(nativeButton);
  TextView note=text("Можно исправить текст или использовать микрофон клавиатуры. Для нескольких дел скажи «следующая задача».",12,0xff63748d);b.addView(note);
  AlertDialog d=new AlertDialog.Builder(this).setTitle("Добавить задачу").setView(scroll(b)).setPositiveButton("Сохранить",null).setNegativeButton("Отмена",null).create();reviewDialog=d;
  system.setOnClickListener(v->launchSystemFromReview());nativeButton.setOnClickListener(v->showNativeVoice());
  d.setOnShowListener(x->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   String content=reviewInput.getText().toString().trim();if(content.isEmpty()){reviewInput.setError("Нужен текст задачи");return;}
   if(addSpoken(content)){d.dismiss();finishQuick();}else reviewStatus.setText("Не удалось сохранить. Текст остался в поле.");
  }));
  d.setOnDismissListener(x->{if(reviewDialog==d){reviewDialog=null;reviewInput=null;reviewStatus=null;}reviewAutoPending=false;finishQuick();});
  d.show();if(d.getWindow()!=null)d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
  if(autoLaunch){reviewAutoPending=true;handler.postDelayed(()->{if(reviewAutoPending&&reviewDialog==d&&d.isShowing()&&!isFinishing()){reviewAutoPending=false;launchSystemFromReview();}},250);}
 }
 private void launchSystemFromReview(){
  if(waitingExternal)return;if(reviewStatus!=null)reviewStatus.setText("Ожидаю результат диктовки…");
  if(!systemVoice()&&reviewStatus!=null)reviewStatus.setText("Системная диктовка недоступна. Попробуй встроенный микрофон или клавиатуру.");
 }
 private void showNativeVoice(){
  if(voiceDialog!=null&&voiceDialog.isShowing())return;
  if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
   permissionPending=true;requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},MIC);return;
  }
  openVoiceDialog();
 }
 @Override public void onRequestPermissionsResult(int code,String[] p,int[] result){
  super.onRequestPermissionsResult(code,p,result);permissionPending=false;
  boolean granted=result.length>0&&result[0]==PackageManager.PERMISSION_GRANTED;
  if(code==MIC){if(granted)openVoiceDialog();else if(reviewStatus!=null)reviewStatus.setText("Нет разрешения на микрофон. Используй системную диктовку или клавиатуру.");}
  else if(code==NOTIFY){if(granted)ReminderReceiver.reschedule(this);else toast("Напоминания требуют разрешения на уведомления");finishQuick();}
  else if(code==CALENDAR_PERMISSION){if(!granted)toast("События телефона недоступны без разрешения");TaskStore.refresh(this);}
 }
 private void openVoiceDialog(){
  LinearLayout b=dialogBox();TextView hint=text("Нажми, дождись надписи «Слушаю» и говори.",17,0xff15243b);hint.setPadding(0,dp(8),0,dp(10));b.addView(hint);
  Button press=button("🎙  Начать диктовку");press.setBackgroundTintList(ColorStateList.valueOf(BLUE));press.setTextColor(Color.WHITE);b.addView(press,new LinearLayout.LayoutParams(-1,dp(64)));
  AlertDialog d=new AlertDialog.Builder(this).setTitle("Встроенный микрофон").setView(b).setNegativeButton("Назад",null).create();voiceDialog=d;
  boolean available=SpeechRecognizer.isRecognitionAvailable(this);press.setEnabled(available);if(!available)hint.setText("Встроенная служба недоступна.");
  press.setOnClickListener(v->{
   if(recognizer==null){holding=false;released=true;pendingResult=null;press.setText("Остановить и распознать");startSpeech(hint,d,press);}
   else if(listening){released=true;hint.setText("Распознаю…");press.setEnabled(false);try{recognizer.stopListening();scheduleTimeout(hint,press,12000);}catch(Exception ex){speechFailed(hint,press,"Не удалось завершить запись.");}}
  });
  d.setOnDismissListener(dd->{stopSpeech();if(voiceDialog==d)voiceDialog=null;});d.show();
 }
 private Intent voiceIntent(){return new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE,"ru-RU").putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,3);}
 private void startSpeech(TextView hint,AlertDialog d,Button press){
  hint.setText("Включаю микрофон…");
  try{
   final SpeechRecognizer active=SpeechRecognizer.createSpeechRecognizer(this);recognizer=active;listening=true;
   active.setRecognitionListener(new RecognitionListener(){
    boolean current(){return recognizer==active&&d.isShowing();}
    public void onReadyForSpeech(Bundle p){if(current())hint.setText("Слушаю… Говори.");}
    public void onBeginningOfSpeech(){}public void onRmsChanged(float r){}public void onBufferReceived(byte[] b){}
    public void onEndOfSpeech(){if(current())hint.setText("Распознаю…");}
    public void onPartialResults(Bundle b){if(current()){String s=first(b);if(s!=null)hint.setText(s);}}
    public void onEvent(int t,Bundle b){}
    public void onError(int e){if(current())speechFailed(hint,press,speechError(e));}
    public void onResults(Bundle b){if(!current())return;String result=first(b);
     if(result==null){speechFailed(hint,press,"Не расслышал. Попробуй ещё раз.");return;}
     clearRecognizer();d.dismiss();showReview(result,"Результат получен. Проверь текст и нажми «Сохранить».",false);
    }
   });
   active.startListening(voiceIntent().putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true));scheduleTimeout(hint,press,60000);
  }catch(Exception e){speechFailed(hint,press,"Не удалось включить микрофон. Попробуй обычную диктовку.");}
 }
 private String first(Bundle b){if(b==null)return null;ArrayList<String> a=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);if(a!=null)for(String s:a)if(s!=null&&!s.trim().isEmpty())return s.trim();return null;}
 private void scheduleTimeout(TextView hint,Button press,long ms){if(timeout!=null)handler.removeCallbacks(timeout);timeout=()->speechFailed(hint,press,"Нет ответа. Попробуй обычную диктовку.");handler.postDelayed(timeout,ms);}
 private void speechFailed(TextView hint,Button press,String s){stopSpeech();press.setPressed(false);press.setEnabled(true);press.setText("🎙  Начать диктовку");hint.setText(s);}
 private String speechError(int e){switch(e){case 1:case 2:return "Ошибка сети. Проверь интернет.";case 3:return "Ошибка микрофона.";case 6:case 7:return "Речь не распознана. Дождись надписи «Слушаю».";case 8:return "Служба занята. Попробуй ещё раз.";case 9:return "Нет доступа к микрофону.";case 12:case 13:return "Русский язык недоступен. Попробуй системную диктовку.";default:return "Ошибка распознавания ("+e+"). Попробуй обычную диктовку.";}}
 private void clearRecognizer(){if(timeout!=null){handler.removeCallbacks(timeout);timeout=null;}SpeechRecognizer old=recognizer;recognizer=null;listening=false;if(old!=null){try{old.cancel();}catch(Exception ignored){}try{old.destroy();}catch(Exception ignored){}}}
 private void stopSpeech(){holding=false;released=false;pendingResult=null;clearRecognizer();}
 private boolean addSpoken(String s){
  ArrayList<TaskStore.Task> tasks=VoiceParser.parse(s,defaultCategory());if(tasks.isEmpty()){toast("Нет задачи для сохранения");return false;}
  long date=defaultDue();for(TaskStore.Task t:tasks)if(t.due==0&&date>0)t.due=date;
  try{TaskStore.upsert(this,tasks);}catch(Exception e){toast("Ошибка записи задач");return false;}
  boolean due=false;for(TaskStore.Task t:tasks){if(TaskStore.get(this,t.id)==null){toast("Не удалось проверить сохранение");return false;}if(t.due>0)due=true;}
  if(due)requestNotificationIfNeeded();refresh();toast(tasks.size()==1?"Задача добавлена":"Добавлено задач: "+tasks.size());return true;
 }
 private boolean systemVoice(){
  waitingExternal=true;
  try{startActivityForResult(voiceIntent().putExtra(RecognizerIntent.EXTRA_PROMPT,"Скажи, что нужно сделать"),SYSTEM_VOICE);return true;}
  catch(Exception e){waitingExternal=false;return false;}
 }
 private String resultText(Intent data){
  if(data==null)return "";Bundle extras=data.getExtras();if(extras==null)return "";
  for(String key:new String[]{RecognizerIntent.EXTRA_RESULTS,SpeechRecognizer.RESULTS_RECOGNITION,Intent.EXTRA_TEXT}){
   try{Object value=extras.get(key);if(value instanceof CharSequence&&!value.toString().trim().isEmpty())return value.toString().trim();
    if(value instanceof List)for(Object item:(List<?>)value)if(item instanceof CharSequence&&!item.toString().trim().isEmpty())return item.toString().trim();
    if(value instanceof CharSequence[])for(CharSequence item:(CharSequence[])value)if(item!=null&&!item.toString().trim().isEmpty())return item.toString().trim();
   }catch(Exception ignored){}
  }return "";
 }
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request==SYSTEM_VOICE){
   waitingExternal=false;String recognized=resultText(data);
   if(!recognized.isEmpty())showReview(recognized,"Результат получен. Проверь текст и нажми «Сохранить».",false);
   else showReview("","Служба не передала текст. Повтори диктовку или введи задачу вручную.",false);
   return;
  }
  if(result!=RESULT_OK||data==null||data.getData()==null)return;
  Uri uri=data.getData();
  try{
   if(request==BACKUP){try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new IOException();out.write(TaskStore.backup(this).toString(2).getBytes(StandardCharsets.UTF_8));}toast("Резервная копия сохранена");}
   else if(request==RESTORE){ByteArrayOutputStream out=new ByteArrayOutputStream();try(InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new IOException();byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>5_000_000)throw new IOException("Слишком большой файл");out.write(buf,0,n);}}
    int count=TaskStore.restore(this,new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8)));showMain();toast("Восстановлено задач: "+count);boolean hasReminder=false;for(TaskStore.Task t:TaskStore.load(this))if(!t.done&&!t.notified&&t.due>0)hasReminder=true;if(hasReminder)requestNotificationIfNeeded();
   }
  }catch(Exception e){toast(request==RESTORE?"Не удалось восстановить: проверь файл":"Не удалось сохранить копию");}
 }
 @Override protected void onStop(){stopSpeech();super.onStop();}
 @Override protected void onDestroy(){stopSpeech();super.onDestroy();}
}
