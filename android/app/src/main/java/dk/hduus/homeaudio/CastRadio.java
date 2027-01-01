// SPDX-License-Identifier: GPL-3.0-or-later
package dk.hduus.homeaudio;
import android.content.Context;
import android.net.Uri;
import java.util.concurrent.*;
import org.json.JSONObject;

final class CastRadio {
 private static final ExecutorService pool=Executors.newFixedThreadPool(3);
 static String logo(Context context,String station){
  int id=MainActivity.logoFor(station);
  if(id==0)return "";
  String name=context.getResources().getResourceEntryName(id);
  String ext=name.equals("somadronezone")||name.equals("somagsclassic")?".jpg":".png";
  return "https://raw.githubusercontent.com/Fupper19/WiiM-Play-Home/main/android/app/src/main/res/drawable-nodpi/"+name+ext;
 }
 static String detect(String station,String link){
  if(station.startsWith("DR "))try{
   String id=new Artwork(null).channel(station);
   if(id!=null){
    String song=Artwork.live(new JSONObject(Artwork.json(Artwork.DR+"/indexpoints/live/"+id)).getJSONArray("items"),System.currentTimeMillis()-7000);
    if(!song.isEmpty())return song;
   }
  }catch(Exception ignored){}
  return Artwork.parse(station,Artwork.sampleRadio(link));
 }
 static String cover(String artist,String title){
  if(artist.isEmpty()||artist.length()+title.length()>250||artist.contains("://")||title.contains("://"))return "";
  try{
   org.json.JSONArray rows=new JSONObject(Artwork.json("https://itunes.apple.com/search?country=DK&entity=song&limit=12&term="+Uri.encode(artist+" "+title))).getJSONArray("results");
   for(int i=0;i<rows.length();i++){
    JSONObject r=rows.getJSONObject(i);
    if(!Artwork.norm(artist).equals(Artwork.norm(r.optString("artistName")))||
       !Artwork.norm(title).equals(Artwork.norm(r.optString("trackName"))))continue;
    String url=r.optString("artworkUrl100");
    Uri u=Uri.parse(url);
    if("https".equals(u.getScheme())&&u.getHost()!=null&&u.getHost().endsWith(".mzstatic.com"))
     return url.replace("100x100","600x600");
   }
  }catch(Exception ignored){}
  return "";
 }
 static TrackInfo fields(String station,String song,String logo){
  String[] pair=song.trim().split(" — ",2);
  Artwork.Track t=new Artwork.Track(song.trim().isEmpty()?station:pair[pair.length-1]);
  t.artist=pair.length==2?pair[0]:song.isEmpty()?"":station;
  t.album=station;t.art=logo;
  TrackInfo info=new TrackInfo(t);
  info.castSong=song;info.castLogo=logo;
  return info;
 }
 static TrackInfo read(Context context,String station,String link,TrackInfo previous){
  String logo=logo(context,station);
  if(!context.getSharedPreferences("audio_settings",0).getBoolean("onlineArt",true))return fields(station,"",logo);
  Future<String> probe=pool.submit(()->detect(station,link));
  String song="";
  try{song=probe.get(previous==null?2600:6000,TimeUnit.MILLISECONDS);}
  catch(Exception ignored){probe.cancel(true);}
  if(previous!=null&&(song.isEmpty()||song.equals(previous.castSong)))return previous;
  TrackInfo info=fields(station,song,logo);
  if(song.contains(" — ")){
   Future<String> art=pool.submit(()->cover(info.artist,info.title));
   try{
    String url=art.get(1200,TimeUnit.MILLISECONDS);
    if(!url.isEmpty())info.cover=url;
   }catch(Exception ignored){art.cancel(true);}
  }
  return info;
 }
}
