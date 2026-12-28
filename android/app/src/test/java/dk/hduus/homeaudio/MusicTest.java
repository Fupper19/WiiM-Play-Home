package dk.hduus.homeaudio;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import java.net.URL;
import android.net.Uri;
import org.json.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public class MusicTest {
 @Test public void metadata()throws Exception{
  assertEquals("Artist — Titel",Artwork.parse("DR P3","Nu spilles: DR P3 - Artist - Titel"));
  assertEquals("Artist — Titel",Artwork.parse("DR P3","Titel med Artist"));
  JSONArray rows=new JSONArray().put(new JSONObject().put("type","Track").put("playedTime","2026-01-01T00:00:00Z").put("durationMilliseconds",120000).put("description","Artist").put("title","Titel"));
  long at=java.time.Instant.parse("2026-01-01T00:00:01Z").toEpochMilli();
  assertEquals("Artist — Titel",Artwork.live(rows,at));assertEquals("",Artwork.live(rows,at+120000));
 }
 @Test public void browse()throws Exception{
  String doc="<DIDL-Lite xmlns='urn:didl' xmlns:dc='urn:dc' xmlns:u='urn:upnp'><container id='88'><dc:title>Album</dc:title></container>"+
    "<item><dc:title>A</dc:title><u:artist>X</u:artist><res protocolInfo='http-get:*:audio/flac:*'>/a</res><u:albumArtURI>art.jpg</u:albumArtURI></item>"+
    "<item><res protocolInfo='http-get:*:video/mp4:*'>/movie</res></item><item><dc:title>B</dc:title><res>/b.mp3</res><res protocolInfo='http-get:*:image/jpeg:*'>/b.jpg</res></item></DIDL-Lite>";
  java.util.List<Dlna.Entry> entries=Dlna.parse(new URL("http://192.168.1.3:8200/ctl/dir"),doc);
  assertEquals(3,entries.size());assertNull(entries.get(0).uri);
  assertEquals("X — A",entries.get(1).label());assertEquals("http://192.168.1.3:8200/ctl/art.jpg",entries.get(1).art);
  assertEquals("http://192.168.1.3:8200/b.jpg",entries.get(2).art);
 }
 @Test public void queue(){
  PlaybackService s=new PlaybackService();
  s.queue.add(Uri.parse("http://192.168.1.3/a"));s.queue.add(Uri.parse("http://192.168.1.3/b"));s.index=0;
  assertTrue(s.advance());assertEquals(1,s.index);assertFalse(s.advance());
  s.repeat=true;assertTrue(s.advance());assertEquals(0,s.index);
  s.repeatOne=true;assertTrue(s.advance());assertEquals(0,s.index);
  s.lastDuration=120000;s.lastAt=5000;assertFalse(s.completed(0,0));s.lastAt=119000;assertTrue(s.completed(0,0));
  s.lastAt=0;assertTrue(s.completed(0,0));s.pausedByUser=true;assertFalse(s.completed(0,0));
 }
 @Test public void controlsAndAutomaticAdvance(){
  class Fake extends PlaybackService {
   int opens;
   @Override void open(Uri u,String name){source=u;opens++;}
  }
  Fake f=new Fake();
  Uri first=Uri.parse("http://192.168.1.3/a"),second=Uri.parse("http://192.168.1.3/b");
  for(Uri uri:new Uri[]{first,second}){
   Dlna.Entry entry=new Dlna.Entry();entry.uri=uri;entry.title=uri.getLastPathSegment();
   f.tracks.put(uri,entry);f.queue.add(uri);
  }
  f.index=0;f.step(1);assertEquals(second,f.source);f.step(-1);assertEquals(first,f.source);
  f.playing=false;assertFalse(f.playNext());assertEquals(2,f.opens);
  f.playing=true;assertTrue(f.playNext());assertEquals(second,f.source);assertFalse(f.playNext());assertEquals(3,f.opens);f.repeat=true;f.step(1);assertEquals(first,f.source);f.step(-1);assertEquals(second,f.source);
 }
 static class Simulated extends PlaybackService {
  java.util.List<String> sent=new java.util.concurrent.CopyOnWriteArrayList<>();
  boolean watched,released,failed,readyToPlay;
  long offset;
  @Override long localPosition(){return 42000;}
  @Override long localDuration(){return 180000;}
  @Override String endpoint(String host,String protocol,String cmd){
   sent.add(cmd);
   if(cmd.equals("getPlayerStatus"))return "{\"status\":\"play\",\"curpos\":53000}";
   return "OK";
  }
  @Override void publish(){}
  @Override void watchTrack(int t,String host,String scheme,int misses,boolean started){watched=true;}
  @Override void releasePlayer(){released=true;}
  @Override void transferFailed(int id){failed=true;}
  @Override void open(Uri u,String name){offset=returnAt;readyToPlay=true;}
  void init(boolean live){
   audio=(android.media.AudioManager)org.robolectric.RuntimeEnvironment.getApplication().getSystemService("audio");
   focus=new android.media.AudioFocusRequest.Builder(1).build();
   playing=ready=true;index=live?-1:1;
   source=Uri.parse(live?"https://example.org/radio":"http://192.168.1.3/b");
   queue.add(Uri.parse("http://192.168.1.3/a"));queue.add(source);
  }
  void drain()throws Exception{
   network.submit(()->{}).get(4,java.util.concurrent.TimeUnit.SECONDS);
   org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
  }
 }
 @Test public void moveBothWays()throws Exception{
  for(boolean live:new boolean[]{false,true}){
   Simulated s=new Simulated();s.init(live);
   try{
    s.switchOutput("192.168.1.6","https");
    assertFalse(s.released);s.drain();
    assertTrue(s.released);assertTrue(s.watched);assertFalse(s.failed);
    assertEquals("192.168.1.6",s.destination);
    assertEquals("setPlayerCmd:play:"+s.source,s.sent.get(0));
    if(live)assertEquals(2,s.sent.size());else assertTrue(s.sent.get(2).startsWith("setPlayerCmd:seek:"));
    s.switchOutput("","https");s.drain();assertTrue(s.readyToPlay);assertEquals(53000,s.offset);
    assertFalse(s.sent.contains("setPlayerCmd:stop"));s.phoneReady();s.drain();
    assertTrue(s.sent.contains("setPlayerCmd:stop"));assertEquals("",s.destination);
    assertEquals(live?-1:1,s.index);assertEquals(2,s.queue.size());
   }finally{s.network.shutdownNow();}
  }
 }
 @Test public void rejectOrCancel()throws Exception{
  Simulated s=new Simulated(){@Override String endpoint(String h,String p,String c){return "ERROR";}};
  s.init(false);
  try{
   s.switchOutput("","https");assertFalse(s.transferring);
   s.switchOutput("192.168.1.6","https");s.drain();
   assertTrue(s.failed);assertFalse(s.released);assertTrue(s.playing);assertEquals("",s.destination);
   assertEquals(45500,PlaybackService.projected(42000,1000,4500,180000));
   assertEquals("setPlayerCmd:seek:45",PlaybackService.seekCommand(45500));
  }finally{s.network.shutdownNow();}
 }
 @Test public void rendererDiscovery()throws Exception{
  URL u=Renderer.location("192.168.1.3","HTTP/1.1 200 OK\r\nLocation: http://192.168.1.3:1234/x/device.xml\r\n");
  String prefix="urn:schemas-upnp-org:service:";
  String root="<root xmlns='urn:schemas-upnp-org:device-1-0'><device><friendlyName>Stue</friendlyName><serviceList>"+
    "<service><serviceType>"+prefix+"AVTransport:2</serviceType><controlURL>/transport</controlURL></service>"+
    "<service><serviceType>"+prefix+"RenderingControl:1</serviceType><controlURL>volume</controlURL></service>"+
    "</serviceList></device></root>";
  Renderer r=Renderer.describe(u,Dlna.xml(root).getDocumentElement());
  assertEquals("DLNA · Stue",r.name);assertEquals("http://192.168.1.3:1234/transport",r.av.toString());
  assertEquals("http://192.168.1.3:1234/x/volume",r.rc.toString());
  try{Renderer.location("192.168.1.4","HTTP/1.1 200 OK\r\nLocation: http://192.168.1.3/x\r\n");fail();}catch(java.io.IOException expected){}
  assertEquals(3723500,Renderer.millis("01:02:03.5"));
  assertEquals("01:02:03",Renderer.time(3723));
 }
 @Test public void playControl()throws Exception{
  java.util.List<String> sent=new java.util.ArrayList<>();
  Renderer r=new Renderer(){
   @Override org.w3c.dom.Element call(String cmd,String args)throws Exception{
    sent.add(cmd+args);
    return Dlna.xml("<r><CurrentTransportState>PLAYING</CurrentTransportState><RelTime>00:00:25</RelTime><TrackDuration>00:04:00</TrackDuration><CurrentVolume>13</CurrentVolume><CurrentMute>0</CurrentMute></r>").getDocumentElement();
   }
  };
  r.rc=new URL("http://192.168.1.3/control");
  String uri="http://192.168.1.4/music.flac?x=3&y=4";
  assertEquals("OK",r.command("setPlayerCmd:play:"+uri));
  assertTrue(sent.get(0).contains("x=3&amp;y=4"));assertTrue(sent.get(0).contains("audio/flac"));
  assertTrue(sent.get(1).startsWith("Play"));
  String xml=Renderer.envelope("urn:schemas-upnp-org:service:AVTransport:1","SetAVTransportURI",sent.get(0).substring("SetAVTransportURI".length()));
  assertEquals(uri,Dlna.val(Dlna.xml(xml).getDocumentElement(),"CurrentURI"));
  JSONObject j=new JSONObject(r.command("getPlayerStatus"));
  assertEquals(25000,j.getLong("curpos"));assertEquals(240000,j.getLong("totlen"));assertEquals("play",j.getString("status"));assertEquals(13,j.getInt("vol"));
  for(String action:new String[]{"pause","resume","seek:61","vol:50","mute:1","stop"})assertEquals("OK",r.command("setPlayerCmd:"+action));
  assertTrue(sent.contains("Seek<Unit>REL_TIME</Unit><Target>00:01:01</Target>"));
  assertTrue(sent.contains("SetVolume<Channel>Master</Channel><DesiredVolume>50</DesiredVolume>"));
  assertTrue(sent.contains("Pause"));assertTrue(sent.contains("Stop"));
  assertEquals("play",CastOutput.state(com.google.android.gms.cast.MediaStatus.PLAYER_STATE_PLAYING,0));
  assertEquals("error",CastOutput.state(com.google.android.gms.cast.MediaStatus.PLAYER_STATE_IDLE,com.google.android.gms.cast.MediaStatus.IDLE_REASON_ERROR));
 }
 @Test public void moveBetweenSpeakers()throws Exception{
  Simulated s=new Simulated();s.init(false);
  try{
   s.destination="192.168.1.5";s.protocol="http";s.lastAt=42000;s.lastDuration=180000;
   s.switchOutput("192.168.1.6","https");s.drain();s.drain();
   assertEquals("192.168.1.6",s.destination);assertEquals(1,s.index);assertEquals(2,s.queue.size());
   assertTrue(s.sent.get(2).startsWith("setPlayerCmd:seek:"));assertEquals("setPlayerCmd:stop",s.sent.get(3));
  }finally{s.network.shutdownNow();}
 }
 @Test public void metadataTravelsWithMusic()throws Exception{
  String link="http://192.168.1.3/a.flac?x=3&y=4";
  Dlna.Entry entry=new Dlna.Entry();entry.title="Sø & strand";entry.artist="A < B";entry.album="Sommer";
  entry.art="http://192.168.1.3/image.jpg?size=500&track=1";entry.uri=Uri.parse(link);
  TrackInfo info=new TrackInfo(Artwork.readTrack(org.robolectric.RuntimeEnvironment.getApplication(),entry.uri,entry,entry.label(),false));
  org.w3c.dom.Element d=Dlna.xml(Renderer.didl(link,info)).getDocumentElement();
  assertEquals(entry.title,Dlna.val(d,"title"));assertEquals(entry.album,Dlna.val(d,"album"));
  assertEquals(entry.artist,Dlna.val(d,"artist"));assertEquals(entry.art,Dlna.val(d,"albumArtURI"));
  assertEquals(link,Dlna.val(d,"res"));
  com.google.android.gms.cast.MediaMetadata m=CastOutput.metadata(info);
  assertEquals(entry.art,m.getImages().get(0).getUrl().toString());
  assertEquals(entry.title,m.getString(com.google.android.gms.cast.MediaMetadata.KEY_TITLE));
  TrackInfo next=new TrackInfo(new Artwork.Track("Næste"));
  assertTrue(CastOutput.metadata(next).getImages().isEmpty());
  assertFalse(Renderer.didl(link,next).contains("albumArtURI"));
  Renderer r=new Renderer();r.host="192.168.1.8";r.av=new URL("http://192.168.1.8/ctrl");
  Renderer.known.put("dlna:test",r);
  try{assertSame(r,Renderer.receiver(r.host));assertSame(r,Renderer.receiver("dlna:test"));}
  finally{Renderer.known.remove("dlna:test");}
 }
 @Test public void metadataRetryKeepsArt()throws Exception{
  java.util.List<String> attempts=new java.util.ArrayList<>();
  Renderer device=new Renderer(){
   @Override org.w3c.dom.Element call(String cmd,String args)throws Exception{
    if(cmd.equals("SetAVTransportURI")){
     attempts.add(args);
     if(attempts.size()==1)throw new java.io.IOException("busy");
    }
    return null;
   }
  };
  Artwork.Track track=new Artwork.Track("Song");
  track.art="http://192.168.1.3:1234/cover.jpg";
  device.command("setPlayerCmd:play:http://192.168.1.3/a.flac",new TrackInfo(track));
  assertEquals(2,attempts.size());assertEquals(attempts.get(0),attempts.get(1));
  assertTrue(attempts.get(1).contains(track.art));
 }
 @Test public void cacheSurvivesQuickSkip(){
  android.content.Context context=org.robolectric.RuntimeEnvironment.getApplication();
  Dlna.Entry a=new Dlna.Entry();a.title="A - B.flac";a.uri=Uri.parse("http://192.168.1.4/1");
  Dlna.Entry b=new Dlna.Entry();b.title="C";b.uri=Uri.parse("http://192.168.1.4/2");
  Artwork.Track first=Artwork.readTrack(context,a.uri,a,a.title,false);
  assertEquals("A",first.artist);assertEquals("B",first.title);
  assertNotSame(first,Artwork.readTrack(context,b.uri,b,b.title,false));
  assertSame(first,Artwork.readTrack(context,a.uri,a,a.title,false));
  a.art="http://192.168.1.4/replacement.jpg";assertNotSame(first,Artwork.readTrack(context,a.uri,a,a.title,false));
 }
}
