// SPDX-License-Identifier: GPL-3.0-or-later
package dk.hduus.homeaudio;
import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;

final class TrackInfo implements Closeable {
 final String title,artist,album;
 String cover;
 String castSong=null,castLogo="";
 RadioLink radio;
 TrackInfo(RadioLink link){
  radio=link;
  String[] pair=link.frame.song.split(" — ",2);
  title=pair.length==2?pair[1]:pair[0].isEmpty()?link.station:pair[0];
  artist=pair.length==2?pair[0]:"";album=link.station;cover=link.cover();
 }
 private TrackServer server;
 private static final ExecutorService prepare=Executors.newFixedThreadPool(2);
 private Future<?> warming;
 static byte[] jpeg(Bitmap image){
  int w=image.getWidth(),h=image.getHeight();
  double scale=Math.min(1.0,600.0/Math.max(w,h));
  Bitmap small=Bitmap.createScaledBitmap(image,Math.max(1,(int)Math.round(w*scale)),Math.max(1,(int)Math.round(h*scale)),true);
  ByteArrayOutputStream out=new ByteArrayOutputStream();
  if(!small.compress(Bitmap.CompressFormat.JPEG,87,out))return null;
  return out.toByteArray();
 }
 TrackInfo(Artwork.Track data){
  title=data.title;artist=data.artist;album=data.album;cover=data.art;
 }
 // Only the chosen receiver can fetch a local cover, through an unguessable URL.
 static TrackInfo create(Context context,String destination,Uri uri,Dlna.Entry entry,String label){
  boolean online=context.getSharedPreferences("audio_settings",0).getBoolean("onlineArt",true);
  Artwork.Track data=Artwork.readTrack(context,uri,entry,label,online);
  TrackInfo info=new TrackInfo(data);
  if(info.cover.isEmpty()&&data.picture==null&&(!online||data.artist.isEmpty()))return info;
  try{
   InetAddress peer=InetAddress.getByName(Renderer.address(destination)),local;
   try(DatagramSocket route=new DatagramSocket()){
    route.connect(peer,80);local=route.getLocalAddress();
   }
   if(!Room.privateIp(local.getHostAddress()))return info;
   // Use the phone's decoded cover even when the server URL is stale or points to a different format.
   TrackServer.Source source=new TrackServer.Source(){
    byte[] bytes;
    public synchronized InputStream open(){
     if(bytes==null){
      Bitmap image=data.image(online);
      if(image==null)return null;
      bytes=jpeg(image);
     }
     return bytes==null?null:new ByteArrayInputStream(bytes);
    }
   };
   info.server=new TrackServer(local,peer,source,-1,"image/jpeg","cover.jpg");
   info.warming=prepare.submit(()->{try(InputStream ignored=source.open()){}catch(Exception ignored){}});
   // Give a receiver that only requests the artwork once a head start, without waiting on a slow server.
   try{info.warming.get(700,TimeUnit.MILLISECONDS);}catch(TimeoutException ignored){}
   info.cover=info.server.url();
  }catch(Exception ignored){info.close();}
  return info;
 }
 public void close(){if(radio!=null)radio.close();if(warming!=null)warming.cancel(false);if(server!=null)server.close();}
}
