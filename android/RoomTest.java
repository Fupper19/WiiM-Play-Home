package dk.hduus.homeaudio;
public class RoomTest {
 public static void main(String[] args) {
  assert VisualMath.cover(336,800,false,false)==336;
  assert VisualMath.cover(1111,800,true,false)==450;
  assert VisualMath.cover(256,640,false,true)<=256;
  assert VisualMath.dominant(new int[]{0xffffffff,0xffff0000,0xffff0000,0xff00ff00},0)==0xffff0000;
  assert VisualMath.dominant(new int[]{0xff111111,0x00123456},42)==42;
  float[] bars=new float[44];byte[] fft=new byte[1024];fft[2]=100;VisualMath.spectrum(fft,bars);
  assert bars[0]>0.9f&&bars[43]==0;
  for(float bar:bars)assert bar>=0&&bar<=1;
  assert Speaker.source("1").equals("AirPlay");
  assert Speaker.source("41").equals("Bluetooth");
  assert Speaker.source("10").equals("Wi-Fi");
  assert Speaker.source("99").equals("Multiroom");
  assert Speaker.source("987").isEmpty();
  assert Speaker.validName("Køkken Øst");
  assert !Speaker.validName("  ");
  assert !Speaker.validName("bad:name");
  assert !Speaker.validName("Ø".repeat(17));
  assert Speaker.volume("10.0.0.1","10.0.0.2",30).equals("multiroom:SlaveVolume:10.0.0.2:30");
  assert Speaker.volume("10.0.0.1","10.0.0.1",10).equals("setPlayerCmd:vol:10");
  assert Speaker.balance("-0.55")==-55;
  assert Speaker.balance("1")==100;
  assert Speaker.gain(9,6)==12;
  assert Speaker.gain(-11,-6)==-12;
  assert Speaker.gain(1.5,-2)==-0.5;
  try{Speaker.balance("NaN");throw new AssertionError();}catch(IllegalArgumentException expected){}
  assert RadioData.valid("https://example.org/live?stream=1",true);
  assert RadioData.valid("http://192.168.1.3:8000/radio",false);
  assert !RadioData.valid("http://192.168.1.3:8000/radio",true);
  assert !RadioData.valid("file:///data/music",false);
  assert !RadioData.valid("https://name:pass@example.org",true);
  assert !RadioData.valid("not a url",false);
  assert RadioData.quality("audio/mpeg",128000,44100,2).equals("MP3 · 128 kbps · 44.1 kHz · Stereo");
  assert RadioData.quality("audio/mp4a-latm",192,48000,1).equals("AAC · 192 kbps · 48 kHz · Mono");
  assert RadioData.quality("",-1,0,0).isEmpty();
  assert RadioData.unique("dr p1",java.util.Collections.singletonList(new String[]{"DR P1","url"})).equals("dr p1 (2)");
  assert PlayerTools.decode("42C3B8726B").equals("Børk");
  assert PlayerTools.song("A","B").equals("A — B");
  assert PlayerTools.version("android-1.3-beta10")>PlayerTools.version("android-1.3-beta5");
  assert PlayerTools.version("android-1.3")>PlayerTools.version("android-1.3-beta99");
  assert PlayerTools.version("linux-4.0")==-1;
  assert PlayerTools.move(2,2,1)==1;
  assert PlayerTools.move(2,1,2)==1;
  assert PlayerTools.move(2,3,2)==3;
  assert PlayerTools.seconds(30)==1800;
  assert PlayerTools.seconds(0)==-1;
  assert PlayerTools.matches("123","123","10.0.0.1","10.0.0.2");
  assert !PlayerTools.matches("123","other","10.0.0.1","10.0.0.1");
  assert Room.airName("AABBcc112233@Stue").equals("Stue");
  assert Room.airName("WiiM Mini").equals("WiiM Mini");
  assert Room.airName("Stue@Home").equals("Stue@Home");
  for(String a:new String[]{"192.168.1.1","172.16.0.2","172.31.0.1","10.0.0.3","169.254.1.1"}) assert Room.privateIp(a):a;
  for(String a:new String[]{"","127.0.0.1","172.32.0.1","192.168.2.256","10.0.0.01","10.1.2.3/","example.com","8.8.8.8"}) assert !Room.privateIp(a):a;
  assert Room.join("10.0.0.1","ABC-12").equals("multiroom:JoinGroup:IP=10.0.0.1:uuid=ABC-12");
  assert Room.join("10.0.0.1",null).equals("ConnectMasterAp:JoinGroupMaster:eth10.0.0.1:wifi0.0.0.0");
 }
}
