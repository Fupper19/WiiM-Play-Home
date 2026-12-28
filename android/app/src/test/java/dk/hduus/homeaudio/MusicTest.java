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
}
