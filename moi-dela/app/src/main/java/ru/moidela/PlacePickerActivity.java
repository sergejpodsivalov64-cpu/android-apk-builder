package ru.moidela;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.location.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public class PlacePickerActivity extends Activity {
 static final int FINE=71,BG=72;
 EditText address,latitude,longitude;TextView status,permission;Spinner radius;Button find,current,save;boolean busy=false;
 LocationManager lm;LocationListener listener;final Handler handler=new Handler(Looper.getMainLooper());Runnable locationTimeout;
 int dp(float x){return (int)(getResources().getDisplayMetrics().density*x+.5f);}
 TextView text(String s,int size,int color){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);return v;}
 Button button(String s){Button b=new Button(this);b.setText(s);b.setAllCaps(false);return b;}
 EditText field(String s){EditText e=new EditText(this);e.setHint(s);e.setSingleLine(true);return e;}
 @Override public void onCreate(Bundle b){super.onCreate(b);
  lm=getSystemService(LocationManager.class);
  ScrollView sc=new ScrollView(this);LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(20),dp(20),dp(20),dp(18));root.setBackgroundColor(0xfff4f6fb);sc.addView(root);setContentView(sc);
  TextView title=text("Напоминание по месту",25,0xff15243b);title.setTypeface(null,android.graphics.Typeface.BOLD);root.addView(title);
  TextView desc=text("Сигнал при входе в выбранную область. Адрес и координаты сохраняются в телефоне.",14,0xff53657d);desc.setPadding(0,dp(8),0,dp(12));root.addView(desc);
  address=field("Название или полный адрес");root.addView(address);
  find=button("Найти адрес");find.setOnClickListener(v->lookup());root.addView(find);
  current=button("Использовать текущее место");current.setOnClickListener(v->locate());root.addView(current);
  status=text("Выбери найденный адрес или укажи координаты вручную.",14,0xff53657d);status.setPadding(0,dp(5),0,dp(6));root.addView(status);
  LinearLayout coords=new LinearLayout(this);coords.setOrientation(0);latitude=field("Широта");longitude=field("Долгота");
  for(EditText f:new EditText[]{latitude,longitude}){f.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL|android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);coords.addView(f,new LinearLayout.LayoutParams(0,-2,1));}root.addView(coords);
  root.addView(text("Радиус срабатывания",15,0xff15243b));radius=new Spinner(this);ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"100 м","200 м","300 м","500 м","1000 м","2000 м"});adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);radius.setAdapter(adapter);radius.setSelection(1);root.addView(radius);
  permission=text("",14,0xff53657d);permission.setPadding(0,dp(10),0,dp(8));root.addView(permission);
  Button allow=button("Разрешения геолокации");allow.setOnClickListener(v->permissions());root.addView(allow);
  save=button("Выбрать это место");save.setTextColor(0xffffffff);save.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff3867da));save.setOnClickListener(v->select());root.addView(save);Button close=button("Отмена");close.setOnClickListener(v->finish());root.addView(close);
  if(b!=null){address.setText(b.getString("address",""));latitude.setText(b.getString("lat",""));longitude.setText(b.getString("lon",""));radius.setSelection(b.getInt("radius",1));}
  else try{PlaceReminder.Place p=PlaceReminder.Place.from(new org.json.JSONObject(getIntent().getStringExtra("place")));if(p!=null){address.setText(p.label);setCoords(p.lat,p.lon);int[] a={100,200,300,500,1000,2000};for(int j=0;j<a.length;j++)if(p.radius==a[j])radius.setSelection(j);}}catch(Exception ignored){}
  root.setFocusableInTouchMode(true);root.requestFocus();
 }
 @Override protected void onSaveInstanceState(Bundle b){b.putString("address",address.getText().toString());b.putString("lat",latitude.getText().toString());b.putString("lon",longitude.getText().toString());b.putInt("radius",radius.getSelectedItemPosition());super.onSaveInstanceState(b);}
 @Override protected void onResume(){super.onResume();updatePermission();}
 void updatePermission(){if(permission!=null)permission.setText(PlaceReminder.ready(this)&&PlaceReminder.enabled(this)?"Геолокация разрешена. Android может доставить сигнал с задержкой.":"Неактивно: "+PlaceReminder.status(this)+". Для напоминания при закрытом приложении разреши точную геолокацию всегда.");}
 void permissions(){
  if(!PlaceReminder.foreground(this)){requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},FINE);return;}
  if(!PlaceReminder.ready(this)){
   String option=Build.VERSION.SDK_INT>=30?getPackageManager().getBackgroundPermissionOptionLabel().toString():"Разрешить всегда";
   new AlertDialog.Builder(this).setTitle("Напоминание в фоне").setMessage("Для срабатывания при приближении, даже когда экран заблокирован, выбери «"+option+"» в разрешениях местоположения. Можно отказать и пользоваться остальными функциями.").setNegativeButton("Не сейчас",null).setPositiveButton("Продолжить",(d,w)->{
    if(Build.VERSION.SDK_INT==29)requestPermissions(new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION},BG);else openSettings();
   }).show();return;
  }
  if(!PlaceReminder.enabled(this)){try{startActivity(new Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS));}catch(Exception ignored){}}
  else Toast.makeText(this,"Геолокация уже разрешена",Toast.LENGTH_SHORT).show();
 }
 void openSettings(){try{startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}catch(Exception e){Toast.makeText(this,"Открой настройки приложения вручную",Toast.LENGTH_LONG).show();}}
 @Override public void onRequestPermissionsResult(int code,String[] p,int[] result){super.onRequestPermissionsResult(code,p,result);updatePermission();if(code==FINE&&PlaceReminder.foreground(this))permissions();}
 void setCoords(double lat,double lon){latitude.setText(String.format(Locale.US,"%.6f",lat));longitude.setText(String.format(Locale.US,"%.6f",lon));}
 void setBusy(boolean b,String msg){busy=b;find.setEnabled(!b);current.setEnabled(!b);save.setEnabled(!b);status.setText(msg);}
 void lookup(){
  String query=address.getText().toString().trim();if(query.isEmpty()){address.setError("Укажи город и адрес");return;}if(!Geocoder.isPresent()){status.setText("Поиск адресов недоступен. Укажи координаты или текущее место.");return;}
  setBusy(true,"Ищу адрес…");new Thread(()->{
   List<Address> result=null;try{result=new Geocoder(this,new Locale("ru","RU")).getFromLocationName(query,5);}catch(Exception ignored){}
   final List<Address> values=result;
   runOnUiThread(()->{if(isFinishing()||isDestroyed())return;setBusy(false,"Проверь выбранный адрес и радиус.");
    if(values==null||values.isEmpty()){status.setText("Адрес не найден. Уточни город или введи координаты.");return;}
    ArrayList<Address> valid=new ArrayList<>();ArrayList<String> labels=new ArrayList<>();
    for(Address a:values)if(a.hasLatitude()&&a.hasLongitude()){valid.add(a);String label=a.getMaxAddressLineIndex()>=0?a.getAddressLine(0):query;labels.add(label==null?query:label);}
    if(valid.isEmpty()){status.setText("Координаты не найдены.");return;}
    new AlertDialog.Builder(this).setTitle("Выбери нужный адрес").setItems(labels.toArray(new String[0]),(d,w)->{address.setText(labels.get(w));setCoords(valid.get(w).getLatitude(),valid.get(w).getLongitude());status.setText("Адрес выбран. Проверь радиус.");}).setNegativeButton("Отмена",null).show();
   });
  },"moidela-geocoder").start();
 }
 void locate(){
  if(!PlaceReminder.foreground(this)){permissions();status.setText("Разреши точную геолокацию, затем нажми ещё раз.");return;}
  if(!PlaceReminder.enabled(this)){permissions();return;}
  setBusy(true,"Определяю текущее место…");
  try{
   ArrayList<String> providers=new ArrayList<>(lm.getProviders(true));providers.remove(LocationManager.PASSIVE_PROVIDER);
   if(providers.isEmpty()){setBusy(false,"Нет доступного источника геолокации.");return;}
   listener=new LocationListener(){public void onLocationChanged(Location l){accept(l);}public void onProviderEnabled(String p){}public void onProviderDisabled(String p){}public void onStatusChanged(String p,int s,Bundle b){}};
   for(String p:providers)try{lm.requestSingleUpdate(p,listener,Looper.getMainLooper());}catch(Exception ignored){}
   locationTimeout=()->{stopLocation();setBusy(false,"Не удалось получить свежую позицию. Подойди к окну или введи координаты.");};handler.postDelayed(locationTimeout,20000);
  }catch(Exception e){stopLocation();setBusy(false,"Не удалось определить место.");}
 }
 void accept(Location l){if(!busy||l==null)return;stopLocation();setCoords(l.getLatitude(),l.getLongitude());if(address.getText().toString().trim().isEmpty())address.setText("Текущее место");setBusy(false,"Позиция получена"+(l.hasAccuracy()?" (точность около "+Math.round(l.getAccuracy())+" м)":"")+".");}
 void stopLocation(){if(locationTimeout!=null)handler.removeCallbacks(locationTimeout);locationTimeout=null;if(listener!=null){try{lm.removeUpdates(listener);}catch(Exception ignored){}listener=null;}}
 void select(){
  try{
   String name=address.getText().toString().trim();if(name.isEmpty()){address.setError("Укажи название места");return;}
   double lat=Double.parseDouble(latitude.getText().toString().replace(',','.')),lon=Double.parseDouble(longitude.getText().toString().replace(',','.'));
   int[] r={100,200,300,500,1000,2000};PlaceReminder.Place place=new PlaceReminder.Place(name,lat,lon,r[radius.getSelectedItemPosition()]);
   Runnable finishSelection=()->{try{setResult(RESULT_OK,new Intent().putExtra("place",place.json().toString()));finish();}catch(Exception e){status.setText("Не удалось выбрать место.");}};
   if(!PlaceReminder.ready(this)||!PlaceReminder.enabled(this))new AlertDialog.Builder(this).setTitle("Геолокация пока не разрешена").setMessage("Место можно сохранить, но сигнал не сработает, пока не выдашь разрешения и не включишь геолокацию.").setNegativeButton("Настроить",(d,w)->permissions()).setPositiveButton("Сохранить место",(d,w)->finishSelection.run()).show();else finishSelection.run();
  }catch(Exception e){status.setText("Укажи корректные координаты: широта от −90 до 90, долгота от −180 до 180.");}
 }
 @Override protected void onDestroy(){stopLocation();super.onDestroy();}
}
