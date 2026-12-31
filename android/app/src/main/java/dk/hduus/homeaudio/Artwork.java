// SPDX-License-Identifier: GPL-3.0-or-later
package dk.hduus.homeaudio;
import android.graphics.*;
import android.net.Uri;
import android.media.MediaMetadataRetriever;
import android.widget.ImageView;
import java.io.*;
import java.util.*;
import java.net.*;
import org.json.*;

final class Artwork {
 final MainActivity a;
 Artwork(MainActivity a){this.a=a;}
 static byte[] read(InputStream in)throws IOException{
  ByteArrayOutputStream out=new ByteArrayOutputStream();
  byte[] buf=new byte[16384];int n;
  while((n=in.read(buf))!=-1){if(out.size()+n>8388608)throw new IOException();out.write(buf,0,n);}
  return out.toByteArray();
 }
 static byte[] get(String url)throws Exception{
  URL u=new URL(url);
  for(int i=0;i<5;i++){
   boolean lan=Room.privateIp(u.getHost());
   if(!lan&&(!u.getProtocol().equals("https")||InetAddress.getByName(u.getHost()).isSiteLocalAddress()||
     InetAddress.getByName(u.getHost()).isLoopbackAddress()))throw new IOException();
   HttpURLConnection c=(HttpURLConnection)u.openConnection();
   c.setConnectTimeout(3500);c.setReadTimeout(5000);c.setInstanceFollowRedirects(false);
   c.setRequestProperty("User-Agent","HomeAudioPlayer/1.4 (https://github.com/Fupper19/WiiM-Play-Home)");
   try{
    int code=c.getResponseCode();
    if(code>=300&&code<400){
     URL next=new URL(u,c.getHeaderField("Location"));
     if(lan?!next.getHost().equals(u.getHost()):Room.privateIp(next.getHost()))throw new IOException();
     u=next;continue;
    }
    try(InputStream in=c.getInputStream()){return read(in);}
   }finally{c.disconnect();}
  }
  throw new IOException();
 }
 static String json(String u)throws Exception{return new String(get(u),"UTF-8");}
 static Bitmap decode(byte[] b){
  if(b==null)return null;
  BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
  BitmapFactory.decodeByteArray(b,0,b.length,o);o.inSampleSize=1;
  while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>1200)o.inSampleSize*=2;
  o.inJustDecodeBounds=false;return BitmapFactory.decodeByteArray(b,0,b.length,o);
 }
 static String norm(String x){return x.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]","");}
 static String parse(String station,String raw){
  String s=raw.replaceFirst("(?i)^(nu spiller vi|nu spilles|lige nu(?: på (?:DR )?P[1-8])?|now playing)\\s*:\\s*","").trim();
  String[] p=s.split("\\s+[-–—]\\s+|\\s*\\|\\s*");
  int i=0,j=p.length;
  while(i<j&&same(station,p[i]))i++;
  while(i<j&&same(station,p[j-1]))j--;
  if(i>=j)return "";
  if(j-i>=2)return PlayerTools.song(p[i],String.join(" - ",Arrays.copyOfRange(p,i+1,j)));
  String[] pair=p[i].split("(?i)\\s+med\\s+",2);
  return station.startsWith("DR ")&&pair.length==2?PlayerTools.song(pair[1],pair[0]):p[i];
 }
 static boolean same(String station,String part){return norm(station).replaceFirst("^dr","").equals(norm(part).replaceFirst("^dr",""));}
 static Bitmap online(String track){
  String[] pair=track.split(" — ",2);
  if(pair.length!=2||track.contains("://")||track.length()>250)return null;
  String artist=norm(pair[0]),title=norm(pair[1]);if(artist.isEmpty()||title.isEmpty())return null;
  try{
   JSONArray rows=new JSONObject(json("https://itunes.apple.com/search?country=DK&entity=song&limit=12&term="+Uri.encode(pair[0]+" "+pair[1]))).getJSONArray("results");
   for(int i=0;i<rows.length();i++){
    JSONObject r=rows.getJSONObject(i);
    String a=norm(r.optString("artistName")),t=norm(r.optString("trackName"));
    if((artist.equals(a)&&title.equals(t))||(artist.equals(t)&&title.equals(a)))
     return decode(get(r.getString("artworkUrl100").replace("100x100","600x600")));
   }
  }catch(Exception ignored){}
  try{
   String query="recording:\""+pair[1]+"\" AND artist:\""+pair[0]+"\"";
   JSONArray rows=new JSONObject(json("https://musicbrainz.org/ws/2/recording?fmt=json&limit=5&query="+Uri.encode(query))).getJSONArray("recordings");
   for(int i=0;i<rows.length();i++){
    JSONObject r=rows.getJSONObject(i);
    if(!title.equals(norm(r.optString("title")))||!artist.equals(norm(r.getJSONArray("artist-credit").getJSONObject(0).optString("name"))))continue;
    String id=r.getJSONArray("releases").getJSONObject(0).getString("id");
    if(id.matches("[a-f0-9-]{36}"))return decode(get("https://coverartarchive.org/release/"+id+"/front-500"));
   }
  }catch(Exception ignored){}
  return null;
 }
 static final String DR="https://api.dr.dk/radio/v5";
 final Map<String,String> channels=new HashMap<>();
 String channel(String station)throws Exception{
  String[] names={"DR P1","DR P2","DR P3","DR P4 København","DR P6 Beat","DR P8 Jazz"};
  String[] ids={"1da351264f87b462d","2da351264f87b4633","2da351264f87b4634","3da351264f87b4651","2da351264f87b463e","1da351264f87b4631"};
  for(int i=0;i<names.length;i++)if(names[i].equals(station))return "urn:dr:radio:channel:5fa156d"+ids[i];
  if(!channels.containsKey(station)){
   Object data=new JSONTokener(json(DR+"/channels")).nextValue();
   JSONArray rows=data instanceof JSONArray?(JSONArray)data:((JSONObject)data).getJSONArray("items");
   for(int i=0;i<rows.length();i++){
    JSONObject row=rows.getJSONObject(i);
    JSONArray districts=row.optJSONArray("districts");
    if(districts!=null)for(int j=0;j<districts.length();j++)rows.put(districts.get(j));
    if(same(station,row.optString("slug"))&&row.optString("id").matches("[a-zA-Z0-9:_-]+"))channels.put(station,row.getString("id"));
   }
  }
  return channels.get(station);
 }
 static String live(JSONArray rows,long now)throws Exception{
  long latest=0;String result="";
  for(int i=0;i<rows.length();i++){
   JSONObject r=rows.getJSONObject(i);if(!"Track".equals(r.optString("type")))continue;
   long start;
   try{start=java.time.OffsetDateTime.parse(r.getString("playedTime")).toInstant().toEpochMilli();}catch(Exception e){continue;}
   if(start>now||start<latest||start+r.optLong("durationMilliseconds")<=now)continue;
   String artist=r.optString("description","");
   JSONArray roles=r.optJSONArray("roles");
   if(roles!=null&&(artist.isEmpty()||r.optBoolean("classical")))for(int k=0;k<roles.length();k++){
    JSONObject role=roles.getJSONObject(k);
    if(role.optString("role").matches("(?i)composer|komponist|artist|hovedkunstner")){artist=role.optString("name");break;}
   }
   if(!artist.isEmpty()&&!r.optString("title").isEmpty()){latest=start;result=PlayerTools.song(artist,r.getString("title"));}
  }
  return result;
 }
 static String icyTitle(InputStream in,int interval)throws IOException{
  if(interval<1||interval>524288)return "";
  DataInputStream data=new DataInputStream(in);
  byte[] buf=new byte[8192];
  for(int n=0;n<3;n++){
   for(int left=interval;left>0;left-=buf.length)data.readFully(buf,0,Math.min(left,buf.length));
   int size=data.readUnsignedByte()*16;
   if(size==0)continue;
   data.readFully(buf,0,size);
   String block=new String(buf,0,size,"UTF-8");
   if(block.contains("\ufffd"))block=new String(buf,0,size,"ISO-8859-1");
   int start=block.indexOf("StreamTitle='");
   if(start>=0){
    int end=block.indexOf("';",start+13);
    if(end>start+13)return block.substring(start+13,end).trim();
   }
  }
  return "";
 }
 static String sampleRadio(String url){
  try{
   URL u=new URL(url);
   if(!"https".equals(u.getProtocol())&&!"http".equals(u.getProtocol()))return "";
   HttpURLConnection c=(HttpURLConnection)u.openConnection();
   try{
    c.setRequestProperty("Icy-MetaData","1");
    c.setConnectTimeout(2500);c.setReadTimeout(4000);
    int interval=c.getHeaderFieldInt("icy-metaint",0);
    if(interval>0)try(InputStream in=c.getInputStream()){return icyTitle(in,interval);}
   }finally{c.disconnect();}
  }catch(Exception ignored){}
  return "";
 }
 String icy="",radioKey="";
 Bitmap currentImage;
 long nextIcy;
 String dr="",last="",localTitle="",wiimArt="",lastArt="";
 long nextDR,retry;
 int lookup;
 void reset(){currentImage=null;nextIcy=0;radioKey=icy=dr=last=localTitle=wiimArt=lastArt="";nextDR=retry=0;lookup++;}
 boolean enabled(){return a.prefs.getBoolean("onlineArt",true);}
 static Bitmap resolve(String target,String url,boolean radio){
  // Radio artwork commonly identifies the station rather than the track.
  if(radio&&target.contains(" — ")){
   Bitmap b=online(target);if(b!=null)return b;
  }
  if(!url.isEmpty())try{
   Bitmap b=decode(get(url));if(b!=null)return b;
  }catch(Exception ignored){}
  return radio?null:online(target);
 }
 String linked(RadioLink link){
  RadioLink.Frame f=link.frame;
  String key=link.base;
  if(!radioKey.equals(key)||!last.equals(f.song)){
   lookup++;radioKey=key;last=f.song;lastArt=wiimArt=dr=icy="";retry=0;
   currentImage=null;a.stationArt();
  }
  PlaybackService p=a.playback;
  p.externalSong(p.destination,f.song,link.station);
  if(f.image!=null&&f.image!=currentImage)display(f.image);
  else if(f.image!=null&&p.image==null)p.supplyArt(f.image);
  return f.song;
 }
 String radio(String raw){
  return radio(a.isStation()?a.current:"",raw,"",a.playing);
 }
 static String bestSong(String station,String raw,String dr,String icy){
  String song=parse(station,raw);
  if(!song.contains(" — ")){
   if(dr.contains(" — "))return dr;
   if(icy.contains(" — "))return icy;
   if(song.isEmpty()&&!icy.isEmpty())return icy;
  }
  return song;
 }
 String radio(String station,String raw,String stream,boolean active){
  String key=station+"\n"+stream;
  if(!radioKey.equals(key)){
   radioKey=key;icy=dr=last=lastArt="";nextIcy=nextDR=retry=0;currentImage=null;lookup++;
  }
  int token=a.artToken;
  long now=android.os.SystemClock.elapsedRealtime();
  if(enabled()&&active&&station.startsWith("DR ")&&now>=nextDR&&!parse(station,raw).contains(" — ")){
   nextDR=now+15000;
   a.background.execute(()->{
    try{
     String id=channel(station);if(id==null)return;
     String name=live(new JSONObject(json(DR+"/indexpoints/live/"+id)).getJSONArray("items"),System.currentTimeMillis()-7000);
     a.ui(()->{if(token==a.artToken&&key.equals(radioKey))dr=name;});
    }catch(Exception e){a.ui(()->{if(token==a.artToken&&key.equals(radioKey))dr="";});}
   });
  }
  // Probe only the stream started by this app, never a URL from a speaker.
  if(active&&enabled()&&!stream.isEmpty()&&now>=nextIcy&&dr.isEmpty()&&!parse(station,raw).contains(" — ")){
   nextIcy=now+20000;
   a.background.execute(()->{
    String result=parse(station,sampleRadio(stream));
    a.ui(()->{if(token==a.artToken&&key.equals(radioKey))icy=result;});
   });
  }
  String song=bestSong(station,raw,dr,icy);
  if(!stream.isEmpty()&&a.playback!=null&&a.playback.remote()&&a.playback.index<0)
   a.playback.externalSong(a.playback.destination,song,station);

  if(!song.equals(last)||!lastArt.equals(wiimArt)||now>=retry&&retry>0){
   if(!song.equals(last)||!lastArt.equals(wiimArt)){currentImage=null;a.stationArt();}
   last=song;lastArt=wiimArt;retry=0;int req=++lookup;
   if(enabled()&&(song.contains(" — ")||!wiimArt.isEmpty())){
    String target=song,url=wiimArt;
    a.background.execute(()->{
     Bitmap b=resolve(target,url,!station.isEmpty());
     a.ui(()->{if(req==lookup&&token==a.artToken){
      if(b!=null)display(b);else retry=android.os.SystemClock.elapsedRealtime()+60000;
     }});
    });
   }
  }
  return song;
 }
 void display(Bitmap b){
  currentImage=b;
  if(a.artImage!=null&&a.cover!=null){
  a.artImage.setBackground(a.shape(a.panel,24));a.artImage.setPadding(0,0,0,0);
  a.artImage.setScaleType(ImageView.ScaleType.FIT_CENTER);a.artImage.setImageBitmap(b);
  a.artImage.setVisibility(0);a.cover.setVisibility(8);a.accent(b);
  }
  if(a.playback!=null&&(a.wiiMView==null||a.playback.hasLocal()||a.playback.remote()))a.playback.supplyArt(b);
 }
 // The screen and the receiver use one lookup for the same recording.
 static final class Track {
  String title,artist="",album="",song="",art="";
  volatile Bitmap picture;
  private long retryAt;
  Track(String name){title=name;}
  synchronized Bitmap image(boolean enabled){
   if(picture!=null||android.os.SystemClock.elapsedRealtime()<retryAt)return picture;
   if(!art.isEmpty()){
    for(int attempt=0;attempt<2&&picture==null;attempt++){
     if(attempt>0)try{Thread.sleep(220);}catch(InterruptedException e){Thread.currentThread().interrupt();return null;}
     try{picture=decode(get(art));}catch(Exception ignored){}
    }
   }
   if(picture==null&&enabled)picture=online(song);
   if(picture==null)retryAt=android.os.SystemClock.elapsedRealtime()+5000;
   return picture;
  }
 }
 // Keep a small number of tracks so a rapid skip/back does not lose a pending lookup.
 private static final android.util.LruCache<String,Track> tracks=new android.util.LruCache<>(3);
 static synchronized Track readTrack(android.content.Context context,Uri uri,Dlna.Entry entry,String displayName,boolean enabled){
  String key=uri.toString()+"\n"+enabled+"\n"+(entry==null?displayName:entry.label()+"\n"+entry.album+"\n"+entry.art);
  Track cached=tracks.get(key);if(cached!=null)return cached;
  Track data=new Track(displayName);
  if(entry!=null){
   data.title=entry.title;data.artist=entry.artist;data.album=entry.album;data.song=entry.label();data.art=entry.art;
   if(data.artist.isEmpty()){
    String parsed=parse("",data.title.replaceFirst("(?i)[.](mp3|wav|flac|aac|ogg|m4a|opus)$",""));
    String[] pair=parsed.split(" — ",2);
    if(pair.length==2){data.artist=pair[0];data.title=pair[1];data.song=parsed;}
   }
  }else{
   String album="",song="";Bitmap b=null;
   if("content".equals(uri.getScheme())||"file".equals(uri.getScheme())){
    MediaMetadataRetriever mm=new MediaMetadataRetriever();
    try{
     mm.setDataSource(context,uri);
     String title=mm.extractMetadata(7),artist=mm.extractMetadata(2);
     if(title!=null)song=PlayerTools.song(artist==null?"":artist,title);
     String albumName=mm.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM);
     if(albumName!=null)album=albumName;
     b=decode(mm.getEmbeddedPicture());
    }catch(Exception ignored){}finally{try{mm.release();}catch(Exception ignored){}}
    if(b==null&&"file".equals(uri.getScheme())&&uri.getPath()!=null){
     File parent=new File(uri.getPath()).getParentFile();
     for(String name:new String[]{"cover.jpg","folder.jpg","front.jpg","cover.png","Folder.jpg"})try(InputStream in=new FileInputStream(new File(parent,name))){
      b=decode(read(in));if(b!=null)break;
     }catch(Exception ignored){}
    }
    if(b==null&&android.os.Build.VERSION.SDK_INT>=29)try{b=context.getContentResolver().loadThumbnail(uri,new android.util.Size(900,900),null);}catch(Exception ignored){}
    if(b==null)try(android.database.Cursor c=context.getContentResolver().query(uri,new String[]{"album_id"},null,null,null)){
     if(c!=null&&c.moveToFirst())try(InputStream in=context.getContentResolver().openInputStream(Uri.parse("content://media/external/audio/albumart/"+c.getLong(0)))){b=decode(read(in));}
    }catch(Exception ignored){}
    if(song.isEmpty())song=parse("",displayName.replaceFirst("\\.[^.]+$",""));
   }
   data.album=album;data.picture=b;data.song=song;
   String[] fields=song.split(" — ",2);
   if(fields.length==2){data.artist=fields[0];data.title=fields[1];}
   else if(!song.isEmpty())data.title=song;
  }
  tracks.put(key,data);return data;
 }
 void file(Uri uri){
  if(uri==null||uri.equals(a.artworkUri))return;
  a.artworkUri=uri;int token=++a.artToken;
  Dlna.Entry t=a.playback==null?null:a.playback.tracks.get(uri);
  String displayName=a.current;
  localTitle=t==null?"":t.label();
  a.background.execute(()->{
   Track track=readTrack(a,uri,t,displayName,enabled());
   a.ui(()->{if(token==a.artToken)localTitle=track.song;});
   showTrack(track,token,0);
  });
 }
 void showTrack(Track track,int token,int attempt){
  Bitmap image=track.image(enabled());
  a.ui(()->{
   if(token!=a.artToken)return;
   if(image!=null)display(image);
   else if(attempt<2&&(!track.art.isEmpty()||enabled()&&!track.artist.isEmpty())){
    a.handler.postDelayed(()->{
     if(!a.disposed&&token==a.artToken)a.background.execute(()->showTrack(track,token,attempt+1));
    },attempt==0?5500:18000);
   }
  });
 }
}
