// SPDX-License-Identifier: GPL-3.0-or-later
package dk.hduus.homeaudio;

import java.util.Locale;
import java.nio.charset.StandardCharsets;

final class Speaker {
 static String source(String mode){
  switch(mode.trim().toLowerCase(Locale.ROOT)){
   case "1":case "airplay":return "AirPlay";
   case "2":case "dlna":return "DLNA";
   case "3":case "10":case "20":case "wifi":case "wi-fi":return "Wi-Fi";
   case "4":case "40":case "60":case "line-in":case "line_in":return "Line In";
   case "5":case "41":case "bluetooth":case "bt":return "Bluetooth";
   case "6":case "43":case "optical":return "S/PDIF";
   case "11":case "51":case "usb":return "USB";
   case "31":case "spotify":return "Spotify Connect";
   case "34":return "Lyrion";
   case "36":return "Qobuz";
   case "44":return "RCA";
   case "47":return "Line In 2";
   case "49":return "HDMI";
   case "99":return "Multiroom";
   default:return "";
  }
 }
 static boolean validName(String s){
  return !s.trim().isEmpty()&&s.getBytes(StandardCharsets.UTF_8).length<=32&&!s.matches("(?s).*[\\p{Cntrl}:&?#].*");
 }
 static String volume(String leader,String target,int value){
  if(value<0||value>100||!Room.privateIp(target)||!Room.privateIp(leader))throw new IllegalArgumentException();
  return leader.equals(target)?"setPlayerCmd:vol:"+value:"multiroom:SlaveVolume:"+target+":"+value;
 }
 static int balance(String raw){
  double v=Double.parseDouble(raw.trim());
  if(!Double.isFinite(v)||Math.abs(v)>1)throw new IllegalArgumentException();
  return (int)Math.round(v*100);
 }
 static double gain(double current,int delta){
  if(!Double.isFinite(current)||Math.abs(current)>12)throw new IllegalArgumentException();
  return Math.max(-12,Math.min(12,current+delta));
 }
}
