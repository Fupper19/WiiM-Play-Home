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
  @Override void scan(boolean show){}
  @Override void checkUpdates(boolean manual){}
  @Override public boolean bindService(Intent i,ServiceConnection c,int flags){return false;}
  @Override public void unbindService(ServiceConnection c){}
 }
 @Test @Config(qualifiers="sw360dp-w360dp-h800dp-port")
 public void phone(){check(false);}
 @Test @Config(qualifiers="sw800dp-w1280dp-h800dp-land")
 public void tablet(){check(true);}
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
