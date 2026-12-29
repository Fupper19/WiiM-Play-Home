// SPDX-License-Identifier: GPL-3.0-or-later
package dk.hduus.homeaudio;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class AirData {
 static String[] track(byte[] raw){
  String[] fields={"","",""};
  if(raw!=null&&raw.length<=262144)read(ByteBuffer.wrap(raw),fields,0);
  return fields;
 }
 private static void read(ByteBuffer b,String[] fields,int depth){
  while(b.remaining()>=8){
   int id=b.getInt(),n=b.getInt();
   if(n<0||n>b.remaining())return;
   if(id==0x6d6c6974&&depth<3){
    ByteBuffer items=b.slice();items.limit(n);read(items,fields,depth+1);
   }else if(n>0&&n<=1024){
    int i=id==0x6d696e6d?0:id==0x61736172?1:id==0x6173616c?2:-1;
    if(i>=0)fields[i]=new String(b.array(),b.arrayOffset()+b.position(),n,StandardCharsets.UTF_8).trim();
   }
   b.position(b.position()+n);
  }
 }
 static Map<String,String> txt(byte[] raw){
  Map<String,String> m=new LinkedHashMap<>();
  for(int p=0;p<raw.length;){
   int n=raw[p++]&255;
   if(n>raw.length-p)throw new IllegalArgumentException("TXT");
   String kv=new String(raw,p,n,StandardCharsets.US_ASCII);p+=n;
   int k=kv.indexOf('=');
   if(k>0)m.put(kv.substring(0,k),kv.substring(k+1));
  }
  return m;
 }
 static void measure(byte[] pcm,float[] values){
  float peak=0;double sum=0;
  for(int i=1;i<pcm.length;i+=2){
   float sample=(short)((pcm[i-1]&255)|(pcm[i]<<8))/32768f;
   peak=Math.max(peak,Math.abs(sample));sum+=sample*sample;
  }
  values[0]=(float)Math.sqrt(sum/Math.max(1,pcm.length/2));values[1]=peak;
 }
}
