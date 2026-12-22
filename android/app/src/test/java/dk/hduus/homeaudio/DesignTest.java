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
}
