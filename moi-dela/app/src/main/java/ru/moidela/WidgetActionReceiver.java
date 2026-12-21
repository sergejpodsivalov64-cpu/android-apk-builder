package ru.moidela;
import android.content.*;
import android.widget.Toast;
public class WidgetActionReceiver extends BroadcastReceiver {
 @Override public void onReceive(Context c,Intent i){
  if("ru.moidela.DONE".equals(i.getAction())){
   String id=i.getStringExtra("id");if(id!=null){boolean done=TaskStore.completeFromList(c,id,i.getLongExtra("due",-1));if(!done)TaskStore.refresh(c);Toast.makeText(c,done?"Дело выполнено":"Задача ещё не наступила или уже перенесена",Toast.LENGTH_SHORT).show();}
  }
 }
}
