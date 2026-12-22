// SPDX-License-Identifier: GPL-3.0-or-later
package dk.hduus.homeaudio;

import java.nio.charset.StandardCharsets;
import java.util.regex.*;

final class PlayerTools {
 static String decode(String s){
  if(s.length()>=4&&s.length()%2==0&&s.matches("[a-fA-F0-9]+")){
   byte[] bytes=new byte[s.length()/2];
   for(int i=0;i<bytes.length;i++)bytes[i]=(byte)Integer.parseInt(s.substring(i*2,i*2+2),16);
   String plain=new String(bytes,StandardCharsets.UTF_8);
   if(!plain.contains("\ufffd")&&!plain.matches("(?s).*\\p{Cntrl}.*"))return plain.trim();
  }
  return s.trim();
 }
 static String song(String artist,String title){
  if(title.isEmpty()||title.equalsIgnoreCase("unknown"))return "";
  return artist.isEmpty()||artist.equalsIgnoreCase("unknown")||title.startsWith(artist+" - ")?title:artist+" — "+title;
 }
 static long version(String tag){
  Matcher m=Pattern.compile("android-(\\d{1,3})[.](\\d{1,3})(?:[.](\\d{1,3}))?(?:-beta(\\d{1,3}))?").matcher(tag);
  if(!m.matches())return -1;
  long v=0;
  for(int i=1;i<=4;i++)v=v*1001+(m.group(i)==null?(i==4?1000:0):Integer.parseInt(m.group(i)));
  return v;
 }
 static int move(int active,int from,int to){
  if(active==from)return to;
  if(from<active&&to>=active)return active-1;
  if(from>active&&to<=active)return active+1;
  return active;
 }
 static int seconds(int min){return min==0?-1:min*60;}
 static boolean matches(String saved,String uuid,String last,String address){
  return !last.isEmpty()&&(saved.isEmpty()?last.equals(address):saved.equals(uuid));
 }
}
