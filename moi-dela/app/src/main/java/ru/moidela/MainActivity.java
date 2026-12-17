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
 public void onCreate(Bundle b){super.onCreate(b);showMain();if(getIntent().getBooleanExtra("voice",false))showVoice();}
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
 void showVoice(){if(!SpeechRecognizer.isRecognitionAvailable(this)){Toast.makeText(this,"На телефоне нет службы распознавания речи",Toast.LENGTH_LONG).show();return;}
 LinearLayout box=new LinearLayout(this);box.setPadding(30,20,30,20);box.setOrientation(1);TextView hint=text("Удерживай кнопку, говори и отпусти",17);box.addView(hint);Button press=button("🎙  ДЕРЖАТЬ ДЛЯ ЗАПИСИ");box.addView(press);
 final AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Новая задача голосом").setView(box).setNegativeButton("Отмена",(d,w)->stopSpeech()).create();
 press.setOnTouchListener((v,e)->{if(e.getAction()==MotionEvent.ACTION_DOWN){hint.setText("Слушаю...");startSpeech(hint,dialog);return true;}if(e.getAction()==MotionEvent.ACTION_UP||e.getAction()==MotionEvent.ACTION_CANCEL){hint.setText("Распознаю...");if(recognizer!=null&&listening){recognizer.stopListening();listening=false;}return true;}return false;});dialog.setOnDismissListener(d->stopSpeech());dialog.show();}
 void startSpeech(TextView hint,AlertDialog dialog){stopSpeech();recognizer=SpeechRecognizer.createSpeechRecognizer(this);recognizer.setRecognitionListener(new RecognitionListener(){
 public void onReadyForSpeech(Bundle p){}public void onBeginningOfSpeech(){}public void onRmsChanged(float r){}public void onBufferReceived(byte[] b){}public void onEndOfSpeech(){}public void onPartialResults(Bundle b){}public void onEvent(int t,Bundle b){}
 public void onError(int e){listening=false;hint.setText("Не удалось распознать. Попробуй ещё раз.");}
 public void onResults(Bundle b){listening=false;ArrayList<String> a=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);if(a!=null&&!a.isEmpty()){add(a.get(0));dialog.dismiss();Toast.makeText(MainActivity.this,"Задача добавлена",Toast.LENGTH_SHORT).show();}else hint.setText("Не расслышал. Попробуй ещё раз.");}
 });Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"ru-RU");i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,false);i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true);try{recognizer.startListening(i);listening=true;}catch(Exception e){hint.setText("Ошибка запуска микрофона");}}
 void stopSpeech(){if(recognizer!=null){try{recognizer.cancel();recognizer.destroy();}catch(Exception ignored){}recognizer=null;}listening=false;}
 protected void onDestroy(){stopSpeech();super.onDestroy();}
}