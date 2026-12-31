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
}
