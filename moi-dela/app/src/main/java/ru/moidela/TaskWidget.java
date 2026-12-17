package ru.moidela;
import android.app.*;import android.appwidget.*;import android.content.*;import android.widget.*;import org.json.*;
public class TaskWidget extends AppWidgetProvider {
 public void onUpdate(Context c,AppWidgetManager m,int[] ids){
 StringBuilder s=new StringBuilder();try{JSONArray a=new JSONArray(c.getSharedPreferences("tasks",0).getString("items","[]"));for(int i=0;i<a.length();i++){JSONObject o=a.getJSONObject(i);if(!o.optBoolean("done")){if(s.length()>0)s.append("\n");s.append("□ ").append(o.optString("text"));if(s.length()>250)break;}}}catch(Exception ignored){}
 for(int id:ids){RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget);v.setTextViewText(R.id.tasks,s.length()==0?"Задач пока нет":s.toString());Intent intent=new Intent(c,MainActivity.class).putExtra("voice",true);PendingIntent pi=PendingIntent.getActivity(c,0,intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);v.setOnClickPendingIntent(R.id.title,pi);m.updateAppWidget(id,v);}
 }
}