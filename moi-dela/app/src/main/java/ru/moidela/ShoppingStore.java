package ru.moidela;
import android.content.Context;
import org.json.*;
import java.util.*;

final class ShoppingStore {
 static final class Item {
  String id=UUID.randomUUID().toString(), name="", amount=""; boolean bought=false;
  static Item from(JSONObject o){Item x=new Item();x.id=o.optString("id",x.id);x.name=o.optString("name","").trim();x.amount=o.optString("amount","").trim();x.bought=o.optBoolean("bought",false);return x;}
  JSONObject json() throws JSONException {return new JSONObject().put("id",id).put("name",name).put("amount",amount).put("bought",bought);}
 }
 static synchronized ArrayList<Item> load(Context c){
  ArrayList<Item> a=new ArrayList<>(); try{JSONArray arr=new JSONArray(TaskStore.prefs(c).getString("shopping","[]"));HashSet<String> ids=new HashSet<>();
   for(int i=0;i<arr.length();i++){JSONObject o=arr.optJSONObject(i);if(o==null)continue;Item x=Item.from(o);if(!x.name.isEmpty()&&ids.add(x.id))a.add(x);}
  }catch(JSONException ignored){}return a;
 }
 static JSONArray json(List<Item> a)throws JSONException{JSONArray j=new JSONArray();for(Item x:a)j.put(x.json());return j;}
 static synchronized void save(Context c,List<Item> a){try{if(!TaskStore.prefs(c).edit().putString("shopping",json(a).toString()).commit())throw new IllegalStateException("Ошибка сохранения");}catch(JSONException e){throw new IllegalStateException(e);}}
 static synchronized void put(Context c,Item x){ArrayList<Item>a=load(c);for(int i=0;i<a.size();i++)if(a.get(i).id.equals(x.id)){a.set(i,x);save(c,a);return;}a.add(x);save(c,a);}
 static synchronized void delete(Context c,String id){ArrayList<Item>a=load(c);a.removeIf(x->x.id.equals(id));save(c,a);}
 static synchronized void clearBought(Context c){ArrayList<Item>a=load(c);a.removeIf(x->x.bought);save(c,a);}
 static int remaining(Context c){int n=0;for(Item x:load(c))if(!x.bought)n++;return n;}
 static synchronized void merge(Context c,JSONArray arr)throws JSONException{
  if(arr==null)return;if(arr.length()>10000)throw new JSONException("Слишком много покупок");
  ArrayList<Item>a=load(c);HashSet<String> ids=new HashSet<>();for(Item x:a)ids.add(x.id);
  for(int i=0;i<arr.length();i++){JSONObject o=arr.optJSONObject(i);if(o==null)continue;Item x=Item.from(o);if(!x.name.isEmpty()&&ids.add(x.id))a.add(x);}
  save(c,a);
 }
}
