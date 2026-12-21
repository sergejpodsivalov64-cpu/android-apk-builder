package ru.moidela;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

/** Shared Nova palette and small, original canvas icons. */
final class Nova {
 static final int PURPLE=0xff6743b0, PURPLE_DARK=0xffaa8be9,
  BG=0xfff8f5ff, FG=0xff2a2041, MUTED=0xff706781, CARD=0xffffffff,
  DARK_BG=0xff171321,DARK_FG=0xfff5efff,DARK_MUTED=0xffc0b5d3,DARK_CARD=0xff282136;
 static final int[] LIGHT_TILES={0xffe2d6ff,0xffffdcca,0xffccebdc,0xfff8e8aa};
 static final int[] LIGHT_INK={0xff6743b0,0xff87441f,0xff25684b,0xff735808};
 static final int[] DARK_TILES={0xff3f2a66,0xff563626,0xff214b3c,0xff50421e};
 static final int[] DARK_INK={0xffe1d3ff,0xffffc5aa,0xffb7eed1,0xffffe29b};
 static int dp(Context c,float d){return Math.round(c.getResources().getDisplayMetrics().density*d);}
 static GradientDrawable round(Context c,int color,float r){GradientDrawable b=new GradientDrawable();b.setColor(color);b.setCornerRadius(dp(c,r));return b;}
 static Drawable ripple(Context c,int color,float r){return new RippleDrawable(ColorStateList.valueOf(0x19000000),round(c,color,r),round(c,0xffffffff,r));}
 static void button(Button b,int bg,int fg,float radius){
  Context c=b.getContext();StateListDrawable states=new StateListDrawable();
  states.addState(new int[]{-android.R.attr.state_enabled},round(c,0xffd9d4e2,radius));states.addState(new int[]{},ripple(c,bg,radius));
  b.setBackgroundTintList(null);b.setBackground(states);b.setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{0xff807b88,fg}));
  b.setStateListAnimator(null);b.setAllCaps(false);b.setMinHeight(dp(c,44));b.setMinimumHeight(dp(c,44));b.setPadding(dp(c,10),dp(c,10),dp(c,10),dp(c,10));
  b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
 }
 static void medium(TextView t){t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));}
 static class Icon extends View {
  final String kind;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  Icon(Context c,String kind,int color){super(c);this.kind=kind;p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.9f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
  private void line(Canvas c,float... xy){Path a=new Path();a.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)a.lineTo(xy[i],xy[i+1]);c.drawPath(a,p);}
  private void rect(Canvas c,float l,float t,float r,float b,float rad){c.drawRoundRect(l,t,r,b,rad,rad,p);}
  @Override protected void onDraw(Canvas c){super.onDraw(c);float size=Math.min(Math.min(getWidth(),getHeight()),dp(getContext(),24));c.save();c.translate((getWidth()-size)/2,(getHeight()-size)/2);c.scale(size/24,size/24);
   switch(kind){
    case "work":rect(c,3,7,21,21,2);rect(c,8,3,16,7,1);line(c,3,12,10,14,14,14,21,12);break;
    case "home":line(c,2,11,12,3,22,11);line(c,5,10,5,21,10,21,10,15,14,15,14,21,19,21,19,10);break;
    case "repeat":line(c,17,2,21,6,17,10);line(c,21,6,7,6,4,9,4,12);line(c,7,22,3,18,7,14);line(c,3,18,17,18,20,15,20,12);break;
    case "shop":line(c,2,6,6,6,8,17,19,17,22,8,7,8);c.drawCircle(9,21,1,p);c.drawCircle(18,21,1,p);break;
    case "mic":rect(c,9,2,15,14,3);c.drawArc(5,6,19,18,0,180,false,p);line(c,12,18,12,22);line(c,8,22,16,22);break;
    case "add":line(c,12,5,12,19);line(c,5,12,19,12);break;
    case "back":line(c,15,5,8,12,15,19);break;
    case "next":line(c,9,6,15,12,9,18);break;
    case "check":c.drawCircle(12,12,8,p);break;
    case "done":c.drawCircle(12,12,8,p);line(c,8,12,11,15,16,9);break;
    case "settings":c.drawCircle(12,12,3.2f,p);Path gear=new Path();for(int i=0;i<32;i++){double a=Math.PI*2*i/32-Math.PI/2;float r=(i%4==0||i%4==3)?8.4f:10.1f;float x=12+(float)Math.cos(a)*r,y=12+(float)Math.sin(a)*r;if(i==0)gear.moveTo(x,y);else gear.lineTo(x,y);}gear.close();c.drawPath(gear,p);break;
    default:rect(c,4,4,20,20,3);line(c,8,9,16,9);line(c,8,14,16,14);
   }
   c.restore();
  }
 }
}
