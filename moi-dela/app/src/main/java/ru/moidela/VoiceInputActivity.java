package ru.moidela;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.speech.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.*;

public class VoiceInputActivity extends Activity {
 static final int MIC=61,NOTIFY=62,SYSTEM=63;
 private EditText input;
 private TextView status,reminderPreview;
 private Button voice,save;
 private SpeechRecognizer recognizer;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final int BLUE=Nova.PURPLE;
 private int FG=Nova.FG, SURFACE=Nova.CARD, MUTED=Nova.MUTED, PREVIEW=Nova.LIGHT_TILES[0];
 private boolean dark=false;
 private boolean recording=false,permissionPending=false,saved=false,restoring=false,waitingSystem=false;
 private String beforeSystem="";
 private String selectedDay="", category=TaskStore.WORK, beforeVoice="", lastPartial="";
 private Runnable timeout;
 private String diagnostic="";
 static final String DRAFT="voice_draft",DRAFT_CAT="voice_draft_category",DRAFT_DAY="voice_draft_day";
 private String appVersion(){try{return getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(Exception e){return "8.0";}}
 private SharedPreferences prefs(){return TaskStore.prefs(this);}
 private int dp(float x){return (int)(getResources().getDisplayMetrics().density*x+.5f);}
 private GradientDrawable rounded(int c,int r){GradientDrawable b=new GradientDrawable();b.setColor(c);b.setCornerRadius(dp(r));return b;}
 private TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextColor(color);t.setTextSize(size);return t;}
 private Button button(String s){Button b=new Button(this);b.setText(s);b.setTextSize(14);Nova.button(b,dark?Nova.DARK_TILES[0]:0xffeee8f8,dark?Nova.DARK_INK[0]:Nova.PURPLE,14);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(6);b.setLayoutParams(lp);return b;}
 private LinearLayout.LayoutParams buttonParams(int w,int h,float weight){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(w,h,weight);lp.topMargin=dp(8);return lp;}
 @Override public void onCreate(Bundle b){
  super.onCreate(b);ReminderReceiver.channel(this);dark=prefs().getBoolean("dark",false);if(dark){FG=Nova.DARK_FG;SURFACE=Nova.DARK_CARD;MUTED=Nova.DARK_MUTED;PREVIEW=Nova.DARK_TILES[0];}
  String c=getIntent().getStringExtra("category");if(TaskStore.WORK.equals(c)||TaskStore.PERSONAL.equals(c))category=c;else category=prefs().getString("defaultCategory",TaskStore.WORK);
  String d=getIntent().getStringExtra("selectedDay");if(d!=null)selectedDay=d;
  String draft=prefs().getString(DRAFT,"");
  if(b!=null){draft=b.getString("draft",draft);category=b.getString("category",category);selectedDay=b.getString("day",selectedDay);waitingSystem=b.getBoolean("waitingSystem");beforeSystem=b.getString("beforeSystem","");}
  else if(!draft.trim().isEmpty()){category=prefs().getString(DRAFT_CAT,category);selectedDay=prefs().getString(DRAFT_DAY,selectedDay);}
  boolean auto=b==null&&draft.trim().isEmpty()&&getIntent().getBooleanExtra("autoDictate",false);
  build(draft,auto);
 }
 private void build(String draft,boolean auto){
  LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(20),dp(17),dp(20),dp(15));root.setBackground(rounded(SURFACE,24));
  TextView title=text("Новая задача",23,FG);title.setTypeface(null,Typeface.BOLD);root.addView(title);
  String meta=category+" · v"+appVersion();long selected=CalendarData.date(selectedDay);if(selected>0)meta+=" · "+CalendarData.label(selected);TextView subtitle=text(meta,13,MUTED);subtitle.setPadding(0,dp(3),0,dp(8));root.addView(subtitle);
  input=new EditText(this);input.setId(View.generateViewId());input.setTextSize(18);input.setTextColor(FG);input.setHint("Текст задачи");input.setHintTextColor(MUTED);
  input.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
  input.setMinLines(2);input.setMaxLines(5);input.setGravity(Gravity.TOP|Gravity.START);input.setBackground(rounded(dark?Nova.DARK_BG:0xfff6f1fc,16));input.setPadding(dp(13),dp(13),dp(13),dp(13));
  root.addView(input,new LinearLayout.LayoutParams(-1,-2));input.setText(draft);input.setSelection(input.length());
  status=text(draft.isEmpty()?"Надиктуй задачу или введи текст.":"Черновик восстановлен. Проверь текст и сохрани.",14,MUTED);status.setPadding(0,dp(7),0,dp(8));root.addView(status);
  reminderPreview=text("",15,FG);reminderPreview.setBackground(rounded(PREVIEW,16));reminderPreview.setPadding(dp(13),dp(10),dp(13),dp(10));
  LinearLayout.LayoutParams previewParams=new LinearLayout.LayoutParams(-1,-2);previewParams.setMargins(0,0,0,dp(9));root.addView(reminderPreview,previewParams);
  Button system=button("🎙  Диктовка");Nova.button(system,BLUE,Color.WHITE,16);system.setOnClickListener(v->launchSystem());root.addView(system,buttonParams(-1,dp(50),0));
  LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);root.addView(row);
  voice=button("Встроенный микрофон");voice.setOnClickListener(v->{if(recording)stopListening();else startWithPermission();});row.addView(voice,buttonParams(0,-2,1));
  Button keyboard=button("Клавиатура");keyboard.setOnClickListener(v->{stopCapture();showKeyboard();message("Используй микрофон на клавиатуре.");});LinearLayout.LayoutParams kp=buttonParams(0,-2,1);kp.leftMargin=dp(8);row.addView(keyboard,kp);
  save=button("Сохранить задачу");Nova.button(save,BLUE,Color.WHITE,16);save.setOnClickListener(v->saveTask());root.addView(save,buttonParams(-1,dp(54),0));
  Button examples=button("Примеры голосовых команд");examples.setTextSize(13);examples.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Что можно сказать").setMessage("Напомни двадцатого в 10 про ТО\n\nНапомни каждый месяц пятнадцатого числа в 18:00 передать показания\n\nКаждый день в 9 проверить заявки\n\nДобавь в список покупок молоко и хлеб\n\nПеренеси ТО на завтра в десять\n\nВыполни задачу ТО\n\nДобавь подзадачу взять ключи к задаче монтаж").setPositiveButton("Понятно",null).show());root.addView(examples,buttonParams(-1,-2,0));
  Button close=button("Закрыть");close.setOnClickListener(v->{persistDraft();finish();});root.addView(close,buttonParams(-1,-2,0));
  Button clear=button("Очистить черновик");clear.setTextSize(13);clear.setOnClickListener(v->{stopCapture();input.setText("");message("Черновик очищен.");});root.addView(clear,buttonParams(-1,-2,0));
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);scroll.addView(root);setContentView(scroll);
  getWindow().setLayout(Math.min(getResources().getDisplayMetrics().widthPixels-dp(24),dp(450)),WindowManager.LayoutParams.WRAP_CONTENT);
  getWindow().setSoftInputMode((auto||waitingSystem?WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN:WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
  input.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int st,int before,int count){if(!restoring)persistDraft();updatePreview();}public void afterTextChanged(Editable e){}});
  updatePreview();input.requestFocus();input.postDelayed(()->{if(!isFinishing()&&!recording&&!waitingSystem){if(auto)launchSystem();else showKeyboard();}},250);
 }
 private void showKeyboard(){if(input==null)return;input.requestFocus();getSystemService(InputMethodManager.class).showSoftInput(input,InputMethodManager.SHOW_IMPLICIT);}
 private void hideKeyboard(){if(input!=null)getSystemService(InputMethodManager.class).hideSoftInputFromWindow(input.getWindowToken(),0);}
 private void message(String s){if(status!=null)status.setText(s);}
 private void persistDraft(){if(input==null||saved)return;prefs().edit().putString(DRAFT,input.getText().toString()).putString(DRAFT_CAT,category).putString(DRAFT_DAY,selectedDay).apply();}
 private void commitDraft(){if(input==null||saved)return;prefs().edit().putString(DRAFT,input.getText().toString()).putString(DRAFT_CAT,category).putString(DRAFT_DAY,selectedDay).commit();}
 private void clearDraft(){prefs().edit().remove(DRAFT).remove(DRAFT_CAT).remove(DRAFT_DAY).commit();}
 private void trace(String event){diagnostic=event;prefs().edit().putString("lastVoiceDiagnostic",event).apply();}
 private long defaultDue(){long date=CalendarData.date(selectedDay);if(date==0||date<CalendarData.day(System.currentTimeMillis()).getTimeInMillis())return 0;
  Calendar c=CalendarData.day(date);c.set(Calendar.HOUR_OF_DAY,9);if(c.getTimeInMillis()<=System.currentTimeMillis()){c=Calendar.getInstance();c.add(Calendar.HOUR_OF_DAY,1);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);if(!selectedDay.equals(CalendarData.key(c.getTimeInMillis())))return 0;}return c.getTimeInMillis();}
 private ArrayList<TaskStore.Task> parsedTasks(String content){
  ArrayList<TaskStore.Task> tasks;
  try{tasks=VoiceParser.parse(content,category);}
  catch(RuntimeException|LinkageError e){tasks=new ArrayList<>();TaskStore.Task literal=new TaskStore.Task();literal.text=content;literal.category=category;tasks.add(literal);}
  long due=defaultDue();for(TaskStore.Task t:tasks)if(t.due==0&&due>0&&t.parseWarning.isEmpty())t.due=due;
  return tasks;
 }
 private void updatePreview(){
  if(reminderPreview==null||input==null)return;
  String content=input.getText().toString().trim();if(content.isEmpty()){reminderPreview.setVisibility(View.GONE);save.setText("Сохранить задачу");save.setEnabled(true);return;}
  reminderPreview.setVisibility(View.VISIBLE);
  SmartCommand command=SmartCommand.parse(content,TaskStore.load(this),System.currentTimeMillis());
  if(command!=null){save.setText("Выполнить команду");save.setEnabled(command.valid());reminderPreview.setText(command.preview());reminderPreview.setTextColor(command.valid()?FG:0xff8a4c13);reminderPreview.setBackground(rounded(command.valid()?PREVIEW:0xfffff3df,16));return;}
  save.setText("Сохранить задачу");save.setEnabled(true);
  ArrayList<TaskStore.Task> tasks=parsedTasks(content);StringBuilder details=new StringBuilder();boolean warning=false,blocked=false;
  java.text.SimpleDateFormat dateFormat=new java.text.SimpleDateFormat("EEEE, dd.MM.yyyy 'в' HH:mm",new Locale("ru","RU"));
  for(int j=0;j<Math.min(3,tasks.size());j++){
   TaskStore.Task t=tasks.get(j);if(j>0)details.append("\n\n");
   details.append("Задача: ").append(t.text);
   if(!t.parseWarning.isEmpty()){details.append("\n").append(t.parseWarning);warning=true;blocked=true;}
   else if(t.due>0){details.append("\nНапоминание: ").append(dateFormat.format(new Date(t.due)));if(t.due<=System.currentTimeMillis()){details.append(" (время прошло)");warning=true;}}
   else if(content.toLowerCase(Locale.ROOT).contains("напомни")){details.append("\nДата не распознана — уточни число и время.");warning=true;}
   else details.append("\nБез напоминания");
   if(t.repeat!=0)details.append("\nПовтор: ").append(RepeatRule.label(t.repeat));
  }
  for(TaskStore.Task t:tasks)if(!t.parseWarning.isEmpty())blocked=true;
  save.setEnabled(!blocked&&!tasks.isEmpty());
  if(tasks.size()>3)details.append("\nИ ещё задач: ").append(tasks.size()-3);
  if(tasks.isEmpty()){details.append("Не удалось выделить задачу. Уточни текст.");warning=true;}
  reminderPreview.setText(details.toString());reminderPreview.setTextColor(warning?0xff8a4c13:FG);
  reminderPreview.setBackground(rounded(warning?0xfffff3df:PREVIEW,16));
 }
 private void saveTask(){
  if(saved)return;stopCapture();String content=input.getText().toString().trim();if(content.isEmpty()){input.setError("Нужен текст задачи");return;}
  SmartCommand command=SmartCommand.parse(content,TaskStore.load(this),System.currentTimeMillis());
  if(command!=null){
   if(!command.valid()){message(command.error);return;}save.setEnabled(false);
   boolean needsNotification;
   try{needsNotification=command.apply(this);}catch(RuntimeException e){save.setEnabled(true);message("Команда не выполнена. Проверь задачу.");commitDraft();return;}
   saved=true;clearDraft();hideKeyboard();Toast.makeText(this,"Команда выполнена",Toast.LENGTH_SHORT).show();
   if(needsNotification&&Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){permissionPending=true;requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},NOTIFY);}else finish();return;
  }
  ArrayList<TaskStore.Task> tasks=parsedTasks(content);if(tasks.isEmpty()){input.setError("Не удалось выделить задачу");return;}
  for(TaskStore.Task t:tasks)if(!t.parseWarning.isEmpty()){message(t.parseWarning);return;}
  save.setEnabled(false);message("Сохраняю задачу…");
  try{
   TaskStore.upsert(this,tasks);
   for(TaskStore.Task t:tasks)if(TaskStore.get(this,t.id)==null)throw new IllegalStateException("Нет записанной задачи");
  }catch(Exception e){save.setEnabled(true);trace("ошибка сохранения: "+e.getClass().getSimpleName());message("Не удалось сохранить. Черновик остался — попробуй ещё раз.");commitDraft();return;}
  saved=true;clearDraft();trace("сохранено задач: "+tasks.size());message("Сохранено");hideKeyboard();Toast.makeText(this,tasks.size()==1?"Задача сохранена":"Сохранено задач: "+tasks.size(),Toast.LENGTH_SHORT).show();
  boolean reminder=false;for(TaskStore.Task t:tasks)if(t.due>0)reminder=true;
  if(reminder&&Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
   permissionPending=true;requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},NOTIFY);
  }else finish();
 }
 private void startWithPermission(){
  if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){permissionPending=true;requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},MIC);return;}
  startCapture();
 }
 @Override public void onRequestPermissionsResult(int code,String[] p,int[] results){
  super.onRequestPermissionsResult(code,p,results);permissionPending=false;
  boolean granted=results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED;
  if(code==MIC){if(granted)startCapture();else{message("Нет разрешения на встроенный микрофон. Можно диктовать через клавиатуру.");showKeyboard();}}
  else if(code==NOTIFY){if(granted)ReminderReceiver.reschedule(this);else Toast.makeText(this,"Для напоминаний разреши уведомления",Toast.LENGTH_SHORT).show();finish();}
 }
 private void launchSystem(){
  if(waitingSystem)return;
  stopCapture();beforeSystem=input.getText().toString().trim();commitDraft();hideKeyboard();
  waitingSystem=true;trace("запуск обычной диктовки");message("Ожидаю распознанный текст…");
  try{startActivityForResult(speechIntent().putExtra(RecognizerIntent.EXTRA_PROMPT,"Скажи, что нужно сделать"),SYSTEM);}
  catch(Exception e){waitingSystem=false;trace("системная диктовка недоступна");message("Системная диктовка недоступна. Используй микрофон клавиатуры или встроенный.");showKeyboard();}
 }
 private String systemResult(Intent data){
  if(data==null||data.getExtras()==null)return "";Bundle b=data.getExtras();
  for(String key:new String[]{RecognizerIntent.EXTRA_RESULTS,SpeechRecognizer.RESULTS_RECOGNITION,Intent.EXTRA_TEXT}){
   try{Object val=b.get(key);if(val instanceof CharSequence&&!val.toString().trim().isEmpty())return val.toString().trim();
    if(val instanceof List)for(Object x:(List<?>)val)if(x instanceof CharSequence&&!x.toString().trim().isEmpty())return x.toString().trim();
    if(val instanceof CharSequence[])for(CharSequence x:(CharSequence[])val)if(x!=null&&!x.toString().trim().isEmpty())return x.toString().trim();
   }catch(Exception ignored){}
  }return "";
 }
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request!=SYSTEM)return;waitingSystem=false;String recognized=systemResult(data);
  if(!recognized.isEmpty()){
   beforeVoice=beforeSystem;insertSpeech(recognized);trace("системная диктовка передала текст");message("Текст получен. Нажми «Сохранить задачу».");
  }else{trace("системная диктовка без текста, код "+result);message("Диктовка не передала текст. Черновик сохранён; можно использовать клавиатуру.");showKeyboard();}
 }
 private Intent speechIntent(){return new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE,"ru-RU").putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true).putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,3);}
 private void startCapture(){
  if(recording)return;if(!SpeechRecognizer.isRecognitionAvailable(this)){message("Встроенная служба недоступна. Используй микрофон клавиатуры.");trace("нет встроенной службы");showKeyboard();return;}
  hideKeyboard();beforeVoice=input.getText().toString().trim();lastPartial="";message("Включаю микрофон…");trace("запуск встроенного микрофона");
  try{
   final SpeechRecognizer active=SpeechRecognizer.createSpeechRecognizer(this);recognizer=active;recording=true;voice.setText("Остановить");
   active.setRecognitionListener(new RecognitionListener(){
    boolean current(){return recognizer==active&&!isFinishing();}
    public void onReadyForSpeech(Bundle p){if(current()){message("Слушаю… Говори.");trace("микрофон готов");}}
    public void onBeginningOfSpeech(){}public void onRmsChanged(float r){}public void onBufferReceived(byte[] b){}
    public void onEndOfSpeech(){if(current()){message("Распознаю…");scheduleTimeout(12000);}}
    public void onPartialResults(Bundle b){if(current()){String s=first(b);if(!s.isEmpty()){lastPartial=s;insertSpeech(s);trace("получен промежуточный текст");}}}
    public void onEvent(int e,Bundle b){}
    public void onError(int e){if(current()){trace("ошибка распознавания "+e);boolean partial=!lastPartial.isEmpty();stopCapture();message(partial?"Часть текста получена. Проверь и сохрани.":"Не удалось распознать (код "+e+"). Используй микрофон клавиатуры.");if(!partial)showKeyboard();}}
    public void onResults(Bundle b){if(current()){String s=first(b);if(!s.isEmpty())insertSpeech(s);boolean has=!s.isEmpty()||!lastPartial.isEmpty();trace(has?"получен текст":"пустой результат");stopCapture();message(has?"Текст получен. Нажми «Сохранить задачу».":"Пустой результат. Попробуй микрофон клавиатуры.");if(!has)showKeyboard();}}
   });active.startListening(speechIntent());scheduleTimeout(60000);
  }catch(Exception e){trace("ошибка запуска "+e.getClass().getSimpleName());stopCapture();message("Не удалось включить микрофон. Используй клавиатуру.");showKeyboard();}
 }
 private String first(Bundle b){if(b==null)return "";try{ArrayList<String> a=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);if(a!=null)for(String s:a)if(s!=null&&!s.trim().isEmpty())return s.trim();}catch(Exception ignored){}return "";}
 private void insertSpeech(String s){String combined=beforeVoice.isEmpty()?s:beforeVoice+"\n"+s;input.setText(combined);input.setSelection(input.length());commitDraft();}
 private void scheduleTimeout(long ms){if(timeout!=null)handler.removeCallbacks(timeout);timeout=()->{trace("время ожидания истекло");boolean partial=!lastPartial.isEmpty();stopCapture();message(partial?"Текст получен частично. Проверь и сохрани.":"Нет ответа от службы. Используй микрофон клавиатуры.");if(!partial)showKeyboard();};handler.postDelayed(timeout,ms);}
 private void stopListening(){if(recognizer==null)return;try{voice.setEnabled(false);message("Распознаю…");recognizer.stopListening();scheduleTimeout(12000);}catch(Exception e){stopCapture();message("Запись остановлена. Проверь текст.");}}
 private void stopCapture(){if(timeout!=null){handler.removeCallbacks(timeout);timeout=null;}SpeechRecognizer old=recognizer;recognizer=null;recording=false;if(old!=null){try{old.cancel();}catch(Exception ignored){}try{old.destroy();}catch(Exception ignored){}}if(voice!=null){voice.setText("Встроенный микрофон");voice.setEnabled(true);}}
 @Override protected void onSaveInstanceState(Bundle b){if(input!=null)b.putString("draft",input.getText().toString());b.putString("category",category);b.putString("day",selectedDay);b.putBoolean("waitingSystem",waitingSystem);b.putString("beforeSystem",beforeSystem);super.onSaveInstanceState(b);}
 @Override protected void onPause(){commitDraft();super.onPause();}
 @Override protected void onStop(){stopCapture();super.onStop();}
 @Override protected void onDestroy(){stopCapture();super.onDestroy();}
}
