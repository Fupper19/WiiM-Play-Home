// SPDX-License-Identifier: GPL-3.0-or-later
package dk.hduus.homeaudio;

import android.graphics.*;
import android.media.audiofx.Visualizer;
import android.os.SystemClock;
import android.view.View;

final class SpectrumView extends View {
 private final MainActivity a;
 private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final float[] data=new float[44],bars=new float[44];
 private final AnalogMeters meters=new AnalogMeters();
 private final float[] levels=new float[2];
 private long captured;
 private Visualizer visualizer;
 private int session,failed;
 private long last;
 SpectrumView(MainActivity activity){super(activity);a=activity;}
 void sync(){
  int next=0;
  if(isShown()&&a.playing&&a.ip.isEmpty()&&a.playback!=null&&a.prefs.getInt("spectrum",0)==1&&
     a.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)==0){
   try{
    if(a.playback.radio!=null)next=a.playback.radio.getAudioSessionId();
    else if(a.playback.player!=null&&a.playback.ready)next=a.playback.player.getAudioSessionId();
   }catch(RuntimeException ignored){}
  }
  if(next==session)return;
  release();
  if(next<=0||next==failed)return;
  try{
   session=next;
   visualizer=new Visualizer(next);
   int[] range=Visualizer.getCaptureSizeRange();
   visualizer.setScalingMode(Visualizer.SCALING_MODE_AS_PLAYED);
   visualizer.setCaptureSize(Math.min(range[1],Math.max(1024,range[0])));
   int result=visualizer.setDataCaptureListener(new Visualizer.OnDataCaptureListener(){
    public void onWaveFormDataCapture(Visualizer v,byte[] buffer,int rate){
     if(v!=visualizer)return;
     AnalogMeters.measure(buffer,levels);captured=SystemClock.uptimeMillis();invalidate();
    }
    public void onFftDataCapture(Visualizer v,byte[] buffer,int rate){
     if(v!=visualizer)return;
     VisualMath.spectrum(buffer,data);last=SystemClock.uptimeMillis();invalidate();
    }
   },Math.min(24000,Visualizer.getMaxCaptureRate()),true,true);
   if(result!=Visualizer.SUCCESS||visualizer.setEnabled(true)!=Visualizer.SUCCESS)throw new IllegalStateException();
  }catch(RuntimeException|LinkageError error){failed=next;release();}
 }
 void release(){
  session=0;last=captured=0;
  if(visualizer!=null){
   try{visualizer.release();}catch(RuntimeException ignored){}
   visualizer=null;
  }
 }
 @Override protected void onDetachedFromWindow(){release();super.onDetachedFromWindow();}
 @Override protected void onDraw(Canvas c){
  long now=SystemClock.uptimeMillis();
  boolean live=last!=0&&now-last<650;
  float step=getWidth()/(float)bars.length;
  int style=a.prefs.getInt("visual",4);float prev=getHeight()/2f;paint.setColor(a.mint);
  if(style>=4&&getHeight()>a.dp(32)){
   meters.draw(c,getWidth(),getHeight(),style,levels,captured!=0&&now-captured<650,a.playing,now,a.tr("DEMO","DEMO","DEMO"));
   if(a.playing)postInvalidateDelayed(33);
   return;
  }
  if(style>=4)style=1;
  for(int i=0;i<bars.length;i++){
   double t=now/430.0;
   float target=live?data[i]:(float)((.45+.22*Math.sin(i*.61+t*2)+.18*Math.cos(t*3-i*.29)+.12*Math.sin(i*1.1+t))*(.36+.64*Math.sin((i+1)*Math.PI/45)));
   bars[i]=a.playing?bars[i]+(target-bars[i])*(target>bars[i]?.7f:.19f):0;
   float h=Math.max(a.dp(3),getHeight()*.93f*bars[i]);
   paint.setAlpha(110+(int)(145*bars[i]));
   float x=(i+.5f)*step,mid=getHeight()/2f;
   if(style==0)c.drawRoundRect((i+.15f)*step,getHeight()-h,(i+.85f)*step,getHeight(),step/3,step/3,paint);
   else if(style==2){
    float y=mid+(float)Math.sin(i*.33-now*.006)*h*.48f;
    paint.setStrokeWidth(a.dp(3));paint.setStrokeCap(Paint.Cap.ROUND);
    c.drawLine(i==0?0:x-step,prev,x,y,paint);prev=y;
   }else if(style==3){
    for(float y=getHeight()-step/2;y>=getHeight()-h-step/2&&y>0;y-=Math.max(1,step))c.drawCircle(x,y,step*.32f,paint);
   }else c.drawRoundRect((i+.18f)*step,(getHeight()-h)/2,(i+.82f)*step,(getHeight()+h)/2,step/2,step/2,paint);
  }
  if(a.playing)postInvalidateDelayed(36);
 }
}
