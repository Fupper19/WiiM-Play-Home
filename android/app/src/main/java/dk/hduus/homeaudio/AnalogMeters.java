// SPDX-License-Identifier: GPL-3.0-or-later
package dk.hduus.homeaudio;
import android.graphics.*;

final class AnalogMeters {
 private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final float[] needle={0,0};
 private long last;
 private Bitmap plate;
 private boolean night;
 private static final int[] marks={-30,-20,-15,-10,-7,-5,-3,-2,-1,0,1,2,3};
 private static final int RED=0xffdb4831;
 static float db(float level){return (float)(20*Math.log10(Math.max(.0001,level)));}
 static float angle(float decibels){
  float amp=(float)Math.pow(10,(decibels-3)/20);
  return -55+110*Math.max(0,Math.min(1,amp));
 }
 static void measure(byte[] wave,float[] levels){
  double power=0;float peak=0;
  for(byte sample:wave){
   float v=((sample&255)-128)/128f;
   peak=Math.max(peak,Math.abs(v));power+=v*v;
  }
  levels[0]=(float)Math.sqrt(power/Math.max(1,wave.length));levels[1]=peak;
 }
 private void fill(int color){p.setShader(null);p.setColor(color);p.setStyle(Paint.Style.FILL);}
 private void label(Canvas c,String s,float x,float y,float size,int color){
  fill(color);p.setTextSize(size);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextAlign(Paint.Align.CENTER);c.drawText(s,x,y,p);
 }
 private void dial(Canvas c,int index){
  int ink=night?0xffbbf6ed:0xff352617;
  fill(0xff14191c);c.drawRoundRect(2,2,398,216,17,17,p);
  p.setShader(new LinearGradient(0,4,0,214,new int[]{0xff919392,0xff444749,0xff222526,0xff686969},null,Shader.TileMode.CLAMP));
  c.drawRoundRect(5,5,395,213,14,14,p);
  fill(0xff0a0d0e);c.drawRoundRect(8,8,392,210,12,12,p);
  p.setShader(new RadialGradient(200,158,238,night?new int[]{0xff183c40,0xff102628,0xff061416}:new int[]{0xfffff3cc,0xfff9d690,0xffad7034},null,Shader.TileMode.CLAMP));
  c.drawRoundRect(13,13,387,205,9,9,p);
  c.save();c.translate(200,200);
  p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setColor(ink);
  float zero=angle(0);
  c.drawArc(-142,-142,142,142,-145,55+zero,false,p);
  p.setStrokeWidth(6);p.setColor(RED);c.drawArc(-142,-142,142,142,zero-90,55-zero,false,p);
  for(int n=-20;n<=6;n++){
   float d=n/2f;
   c.save();c.rotate(angle(d));p.setStrokeWidth(1);p.setColor(d>0?RED:ink);c.drawLine(0,-141,0,-135,p);c.restore();
  }
  for(int mark:marks){
   float degree=angle(mark);int color=mark>0?RED:ink;
   c.save();c.rotate(degree);p.setStrokeWidth(mark==0?4:2);p.setColor(color);
   c.drawLine(0,-143,0,-125,p);
   if(mark!=-15&&mark!=-7&&mark!=-2&&mark!=-1&&mark!=-30){
    c.translate(0,-162);c.rotate(-degree);
    label(c,(mark>0?"+":"")+mark,0,5,16,color);
   }
   c.restore();
  }
  c.restore();
  label(c,index==0?"VU":"PEAK",200,133,index==0?32:25,ink);
  label(c,index==0?"RMS   /   300 ms":"FAST   /   dB",200,153,12,ink);
  for(int x:new int[]{29,371}){
   fill(0x50000000);c.drawCircle(x,188,7,p);fill(0x80ffffff);c.drawLine(x-4,188,x+4,188,p);
  }
  fill(0x13ffffff);c.drawRoundRect(15,14,385,38,10,10,p);
 }
 void draw(Canvas canvas,int width,int height,int style,float[] levels,boolean live,boolean playing,long now,String demo){
  if(width<1||height<1)return;
  if(plate==null||night!=(style==5)){
   night=style==5;plate=Bitmap.createBitmap(804,220,Bitmap.Config.ARGB_8888);
   Canvas fixed=new Canvas(plate);dial(fixed,0);fixed.translate(404,0);dial(fixed,1);
  }
  float scale=Math.min(width/804f,height/220f);
  canvas.save();canvas.translate((width-804*scale)/2,(height-220*scale)/2);canvas.scale(scale,scale);
  canvas.drawBitmap(plate,0,0,null);
  long delta=Math.min(100,Math.max(1,now-last));last=now;
  for(int i=0;i<2;i++){
   canvas.save();canvas.translate(i*404,0);
   float value=levels[i];
   if(!live)value=(float)(.29+.14*Math.sin(now*.006)+.09*Math.cos(now*.014)+i*.23);
   if(!playing)value=0;
   float tau=i==0?100:(value>needle[i]?22:330);
   needle[i]=playing?needle[i]+(value-needle[i])*(1-(float)Math.exp(-delta/tau)):0;
   canvas.save();canvas.translate(200,200);canvas.rotate(angle(db(needle[i])+3));
   fill(0x45000000);p.setStrokeWidth(5);canvas.drawLine(3,0,3,-143,p);
   fill(night?0xffffa546:0xff522215);p.setStrokeWidth(2.6f);canvas.drawLine(0,0,0,-148,p);
   p.setColor(RED);canvas.drawLine(0,-107,0,-150,p);canvas.restore();
   fill(0xff101617);canvas.drawRoundRect(163,180,237,209,12,12,p);
   fill(0xff5d6060);canvas.drawCircle(200,195,11,p);fill(0xff1a1e21);canvas.drawCircle(200,195,8,p);
   label(canvas,playing?(live?"LIVE":demo):"—",83,191,14,night?0xff72ecd6:0xff493421);
   fill(playing&&needle[i]>.91f?0xffff2715:0xff602821);canvas.drawCircle(330,185,6,p);
   canvas.restore();
  }
  canvas.restore();
 }
}
