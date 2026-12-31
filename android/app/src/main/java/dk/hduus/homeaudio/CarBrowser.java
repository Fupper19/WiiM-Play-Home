// SPDX-License-Identifier: GPL-3.0-or-later
package dk.hduus.homeaudio;
import android.content.*;
import android.media.MediaDescription;
import android.media.browse.MediaBrowser.MediaItem;
import android.os.*;
import android.service.media.MediaBrowserService;
import java.io.*;
import java.util.*;

public final class CarBrowser extends MediaBrowserService {
 static final String ROOT="stations";
 static final class Station {
  final String id,name,url;
  Station(String n,String u){name=n;url=u;id="radio:"+n;}
 }
 static List<Station> stations(Context c){
  List<Station> rows=new ArrayList<>();
  try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getAssets().open("radio.txt"),"UTF-8"))){
   String line;
   while((line=r.readLine())!=null){
    String[] pair=line.split("\\|",2);
    if(pair.length==2&&(pair[1].startsWith("https://")||pair[1].startsWith("http://")))rows.add(new Station(pair[0],pair[1]));
   }
  }catch(IOException ignored){}
  Set<String> fav=c.getSharedPreferences("audio_settings",MODE_PRIVATE).getStringSet("favorites",Collections.emptySet());
  Collections.sort(rows,(a,b)->Boolean.compare(fav.contains(b.name),fav.contains(a.name)));
  return rows;
 }
 boolean bound;
 final ServiceConnection connection=new ServiceConnection(){
  public void onServiceConnected(ComponentName n,IBinder b){
   if(getSessionToken()==null)setSessionToken(((PlaybackService.LocalBinder)b).get().session.getSessionToken());
  }
  public void onServiceDisconnected(ComponentName n){stopSelf();}
 };
 public BrowserRoot onGetRoot(String pkg,int uid,Bundle hints){
  if(uid!=android.os.Process.myUid()&&uid!=android.os.Process.SYSTEM_UID&&
     !"com.google.android.projection.gearhead".equals(pkg)&&!"com.google.android.googlequicksearchbox".equals(pkg)&&!"com.android.car.media".equals(pkg))return null;
  if(!bound)bound=bindService(new Intent(this,PlaybackService.class),connection,BIND_AUTO_CREATE);
  return bound?new BrowserRoot(ROOT,null):null;
 }
 public void onLoadChildren(String parent,Result<List<MediaItem>> result){
  List<MediaItem> list=new ArrayList<>();
  if(ROOT.equals(parent))for(Station s:stations(this))
   list.add(new MediaItem(new MediaDescription.Builder().setMediaId(s.id).setTitle(s.name).setSubtitle("Radio").build(),MediaItem.FLAG_PLAYABLE));
  result.sendResult(list);
 }
 @Override public void onDestroy(){if(bound)unbindService(connection);super.onDestroy();}
}