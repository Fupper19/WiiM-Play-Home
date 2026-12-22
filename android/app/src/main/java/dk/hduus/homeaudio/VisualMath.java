// SPDX-License-Identifier: GPL-3.0-or-later
package dk.hduus.homeaudio;

final class VisualMath {
 static int cover(int available,int height,boolean side,boolean full){
  int w=side?Math.min(available*46/100,available-278):available;
  int h=side?height-74:height-(full?350:428);
  return Math.max(1,Math.min(w,Math.max(side?220:280,Math.min(full?620:450,h))));
 }
 // Histogram of saturated pixels. Ignore transparent padding and neutral backgrounds.
 static int dominant(int[] pixels,int fallback){
  long[] count=new long[512],red=new long[512],green=new long[512],blue=new long[512];
  int best=0;
  for(int pixel:pixels){
   if((pixel>>>24)<180)continue;
   int r=pixel>>16&255,g=pixel>>8&255,b=pixel&255;
   int max=Math.max(r,Math.max(g,b)),min=Math.min(r,Math.min(g,b));
   if(max<48||max-min<24)continue;
   int i=(r>>5)*64+(g>>5)*8+(b>>5);
   int weight=max-min;
   count[i]+=weight;red[i]+=weight*r;green[i]+=weight*g;blue[i]+=weight*b;
   if(count[i]>count[best])best=i;
  }
  long n=count[best];
  return n==0?fallback:0xff000000|((int)(red[best]/n)<<16)|((int)(green[best]/n)<<8)|(int)(blue[best]/n);
 }
 static void spectrum(byte[] fft,float[] levels){
  int half=fft.length/2;
  for(int i=0;i<levels.length;i++){
   int start=(int)Math.pow(half,i/(double)levels.length);
   int end=Math.max(start+1,(int)Math.pow(half,(i+1.0)/levels.length));
   double peak=0;
   for(int k=start;k<end&&k<half;k++)peak=Math.max(peak,Math.hypot(fft[2*k],fft[2*k+1]));
   levels[i]=(float)Math.min(1,Math.log1p(peak)/Math.log(100));
  }
 }
}
