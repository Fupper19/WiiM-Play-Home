// SPDX-License-Identifier: GPL-3.0-or-later
package dk.hduus.homeaudio;
import android.app.*;
import android.content.*;
import android.os.*;
import android.media.*;
import android.media.session.*;
import android.media.audiofx.Equalizer;
import android.net.Uri;
import java.util.*;

public class PlaybackService extends Service {
 String tr(String da,String en,String de){int l=getSharedPreferences("audio_settings",MODE_PRIVATE).getInt("language",0);return l==1?en:l==2?de:da;}
 public class LocalBinder extends Binder { public PlaybackService get(){return PlaybackService.this;} }
 final LocalBinder binder=new LocalBinder();
 MediaPlayer player; Equalizer eq; MediaSession session; AudioManager audio;
 AudioFocusRequest focus; boolean ready=false,playing=false,foreground=false;
 String name="",status=""; Uri source;
 ArrayList<Uri> queue=new ArrayList<>(); int index=-1; boolean repeat,shuffle;
 Runnable listener; final Random random=new Random();
 public IBinder onBind(Intent i){return binder;}
 @Override public void onCreate(){super.onCreate();audio=(AudioManager)getSystemService(AUDIO_SERVICE);
  NotificationManager nm=getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel("playback","Home Audio Player",NotificationManager.IMPORTANCE_LOW));
  session=new MediaSession(this,"HomeAudio");session.setCallback(new MediaSession.Callback(){
   public void onPlay(){resumePlayback();}public void onPause(){pause();}public void onStop(){stopPlayback();}public void onSkipToNext(){step(1);}public void onSkipToPrevious(){step(-1);}
  });session.setActive(true);focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()).setOnAudioFocusChangeListener(v->{if(v==AudioManager.AUDIOFOCUS_LOSS||v==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT||v==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)pause();}).build();
 }
 @Override public int onStartCommand(Intent i,int flags,int id){String a=i==null?null:i.getAction();if(EXIT.equals(a))exitPlayer();else if("toggle".equals(a))toggle();else if("stop".equals(a))stopPlayback();else if("next".equals(a))step(1);else if("prev".equals(a))step(-1);return START_NOT_STICKY;}
 final java.util.concurrent.ExecutorService network=java.util.concurrent.Executors.newSingleThreadExecutor();
 final Handler main=new Handler(Looper.getMainLooper());
 volatile int generation;
 String destination="", protocol="";
 TrackServer stream;
 TrackInfo currentInfo;
 void replaceInfo(TrackInfo next){
  if(currentInfo!=null)currentInfo.close();
  currentInfo=next;
 }
 TrackInfo startTrack(String host,String scheme,Uri track,String label,Dlna.Entry entry,TrackServer server,boolean live,java.util.function.BooleanSupplier valid)throws Exception{
  String cmd="setPlayerCmd:play:"+(server==null?track.toString():server.url());
  Renderer receiver=Renderer.receiver(host);
  if(receiver!=null&&!live){
   TrackInfo info=null;
   try{info=TrackInfo.create(this,host,track,entry,label);}catch(Exception ignored){}
   if(!valid.getAsBoolean()){if(info!=null)info.close();throw new java.io.IOException();}
   if(info!=null)try{
    if(!MainActivity.accepted(receiver.command(cmd,info)))throw new java.io.IOException();
    return info;
   }catch(Exception e){
    info.close();
    if(Renderer.other(host))throw e;
    // WiiM may not accept UPnP transport. Retain its normal audio path.
   }
  }
  if(!valid.getAsBoolean())throw new java.io.IOException();
  requireOK(host,scheme,cmd);return null;
 }
 final Map<Uri,Dlna.Entry> tracks=new HashMap<>();
 boolean repeatOne,pausedByUser;
 long lastAt,lastDuration;
 int stopped;
 boolean networkTrack(Uri u){return "http".equals(u.getScheme())||"https".equals(u.getScheme());}
 boolean completed(long at,long duration){
  long total=duration>0?duration:lastDuration;
  long pos=Math.max(at,lastAt);
  if(pausedByUser)return false;
  if(total>0&&pos>0)return pos>=Math.max(total*8/10,total-3600);
  return stream==null||stream.downloaded;
 }
 boolean remote(){return !destination.isEmpty();}
 // Keep the source active until the new output is ready.
 volatile int transferId;
 boolean transferring,returning;
 long returnAt,returnTime;
 String endpoint(String host,String scheme,String cmd)throws Exception{
  return MainActivity.http(host,scheme,cmd);
 }
 static long projected(long at,long time,long now,long duration){
  long position=Math.max(0,at)+Math.max(0,now-time);
  return duration>0?Math.min(position,Math.max(0,duration-250)):position;
 }
 static String seekCommand(long millis){
  return "setPlayerCmd:seek:"+Math.max(0,millis/1000);
 }
 void transferFailed(int id){
  if(id!=transferId)return;
  boolean restore=returning;
  cancelTransfer();
  status=tr("Kunne ikke skifte lydudgang","Could not switch output","Ausgabewechsel fehlgeschlagen");
  android.widget.Toast.makeText(this,status,android.widget.Toast.LENGTH_LONG).show();
  if(restore)watchTrack(generation,destination,protocol,0,true);
  publish();
 }
 void cancelTransfer(){
  transferId++;transferring=false;
  if(returning){
   returning=false;releasePlayer();audio.abandonAudioFocusRequest(focus);
   ready=true;playing=true;
  }
 }
 void switchOutput(String host,String scheme){
  if(transferring||!playing||source==null||destination.equals(host))return;
  int id=++transferId;
  transferring=true;
  if(host.isEmpty())toPhone(id);
  else toSpeaker(id,host,scheme);
  main.postDelayed(()->{if(transferring&&transferId==id)transferFailed(id);},20000);
 }
 TrackServer share(String host,Uri track,String label)throws Exception{
  java.net.InetAddress peer=java.net.InetAddress.getByName(Renderer.address(host)),local;
  try(java.net.DatagramSocket route=new java.net.DatagramSocket()){
   route.connect(peer,80);local=route.getLocalAddress();
  }
  if(!Room.privateIp(local.getHostAddress()))throw new java.io.IOException();
  long length;
  try(android.content.res.AssetFileDescriptor fd=getContentResolver().openAssetFileDescriptor(track,"r")){
   length=fd.getLength();
  }
  return new TrackServer(local,peer,()->getContentResolver().openInputStream(track),length,getContentResolver().getType(track),label);
 }
 void requireOK(String host,String scheme,String cmd)throws Exception{
  if(!MainActivity.accepted(endpoint(host,scheme,cmd)))throw new java.io.IOException();
 }
 void discard(String host,String scheme,TrackServer server,boolean started){
  if(started)try{endpoint(host,scheme,"setPlayerCmd:stop");}catch(Exception ignored){}
  if(server!=null)server.close();
 }
 long localPosition(){return player.getCurrentPosition();}
 long localDuration(){return player.getDuration();}
 void toSpeaker(int id,String host,String scheme){
  Uri track=source;String label=name;
  String old=destination,oldProtocol=protocol;TrackServer previous=stream;
  boolean live=index<0;Dlna.Entry entry=tracks.get(track);
  long at=0,length=0;
  try{
   if(!live){at=remote()?lastAt:localPosition();length=remote()?lastDuration:localDuration();}
  }catch(Exception e){transferFailed(id);return;}
  long when=SystemClock.elapsedRealtime(),offset=at,total=length;
  network.execute(()->{
   TrackServer server=null;TrackInfo info=null;boolean started=false;
   try{
    if(id!=transferId)return;
    if(!networkTrack(track))server=share(host,track,label);
    else if(!live&&!Room.privateIp(track.getHost()))throw new java.io.IOException();
    if(id!=transferId){discard(host,scheme,server,false);return;}
    if(Renderer.known.containsKey(host))Renderer.known.get(host).live=live;
    info=startTrack(host,scheme,track,label,entry,server,live,()->id==transferId);
    started=true;
    boolean active=false;
    for(int i=0;i<24&&id==transferId;i++){
     Thread.sleep(250);
     org.json.JSONObject playerStatus=new org.json.JSONObject(endpoint(host,scheme,"getPlayerStatus"));
     String state=playerStatus.optString("status");
     if("play".equalsIgnoreCase(state)||"playing".equalsIgnoreCase(state)){active=true;break;}
    }
    if(!active||id!=transferId)throw new java.io.IOException();
    long pos=live?0:projected(offset,when,SystemClock.elapsedRealtime(),total);
    if(pos>=1000)requireOK(host,scheme,seekCommand(pos));
    TrackServer opened=server;TrackInfo readyInfo=info;
    main.post(()->{
     if(id!=transferId){
      if(readyInfo!=null)readyInfo.close();
      Runnable cleanup=()->discard(host,scheme,opened,true);
      if(network.isShutdown())new Thread(cleanup,"Stop pending output").start();else network.execute(cleanup);
      return;
     }
     transferring=false;releasePlayer();audio.abandonAudioFocusRequest(focus);
     if(!old.isEmpty()){
      network.execute(()->{
       boolean same=false;
       try{same=Renderer.address(old).equals(Renderer.address(host));}catch(Exception ignored){}
       discard(old,oldProtocol,previous,!same);
      });
     }
     replaceInfo(readyInfo);destination=host;protocol=scheme;stream=opened;lastAt=pos;lastDuration=total;
     stopped=0;pausedByUser=false;ready=playing=true;status=Renderer.other(host)?Renderer.label(host):"WiiM · "+host;
     publish();watchTrack(++generation,host,scheme,0,true);
    });
   }catch(Exception e){
    if(info!=null)info.close();
    discard(host,scheme,server,started);
    main.post(()->transferFailed(id));
   }
  });
 }
 void toPhone(int id){
  String host=destination,scheme=protocol;
  returning=true;generation++;
  network.execute(()->{
   try{
    org.json.JSONObject info=new org.json.JSONObject(endpoint(host,scheme,"getPlayerStatus"));
    long pos=info.optLong("curpos",-1),time=SystemClock.elapsedRealtime();
    String state=info.optString("status");
    if(!"play".equalsIgnoreCase(state)&&!"playing".equalsIgnoreCase(state))throw new java.io.IOException();
    main.post(()->{
     if(id!=transferId)return;
     returnAt=pos<0?lastAt:pos;returnTime=time;
     open(source,name);
    });
   }catch(Exception error){main.post(()->transferFailed(id));}
  });
 }
 void phoneReady(){
  if(!returning)return;
  String host=destination,scheme=protocol;TrackServer previous=stream;
  replaceInfo(null);stream=null;destination="";returning=transferring=false;transferId++;generation++;
  network.execute(()->{
   boolean ok=false;
   for(int i=0;i<2&&!ok;i++)try{requireOK(host,scheme,"setPlayerCmd:stop");ok=true;}catch(Exception ignored){}
   if(previous!=null)previous.close();
   if(!ok)main.post(()->android.widget.Toast.makeText(this,tr("Kontrollér om afspilleren er stoppet","Check if player stopped","Wiedergabe prüfen"),1).show());
  });
 }
 void prepared(MediaPlayer m){
  if(player!=m)return;
  try{
   ready=true;setupEq();
   if(returning&&index>=0){
    long target=projected(returnAt,returnTime,SystemClock.elapsedRealtime(),m.getDuration());
    if(target>=250){
     m.setOnSeekCompleteListener(p->{if(player==p&&returning){p.setOnSeekCompleteListener(null);startPhone(p);}});
     m.seekTo(target,MediaPlayer.SEEK_CLOSEST);return;
    }
   }
   startPhone(m);
  }catch(Exception error){playError();}
 }
 void startPhone(MediaPlayer m){
  try{
   m.start();phoneReady();playing=true;status=tr("Afspiller","Playing","Wiedergabe");publish();
  }catch(Exception e){playError();}
 }
 void playError(){if(returning)transferFailed(transferId);else finish();}
 void closeStream(){
  replaceInfo(null);
  cancelTransfer();
  generation++;
  destination="";
  if(stream!=null){stream.close();stream=null;}
 }
 void command(String cmd){
  String a=destination, scheme=protocol;
  network.execute(()->{try{MainActivity.http(a,scheme,cmd);}catch(Exception ignored){}});
 }
 void playOn(String a,String scheme,ArrayList<Uri> list,int pos,boolean r,boolean s){
  playRemote(a,scheme,list,pos,r,s,list.get(pos),displayName(list.get(pos)));
 }
 void playRemote(String a,String scheme,ArrayList<Uri> list,int pos,boolean r,boolean s,Uri item,String title){
  exiting=false;
  closeStream();releasePlayer();
  queue=new ArrayList<>(list);index=pos;repeat=r;shuffle=s;
  lastAt=lastDuration=stopped=0;pausedByUser=false;destination=a;protocol=scheme;source=item;
  Uri track=source;
  name=title;String label=name;Dlna.Entry entry=tracks.get(track);
  playing=false;status=tr("Forbinder til afspiller","Connecting to player","Verbinde mit Player");publish();
  int token=generation;
  network.execute(()->{
   TrackServer server=null;
   try{
    if(token!=generation)return;
    if(Renderer.known.containsKey(a))Renderer.known.get(a).live=pos<0;
    if(!networkTrack(track))server=share(a,track,label);
    else if(pos>=0&&!Room.privateIp(track.getHost()))throw new java.io.IOException();
    TrackInfo info=startTrack(a,scheme,track,label,entry,server,pos<0,()->token==generation);
    TrackServer opened=server;
    main.post(()->{
     if(token!=generation){
      if(opened!=null)opened.close();
      if(info!=null)info.close();
      return;
     }
     replaceInfo(info);stream=opened;watchTrack(token,a,scheme,0,false);
    });
   }catch(Exception e){
    if(server!=null)server.close();
    main.post(()->{if(token==generation)remoteError();});
   }
  });
 }
 void remoteError(){
  status=tr("Kan ikke afspille på enheden","Cannot play on this device","Wiedergabe nicht möglich");
  android.widget.Toast.makeText(this,status,android.widget.Toast.LENGTH_LONG).show();
  finish();
 }
 void watchTrack(int token,String a,String scheme,int misses,boolean started){
  main.postDelayed(()->{
   if(token!=generation)return;
   network.execute(()->{
    try{
     org.json.JSONObject j=new org.json.JSONObject(MainActivity.http(a,scheme,"getPlayerStatus"));
     String state=j.optString("status").toLowerCase(Locale.ROOT);
     long at=j.optLong("curpos",-1),duration=j.optLong("totlen",0);
     main.post(()->{
      if(token!=generation)return;
      if(transferring){watchTrack(token,a,scheme,0,started);return;}
      if(state.equals("error")){remoteError();return;}
      if(state.equals("pause")||state.equals("paused")){pausedByUser=true;stopped=0;}
      if(state.equals("play")||state.equals("playing")){
       if(!playing&&ready)pausedByUser=false;
       if(at>0)lastAt=at;if(duration>0)lastDuration=duration;
       stopped=0;
      }
      if((state.equals("stop")||state.equals("stopped"))&&started){
       if(++stopped<2&&(lastAt<=0||lastDuration<=0||!completed(at,duration))){watchTrack(token,a,scheme,0,true);return;}
       boolean ended=completed(at,duration);
       long timer=getSharedPreferences("audio_settings",0).getLong("sleep:"+a,0);
       boolean expired=timer>0&&Math.abs(System.currentTimeMillis()-timer)<12000;
       if(index>=0&&ended&&!expired&&advance())playOn(a,scheme,queue,index,repeat,shuffle);
       else{status=tr("Stoppet","Stopped","Gestoppt");finish();}
       return;
      }
      boolean active=state.equals("play")||state.equals("playing");
      if(active!=playing||!ready){
       ready=true;playing=active;status=playing?(Renderer.other(a)?Renderer.label(a):"WiiM · "+a):state.equals("pause")?"Pause":status;publish();
      }
      if(!started&&!active&&misses>=12){remoteError();return;}
      watchTrack(token,a,scheme,active||started?0:misses+1,started||active);
     });
    }catch(Exception e){main.post(()->{
     if(token!=generation)return;
     if(transferring)watchTrack(token,a,scheme,0,started);else if(misses>=5)remoteError();else watchTrack(token,a,scheme,misses+1,started);
    });}
   });
  },1500);
 }
 void begin(Uri u,String title,ArrayList<Uri> list,int pos,boolean r,boolean s){exiting=false;generation++;queue=new ArrayList<>(list);index=pos;repeat=r;shuffle=s;open(u,title);}
 String displayName(Uri u){if(tracks.containsKey(u))return tracks.get(u).label();try(android.database.Cursor c=getContentResolver().query(u,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())return c.getString(0);}catch(Exception ignored){}return String.valueOf(u.getLastPathSegment());}
 androidx.media3.exoplayer.ExoPlayer radio;
 String song="";
 boolean hasLocal(){return player!=null||radio!=null;}
 String radioQuality(){
  if(radio==null)return "";
  androidx.media3.common.Format f=radio.getAudioFormat();
  if(f==null)return "";
  String codec=f.sampleMimeType==null?"":f.sampleMimeType;
  int bitrate=f.averageBitrate;
  androidx.media3.common.Metadata meta=f.metadata;
  if(meta!=null&&bitrate<=0)for(int i=0;i<meta.length();i++){
   if(meta.get(i) instanceof androidx.media3.extractor.metadata.icy.IcyHeaders)
    bitrate=((androidx.media3.extractor.metadata.icy.IcyHeaders)meta.get(i)).bitrate;
  }
  return RadioData.quality(codec,bitrate,f.sampleRate,f.channelCount);
 }
 void openRadio(Uri uri){
  androidx.media3.exoplayer.ExoPlayer r=new androidx.media3.exoplayer.ExoPlayer.Builder(this).build();
  radio=r;
  r.addListener(new androidx.media3.common.Player.Listener(){
   @Override public void onMetadata(androidx.media3.common.Metadata metadata){
    if(r!=radio)return;
    for(int i=0;i<metadata.length();i++){
     if(metadata.get(i) instanceof androidx.media3.extractor.metadata.icy.IcyInfo){
      String now=((androidx.media3.extractor.metadata.icy.IcyInfo)metadata.get(i)).title;
      song=now==null?"":now.trim();publish();
     }
    }
   }
   @Override public void onMediaMetadataChanged(androidx.media3.common.MediaMetadata m){
    if(r!=radio)return;
    song=PlayerTools.song(m.artist==null?"":m.artist.toString(),m.title==null?"":m.title.toString());
    publish();
   }
   @Override public void onAudioSessionIdChanged(int id){
    if(r==radio&&id>0){
     if(eq!=null){eq.release();eq=null;}
     setupEq();
    }
   }
   @Override public void onIsPlayingChanged(boolean value){
    if(r!=radio)return;
    playing=value;
    if(value){phoneReady();ready=true;status=tr("Afspiller","Playing","Wiedergabe");}
    else if(ready)status="Pause";
    publish();
   }
   @Override public void onPlayerError(androidx.media3.common.PlaybackException error){
    if(r!=radio)return;
    // Keep platform playback as a fallback for streams unsupported by Media3.
    fallback=true;
    open(uri,name);
   }
  });
  r.setMediaItem(androidx.media3.common.MediaItem.fromUri(uri));r.prepare();r.play();
 }
 boolean fallback;
 long deadline;
 final Runnable timeout=new Runnable(){
  public void run(){
   long left=deadline-SystemClock.elapsedRealtime();
   if(deadline==0)return;
   if(left<=0){deadline=0;stopPlayback();}
   else main.postDelayed(this,Math.min(left,15000));
  }
 };
 void sleep(int minutes){
  main.removeCallbacks(timeout);
  deadline=minutes==0?0:SystemClock.elapsedRealtime()+minutes*60000L;
  if(deadline!=0)main.post(timeout);
 }
 void open(Uri u,String title){if(!returning)cancelTransfer();releasePlayer();source=u;name=title;status=tr("Indlæser...","Loading...","Laden...");ready=false;playing=false;publish();try{
  if(audio.requestAudioFocus(focus)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED){status=tr("Lydoptaget","Audio busy","Audio belegt");playError();return;}
  if(index<0&&!fallback){openRadio(u);return;}fallback=false;
  MediaPlayer p=new MediaPlayer();player=p;p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());p.setDataSource(this,u);p.setVolume(1f,1f);
  p.setOnPreparedListener(this::prepared);
  p.setOnCompletionListener(m->{if(player!=m||!playing)return;if(!playNext()){status=tr("Færdig","Finished","Beendet");finish();}});
  p.setOnErrorListener((m,a,b)->{if(player==m){status=tr("Afspilningsfejl","Playback error","Wiedergabefehler");playError();}return true;});
  p.prepareAsync();
 }catch(Exception e){status=tr("Afspilningsfejl","Playback error","Wiedergabefehler");playError();}}
 void applyEq(){
  android.content.SharedPreferences p=getSharedPreferences("audio_settings",0);
  int[][] curves={{0,0,0,0,0},{0,0,0,0,0},{0,0,0,0,0},{4,2,-2,2,4},{3,1,0,2,3},{-1,2,4,2,-1},{6,4,0,-1,-1},{-3,-1,3,4,1}};
  int profile=p.getInt("curve",1);
  short[] range=eq.getBandLevelRange();
  for(short b=0;b<eq.getNumberOfBands();b++){
   int hz=eq.getCenterFreq(b)/1000;
   int slot=hz<140?0:hz<500?1:hz<2000?2:hz<6000?3:4;
   int level=profile==1?p.getInt("eq"+b,0):100*curves[profile][slot];
   eq.setBandLevel(b,(short)Math.max(range[0],Math.min(range[1],level)));
  }
  eq.setEnabled(p.getBoolean("eq_enabled",false));
 }
 void setupEq(){try{eq=new Equalizer(0,radio==null?player.getAudioSessionId():radio.getAudioSessionId());applyEq();}catch(Exception ignored){if(eq!=null){try{eq.release();}catch(Exception e){}eq=null;}}}
 boolean playNext(){
  if(!playing||index<0||!advance())return false;
  Uri next=queue.get(index);open(next,displayName(next));return true;
 }
 boolean advance(){if(queue.isEmpty())return false;if(repeatOne&&index>=0)return true;if(shuffle&&queue.size()>1){index=(index+1+random.nextInt(queue.size()-1))%queue.size();return true;}if(index+1<queue.size()){index++;return true;}if(repeat){index=0;return true;}return false;}
 void step(int n){
  if(transferring)return;
  if(index<0||queue.size()<2)return;
  int target=index+n;
  if(repeat)target=Math.floorMod(target,queue.size());
  if(target>=0&&target<queue.size()){index=target;if(remote()){playOn(destination,protocol,queue,index,repeat,shuffle);return;}Uri u=queue.get(index);open(u,displayName(u));}}
 void resumePlayback(){if(transferring)return;if(radio!=null){if(audio.requestAudioFocus(focus)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED)radio.play();return;}if(remote()){pausedByUser=false;command("setPlayerCmd:resume");return;}if(player!=null&&ready)try{if(audio.requestAudioFocus(focus)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED){player.start();playing=true;status=tr("Afspiller","Playing","Wiedergabe");publish();}}catch(Exception ignored){}}
 void pause(){if(transferring){boolean restore=returning;cancelTransfer();if(restore)watchTrack(generation,destination,protocol,0,true);}if(radio!=null){radio.pause();return;}if(remote()){pausedByUser=true;command("setPlayerCmd:pause");return;}if(player!=null&&ready)try{if(player.isPlaying())player.pause();playing=false;status="Pause";publish();}catch(Exception ignored){}}
 void toggle(){if(playing)pause();else resumePlayback();}
 static final String EXIT="dk.hduus.homeaudio.EXIT";
 boolean exiting;
 @Override public void onTaskRemoved(Intent rootIntent){
  exitPlayer();
  super.onTaskRemoved(rootIntent);
 }
 void exitPlayer(){
  if(exiting)return;
  exiting=true;
  // Do not stop a device merely selected for browsing.
  index=-1;queue.clear();tracks.clear();
  stopPlayback();
  source=null;
 }
 void stopPlayback(){
  if(remote()){
   String target=destination,scheme=protocol;
   network.execute(()->{
    for(int attempt=0;attempt<2;attempt++){
     try{requireOK(target,scheme,"setPlayerCmd:stop");return;}catch(Exception ignored){}
    }
    main.post(()->android.widget.Toast.makeText(this,tr("Kontrollér om musikken er stoppet på enheden","Check whether the device stopped","Wiedergabe am Gerät prüfen"),android.widget.Toast.LENGTH_LONG).show());
   });
  }
  status=tr("Stoppet","Stopped","Gestoppt");finish();
 }
 void finish(){
  boolean wasRemote=remote(),pending=wasRemote||transferring||exiting;
  sleep(0);closeStream();releasePlayer();playing=false;
  audio.abandonAudioFocusRequest(focus);publishState();
  if(wasRemote)index=-1;
  if(listener!=null)listener.run();
  // Let queued speaker commands complete before releasing the foreground service.
  int token=generation;
  Runnable end=()->{
   if(token!=generation||hasLocal()||remote())return;
   stopForeground(true);foreground=false;stopSelf();
  };
  if(pending)network.execute(()->main.post(end));else end.run();
 }
 void releasePlayer(){song="";if(radio!=null){androidx.media3.exoplayer.ExoPlayer old=radio;radio=null;old.release();}ready=false;if(eq!=null){try{eq.release();}catch(Exception ignored){}eq=null;}if(player!=null){player.release();player=null;}}
 PendingIntent action(String a,int id){return PendingIntent.getService(this,id,new Intent(this,PlaybackService.class).setAction(a),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);}
 void publishState(){session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,song.isEmpty()?name:song).putString(MediaMetadata.METADATA_KEY_ARTIST,song.isEmpty()?"Home Audio Player":name).build());session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE|PlaybackState.ACTION_STOP|PlaybackState.ACTION_SKIP_TO_NEXT|PlaybackState.ACTION_SKIP_TO_PREVIOUS).setState(playing?PlaybackState.STATE_PLAYING:ready?PlaybackState.STATE_PAUSED:player!=null?PlaybackState.STATE_BUFFERING:PlaybackState.STATE_STOPPED,PlaybackState.PLAYBACK_POSITION_UNKNOWN,playing?1:0).build());}
 void publish(){publishState();PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);session.setSessionActivity(open);
  Notification n=new Notification.Builder(this,"playback").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle(name.isEmpty()?"Home Audio Player":name).setContentText(song.isEmpty()?status:song).setContentIntent(open).setVisibility(Notification.VISIBILITY_PUBLIC).setOngoing(playing).addAction(new Notification.Action.Builder(android.R.drawable.ic_media_previous,tr("Forrige","Previous","Zurück"),action("prev",1)).build()).addAction(new Notification.Action.Builder(playing?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play,tr("Play / pause","Play / pause","Start / Pause"),action("toggle",2)).build()).addAction(new Notification.Action.Builder(android.R.drawable.ic_media_next,tr("Næste","Next","Weiter"),action("next",3)).build()).addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel,"Stop",action("stop",4)).build()).setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0,1,2)).build();
  if(!foreground){startForeground(101,n);foreground=true;}else getSystemService(NotificationManager.class).notify(101,n);
  if(listener!=null)listener.run();
 }
 @Override public void onDestroy(){sleep(0);closeStream();network.shutdown();releasePlayer();audio.abandonAudioFocusRequest(focus);session.release();super.onDestroy();}
}
