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
}