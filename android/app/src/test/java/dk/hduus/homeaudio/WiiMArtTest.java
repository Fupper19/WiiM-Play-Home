package dk.hduus.homeaudio;
import org.junit.Test;
import static org.junit.Assert.*;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.json.JSONObject;
import java.io.*;
@RunWith(RobolectricTestRunner.class)
public class WiiMArtTest {
 @Test public void readRadioMetadata() throws Exception {
  ByteArrayOutputStream out=new ByteArrayOutputStream();
  out.write(new byte[8]);out.write(0);out.write(new byte[8]);out.write(2);
  out.write(java.util.Arrays.copyOf("StreamTitle='Artist - Song';".getBytes("UTF-8"),32));
  assertEquals("Artist — Song",Artwork.parse("P3",Artwork.icyTitle(new ByteArrayInputStream(out.toByteArray()),8)));
 }
 @Test public void metadataAndUrls() throws Exception{
  JSONObject m=new JSONObject().put("albumArtURL ","/image.jpg");
  JSONObject data=new JSONObject().put("metadata",m);
  assertEquals("http://192.168.1.3/image.jpg",WiiMView.safeArt("192.168.1.3",WiiMView.cover(WiiMView.metadata(data))));
  assertEquals("https://example.org/a",WiiMView.safeArt("192.168.1.3","http://example.org/a"));
  assertEquals("",WiiMView.safeArt("192.168.1.3","file:///etc/test"));
  assertEquals("Artist — Song",Artwork.parse("","Artist - Song"));
 }
}