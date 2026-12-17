package ru.moidela;
/** A separate, translucent activity, opened only by the widget. */
public class QuickVoiceActivity extends MainActivity {
 @Override protected boolean quickMode(){return true;}
}