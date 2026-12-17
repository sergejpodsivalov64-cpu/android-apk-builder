package ru.moidela;
import android.app.*;import android.appwidget.*;import android.content.*;import android.widget.*;import org.json.*;
public class TaskWidget extends AppWidgetProvider {
 @Override public void onReceive(Context c,Intent intent){
  super.onReceive(c,intent);
  if(Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())){
   AppWidgetManager m=AppWidgetManager.getInstance(c);
   onUpdate(c,m,m.getAppWidgetIds(new ComponentName(c,TaskWidget.class)));
  }
 }
 public void onUpdate(Context c,AppWidgetManager m,int[] ids){
 StringBuilder s=new StringBuilder();int count=0;
 try{JSONArray a=new JSONArray(c.getSharedPreferences("tasks",0).getString("items","[]"));for(int i=0;i<a.length();i++){JSONObject o=a.getJSONObject(i);if(!o.optBoolean("done")){count++;if(count<=5){if(s.length()>0)s.append("\n");s.append("□  ").append(o.optString("text"));}}}}catch(Exception ignored){}
 for(int id:ids){RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget);
 v.setTextViewText(R.id.tasks,s.length()==0?"Все дела выполнены":s.toString());
 v.setTextViewText(R.id.count,count+" дел");
 Intent voice=new Intent(c,QuickVoiceActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
 PendingIntent voicePi=PendingIntent.getActivity(c,1,voice,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 v.setOnClickPendingIntent(R.id.mic,voicePi);
 Intent open=new Intent(c,MainActivity.class);
 PendingIntent openPi=PendingIntent.getActivity(c,2,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 v.setOnClickPendingIntent(R.id.title,openPi);v.setOnClickPendingIntent(R.id.tasks,openPi);
 m.updateAppWidget(id,v);}
 }
}