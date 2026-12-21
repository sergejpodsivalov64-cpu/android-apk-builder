package ru.moidela;
import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.*;

public class ShoppingActivity extends Activity {
 int bg,fg,card,muted; static final int BLUE=Nova.PURPLE, SPEECH=70; boolean dark; LinearLayout list; TextView summary; Button clear; EditText quick;
 int dp(float x){return (int)(getResources().getDisplayMetrics().density*x+.5f);}
 LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
 LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(0);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 GradientDrawable round(int c){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(14));return d;}
 TextView t(String s,int size,int color){TextView v=new TextView(this);v.setText(s);v.setTextColor(color);v.setTextSize(size);return v;}
 Button b(String s){Button b=new Button(this);b.setAllCaps(false);b.setText(s);Nova.button(b,dark?Nova.DARK_TILES[0]:0xffeee8f8,dark?Nova.DARK_INK[0]:Nova.PURPLE,14);return b;}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 @Override public void onCreate(Bundle state){super.onCreate(state);dark=TaskStore.prefs(this).getBoolean("dark",false);bg=dark?Nova.DARK_BG:Nova.BG;fg=dark?Nova.DARK_FG:Nova.FG;card=dark?Nova.DARK_CARD:Nova.CARD;muted=dark?Nova.DARK_MUTED:Nova.MUTED;
  getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
  LinearLayout root=col();root.setBackgroundColor(bg);root.setPadding(dp(18),dp(16),dp(18),dp(12));root.setFocusableInTouchMode(true);setContentView(root);
  LinearLayout header=row();Button back=b("‹");back.setContentDescription("Назад");back.setOnClickListener(v->finish());header.addView(back,new LinearLayout.LayoutParams(dp(54),dp(50)));
  TextView title=t("Список покупок",26,fg);Nova.medium(title);title.setPadding(dp(12),0,0,0);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));root.addView(header);
  summary=t("",15,muted);summary.setPadding(0,dp(9),0,dp(12));root.addView(summary);
  LinearLayout add=row();quick=new EditText(this);quick.setTextColor(fg);quick.setHintTextColor(muted);quick.setHint("Добавить покупку");quick.setBackground(round(card));quick.setPadding(dp(12),dp(12),dp(12),dp(12));quick.setSingleLine(true);quick.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);quick.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);add.addView(quick,new LinearLayout.LayoutParams(0,-2,1));Button plus=b("+");Nova.button(plus,Nova.PURPLE,Color.WHITE,16);plus.setContentDescription("Добавить товар");plus.setOnClickListener(v->quickAdd());LinearLayout.LayoutParams plusP=new LinearLayout.LayoutParams(dp(54),dp(56));plusP.leftMargin=dp(8);add.addView(plus,plusP);quick.setOnEditorActionListener((v,a,e)->{if(a==android.view.inputmethod.EditorInfo.IME_ACTION_DONE){quickAdd();return true;}return false;});root.addView(add);View space=new View(this);root.addView(space,new LinearLayout.LayoutParams(1,dp(8)));
  LinearLayout controls=row();Button detailed=b("С количеством");detailed.setOnClickListener(v->edit(null));controls.addView(detailed,new LinearLayout.LayoutParams(0,-2,1));Button mic=b("🎙 Голосом");mic.setOnClickListener(v->dictate());LinearLayout.LayoutParams micP=new LinearLayout.LayoutParams(0,-2,1);micP.leftMargin=dp(8);controls.addView(mic,micP);root.addView(controls);
  Switch keep=new Switch(this);keep.setText("В магазине: экран не гаснет");keep.setTextColor(fg);keep.setChecked(TaskStore.prefs(this).getBoolean("shoppingKeepScreen",false));root.addView(keep);keep.setOnCheckedChangeListener((btn,on)->{TaskStore.prefs(this).edit().putBoolean("shoppingKeepScreen",on).apply();screen(on);});screen(keep.isChecked());
  ScrollView sc=new ScrollView(this);sc.setFillViewport(true);list=col();sc.addView(list);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
  clear=b("Очистить купленные");clear.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Удалить купленное?").setMessage("Остальные товары сохранятся.").setNegativeButton("Отмена",null).setPositiveButton("Очистить",(d,w)->{ShoppingStore.clearBought(this);refresh();}).show());root.addView(clear);refresh();root.requestFocus();
 }
 void screen(boolean keep){if(keep)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);}
 void dictate(){try{startActivityForResult(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE,"ru-RU").putExtra(RecognizerIntent.EXTRA_PROMPT,"Назови покупки через запятую"),SPEECH);}catch(Exception e){toast("Диктовка недоступна. Используй микрофон клавиатуры.");}}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request!=SPEECH||result!=RESULT_OK||data==null)return;ArrayList<String> a=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);if(a==null||a.isEmpty())return;
  EditText words=new EditText(this);words.setMinLines(2);words.setText(a.get(0));new AlertDialog.Builder(this).setTitle("Проверь покупки").setMessage("Раздели товары запятыми или новой строкой.").setView(words).setNegativeButton("Отмена",null).setPositiveButton("Добавить",(d,w)->{addItems(words.getText().toString());refresh();}).show();
 }
 void addItems(String s){ArrayList<ShoppingStore.Item> a=ShoppingStore.load(this);for(String part:s.split("[,;\\n]+")){String n=part.trim();if(n.isEmpty())continue;ShoppingStore.Item x=new ShoppingStore.Item();x.name=n;a.add(x);}ShoppingStore.save(this,a);}
 void quickAdd(){String s=quick.getText().toString().trim();if(s.isEmpty()){quick.setError("Введи название");return;}addItems(s);quick.setText("");refresh();}
 void refresh(){ArrayList<ShoppingStore.Item>a=ShoppingStore.load(this);int open=0;for(ShoppingStore.Item x:a)if(!x.bought)open++;summary.setText("Осталось: "+open+"  •  Куплено: "+(a.size()-open));clear.setEnabled(open<a.size());list.removeAllViews();
  if(a.isEmpty()){TextView empty=t("Список пока пуст",18,muted);empty.setGravity(Gravity.CENTER);empty.setPadding(0,dp(35),0,dp(20));list.addView(empty);return;}
  for(boolean bought:new boolean[]{false,true}){
   boolean first=true;
   for(ShoppingStore.Item x:a){if(x.bought!=bought)continue;
    if(first){TextView label=t(bought?"Куплено":"Нужно купить",14,muted);label.setTypeface(null,Typeface.BOLD);label.setPadding(0,dp(10),0,dp(8));list.addView(label);first=false;}
    LinearLayout r=row();r.setPadding(dp(8),dp(6),dp(6),dp(6));r.setBackground(round(card));CheckBox check=new CheckBox(this);check.setButtonTintList(ColorStateList.valueOf(dark?Nova.PURPLE_DARK:BLUE));check.setContentDescription("Отметить "+x.name);check.setChecked(x.bought);r.addView(check,new LinearLayout.LayoutParams(dp(54),dp(58)));check.setOnCheckedChangeListener((btn,checked)->{x.bought=checked;ShoppingStore.put(this,x);refresh();});
    LinearLayout detail=col();TextView name=t(x.name,19,fg);if(bought)name.setPaintFlags(name.getPaintFlags()|Paint.STRIKE_THRU_TEXT_FLAG);detail.addView(name);if(!x.amount.isEmpty())detail.addView(t(x.amount,14,muted));detail.setOnClickListener(v->check.setChecked(!check.isChecked()));r.addView(detail,new LinearLayout.LayoutParams(0,-2,1));Button more=b("⋮");more.setContentDescription("Редактировать "+x.name);more.setOnClickListener(v->edit(x));r.addView(more,new LinearLayout.LayoutParams(dp(48),dp(48)));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(8);list.addView(r,p);
   }
  }
 }
 void edit(ShoppingStore.Item old){ShoppingStore.Item x=old==null?new ShoppingStore.Item():old;LinearLayout form=col();form.setPadding(dp(22),dp(10),dp(22),dp(8));EditText name=new EditText(this);name.setSingleLine(true);name.setHint("Название товара");name.setText(x.name);form.addView(name);EditText amount=new EditText(this);amount.setSingleLine(true);amount.setHint("Количество, например 2 л");amount.setText(x.amount);form.addView(amount);AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle(old==null?"Новая покупка":"Редактирование").setView(form).setNegativeButton("Отмена",null).setPositiveButton("Сохранить",null);if(old!=null)builder.setNeutralButton("Удалить",(d,w)->new AlertDialog.Builder(this).setTitle("Удалить товар?").setMessage(x.name).setNegativeButton("Отмена",null).setPositiveButton("Удалить",(dd,ww)->{ShoppingStore.delete(this,x.id);refresh();}).show());AlertDialog d=builder.create();d.setOnShowListener(v->d.getButton(-1).setOnClickListener(w->{String n=name.getText().toString().trim();if(n.isEmpty()){name.setError("Введи название");return;}x.name=n;x.amount=amount.getText().toString().trim();ShoppingStore.put(this,x);d.dismiss();refresh();}));d.show();}
}
