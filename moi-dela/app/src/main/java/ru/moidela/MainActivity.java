package ru.moidela;
import android.app.*;import android.appwidget.*;import android.content.*;import android.content.res.ColorStateList;import android.graphics.Color;import android.os.*;import android.speech.*;import android.view.*;import android.widget.*;import org.json.*;import java.util.*;
public class MainActivity extends Activity {
 LinearLayout list,root; TextView count; EditText input; SpeechRecognizer recognizer; boolean listening=false; int blue=Color.rgb(56,103,218);
 android.content.SharedPreferences prefs(){return getSharedPreferences("tasks",0);}
 JSONArray tasks(){try{return new JSONArray(prefs().getString("items","[]"));}catch(Exception e){return new JSONArray();}}
 void save(JSONArray a){prefs().edit().putString("items",a.toString()).apply();refreshWidget();}
 void refreshWidget(){AppWidgetManager m=AppWidgetManager.getInstance(this);int[] ids=m.getAppWidgetIds(new ComponentName(this,TaskWidget.class));new TaskWidget().onUpdate(this,m,ids);}
 void add(String s){if(s==null||s.trim().isEmpty())return;try{JSONArray a=tasks();a.put(new JSONObject().put("text",s.trim()).put("done",false));save(a);refresh();}catch(Exception ignored){}}
 TextView text(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setPadding(10,14,10,14);return t;}
 Button button(String s){Button b=new Button(this);b.setText(s);b.setAllCaps(false);return b;}
 protected boolean quickMode(){return false;}
 public void onCreate(Bundle b){
  super.onCreate(b);
  if(quickMode()){showVoice();return;}
  if(getIntent().getBooleanExtra("voice",false)){
   startActivity(new Intent(this,QuickVoiceActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));finish();return;
  }
  showMain();
 }
 @Override protected void onResume(){super.onResume();if(!quickMode()&&list!=null)refresh();}
 void showMain(){boolean dark=prefs().getBoolean("dark",false);int fg=dark?Color.WHITE:Color.rgb(27,40,63);root=new LinearLayout(this);root.setOrientation(1);root.setPadding(24,28,24,16);root.setBackgroundColor(dark?Color.rgb(22,33,53):Color.rgb(245,247,252));setContentView(root);
 TextView heading=text("Мои дела",27);heading.setTextColor(fg);heading.setTypeface(null,1);root.addView(heading);
 count=text("",15);count.setTextColor(fg);root.addView(count);
 input=new EditText(this);input.setSingleLine(false);input.setHint("Что нужно сделать?");input.setTextColor(fg);input.setHintTextColor(dark?0xffaabbcc:0xff667788);root.addView(input);
 Button add=button("+ Добавить задачу");root.addView(add);add.setOnClickListener(v->{add(input.getText().toString());input.setText("");});
 Button mic=button("🎙  Надиктовать задачу");root.addView(mic);mic.setOnClickListener(v->showVoice());
 ScrollView sc=new ScrollView(this);list=new LinearLayout(this);list.setOrientation(1);sc.addView(list);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
 Button settings=button("⚙ Настройки");root.addView(settings);settings.setOnClickListener(v->showSettings());refresh();}
 void refresh(){if(list==null)return;list.removeAllViews();JSONArray a=tasks();int active=0;boolean hide=prefs().getBoolean("hide",true);boolean dark=prefs().getBoolean("dark",false);int size=prefs().getInt("size",18);
 for(int i=0;i<a.length();i++){JSONObject obj=a.optJSONObject(i);if(obj==null)continue;boolean done=obj.optBoolean("done");if(!done)active++;if(done&&hide)continue;final int index=i;CheckBox cb=new CheckBox(this);cb.setText(obj.optString("text"));cb.setTextSize(size);cb.setTextColor(dark?Color.WHITE:0xff172033);cb.setPadding(4,12,4,12);cb.setChecked(done);cb.setOnCheckedChangeListener((v,checked)->{JSONArray items=tasks();JSONObject item=items.optJSONObject(index);if(item!=null){try{item.put("done",checked);}catch(Exception ignored){}save(items);refresh();}});list.addView(cb);}
 count.setText("Осталось дел: "+active);refreshWidget();}
 void showSettings(){LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(28,18,28,8);
 Switch dark=new Switch(this);dark.setText("Тёмная тема");dark.setChecked(prefs().getBoolean("dark",false));box.addView(dark);
 Switch hide=new Switch(this);hide.setText("Скрывать выполненные");hide.setChecked(prefs().getBoolean("hide",true));box.addView(hide);
 TextView label=text("Размер текста",17);box.addView(label);SeekBar seek=new SeekBar(this);seek.setMax(14);seek.setProgress(prefs().getInt("size",18)-14);box.addView(seek);
 new AlertDialog.Builder(this).setTitle("Настройки").setView(box).setPositiveButton("Сохранить",(d,w)->{prefs().edit().putBoolean("dark",dark.isChecked()).putBoolean("hide",hide.isChecked()).putInt("size",seek.getProgress()+14).apply();showMain();}).setNegativeButton("Отмена",null).show();}
 private static final int MIC_PERMISSION=41, SYSTEM_VOICE=42;
 private final Handler speechHandler=new Handler(Looper.getMainLooper());
 private boolean holding=false, released=false;
 private String pendingResult=null;
 private AlertDialog voiceDialog;
 private boolean systemVoiceActive=false;
 private Runnable speechTimeout;

 void showVoice(){
  if(voiceDialog!=null && voiceDialog.isShowing())return;
  if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
   requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},MIC_PERMISSION);return;
  }
  openVoiceDialog();
 }
 @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
  super.onRequestPermissionsResult(code,permissions,results);
  if(code!=MIC_PERMISSION)return;
  if(results.length>0&&results[0]==android.content.pm.PackageManager.PERMISSION_GRANTED)openVoiceDialog();
  else {AlertDialog denied=new AlertDialog.Builder(this).setTitle("Нужен доступ к микрофону")
   .setMessage("Разреши микрофон в настройках приложения или попробуй системную диктовку.")
   .setPositiveButton("Настройки",(d,w)->startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName()))))
   .setNeutralButton("Системная диктовка",(d,w)->systemVoice()).setNegativeButton("Отмена",null).create();
   denied.setOnDismissListener(d->{if(quickMode()&&!systemVoiceActive)finish();});denied.show();}

 }
 void openVoiceDialog(){
  LinearLayout box=new LinearLayout(this);box.setPadding(30,20,30,20);box.setOrientation(1);
  TextView hint=text("Нажми и держи кнопку. Скажи задачу и отпусти.",17);box.addView(hint);
  Button press=button("🎙  ДЕРЖАТЬ ДЛЯ ЗАПИСИ");box.addView(press);
  Button fallback=button("Обычная голосовая диктовка");box.addView(fallback);
  final AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Новая задача голосом").setView(box).setNegativeButton("Отмена",null).create();
  voiceDialog=dialog;
  boolean available=SpeechRecognizer.isRecognitionAvailable(this);
  press.setEnabled(available);
  if(!available)hint.setText("Встроенная служба недоступна. Попробуй обычную диктовку.");
  press.setOnTouchListener((v,e)->{
   switch(e.getActionMasked()){
    case MotionEvent.ACTION_DOWN:
     if(recognizer==null&&!holding){holding=true;released=false;pendingResult=null;press.setPressed(true);startSpeech(hint,dialog,press);}
     return true;
    case MotionEvent.ACTION_UP:
     press.setPressed(false);
     if(holding){holding=false;released=true;
      if(pendingResult!=null){saveVoice(pendingResult,dialog);}
      else if(recognizer!=null&&listening){
       hint.setText("Распознаю…");press.setEnabled(false);
       try{recognizer.stopListening();scheduleTimeout(hint,press,12000);}catch(Exception err){speechFailed(hint,press,"Не удалось завершить запись.");}
      }
     }return true;
    case MotionEvent.ACTION_CANCEL:
     press.setPressed(false);stopSpeech();press.setEnabled(true);hint.setText("Запись отменена. Нажми и держи кнопку.");return true;
    default:return true;
   }
  });
  fallback.setOnClickListener(v->{if(systemVoice())dialog.dismiss();});
  if(quickMode()){
   EditText manual=new EditText(this);manual.setHint("Или введи задачу");manual.setSingleLine(false);
   manual.setVisibility(View.GONE);box.addView(manual);
   Button type=button("Ввести вручную");box.addView(type);
   type.setOnClickListener(v->{
    if(manual.getVisibility()!=View.VISIBLE){
     stopSpeech();press.setVisibility(View.GONE);fallback.setVisibility(View.GONE);
     hint.setText("Новая задача");manual.setVisibility(View.VISIBLE);type.setText("Сохранить");
     manual.requestFocus();manual.post(()->((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(manual,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT));
    }else if(!manual.getText().toString().trim().isEmpty()){
     saveVoice(manual.getText().toString(),dialog);
    }else manual.setError("Введи задачу");
   });
  }
  dialog.setOnDismissListener(d->{stopSpeech();if(voiceDialog==dialog)voiceDialog=null;if(quickMode()&&!systemVoiceActive&&!isFinishing())finish();});
  dialog.show();
 }
 private Intent voiceIntent(){
  Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
  i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
  i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"ru-RU");
  i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,3);
  return i;
 }
 void startSpeech(TextView hint,AlertDialog dialog,Button press){
  hint.setText("Включаю микрофон…");
  try{
   final SpeechRecognizer active=SpeechRecognizer.createSpeechRecognizer(this);recognizer=active;listening=true;
   active.setRecognitionListener(new RecognitionListener(){
    boolean current(){return recognizer==active&&dialog.isShowing();}
    public void onReadyForSpeech(Bundle p){if(current()&&holding)hint.setText("Слушаю… Говори.");}
    public void onBeginningOfSpeech(){}
    public void onRmsChanged(float r){}
    public void onBufferReceived(byte[] b){}
    public void onEndOfSpeech(){if(current())hint.setText(holding?"Обрабатываю речь. Отпусти кнопку.":"Распознаю…");}
    public void onPartialResults(Bundle b){if(current()&&holding){String s=firstResult(b);if(s!=null)hint.setText(s);}}
    public void onEvent(int t,Bundle b){}
    public void onError(int e){if(current())speechFailed(hint,press,speechError(e));}
    public void onResults(Bundle b){
     if(!current())return;
     String result=firstResult(b);
     if(result==null){speechFailed(hint,press,"Не расслышал. Попробуй ещё раз.");return;}
     clearRecognizer();
     if(released){saveVoice(result,dialog);}
     else if(holding){pendingResult=result;hint.setText(result+"\nОтпусти кнопку, чтобы сохранить.");}
    }
   });
   Intent i=voiceIntent();i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true);
   active.startListening(i);scheduleTimeout(hint,press,60000);
  }catch(Exception e){speechFailed(hint,press,"Не удалось включить микрофон. Попробуй обычную диктовку.");}
 }
 private String firstResult(Bundle b){
  if(b==null)return null;ArrayList<String> a=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
  if(a!=null)for(String s:a){if(s!=null&&!s.trim().isEmpty())return s.trim();}return null;
 }
 private void scheduleTimeout(TextView hint,Button press,long ms){
  if(speechTimeout!=null)speechHandler.removeCallbacks(speechTimeout);
  speechTimeout=()->speechFailed(hint,press,"Ответ от службы не получен. Попробуй обычную диктовку.");
  speechHandler.postDelayed(speechTimeout,ms);
 }
 private void speechFailed(TextView hint,Button press,String message){
  stopSpeech();press.setPressed(false);press.setEnabled(true);hint.setText(message);
 }
 private String speechError(int e){
  switch(e){
   case 1:case 2:return "Ошибка сети. Проверь интернет или попробуй обычную диктовку.";
   case 3:return "Ошибка микрофона. Проверь, не занят ли он.";
   case 4:return "Служба распознавания не ответила. Попробуй обычную диктовку.";
   case 5:return "Служба прервала запись. Попробуй ещё раз.";
   case 6:case 7:return "Речь не распознана. Дождись надписи «Слушаю» и говори.";
   case 8:return "Служба занята. Попробуй ещё раз.";
   case 9:return "Нет доступа к микрофону. Проверь разрешения телефона.";
   case 12:case 13:return "Русский язык недоступен. Попробуй обычную диктовку.";
   default:return "Ошибка распознавания ("+e+"). Попробуй обычную диктовку.";
  }
 }
 private void saveVoice(String s,AlertDialog dialog){
  stopSpeech();add(s);dialog.dismiss();Toast.makeText(this,"Задача добавлена",Toast.LENGTH_SHORT).show();
 }
 private boolean systemVoice(){
  systemVoiceActive=true;
  try{Intent i=voiceIntent();i.putExtra(RecognizerIntent.EXTRA_PROMPT,"Скажи, что нужно сделать");startActivityForResult(i,SYSTEM_VOICE);return true;}
  catch(ActivityNotFoundException e){Toast.makeText(this,"Нет системной службы диктовки. Можно использовать микрофон клавиатуры.",Toast.LENGTH_LONG).show();}
  catch(Exception e){Toast.makeText(this,"Не удалось запустить диктовку.",Toast.LENGTH_LONG).show();}
  systemVoiceActive=false;return false;
 }
 @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
  super.onActivityResult(requestCode,resultCode,data);
  if(requestCode==SYSTEM_VOICE){
   systemVoiceActive=false;
   if(resultCode==RESULT_OK&&data!=null){
   ArrayList<String> a=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
   if(a!=null&&!a.isEmpty()&&a.get(0)!=null&&!a.get(0).trim().isEmpty()){add(a.get(0));Toast.makeText(this,"Задача добавлена",Toast.LENGTH_SHORT).show();}
   }
   if(quickMode())finish();
  }
 }
 private void clearRecognizer(){
  if(speechTimeout!=null){speechHandler.removeCallbacks(speechTimeout);speechTimeout=null;}
  SpeechRecognizer old=recognizer;recognizer=null;listening=false;
  if(old!=null){try{old.cancel();}catch(Exception ignored){}try{old.destroy();}catch(Exception ignored){}}
 }
 void stopSpeech(){holding=false;released=false;pendingResult=null;clearRecognizer();}
 @Override protected void onStop(){if(voiceDialog!=null)voiceDialog.dismiss();stopSpeech();super.onStop();}
 @Override protected void onDestroy(){stopSpeech();super.onDestroy();}
}