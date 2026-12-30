package dk.hduus.homeaudio;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.json.JSONObject;
@RunWith(RobolectricTestRunner.class)
public class WiiMViewTest {
 @Test public void metadata() throws Exception {
  for(String key:new String[]{"albumArtURL","albumArtURL ","albumArtURI","albumArtUrl","artUrl"})
   assertEquals("pic",WiiMView.cover(new JSONObject().put(key,"pic")));
 }
 @Test public void selection(){
  Map<String,WiiMView.State> m=new LinkedHashMap<>();
  WiiMView.State a=new WiiMView.State(),b=new WiiMView.State();
  m.put("A",a);m.put("B",b);
  assertEquals("",WiiMView.choose(m,"",""));
  a.playing=b.playing=true;a.started=1;b.started=2;
  assertEquals("B",WiiMView.choose(m,"","A"));
  assertEquals("A",WiiMView.choose(m,"A","B"));
  a.members.put("B","Room B");
  assertEquals("A",WiiMView.choose(m,"B","B"));
  assertEquals("A",WiiMView.choose(m,"","B"));
  a.playing=false;
  assertEquals("B",WiiMView.choose(m,"","A"));
 }
}