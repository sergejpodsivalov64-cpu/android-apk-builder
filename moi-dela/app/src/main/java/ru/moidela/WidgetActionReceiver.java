package ru.moidela;
import android.content.*;
import android.widget.Toast;
public class WidgetActionReceiver extends BroadcastReceiver {
 @Override public void onReceive(Context c,Intent i){
  if("ru.moidela.DONE".equals(i.getAction())){
   String id=i.getStringExtra("id");if(id!=null){TaskStore.complete(c,id,true);Toast.makeText(c,"Дело выполнено",Toast.LENGTH_SHORT).show();}
  }
 }
}
