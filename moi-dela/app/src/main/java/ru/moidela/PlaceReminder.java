package ru.moidela;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import org.json.*;
import java.util.*;

public class PlaceReminder extends BroadcastReceiver {
 static final String ENTER="ru.moidela.PLACE_ENTER";
 static final Map<String,String> registered=new HashMap<>();
 static final class Place {
  final String label;final double lat,lon;final int radius;
  Place(String label,double lat,double lon,int radius){
   this.label=label.trim();this.lat=lat;this.lon=lon;this.radius=Math.max(100,Math.min(2000,radius));
   if(this.label.isEmpty()||!Double.isFinite(lat)||!Double.isFinite(lon)||lat< -90||lat>90||lon< -180||lon>180)throw new IllegalArgumentException("Invalid place");
  }
  JSONObject json()throws JSONException{return new JSONObject().put("label",label).put("lat",lat).put("lon",lon).put("radius",radius);}
  String key(){return label+"|"+lat+"|"+lon+"|"+radius;}
  static Place from(JSONObject o){if(o==null)return null;try{return new Place(o.getString("label"),o.getDouble("lat"),o.getDouble("lon"),o.optInt("radius",200));}catch(Exception e){return null;}}
  String display(){return label+" · "+radius+" м";}
 }
 static boolean same(Place a,Place b){return a==null?b==null:b!=null&&a.key().equals(b.key());}
 static boolean foreground(Context c){return c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;}
 static boolean ready(Context c){return foreground(c)&&(Build.VERSION.SDK_INT<29||c.checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION)==PackageManager.PERMISSION_GRANTED);}
 static boolean enabled(Context c){try{LocationManager m=c.getSystemService(LocationManager.class);return Build.VERSION.SDK_INT>=28?m.isLocationEnabled():m.isProviderEnabled(LocationManager.GPS_PROVIDER)||m.isProviderEnabled(LocationManager.NETWORK_PROVIDER);}catch(Exception e){return false;}}
 static String status(Context c){return !foreground(c)?"Нужна точная геолокация":!ready(c)?"Нужно разрешение «Всегда»":!enabled(c)?"Включи геолокацию":"При приближении";}
 private static PendingIntent intent(Context c,String id,int options){
  Intent i=new Intent(c,PlaceReminder.class).setAction(ENTER).setData(Uri.parse("moidela://place/"+Uri.encode(id))).putExtra("id",id);
  return PendingIntent.getBroadcast(c,0,i,options|(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0));
 }
 static synchronized void cancel(Context c,String id){if(id==null)return;registered.remove(id);try{PendingIntent pi=intent(c,id,PendingIntent.FLAG_NO_CREATE);if(pi!=null){try{c.getSystemService(LocationManager.class).removeProximityAlert(pi);}catch(Exception ignored){}pi.cancel();}}catch(Exception ignored){}}
 static synchronized boolean sync(Context c,TaskStore.Task t){
  if(t.place==null||t.done||t.notified){cancel(c,t.id);return false;}
  if(!ready(c)||!enabled(c)){cancel(c,t.id);return false;}
  String key=t.place.key();if(key.equals(registered.get(t.id)))return true;
  cancel(c,t.id);
  try{PendingIntent pi=intent(c,t.id,PendingIntent.FLAG_UPDATE_CURRENT);c.getSystemService(LocationManager.class).addProximityAlert(t.place.lat,t.place.lon,t.place.radius,-1,pi);registered.put(t.id,key);return true;}
  catch(Exception e){android.util.Log.w("MoiDelaPlace","Proximity registration unavailable: "+e.getClass().getSimpleName());return false;}
 }
 static void syncAll(Context c){for(TaskStore.Task t:TaskStore.load(c))if(t.place!=null)sync(c,t);}
 @Override public void onReceive(Context c,Intent i){
  if(!ENTER.equals(i.getAction())||!i.getBooleanExtra(LocationManager.KEY_PROXIMITY_ENTERING,false))return;
  TaskStore.Task t=TaskStore.get(c,i.getStringExtra("id"));if(t==null||t.place==null||t.done||t.notified||!ready(c))return;
  ReminderReceiver.ring(c,t);
 }
}
