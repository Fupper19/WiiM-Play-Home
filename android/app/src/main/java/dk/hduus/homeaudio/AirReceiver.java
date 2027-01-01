// SPDX-License-Identifier: GPL-3.0-or-later
package dk.hduus.homeaudio;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.content.res.ColorStateList;
import android.media.*;
import android.net.nsd.*;
import android.net.wifi.WifiManager;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.*;

public final class AirReceiver extends Activity {
 static final String NAME="Home Audio TV Test";
 static final int mint=0xff55e6c6;
 int lang,style;
 TextView state,title,artist,album,tip;
 ImageView art;
 Dial dial;
 Button stop;
 volatile boolean closed;
 long handle;
 String mac;
 NsdManager nsd;
 WifiManager.MulticastLock lock;
 AudioManager audio;
 AudioFocusRequest focus;
 final ArrayList<NsdManager.RegistrationListener> registrations=new ArrayList<>();
 final Handler main=new Handler(Looper.getMainLooper());
 final ExecutorService task=Executors.newSingleThreadExecutor();
 final ExecutorService covers=Executors.newSingleThreadExecutor();
 final ArrayBlockingQueue<byte[]> queue=new ArrayBlockingQueue<>(64);
 volatile float volume=.18f;
 volatile long last;
 volatile float rms,peak;
 volatile boolean paused,flush;
 boolean ready,started,displayPlaying;
 long artId;
 String songKey="";
 long lastImage;
 native long openNative(byte[] id,String file);
 native void closeNative(long id);
 String tr(String da,String en,String de){return lang==1?en:lang==2?de:da;}
 int dp(int d){return Math.round(getResources().getDisplayMetrics().density*d);}
 LinearLayout line(boolean horizontal){
  LinearLayout box=new LinearLayout(this);
  box.setOrientation(horizontal?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
  box.setGravity(Gravity.CENTER_VERTICAL);return box;
 }
 TextView label(String value,int sp,int color){
  TextView t=new TextView(this);t.setText(value);t.setTextSize(sp);t.setTextColor(color);
  t.setMaxLines(2);t.setEllipsize(android.text.TextUtils.TruncateAt.END);
  t.setIncludeFontPadding(false);t.setPadding(0,dp(3),0,dp(3));return t;
 }
 Button button(String name,Runnable action){
  Button b=new Button(this);b.setAllCaps(false);b.setText(name);b.setTextSize(15);
  b.setOnClickListener(v->action.run());b.setPadding(dp(16),0,dp(16),0);
  int[][] states={{android.R.attr.state_focused},{}};
  b.setTextColor(new ColorStateList(states,new int[]{0xff062524,Color.WHITE}));
  b.setBackgroundTintList(new ColorStateList(states,new int[]{mint,0xff193635}));
  return b;
 }
 protected void onCreate(Bundle b){
  super.onCreate(b);
  lang=getIntent().getIntExtra("language",0);style=getIntent().getIntExtra("style",4)==5?5:4;
  getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  setVolumeControlStream(AudioManager.STREAM_MUSIC);
  int w=getResources().getConfiguration().screenWidthDp,h=getResources().getConfiguration().screenHeightDp;
  LinearLayout root=line(false);root.setPadding(dp(38),dp(19),dp(38),dp(18));
  root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff0c2b30,0xff091519,0xff071113}));
  LinearLayout top=line(true);root.addView(top,new LinearLayout.LayoutParams(-1,dp(51)));
  TextView brand=label("HOME AUDIO PLAYER     /     AirPlay",15,mint);brand.setTypeface(Typeface.DEFAULT_BOLD);
  top.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
  top.addView(button("VU",()->{style=style==4?5:4;dial.invalidate();}));
  top.addView(button(tr("Om","About","Info"),this::about));
  stop=button(tr("Stop AirPlay","Stop AirPlay","AirPlay beenden"),this::finish);top.addView(stop);
  LinearLayout middle=line(true);root.addView(middle,new LinearLayout.LayoutParams(-1,0,1));
  int side=Math.max(140,Math.min(w*36/100,h-170));
  art=new ImageView(this);art.setScaleType(ImageView.ScaleType.CENTER_CROP);
  art.setImageResource(R.drawable.logo);art.setContentDescription("AirPlay");
  GradientDrawable shape=new GradientDrawable();shape.setColor(0xff10292b);shape.setCornerRadius(dp(18));
  art.setBackground(shape);art.setClipToOutline(true);
  middle.addView(art,new LinearLayout.LayoutParams(dp(side),dp(side)));
  LinearLayout right=line(false);right.setPadding(dp(34),0,0,0);
  middle.addView(right,new LinearLayout.LayoutParams(0,-1,1));
  state=label(tr("Starter modtager…","Starting receiver…","Empfänger startet…"),15,mint);right.addView(state);
  title=label(NAME,29,Color.WHITE);title.setTypeface(Typeface.DEFAULT_BOLD);right.addView(title);
  artist=label(tr("Vælg AirPlay i Kontrolcenter på din iPhone","Select AirPlay in Control Center on your iPhone","AirPlay im Kontrollzentrum auf dem iPhone wählen"),18,0xffd0e7e5);
  right.addView(artist);
  album=label(tr("Brug samme netværk som TV’et.","Use the same network as the TV.","Dasselbe Netzwerk wie das TV verwenden."),14,0xff93adab);
  right.addView(album);
  dial=new Dial();right.addView(dial,new LinearLayout.LayoutParams(-1,dp(Math.max(80,Math.min(190,h*29/100)))));
  tip=label(tr("Kun musik  ·  Alle på dit lokale netværk kan sende lyd her, mens denne side er åben.","Audio only  ·  Anyone on this network can send audio while this page is open.","Nur Musik  ·  Jeder im lokalen Netz kann senden, solange diese Seite geöffnet ist."),14,0xffacceca);
  root.addView(tip);setContentView(root);stop.requestFocus();immersive();
  try{
   System.loadLibrary("hapair");
   nsd=getSystemService(NsdManager.class);audio=getSystemService(AudioManager.class);
   WifiManager wifi=getApplicationContext().getSystemService(WifiManager.class);
   try{if(wifi!=null){lock=wifi.createMulticastLock("HomeAudioTV");lock.acquire();}}catch(RuntimeException ignored){}
   startReceiver();
  }catch(RuntimeException|LinkageError err){error();}
 }
 void immersive(){getWindow().getDecorView().setSystemUiVisibility(5894);}
 public void onWindowFocusChanged(boolean yes){super.onWindowFocusChanged(yes);if(yes)immersive();}
 void about(){
  new AlertDialog.Builder(this).setTitle("AirPlay · Home Audio TV 1.3.2 Test")
   .setMessage("UxPlay · FDH2 (GPL-3.0)\nFFmpeg · ALAC (LGPL-2.1+)\nOpenSSL (Apache-2.0)\nlibplist (LGPL-2.1+)\n\ngithub.com/Fupper19/WiiM-Play-Home/tree/google-tv-1.2/android/receiver")
   .setPositiveButton("OK",null).show();
 }
 void error(){if(!closed)state.setText(tr("Kunne ikke starte AirPlay. Prøv igen.","Could not start AirPlay. Try again.","AirPlay konnte nicht starten."));}
 void startReceiver(){
  SharedPreferences prefs=getSharedPreferences("receiver",0);
  String saved=prefs.getString("id","");
  byte[] id=new byte[6];
  if(saved.isEmpty()){
   new SecureRandom().nextBytes(id);id[0]=(byte)((id[0]&252)|2);
   prefs.edit().putString("id",android.util.Base64.encodeToString(id,2)).apply();
  }else id=android.util.Base64.decode(saved,2);
  StringBuilder name=new StringBuilder();for(byte b:id)name.append(String.format(Locale.ROOT,"%02X",b&255));
  mac=name.toString();
  final byte[] hw=id;
  task.execute(()->{
   handle=openNative(hw,new File(getFilesDir(),"receiver.pem").getPath());
   if(handle==0)main.post(this::error);
  });
  new Thread(this::playAudio,"AirPlay PCM").start();
  main.post(tick);
 }
 javax.jmdns.JmDNS dns;
 byte[] audioTxt,airTxt;
 int registered;
 void closeDns(){
  if(dns!=null)try{dns.close();}catch(Exception ignored){}finally{dns=null;}
 }
 java.net.InetAddress address() throws Exception {
  android.net.ConnectivityManager cm=getSystemService(android.net.ConnectivityManager.class);
  android.net.LinkProperties lp=cm.getLinkProperties(cm.getActiveNetwork());
  if(lp!=null)for(android.net.LinkAddress link:lp.getLinkAddresses()){
   java.net.InetAddress ip=link.getAddress();
   if(ip instanceof java.net.Inet4Address&&!ip.isLoopbackAddress()&&!ip.isLinkLocalAddress())return ip;
  }
  throw new java.io.IOException("IPv4");
 }
 void announce(int kind,byte[] record,int port){
  if(closed)return;
  if(kind==8)audioTxt=record;else airTxt=record;
  if(audioTxt==null||airTxt==null)return;
  main.postDelayed(()->{if(!closed&&!ready&&!started)state.setText("AirPlay · Timeout ("+registered+"/2)");},18000);
  task.execute(()->{
   if(closed)return;
   try{
    java.net.InetAddress ip=address();
    dns=javax.jmdns.JmDNS.create(ip,"hap-"+mac);
    javax.jmdns.ServiceInfo air=javax.jmdns.ServiceInfo.create("_airplay._tcp.local.",NAME,port,0,0,airTxt);
    dns.registerService(air);
    if(closed)return;
    javax.jmdns.ServiceInfo sound=javax.jmdns.ServiceInfo.create("_raop._tcp.local.",mac+"@"+air.getName(),port,0,0,audioTxt);
    dns.registerService(sound);
    main.post(()->{
     if(closed)return;
     registered=2;ready=true;
     if(!started){title.setText(air.getName());state.setText("Bonjour 2/2 · "+ip.getHostAddress());}
    });
   }catch(Exception|LinkageError failure){
    closeDns();
    main.post(()->{if(!closed){state.setText("Android DNS-SD…");androidAd(8,audioTxt,port);androidAd(9,airTxt,port);}});
   }
  });
 }
 void androidAd(int kind,byte[] record,int port){
  if(closed)return;
  boolean raop=kind==8;
  NsdServiceInfo info=new NsdServiceInfo();
  info.setPort(port);info.setServiceType(raop?"_raop._tcp":"_airplay._tcp");
  info.setServiceName(raop?mac+"@"+NAME:NAME);
  try{
   for(Map.Entry<String,String> e:AirData.txt(record).entrySet())info.setAttribute(e.getKey(),e.getValue());
   NsdManager.RegistrationListener listener=new NsdManager.RegistrationListener(){
    public void onRegistrationFailed(NsdServiceInfo i,int code){main.post(()->{if(!closed)state.setText((raop?"RAOP":"AirPlay")+" · DNS-SD "+code);});}
    public void onServiceRegistered(NsdServiceInfo i){
     main.post(()->{
      if(closed){unregister(this);return;}
      if(++registered==2){
       ready=true;
       if(!started){state.setText("Android DNS-SD 2/2");
        title.setText(i.getServiceName().substring(i.getServiceName().indexOf('@')+1));}
      }
     });
    }
    public void onUnregistrationFailed(NsdServiceInfo i,int code){}
    public void onServiceUnregistered(NsdServiceInfo i){}
   };
   nsd.registerService(info,NsdManager.PROTOCOL_DNS_SD,listener);
   registrations.add(listener);
  }catch(RuntimeException err){error();}
 }
 void unregister(NsdManager.RegistrationListener l){try{nsd.unregisterService(l);}catch(RuntimeException ignored){}}
 // Called by UxPlay. Audio callbacks never wait for the UI or the Android playback buffer.
 void onEvent(int kind,byte[] data,float arg){
  if(closed)return;
  if(kind==1){
   if(data!=null&&!paused&&!queue.offer(data)){queue.poll();queue.offer(data);}
   return;
  }
  if(kind==2){if(Float.isFinite(arg))volume=arg<=-100?0:(float)Math.pow(10,Math.max(-30,Math.min(0,arg))/20);return;}
  if(kind==6){queue.clear();flush=true;return;}
  main.post(()->{
   if(closed)return;
   if(kind==8||kind==9){announce(kind,data,(int)arg);return;}
   if(kind==3){
    String[] tags=AirData.track(data);if(tags[0].isEmpty()&&tags[1].isEmpty())return;
    String key=tags[0]+"\n"+tags[1];
    if(!key.equals(songKey)&&!songKey.isEmpty()&&SystemClock.elapsedRealtime()-lastImage>1300)clearArt();
    songKey=key;title.setText(tags[0].isEmpty()?"AirPlay":tags[0]);artist.setText(tags[1]);album.setText(tags[2]);
   }else if(kind==4){
    if(data==null){clearArt();return;}
    lastImage=SystemClock.elapsedRealtime();long id=++artId;
    covers.execute(()->{
     BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;
     BitmapFactory.decodeByteArray(data,0,data.length,opts);
     if(opts.outWidth<1||opts.outHeight<1||opts.outWidth>12000||opts.outHeight>12000)return;
     opts.inJustDecodeBounds=false;opts.inSampleSize=1;
     while(Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>1400&&opts.inSampleSize>0)opts.inSampleSize*=2;
     Bitmap bmp=BitmapFactory.decodeByteArray(data,0,data.length,opts);
     main.post(()->{if(!closed&&id==artId&&bmp!=null)art.setImageBitmap(bmp);});
    });
   }else if(kind==5){
    last=0;started=false;displayPlaying=false;queue.clear();flush=true;clearArt();songKey="";
    state.setText(ready?tr("●  Klar til iPhone","●  Ready for iPhone","●  Bereit für iPhone"):"AirPlay");
    title.setText(NAME);artist.setText("");album.setText("");
   }else if(kind==7&&arg!=2){
    state.setText(tr("Vælg AirPlay under musik på din iPhone","Select AirPlay in iPhone music controls","AirPlay in der Musiksteuerung wählen"));
   }
  });
 }
 void clearArt(){artId++;art.setImageResource(R.drawable.logo);}
 final Runnable tick=new Runnable(){
  public void run(){
   if(closed)return;
   boolean live=last!=0&&SystemClock.elapsedRealtime()-last<750;
   if(live!=displayPlaying){
    displayPlaying=live;
    if(live){
     if(!started&&songKey.isEmpty()){title.setText("AirPlay");artist.setText("iPhone");album.setText("");}
     started=true;immersive();
     state.setText("●  AirPlay    /    44.1 kHz    ·    ALAC");
    }else if(started)state.setText("Ⅱ  AirPlay");
   }
   dial.invalidate();main.postDelayed(this,live?33:200);
  }
 };
 class Dial extends View{
  final AnalogMeters meters=new AnalogMeters();
  final float[] values=new float[2];
  Dial(){super(AirReceiver.this);}
  protected void onDraw(Canvas c){
   values[0]=rms;values[1]=peak;
   meters.draw(c,getWidth(),getHeight(),style,values,true,displayPlaying,SystemClock.uptimeMillis(),"");
  }
 }
 void playAudio(){
  AudioTrack track=null;
  float[] values=new float[2];
  try{
   AudioAttributes attrs=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
   focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attrs).setOnAudioFocusChangeListener(change->{
    if(change==AudioManager.AUDIOFOCUS_LOSS)main.post(this::finish);
    paused=change<0;
   },main).build();
   int channels=AudioFormat.CHANNEL_OUT_STEREO,format=AudioFormat.ENCODING_PCM_16BIT;
   int size=AudioTrack.getMinBufferSize(44100,channels,format);
   track=new AudioTrack.Builder().setAudioAttributes(attrs).setAudioFormat(new AudioFormat.Builder().setSampleRate(44100).setChannelMask(channels).setEncoding(format).build()).setBufferSizeInBytes(Math.max(32768,size*2)).build();
   float applied=-1;
   while(!closed){
    byte[] pcm=queue.poll(150,TimeUnit.MILLISECONDS);
    if(flush){track.pause();track.flush();flush=false;}
    if(pcm==null||closed||paused)continue;
    if(applied!=volume){applied=volume;track.setVolume(applied);}
    if(track.getPlayState()!=AudioTrack.PLAYSTATE_PLAYING){
     if(audio.requestAudioFocus(focus)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED)continue;
     track.play();
    }
    if(track.write(pcm,0,pcm.length,AudioTrack.WRITE_BLOCKING)<0)throw new IllegalStateException();
    AirData.measure(pcm,values);rms=values[0];peak=values[1];last=SystemClock.elapsedRealtime();
   }
  }catch(Exception e){main.post(this::error);}
  finally{
   if(track!=null)track.release();
   if(focus!=null)audio.abandonAudioFocusRequest(focus);
  }
 }
 public boolean onKeyDown(int code,KeyEvent e){
  if(code==KeyEvent.KEYCODE_MEDIA_STOP){finish();return true;}
  return super.onKeyDown(code,e);
 }
 void shutdown(){
  if(closed)return;closed=true;main.removeCallbacksAndMessages(null);queue.clear();
  for(NsdManager.RegistrationListener l:registrations)unregister(l);
  if(lock!=null&&lock.isHeld())lock.release();
  task.execute(()->{closeDns();if(handle!=0)closeNative(handle);handle=0;});
  task.shutdown();covers.shutdownNow();
 }
 protected void onStop(){shutdown();super.onStop();if(!isFinishing())finish();}
 protected void onDestroy(){shutdown();super.onDestroy();}
}
