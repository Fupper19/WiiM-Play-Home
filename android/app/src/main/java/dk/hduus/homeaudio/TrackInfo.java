// SPDX-License-Identifier: GPL-3.0-or-later
package dk.hduus.homeaudio;
import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import java.io.*;
import java.net.*;

final class TrackInfo implements Closeable {
 final String title,artist,album;
 String cover;
 private TrackServer server;
 TrackInfo(Artwork.Track data){
  title=data.title;artist=data.artist;album=data.album;cover=data.art;
 }
 // Only the chosen receiver can fetch a local cover, through an unguessable URL.
 static TrackInfo create(Context context,String destination,Uri uri,Dlna.Entry entry,String label){
  boolean online=context.getSharedPreferences("audio_settings",0).getBoolean("onlineArt",true);
  Artwork.Track data=Artwork.readTrack(context,uri,entry,label,online);
  TrackInfo info=new TrackInfo(data);
  if(!info.cover.isEmpty())return info;
  if(data.picture==null&&(!online||data.artist.isEmpty()))return info;
  try{
   InetAddress peer=InetAddress.getByName(Renderer.address(destination)),local;
   try(DatagramSocket route=new DatagramSocket()){
    route.connect(peer,80);local=route.getLocalAddress();
   }
   if(!Room.privateIp(local.getHostAddress()))return info;
   // Do not block starting audio on an online cover search.
   info.server=new TrackServer(local,peer,new TrackServer.Source(){
    byte[] bytes;
    public synchronized InputStream open(){
     if(bytes==null){
      Bitmap image=data.image(online);
      if(image==null)return null;
      ByteArrayOutputStream out=new ByteArrayOutputStream();
      if(!image.compress(Bitmap.CompressFormat.JPEG,90,out))return null;
      bytes=out.toByteArray();
     }
     return new ByteArrayInputStream(bytes);
    }
   },-1,"image/jpeg","cover.jpg");
   info.cover=info.server.url();
  }catch(Exception ignored){}
  return info;
 }
 public void close(){if(server!=null)server.close();}
}
