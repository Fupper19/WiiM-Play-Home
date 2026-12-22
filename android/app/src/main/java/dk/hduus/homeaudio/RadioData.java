// SPDX-License-Identifier: GPL-3.0-or-later
package dk.hduus.homeaudio;

import java.net.URI;
import java.util.*;

final class RadioData {
 static boolean valid(String url,boolean directory){
  try{
   URI u=new URI(url);
   if(url.length()>4096||u.getHost()==null||u.getRawUserInfo()!=null||u.getPort()>65535||
      !("http".equalsIgnoreCase(u.getScheme())||"https".equalsIgnoreCase(u.getScheme())))return false;
   String h=u.getHost().toLowerCase(Locale.ROOT);
   if(directory&&(!h.contains(".")||h.endsWith(".local")||h.matches("[0-9.]+")&&
      (h.startsWith("127.")||h.startsWith("0.")||Room.privateIp(h))))return false;
   return true;
  }catch(Exception e){return false;}
 }
 static String quality(String codec,int bitrate,int hz,int channels){
  List<String> info=new ArrayList<>();
  String c=codec.toUpperCase(Locale.ROOT).replace("AUDIO/","").trim();
  if(c.equals("MPEG"))c="MP3";
  if(c.equals("MP4A-LATM"))c="AAC";
  if(!c.isEmpty()&&!c.equals("UNKNOWN")&&!c.equals("NULL"))info.add(c);
  if(bitrate>0)info.add((bitrate>=10000?Math.round(bitrate/1000f):bitrate)+" kbps");
  if(hz>0)info.add((hz%1000==0?Integer.toString(hz/1000):Float.toString(hz/1000f))+" kHz");
  if(channels>0)info.add(channels==1?"Mono":channels==2?"Stereo":channels+" ch");
  return String.join(" · ",info);
 }
 static String unique(String name,List<String[]> stations){
  Set<String> used=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
  for(String[] station:stations)used.add(station[0]);
  String result=name;
  for(int n=2;used.contains(result);n++)result=name+" ("+n+")";
  return result;
 }
}
