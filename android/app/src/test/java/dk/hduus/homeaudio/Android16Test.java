package dk.hduus.homeaudio;
import static org.junit.Assert.*;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.PlaybackState;
import android.content.Intent;
import java.util.*;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public class Android16Test {
 @Test public void metadataAndRelativePictures() throws Exception{
  JSONObject m=WiiMView.metadata(new JSONObject("{\"MetaData\":{\"Title\":\"Hit\",\"ARTIST\":\"Band\",\"albumArtURI\":\"/cover.png\"}}"));
  assertEquals("Hit",WiiMView.value(m,"title"));
  assertEquals("Band",WiiMView.value(m,"artist"));
  assertEquals("http://192.168.1.12/cover.png",WiiMView.safeArt("192.168.1.12",WiiMView.cover(m)));
  assertEquals("",WiiMView.safeArt("192.168.1.12","file:///etc/hosts"));
 }
 @Test public void changeRoomAndPin(){
  Map<String,WiiMView.State> rooms=new LinkedHashMap<>();
  WiiMView.State a=new WiiMView.State(),b=new WiiMView.State();
  a.playing=b.playing=true;a.started=2;b.started=4;
  rooms.put("one",a);rooms.put("two",b);
  assertEquals("two",WiiMView.choose(rooms,"","one"));
  assertEquals("one",WiiMView.choose(rooms,"one","two"));
  b.members.put("one","A");
  assertEquals("two",WiiMView.choose(rooms,"one",""));
  b.playing=false;
  assertEquals("one",WiiMView.choose(rooms,"","two"));
 }
 @Test public void mediaSessionArtAndTrackChange(){
  PlaybackService p=Robolectric.buildService(PlaybackService.class).create().get();
  Bitmap b=Bitmap.createBitmap(640,640,Bitmap.Config.ARGB_8888);
  p.follow("192.168.0.4","https","Title","Artist",true,b);
  MediaMetadata m=p.displayMetadata();
  assertEquals("Title",m.getString(MediaMetadata.METADATA_KEY_TITLE));
  assertEquals(320,m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART).getWidth());
  p.follow("192.168.0.4","https","Next","Artist",true,null);
  assertNull(p.image);
  assertNull(p.displayMetadata().getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART));
  assertEquals("Next",p.displayMetadata().getString(MediaMetadata.METADATA_KEY_TITLE));
  assertEquals("Artist",p.displayMetadata().getString(MediaMetadata.METADATA_KEY_ARTIST));
  assertTrue((p.displayState().getActions()&PlaybackState.ACTION_PLAY_FROM_MEDIA_ID)!=0);
  p.onDestroy();
 }
 @Test public void appStartedWiiMRadio(){
  PlaybackService p=Robolectric.buildService(PlaybackService.class).create().get();
  p.destination="192.168.0.2";p.index=-1;
  p.externalSong(p.destination,"Band — New");
  assertEquals("New",p.displayMetadata().getString(MediaMetadata.METADATA_KEY_TITLE));
  p.externalSong("192.168.0.9","Wrong");
  assertEquals("Band",p.displayMetadata().getString(MediaMetadata.METADATA_KEY_ARTIST));
  p.onDestroy();
 }
 @Test public void carCatalogAndWidget(){
  android.content.Context c=RuntimeEnvironment.getApplication();
  List<CarBrowser.Station> rows=CarBrowser.stations(c);
  assertTrue(rows.size()>=40);
  assertTrue(rows.stream().anyMatch(s->s.name.equals("DR P3")));
  assertNotNull(android.view.LayoutInflater.from(c).inflate(R.layout.player_widget,null).findViewById(R.id.w_artist));
 }
 @Test public void stationWhileSongChangesAndAfterSwitchToLocal(){
  PlaybackService p=Robolectric.buildService(PlaybackService.class).create().get();
  p.source=android.net.Uri.parse("https://example.org/p3");
  p.name="DR P3";p.index=-1;
  p.song="Artist — First";
  assertEquals("DR P3",p.widgetStation());
  p.song="Artist — Next";
  assertEquals("DR P3",p.widgetStation());
  p.destination="192.168.1.5";
  p.externalSong(p.destination,p.song,"Radio Als");
  assertEquals("Radio Als",p.widgetStation());
  p.index=0;
  assertEquals("",p.widgetStation());
  p.onDestroy();
 }
 @Test public void wiimStationChangesEvenWhenTitleStaysTheSame()throws Exception{
  PlaybackService p=Robolectric.buildService(PlaybackService.class).create().get();
  String host="192.168.0.4";
  String name=WiiMView.channel(new JSONObject().put("RadioName","4452205033"));
  assertEquals("DR P3",name);
  p.follow(host,"https","News","Studio",true,null,name);
  assertEquals(name,p.widgetStation());
  p.follow(host,"https","News","Studio",true,null,"DR P1");
  assertEquals("DR P1",p.widgetStation());
  p.follow("192.168.0.9","https","Music","Band",true,null,"");
  assertEquals("",p.widgetStation());
  assertEquals("",WiiMView.channel(new JSONObject().put("station","http://example.org")));
  p.unfollow();assertEquals("",p.widgetStation());
  p.onDestroy();
 }
 @Test public void radioCoverAlongsideStationAndRestoreMusicLayout(){
  android.content.Context c=RuntimeEnvironment.getApplication();
  android.widget.RemoteViews rv=new android.widget.RemoteViews(c.getPackageName(),R.layout.player_widget);
  Bitmap cover=Bitmap.createBitmap(64,64,Bitmap.Config.ARGB_8888);
  PlayerWidget.bindTrack(rv,"DR P3","Song","Artist",cover);
  android.view.View v=rv.apply(c,new android.widget.FrameLayout(c));
  assertEquals("DR P3",((android.widget.TextView)v.findViewById(R.id.w_station)).getText().toString());
  assertEquals(android.view.View.VISIBLE,v.findViewById(R.id.w_station).getVisibility());
  android.widget.ImageView picture=v.findViewById(R.id.w_art);
  assertEquals(android.view.View.VISIBLE,picture.getVisibility());
  assertEquals(64,((android.graphics.drawable.BitmapDrawable)picture.getDrawable()).getBitmap().getWidth());
  assertEquals("Song",((android.widget.TextView)v.findViewById(R.id.w_title)).getText().toString());
  assertEquals("Artist",((android.widget.TextView)v.findViewById(R.id.w_artist)).getText().toString());
  PlayerWidget.bindTrack(rv,"DR P3","DR P3","Home Audio Player",null);
  rv.reapply(c,v);
  assertEquals(android.view.View.GONE,picture.getVisibility());
  assertEquals(android.view.View.VISIBLE,v.findViewById(R.id.w_station).getVisibility());
  assertEquals(android.view.View.GONE,v.findViewById(R.id.w_title).getVisibility());
  assertEquals(android.view.View.GONE,v.findViewById(R.id.w_artist).getVisibility());
  PlayerWidget.bindTrack(rv,"","Song","Artist",cover);
  rv.reapply(c,v);
  assertEquals(android.view.View.GONE,v.findViewById(R.id.w_station).getVisibility());
  assertEquals(android.view.View.VISIBLE,v.findViewById(R.id.w_art).getVisibility());
  assertEquals(android.view.View.VISIBLE,v.findViewById(R.id.w_title).getVisibility());
 }
 @Test public void wiimRadioArtAppearsAfterMetadataAndIsReplaced(){
  PlaybackService p=Robolectric.buildService(PlaybackService.class).create().get();
  String host="192.168.1.9";
  android.widget.RemoteViews rv=new android.widget.RemoteViews(p.getPackageName(),R.layout.player_widget);
  android.view.View v=rv.apply(p,new android.widget.FrameLayout(p));
  android.widget.ImageView picture=v.findViewById(R.id.w_art);
  for(int size:new int[]{32,48}){
   String title="Track "+size;
   p.follow(host,"https",title,"Band",true,null,"Radio Als");
   assertNull(p.image);
   PlayerWidget.bindTrack(rv,p.widgetStation(),p.nowText()[0],p.nowText()[1],p.image);
   rv.reapply(p,v);
   assertEquals(android.view.View.GONE,picture.getVisibility());
   p.follow(host,"https",title,"Band",true,Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888),"Radio Als");
   PlayerWidget.bindTrack(rv,p.widgetStation(),p.nowText()[0],p.nowText()[1],p.image);
   rv.reapply(p,v);
   assertEquals(android.view.View.VISIBLE,picture.getVisibility());
   assertEquals(size,((android.graphics.drawable.BitmapDrawable)picture.getDrawable()).getBitmap().getWidth());
   assertEquals("Radio Als",((android.widget.TextView)v.findViewById(R.id.w_station)).getText().toString());
   assertEquals(title,((android.widget.TextView)v.findViewById(R.id.w_title)).getText().toString());
  }
  p.onDestroy();
 }
 @Test public void radioClearsPreviousCoverWhenSongMetadataEnds(){
  PlaybackService p=Robolectric.buildService(PlaybackService.class).create().get();
  p.name="DR P3";p.index=-1;p.song="";
  p.imageKey="DR P3\nBand — Song";
  p.image=Bitmap.createBitmap(32,32,Bitmap.Config.ARGB_8888);
  p.updateRadioArt();
  assertNull(p.image);
  p.onDestroy();
 }

 @Test public void wiimAliasAndEncodedMetadata()throws Exception{
  JSONObject wrapped=new JSONObject().put("metaData",new JSONObject().put("Title","unknown")
    .put("trackTitle","5469746c65").put("artistName","42616e64").put("albumArt","2f612e6a7067").toString());
  WiiMView.State s=new WiiMView.State();
  JSONObject m=WiiMView.metadata(wrapped);
  WiiMView.readSong(s,m,new JSONObject().put("stationName","Radio Als"));
  assertEquals("Title",s.track);assertEquals("Band",s.artist);
  assertEquals("/a.jpg",WiiMView.cover(m));
  WiiMView.readSong(s,new JSONObject().put("Title","DR P3"),new JSONObject().put("stationName","P3").put("Title","Band - Song"));
  assertEquals("Song",s.track);assertEquals("Band",s.artist);
 }
 @Test public void stationOnlyFallsBackToLiveMetadata()throws Exception{
  byte[] block=new byte[4+1+32];
  block[4]=2;
  byte[] meta="StreamTitle='Band - Song';".getBytes("UTF-8");
  System.arraycopy(meta,0,block,5,meta.length);
  String icy=Artwork.parse("Radio Als",Artwork.icyTitle(new java.io.ByteArrayInputStream(block),4));
  assertEquals("Band — Song",Artwork.bestSong("Radio Als","Radio Als","",icy));
  assertEquals("Band — Live",Artwork.bestSong("DR P3","P3","Band — Live",icy));
  assertEquals("Band — Next",Artwork.bestSong("DR P3","Band - Next","Band — Live",icy));
  assertEquals("",Artwork.bestSong("DR P3","DR P3","",""));
 }
 @Test public void localAndMultiroomMatching(){
  WiiMView.State s=new WiiMView.State();
  s.members.put("192.168.1.3","Kitchen");
  assertTrue(WiiMView.ownsRoom("192.168.1.3","192.168.1.4",s));
  assertFalse(WiiMView.ownsRoom("192.168.1.5","192.168.1.4",s));
  assertArrayEquals(new String[]{"New","Band"},WiiMView.displaySong(s,"","Band — New","track.mp3"));
  assertEquals("track.mp3",WiiMView.displaySong(s,"","","track.mp3")[0]);
 }
 @Test public void androidRadioInNowPlayingDialog(){
  MainActivity a=Robolectric.buildActivity(MainActivity.class).get();
  a.prefs=a.getSharedPreferences("audio_settings",0);
  a.prefs.edit().putBoolean("onlineArt",false).commit();
  PlaybackService p=Robolectric.buildService(PlaybackService.class).create().get();
  a.playback=p;
  p.destination="192.168.0.4";p.index=-1;p.name="DR P3";
  p.source=android.net.Uri.parse("https://example.org/radio");
  WiiMView view=new WiiMView(a);
  try{
   WiiMView.State s=new WiiMView.State();
   s.playing=true;s.track="P3";s.station="DR P3";
   view.rooms.put(p.destination,s);
   a.wiimRadioSong();
   a.pictures.dr="Artist — Song";
   view.render();
   assertEquals("Song",view.title.getText().toString());
   assertEquals("Artist",view.artist.getText().toString());
   Bitmap cover=Bitmap.createBitmap(64,64,Bitmap.Config.ARGB_8888);
   a.pictures.display(cover);view.render();
   assertSame(cover,((android.graphics.drawable.BitmapDrawable)view.image.getDrawable()).getBitmap());
   assertEquals("Song",p.nowText()[0]);
   assertEquals("DR P3",p.widgetStation());
   assertSame(cover,p.image);
   a.pictures.dr="Band — Next";
   view.render();
   assertEquals("Next",view.title.getText().toString());
   assertNull(p.image);assertNull(a.pictures.currentImage);
   assertNotSame(cover,((android.graphics.drawable.BitmapDrawable)view.image.getDrawable()).getBitmap());
  }finally{view.screen.dismiss();p.onDestroy();}
 }

 private static RadioLink link()throws Exception{
  java.net.InetAddress ip=java.net.InetAddress.getByName("127.0.0.1");
  return new RadioLink(ip,ip,"https://example.invalid/radio","P3 & P4","audio/mpeg");
 }
 @Test public void initialRadioMetadataAndNoRestart()throws Exception{
  try(RadioLink radio=link()){
   radio.frame=new RadioLink.Frame("Test & Test — A < B",null,new byte[]{3},1);
   List<String> calls=new ArrayList<>();
   Renderer r=new Renderer(){
    @Override org.w3c.dom.Element call(String action,String args)throws Exception{
     calls.add(action);
     if(action.equals("SetAVTransportURI")){
      org.w3c.dom.Element root=Dlna.xml("<test>"+args+"</test>").getDocumentElement();
      assertEquals(radio.stream(),Dlna.val(root,"CurrentURI"));
      org.w3c.dom.Element d=Dlna.xml(Dlna.val(root,"CurrentURIMetaData")).getDocumentElement();
      assertEquals("A < B",Dlna.val(d,"title"));
      assertEquals("Test & Test",Dlna.val(d,"artist"));
      assertEquals("P3 & P4",Dlna.val(d,"channelName"));
      assertEquals("object.item.audioItem.audioBroadcast",Dlna.val(d,"class"));
      assertEquals(radio.cover(),Dlna.val(d,"albumArtURI"));
     }
     return null;
    }
   };
   r.startRadio(new TrackInfo(radio));
   RadioLink.Frame old=radio.frame;
   radio.update("Changed");
   radio.attach(old,null,new byte[]{5});
   assertNull(radio.frame.bytes);
   assertEquals(Arrays.asList("SetAVTransportURI","Play"),calls);
  }
 }
 @Test public void unchangedBytesWithAndWithoutIcy()throws Exception{
  try(RadioLink radio=link()){
   byte[] original=new byte[RadioLink.INTERVAL*2];
   new Random(2).nextBytes(original);
   java.io.ByteArrayOutputStream data=new java.io.ByteArrayOutputStream();
   for(int i=0;i<original.length;i+=4096){
    data.write(original,i,4096);data.write(i==0?RadioLink.block("Første",""):new byte[]{0});
   }
   java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
   radio.pump(new java.io.ByteArrayInputStream(data.toByteArray()),out,4096,false);
   assertArrayEquals(original,out.toByteArray());assertEquals("Første",radio.frame.song);
   radio.attach(radio.frame,null,new byte[]{1,2});
   out.reset();
   radio.pump(new java.io.ByteArrayInputStream(data.toByteArray()),out,4096,true);
   byte[] tagged=out.toByteArray();
   assertEquals("Første",Artwork.icyTitle(new java.io.ByteArrayInputStream(tagged),RadioLink.INTERVAL));
   int size=(tagged[RadioLink.INTERVAL]&255)*16;
   String metadata=new String(tagged,RadioLink.INTERVAL+1,size,"UTF-8");
   assertTrue(metadata.contains(radio.cover(radio.frame)));
   assertEquals(original.length+size+2,tagged.length);
   for(int i=0;i<original.length;i++)assertEquals(original[i],tagged[i<RadioLink.INTERVAL?i:i+size+1]);
   assertEquals(0,tagged[tagged.length-1]);
  }
 }
 @Test public void coverChangesOnSameConnectionAddress()throws Exception{
  try(RadioLink radio=link()){
   String first="";
   for(int i=1;i<=2;i++){
    byte[] image=new byte[]{(byte)i,42,13};
    radio.frame=new RadioLink.Frame("Music "+i,null,image,i);
    String next=radio.cover(radio.frame);
    assertNotEquals(first,next);
    for(String url:new String[]{radio.cover(),next}){
     try(java.io.InputStream in=new java.net.URL(url).openStream()){assertArrayEquals(image,Artwork.read(in));}
    }
    if(i>1){
     java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL(first).openConnection();
     assertEquals(404,c.getResponseCode());c.disconnect();
    }
    first=next;
   }
  }
 }

 @Test public void httpRadioToReceiverWithIcyRequest()throws Exception{
  java.net.InetAddress ip=java.net.InetAddress.getByName("127.0.0.1");
  try(java.net.ServerSocket station=new java.net.ServerSocket(0,1,ip);
      RadioLink radio=new RadioLink(ip,ip,"http://127.0.0.1:"+station.getLocalPort()+"/test","Test","audio/mpeg")){
   station.setSoTimeout(4000);
   byte[] input=new byte[RadioLink.INTERVAL*2];
   new Random(7).nextBytes(input);
   java.util.concurrent.FutureTask<Boolean> sender=new java.util.concurrent.FutureTask<>(()->{
    try(java.net.Socket s=station.accept()){
     s.setSoTimeout(4000);
     java.io.BufferedReader request=new java.io.BufferedReader(new java.io.InputStreamReader(s.getInputStream()));
     boolean found=false;
     for(String l=request.readLine();l!=null&&!l.isEmpty();l=request.readLine())
      if(l.equalsIgnoreCase("Icy-MetaData: 1"))found=true;
     java.io.OutputStream out=s.getOutputStream();
     out.write(("HTTP/1.1 200 OK\r\nContent-Type: audio/mpeg\r\nicy-metaint: "+RadioLink.INTERVAL+"\r\nConnection: close\r\n\r\n").getBytes("US-ASCII"));
     for(int i=0;i<2;i++){
      out.write(input,i*RadioLink.INTERVAL,RadioLink.INTERVAL);
      out.write(RadioLink.block("Test "+i,""));
     }
     return found;
    }
   });
   new Thread(sender).start();
   java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL(radio.stream()).openConnection();
   c.setRequestProperty("Icy-MetaData","1");c.setReadTimeout(6000);
   try(java.io.InputStream in=c.getInputStream()){
    assertEquals("Test",c.getHeaderField("icy-name"));
    assertEquals(RadioLink.INTERVAL,c.getHeaderFieldInt("icy-metaint",0));
    for(int i=0;i<2;i++)assertEquals("Test "+i,Artwork.icyTitle(in,RadioLink.INTERVAL));
   }finally{c.disconnect();}
   assertTrue(sender.get(4,java.util.concurrent.TimeUnit.SECONDS));
   assertTrue(radio.connected&&radio.icyRequested);
   assertEquals("Test 1",radio.frame.song);
  }
 }
}
