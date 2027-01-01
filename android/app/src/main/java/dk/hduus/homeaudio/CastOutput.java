// SPDX-License-Identifier: GPL-3.0-or-later
package dk.hduus.homeaudio;
import android.content.Context;
import android.os.*;
import androidx.mediarouter.media.MediaRouter;
import androidx.mediarouter.media.MediaRouteSelector;
import com.google.android.gms.cast.*;
import com.google.android.gms.cast.framework.*;
import com.google.android.gms.cast.framework.media.RemoteMediaClient;
import java.util.*;
import java.util.concurrent.*;
import java.io.IOException;
import org.json.JSONObject;

public class CastOutput extends Renderer {
 public static class Options implements OptionsProvider {
  public CastOptions getCastOptions(Context context){
   return new CastOptions.Builder().setReceiverApplicationId(CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID)
    .setCastMediaOptions(null).build();
  }
  public List<SessionProvider> getAdditionalSessionProviders(Context c){return null;}
 }
 static class Browser extends MediaRouter.Callback {
  final MainActivity a;
  MediaRouter router;
  CastContext context;
  MediaRouteSelector selector;
  final Map<String,MediaRouter.RouteInfo> routes=new LinkedHashMap<>();
  Browser(MainActivity activity){a=activity;}
  boolean initializing,closed;
  void start(){
   if(closed||a.disposed||initializing||router!=null)return;
   initializing=true;
   try{
    CastContext.getSharedInstance(a.getApplicationContext(),a.background).addOnCompleteListener(result->{
     initializing=false;
     if(!closed&&!a.disposed&&result.isSuccessful()&&result.getResult()!=null)attach(result.getResult());
    });
   }catch(RuntimeException|LinkageError ignored){initializing=false;}
  }
  void attach(CastContext ready){
   try{
    context=ready;
    selector=new MediaRouteSelector.Builder().addControlCategory(CastMediaControlIntent.categoryForCast(CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID)).build();
    router=MediaRouter.getInstance(a.getApplicationContext());
    router.addCallback(selector,this,MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY);
    refresh();
   }catch(RuntimeException|LinkageError ignored){}
  }
  void close(){
   closed=true;attempt++;
   try{if(router!=null)router.removeCallback(this);}catch(RuntimeException ignored){}
   router=null;routes.clear();
  }
  void refresh(){
   if(closed||router==null||a.disposed)return;
   routes.clear();
   for(MediaRouter.RouteInfo route:router.getRoutes()){
    if(!route.matchesSelector(selector)||route.isDefault()||!route.isEnabled())continue;
    if(route.getExtras()==null)continue;
    CastDevice d=CastDevice.getFromBundle(route.getExtras());
    if(d==null)continue;
    String key="cast:"+d.getDeviceId();
    routes.put(key,route);
    CastOutput item=new CastOutput();
    item.key=key;item.name="Cast · "+d.getFriendlyName();item.manager=context.getSessionManager();
    item.host=d.getIpAddress()==null?"":d.getIpAddress().getHostAddress();
    known.put(key,item);
   }
   a.refreshOutputs();
  }
  public void onRouteAdded(MediaRouter r,MediaRouter.RouteInfo info){refresh();}
  public void onRouteRemoved(MediaRouter r,MediaRouter.RouteInfo info){refresh();}
  public void onRouteChanged(MediaRouter r,MediaRouter.RouteInfo info){refresh();}
  int attempt;
  void choose(String id){
   MediaRouter.RouteInfo route=routes.get(id);if(closed||router==null||route==null)return;
   a.report(a.tr("Forbinder til Cast…","Connecting to Cast…","Cast verbinden…"));
   route.select();waitFor(id,++attempt,0);
  }
  void waitFor(String id,int token,int n){
   if(a.disposed||attempt!=token)return;
   CastOutput output=(CastOutput)known.get(id);
   if(output!=null&&output.session()!=null){a.select(id);return;}
   if(n>=60){a.notice(a.tr("Cast kunne ikke forbindes","Cast connection failed","Cast nicht erreichbar"));return;}
   a.handler.postDelayed(()->waitFor(id,token,n+1),300);
  }
 }
 SessionManager manager;
 CastSession session(){
  CastSession s=manager.getCurrentCastSession();
  if(s==null||!s.isConnected()||s.getCastDevice()==null||!key.equals("cast:"+s.getCastDevice().getDeviceId()))return null;
  return s;
 }
 static String state(int player,int reason){
  switch(player){
   case MediaStatus.PLAYER_STATE_PLAYING:return "play";
   case MediaStatus.PLAYER_STATE_PAUSED:return "pause";
   case MediaStatus.PLAYER_STATE_IDLE:return reason==MediaStatus.IDLE_REASON_ERROR?"error":"stop";
   default:return "buffering";
  }
 }
 static MediaMetadata metadata(TrackInfo track){
  MediaMetadata m=new MediaMetadata(MediaMetadata.MEDIA_TYPE_MUSIC_TRACK);
  m.putString(MediaMetadata.KEY_TITLE,track.title);
  if(!track.artist.isEmpty())m.putString(MediaMetadata.KEY_ARTIST,track.artist);
  if(!track.album.isEmpty())m.putString(MediaMetadata.KEY_ALBUM_TITLE,track.album);
  if(!track.cover.isEmpty())m.addImage(new com.google.android.gms.common.images.WebImage(android.net.Uri.parse(track.cover)));
  if(!track.castLogo.isEmpty()&&!track.castLogo.equals(track.cover))
   m.addImage(new com.google.android.gms.common.images.WebImage(android.net.Uri.parse(track.castLogo)));
  return m;
 }
 @Override String command(String cmd,TrackInfo track)throws Exception{
  return sendCommand(cmd,track,null);
 }
 boolean refreshRadio(String link,TrackInfo next,java.util.function.BooleanSupplier valid)throws Exception{
  return "OK".equals(sendCommand("setPlayerCmd:play:"+link,next,valid));
 }
 private String sendCommand(String cmd,TrackInfo track,java.util.function.BooleanSupplier refresh)throws Exception{
  CompletableFuture<String> result=new CompletableFuture<>();
  new Handler(Looper.getMainLooper()).post(()->{
   try{
    CastSession s=session();if(s==null)throw new IOException("Cast offline");
    RemoteMediaClient m=s.getRemoteMediaClient();if(m==null)throw new IOException();
    if(cmd.equals("getPlayerStatus")){
     String status=state(m.getPlayerState(),m.getIdleReason());
     JSONObject info=new JSONObject().put("status",status).put("vol",Math.round(s.getVolume()*100))
       .put("mute",s.isMute()?1:0).put("curpos",m.getApproximateStreamPosition()).put("totlen",m.getStreamDuration());
     result.complete(info.toString());return;
    }
    if(!cmd.startsWith("setPlayerCmd:"))throw new IOException();
    String action=cmd.substring("setPlayerCmd:".length());
    com.google.android.gms.common.api.PendingResult<RemoteMediaClient.MediaChannelResult> reply;
    if(action.startsWith("play:")){
     String link=action.substring(5);
     if(refresh!=null){
      MediaInfo now=m.getMediaInfo();
      if(!refresh.getAsBoolean()||!m.isPlaying()||now==null||!link.equals(now.getContentId())){
       result.complete("SKIPPED");return;
      }
     }
     MediaInfo.Builder builder=new MediaInfo.Builder(link).setContentType(mime(link)).setStreamType((live||(track!=null&&track.castSong!=null))?MediaInfo.STREAM_TYPE_LIVE:MediaInfo.STREAM_TYPE_BUFFERED);
     if(track!=null)builder.setMetadata(metadata(track));
     MediaInfo info=builder.build();
     reply=m.load(new MediaLoadRequestData.Builder().setMediaInfo(info).setAutoplay(true).build());
    }else if(action.startsWith("vol:")){s.setVolume(Integer.parseInt(action.substring(4))/100.0);result.complete("OK");return;}
    else if(action.startsWith("mute:")){s.setMute(action.endsWith(":1"));result.complete("OK");return;}
    else if(action.startsWith("seek:"))reply=m.seek(1000L*Long.parseLong(action.substring(5)));
    else if(action.equals("pause"))reply=m.pause();
    else if(action.equals("resume"))reply=m.play();
    else if(action.equals("onepause"))reply=m.isPlaying()?m.pause():m.play();
    else if(action.equals("stop"))reply=m.stop();
    else throw new IOException("Unsupported");
    reply.setResultCallback(r->result.complete(r.getStatus().isSuccess()?"OK":"ERROR"));
   }catch(Exception e){result.completeExceptionally(e);}
  });
  return result.get(12,TimeUnit.SECONDS);
 }
}
