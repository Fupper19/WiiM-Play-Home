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
 @Override public int onStartCommand(Intent i,int flags,int id){String a=i==null?null:i.getAction();if("toggle".equals(a))toggle();else if("stop".equals(a))stopPlayback();else if("next".equals(a))step(1);else if("prev".equals(a))step(-1);return START_NOT_STICKY;}
 void begin(Uri u,String title,ArrayList<Uri> list,int pos,boolean r,boolean s){queue=new ArrayList<>(list);index=pos;repeat=r;shuffle=s;open(u,title);}
 String displayName(Uri u){try(android.database.Cursor c=getContentResolver().query(u,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())return c.getString(0);}catch(Exception ignored){}return String.valueOf(u.getLastPathSegment());}
 void open(Uri u,String title){releasePlayer();source=u;name=title;status=tr("Indlæser...","Loading...","Laden...");ready=false;playing=false;publish();try{
  if(audio.requestAudioFocus(focus)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED){status=tr("Lydoptaget","Audio busy","Audio belegt");finish();return;}
  MediaPlayer p=new MediaPlayer();player=p;p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());p.setDataSource(this,u);p.setVolume(1f,1f);
  p.setOnPreparedListener(m->{if(player==m){ready=true;setupEq();m.start();playing=true;status=tr("Afspiller","Playing","Wiedergabe");publish();}});
  p.setOnCompletionListener(m->{if(player!=m)return;if(index>=0&&advance()){Uri next=queue.get(index);open(next,displayName(next));}else{status=tr("Færdig","Finished","Beendet");finish();}});
  p.setOnErrorListener((m,a,b)->{if(player==m){status=tr("Afspilningsfejl","Playback error","Wiedergabefehler");finish();}return true;});
  p.prepareAsync();
 }catch(Exception e){status=tr("Afspilningsfejl","Playback error","Wiedergabefehler");finish();}}
 void setupEq(){try{eq=new Equalizer(0,player.getAudioSessionId());android.content.SharedPreferences p=getSharedPreferences("audio_settings",0);for(short b=0;b<eq.getNumberOfBands();b++){short[] range=eq.getBandLevelRange();eq.setBandLevel(b,(short)Math.max(range[0],Math.min(range[1],p.getInt("eq"+b,0))));}eq.setEnabled(p.getBoolean("eq_enabled",false));}catch(Exception ignored){if(eq!=null){try{eq.release();}catch(Exception e){}eq=null;}}}
 boolean advance(){if(queue.isEmpty())return false;if(shuffle&&queue.size()>1){index=(index+1+random.nextInt(queue.size()-1))%queue.size();return true;}if(index+1<queue.size()){index++;return true;}if(repeat){index=0;return true;}return false;}
 void step(int n){if(index>=0&&index+n>=0&&index+n<queue.size()){index+=n;Uri u=queue.get(index);open(u,displayName(u));}}
 void resumePlayback(){if(player!=null&&ready)try{if(audio.requestAudioFocus(focus)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED){player.start();playing=true;status=tr("Afspiller","Playing","Wiedergabe");publish();}}catch(Exception ignored){}}
 void pause(){if(player!=null&&ready)try{if(player.isPlaying())player.pause();playing=false;status="Pause";publish();}catch(Exception ignored){}}
 void toggle(){if(playing)pause();else resumePlayback();}
 void stopPlayback(){status=tr("Stoppet","Stopped","Gestoppt");finish();}
 void finish(){releasePlayer();playing=false;audio.abandonAudioFocusRequest(focus);publishState();stopForeground(true);foreground=false;stopSelf();if(listener!=null)listener.run();}
 void releasePlayer(){ready=false;if(eq!=null){try{eq.release();}catch(Exception ignored){}eq=null;}if(player!=null){player.release();player=null;}}
 PendingIntent action(String a,int id){return PendingIntent.getService(this,id,new Intent(this,PlaybackService.class).setAction(a),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);}
 void publishState(){session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,name).putString(MediaMetadata.METADATA_KEY_ARTIST,"Home Audio Player").build());session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE|PlaybackState.ACTION_STOP|PlaybackState.ACTION_SKIP_TO_NEXT|PlaybackState.ACTION_SKIP_TO_PREVIOUS).setState(playing?PlaybackState.STATE_PLAYING:ready?PlaybackState.STATE_PAUSED:player!=null?PlaybackState.STATE_BUFFERING:PlaybackState.STATE_STOPPED,PlaybackState.PLAYBACK_POSITION_UNKNOWN,playing?1:0).build());}
 void publish(){publishState();PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);session.setSessionActivity(open);
  Notification n=new Notification.Builder(this,"playback").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle(name.isEmpty()?"Home Audio Player":name).setContentText(status).setContentIntent(open).setVisibility(Notification.VISIBILITY_PUBLIC).setOngoing(playing).addAction(new Notification.Action.Builder(android.R.drawable.ic_media_previous,tr("Forrige","Previous","Zurück"),action("prev",1)).build()).addAction(new Notification.Action.Builder(playing?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play,tr("Play / pause","Play / pause","Start / Pause"),action("toggle",2)).build()).addAction(new Notification.Action.Builder(android.R.drawable.ic_media_next,tr("Næste","Next","Weiter"),action("next",3)).build()).addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel,"Stop",action("stop",4)).build()).setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0,1,2)).build();
  if(!foreground){startForeground(101,n);foreground=true;}else getSystemService(NotificationManager.class).notify(101,n);
  if(listener!=null)listener.run();
 }
 @Override public void onDestroy(){releasePlayer();audio.abandonAudioFocusRequest(focus);session.release();super.onDestroy();}
}
