package ru.moidela;

import android.app.*;
import android.content.*;
import android.os.*;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import java.lang.reflect.Method;

/** Device smoke test for the real editor, persistence, draft restore and widget layout. */
public class VoiceSmokeInstrumentation extends Instrumentation {
 @Override public void onCreate(Bundle args){super.onCreate(args);start();}
 private static void require(boolean condition,String name){if(!condition)throw new AssertionError(name);}
 private EditText findEdit(View v){
  if(v instanceof EditText)return (EditText)v;
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int j=0;j<g.getChildCount();j++){EditText found=findEdit(g.getChildAt(j));if(found!=null)return found;}}
  return null;
 }
 private Button findSave(View v){
  if(v instanceof Button&&"Сохранить задачу".contentEquals(((Button)v).getText()))return (Button)v;
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int j=0;j<g.getChildCount();j++){Button found=findSave(g.getChildAt(j));if(found!=null)return found;}}
  return null;
 }
 private void stage(String name){android.util.Log.i("MoiDelaSmoke",name);}
 private void ui(Runnable r){java.util.concurrent.atomic.AtomicReference<Throwable> error=new java.util.concurrent.atomic.AtomicReference<>();runOnMainSync(()->{try{r.run();}catch(Throwable e){error.set(e);}});if(error.get()!=null)throw new AssertionError("UI action",error.get());}
 private Activity launch(){
  Intent i=new Intent(getTargetContext(),VoiceInputActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
  Activity a=startActivitySync(i);waitForIdleSync();return a;
 }
 @Override public void onStart(){
  Bundle results=new Bundle();
  try{
   Context c=getTargetContext();SharedPreferences p=c.getSharedPreferences("tasks",Context.MODE_PRIVATE);p.edit().clear().commit();
   stage("android voice parser");require(VoiceParser.parse("Через 15 минут проверить камеры",TaskStore.WORK).get(0).due>System.currentTimeMillis(),"relative command");require(VoiceParser.parse("Купить ключи. Следующая задача позвонить Саше",TaskStore.WORK).size()==2,"multiple tasks");
   stage("manual launch");Activity a=launch();stage("manual editor launched");ui(()->{
    EditText e=findEdit(a.getWindow().getDecorView());require(e!=null,"editor");
    e.setText("Проверить камеры");Button b=findSave(a.getWindow().getDecorView());require(b!=null,"save button");b.performClick();
   });waitForIdleSync();require(p.getString("items","").contains("Проверить камеры"),"manual task persisted");
   stage("manual task stored; voice launch");Activity v=launch();stage("voice editor launched");ui(()->{
    try{Method m=VoiceInputActivity.class.getDeclaredMethod("onActivityResult",int.class,int.class,Intent.class);m.setAccessible(true);Intent data=new Intent().putStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS,new java.util.ArrayList<>(java.util.Arrays.asList("Позвонить Саше")));m.invoke(v,VoiceInputActivity.SYSTEM,Activity.RESULT_OK,data);}
    catch(Exception e){throw new AssertionError("insert recognized text",e);}
    EditText e=findEdit(v.getWindow().getDecorView());require(e.getText().toString().contains("Позвонить Саше"),"recognized text displayed");
    findSave(v.getWindow().getDecorView()).performClick();
   });waitForIdleSync();require(p.getString("items","").contains("Позвонить Саше"),"recognized task persisted");
   stage("voice task stored; draft launch");Activity draft=launch();ui(()->{findEdit(draft.getWindow().getDecorView()).setText("Черновик");draft.finish();});waitForIdleSync();
   stage("draft written; restore");Activity restored=launch();ui(()->{require(findEdit(restored.getWindow().getDecorView()).getText().toString().equals("Черновик"),"draft restored");restored.finish();});waitForIdleSync();
   stage("calendar apply");ui(()->{
    RemoteViews views=new RemoteViews(c.getPackageName(),R.layout.widget);
    views.setTextViewText(R.id.day0,"1");views.setViewLayoutHeight(R.id.week0,48,TypedValue.COMPLEX_UNIT_DIP);
    View w=views.apply(c,new FrameLayout(c));
    require(w.findViewById(R.id.day41)!=null,"calendar grid");require(w.findViewById(R.id.mic)!=null,"mic control");require(w.findViewById(R.id.add)!=null,"manual control");
    require(w.findViewById(R.id.week0).getLayoutParams().height>0,"dynamic calendar height");
   });
   results.putString("stream","\nVOICE_WIDGET_SMOKE_PASS\n");finish(Activity.RESULT_OK,results);
  }catch(Throwable e){android.util.Log.e("MoiDelaSmoke","FAILED",e);results.putString("stream","\nVOICE_WIDGET_SMOKE_FAIL: "+android.util.Log.getStackTraceString(e)+"\n");finish(Activity.RESULT_CANCELED,results);}
 }
}
