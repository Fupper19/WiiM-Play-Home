package dk.hduus.homeaudio;

import android.content.*;
import android.view.View;
import android.widget.LinearLayout;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public class DesignTest {
 public static class Screen extends MainActivity {
  @Override boolean tvMode(){return false;}
  @Override String request(String address,String scheme,String command)throws Exception{
   if(!scheme.equals("https4443")||!command.equals("getStatus"))throw new java.io.IOException();
   return "{\"project\":\"WiiM_Mini\",\"uuid\":\"mini-123\",\"DeviceName\":\"Stue\"}";
  }
  @Override void scan(boolean show){}
  @Override void checkUpdates(boolean manual){}
  @Override public boolean bindService(Intent i,ServiceConnection c,int flags){return false;}
  @Override public void unbindService(ServiceConnection c){}
 }
 @Test @Config(qualifiers="sw360dp-w360dp-h800dp-port")
 public void phone(){check(false);}
 @Test @Config(qualifiers="sw800dp-w1280dp-h800dp-land")
 public void tablet(){check(true);}
 @Test public void delayedWiiMDiscovery(){
  try(org.robolectric.android.controller.ActivityController<Screen> controller=Robolectric.buildActivity(Screen.class).setup()){
   Screen a=controller.get();
   a.air.put("192.168.1.3","TV");a.outputs();
   android.app.AlertDialog original=a.outputDialog;
   assertTrue(original.isShowing());
   assertEquals(5,a.outputAdapter.getCount());
   String address="192.168.1.17";
   assertFalse(a.probe("127.0.0.1"));
   assertTrue(a.probe(address));
   a.devices.add(address);a.refreshOutputs();
   assertSame(original,a.outputDialog);
   assertEquals(6,a.outputAdapter.getCount());
   assertTrue(a.outputAdapter.getItem(4).contains("Stue"));
   assertEquals("https4443",a.schemes.get(address));
   a.select(address);a.select("");
   assertEquals(address,a.prefs.getString("knownWiiM",""));
   assertEquals("",a.prefs.getString("lastAddress",""));
   original.dismiss();
  }
 }
 private void check(boolean tablet){
  try(org.robolectric.android.controller.ActivityController<Screen> controller=Robolectric.buildActivity(Screen.class).setup()){
   Screen a=controller.get();
   assertEquals(tablet,a.tablet);
   assertEquals(tablet?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL,a.nav.getOrientation());
   assertEquals(4,a.nav.getChildCount());
   assertEquals(0,a.prefs.getInt("spectrum",0));
   a.current="DR P1";a.refreshArt();
   assertNotNull(a.artImage.getDrawable());
   assertTrue(((View)a.artImage.getParent()).performClick());
   assertTrue(a.full);
   assertEquals(View.GONE,a.nav.getVisibility());
   assertEquals(View.VISIBLE,a.artImage.getVisibility());
   a.onBackPressed();
   assertFalse(a.full);
   assertEquals(View.VISIBLE,a.nav.getVisibility());
   a.nav.getChildAt(1).performClick();
   assertEquals("radio",a.page);
   a.settings();a.music();a.home();
   assertEquals("home",a.page);
  }
 }
 public static class StopService extends PlaybackService {
  java.util.List<String> sent=new java.util.concurrent.CopyOnWriteArrayList<>();
  @Override String endpoint(String host,String scheme,String command){
   sent.add(host+" "+command);return "OK";
  }
  void drain()throws Exception{
   network.submit(()->{}).get(5,java.util.concurrent.TimeUnit.SECONDS);
   org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
  }
 }
 @Test public void swipeStopsRemoteOnce()throws Exception{
  for(String host:new String[]{"192.168.1.3","dlna:living","cast:kitchen"}){
   org.robolectric.android.controller.ServiceController<StopService> c=Robolectric.buildService(StopService.class).create();
   StopService service=c.get();
   try{
    service.destination=host;service.playing=true;service.ready=true;
    service.sleep(10);service.index=0;service.queue.add(android.net.Uri.parse("http://192.168.1.2/song"));
    int gen=service.generation;
    service.onTaskRemoved(new Intent());service.exitPlayer();service.drain();
    assertEquals(java.util.Collections.singletonList(host+" setPlayerCmd:stop"),service.sent);
    assertTrue(service.generation>gen);assertFalse(service.playing);assertFalse(service.remote());
    assertEquals(0,service.deadline);assertTrue(service.queue.isEmpty());assertEquals(-1,service.index);
   }finally{c.destroy();}
  }
 }
 @Test public void closeAndBackStopButMinimizingDoesNot()throws Exception{
  for(boolean button:new boolean[]{true,false}){
   org.robolectric.android.controller.ServiceController<StopService> c=Robolectric.buildService(StopService.class).create();
   try(org.robolectric.android.controller.ActivityController<Screen> screen=Robolectric.buildActivity(Screen.class).setup()){
    Screen a=screen.get();StopService service=c.get();a.playback=service;
    a.ip="192.168.1.8";service.playing=true;
    service.player=new android.media.MediaPlayer();
    screen.pause().stop();assertTrue(service.playing);assertNotNull(service.player);
    screen.restart().start().resume();
    if(button)assertTrue(a.exitButton.performClick());else a.onBackPressed();
    service.drain();assertTrue(a.exiting);assertFalse(service.playing);assertNull(service.player);
    assertTrue(service.sent.isEmpty());
   }finally{c.destroy();}
  }
 }
 public static class Television extends Screen {
  @Override boolean tvMode(){return true;}
  int steps,stops,toggles;
  @Override void step(int n){steps+=n;}
  @Override void stop(){stops++;}
  @Override void toggle(){toggles++;}
 }
 @Test @Config(qualifiers="sw540dp-w960dp-h540dp-land-television-notouch")
 public void livingRoom(){
  try(org.robolectric.android.controller.ActivityController<Television> ctrl=Robolectric.buildActivity(Television.class).setup()){
   Television a=ctrl.get();
   assertTrue(a.tablet);assertTrue(a.output.isFocusable());assertTrue(a.volumeLabel.isFocusable());
   assertEquals(LinearLayout.VERTICAL,a.nav.getOrientation());
   a.nav.getChildAt(1).performClick();
   assertEquals("radio",a.page);assertTrue(a.list.getChildAt(0).isFocusable());
   assertNotNull(a.list.getChildAt(0).getForeground());
   a.onBackPressed();assertEquals("home",a.page);assertFalse(a.exiting);
   a.expand();assertTrue(a.full);assertEquals(View.GONE,a.nav.getVisibility());
   a.onBackPressed();assertFalse(a.full);assertFalse(a.exiting);
   for(int key:new int[]{android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,android.view.KeyEvent.KEYCODE_MEDIA_NEXT,android.view.KeyEvent.KEYCODE_MEDIA_STOP}){
    for(int action:new int[]{0,1})assertTrue(a.dispatchKeyEvent(new android.view.KeyEvent(action,key)));
   }
   assertEquals(1,a.steps);assertEquals(1,a.stops);assertEquals(1,a.toggles);
   a.nav.getChildAt(2).performClick();assertEquals("music",a.page);
   a.onBackPressed();assertEquals("home",a.page);
  }
 }
 @Test public void stableTvOnly()throws Exception{
  String name="Home-Audio-Player-Google-TV-1.10.apk";
  org.json.JSONObject asset=new org.json.JSONObject().put("name",name).put("size",300).put("browser_download_url",TvUpdates.BASE+"google-tv-1.10/"+name);
  org.json.JSONObject r=new org.json.JSONObject().put("tag_name","google-tv-1.10").put("assets",new org.json.JSONArray().put(asset));
  org.json.JSONArray list=new org.json.JSONArray().put(r);
  assertEquals(name,TvUpdates.latest(list,TvUpdates.version("google-tv-1.9")).file);
  assertNull(TvUpdates.latest(list,TvUpdates.version("google-tv-1.10")));
  r.put("prerelease",true);assertNull(TvUpdates.latest(list,0));
  assertEquals(-1,TvUpdates.version("android-3.0"));
  String hash=String.format("%064d",1);
  assertEquals(hash,TvUpdates.checksum(hash+"  "+name,name));
 }
 @Test public void relativeVolume(){
  assertEquals(20,MainActivity.shiftLevel(50,-5)-MainActivity.shiftLevel(30,-5));
  assertEquals(0,MainActivity.shiftLevel(3,-10));assertEquals(100,MainActivity.shiftLevel(96,10));
 }
 @Test public void meters(){
  float[] pair=new float[2];
  AnalogMeters.measure(new byte[]{-128,-128},pair);assertEquals(0,pair[1],.001);
  AnalogMeters.measure(new byte[]{-128,0},pair);assertEquals(.707,pair[0],.001);assertEquals(1,pair[1],.001);
  assertTrue(AnalogMeters.angle(-6)<AnalogMeters.angle(0));
  AnalogMeters m=new AnalogMeters();
  android.graphics.Canvas c=new android.graphics.Canvas(android.graphics.Bitmap.createBitmap(800,220,android.graphics.Bitmap.Config.ARGB_8888));
  for(int s=4;s<=5;s++)m.draw(c,800,220,s,pair,true,true,2000,"DEMO");
 }
 @Test public void airPlayTrackAndVu() throws Exception {
  java.io.ByteArrayOutputStream body=new java.io.ByteArrayOutputStream();
  java.io.DataOutputStream out=new java.io.DataOutputStream(body);
  for(String value:new String[]{"minmNummer","asarSøren","asalPlade"}){
   byte[] b=value.substring(4).getBytes("UTF-8");
   out.writeBytes(value.substring(0,4));out.writeInt(b.length);out.write(b);
  }
  java.nio.ByteBuffer wrapped=java.nio.ByteBuffer.allocate(8+body.size());
  wrapped.putInt(0x6d6c6974).putInt(body.size()).put(body.toByteArray());
  assertArrayEquals(new String[]{"Nummer","Søren","Plade"},AirData.track(wrapped.array()));
  wrapped.putInt(4,Integer.MAX_VALUE);
  assertArrayEquals(new String[]{"","",""},AirData.track(wrapped.array()));
  assertEquals("1",AirData.txt(new byte[]{4,99,110,61,49}).get("cn"));
  float[] meter=new float[2];
  AirData.measure(new byte[]{0,-128,0,0},meter);
  assertEquals(.707,meter[0],.001);assertEquals(1,meter[1],.001);
 }
 @Test @Config(qualifiers="sw540dp-w960dp-h540dp-land-television-notouch")
 public void airPlayButton(){
  try(org.robolectric.android.controller.ActivityController<Television> ctrl=Robolectric.buildActivity(Television.class).setup()){
   Television tv=ctrl.get();
   tv.airButton().performClick();
   Intent receiver=org.robolectric.Shadows.shadowOf(tv).getNextStartedActivity();
   assertEquals(AirReceiver.class.getName(),receiver.getComponent().getClassName());
  }
 }
}
