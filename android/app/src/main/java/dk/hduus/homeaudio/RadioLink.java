// SPDX-License-Identifier: GPL-3.0-or-later
package dk.hduus.homeaudio;

import android.graphics.Bitmap;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import org.json.JSONObject;

/** One transient radio session. Only its selected player can request audio.
 * The initial DIDL points to a stable cover, while ICY carries each revision.
 * No transport commands are involved when a song changes.
 */
final class RadioLink implements Closeable {
 static final int INTERVAL=16384;
 final String station,origin,root="/"+UUID.randomUUID()+"/";
 final InetAddress peer,local;
 final ServerSocket server;
 final String base;
 final ExecutorService clients=Executors.newFixedThreadPool(5);
 final ScheduledExecutorService updates=Executors.newScheduledThreadPool(2);
 final Set<Socket> open=ConcurrentHashMap.newKeySet();
 final Set<HttpURLConnection> sources=ConcurrentHashMap.newKeySet();
 final CountDownLatch initial=new CountDownLatch(1);
 volatile boolean closed,connected,icyRequested,failed;
 volatile long fetched=-1,sent=-1;
 volatile String incoming="";
 volatile Frame frame=new Frame("",null,null,0);
 final String mime;
 final Artwork lookup=new Artwork(null);
 static final class Frame {
  final String song;
  final Bitmap image;
  final byte[] bytes;
  final long id;
  Frame(String song,Bitmap image,byte[] bytes,long id){
   this.song=song;this.image=image;this.bytes=bytes;this.id=id;
  }
 }
 static RadioLink create(String host,String url,String name)throws Exception{
  if(!Room.privateIp(host))throw new IOException();
  InetAddress peer=InetAddress.getByName(host),local;
  try(DatagramSocket route=new DatagramSocket()){
   route.connect(peer,80);local=route.getLocalAddress();
  }
  if(!Room.privateIp(local.getHostAddress()))throw new IOException();
  URL u=new URL(url);
  if(!u.getProtocol().matches("https?")||u.getUserInfo()!=null)throw new IOException();
  String mime=Renderer.mime(url);
  if(!mime.matches("audio/(mpeg|aac)")||u.getPath().matches("(?i).*\\.(m3u|pls|asx|m3u8)$"))throw new IOException();
  RadioLink link=new RadioLink(local,peer,url,name,mime);
  try{
   link.updates.scheduleWithFixedDelay(link::refresh,0,15,TimeUnit.SECONDS);
   link.initial.await(2800,TimeUnit.MILLISECONDS);
   return link;
  }catch(Exception e){link.close();throw e;}
 }
 RadioLink(InetAddress local,InetAddress peer,String url,String name,String mime)throws IOException{
  this.local=local;this.peer=peer;this.origin=url;this.station=name;this.mime=mime;
  server=new ServerSocket(0,4,local);
  base="http://"+local.getHostAddress()+":"+server.getLocalPort()+root;
  clients.execute(this::accept);
 }
 String stream(){return base+("audio/aac".equals(mime)?"radio.aac":"radio.mp3");}
 String cover(){return base+"cover.jpg";}
 String cover(Frame f){return base+f.id+".jpg";}
 void refresh(){
  if(closed)return;
  String song="";
  if(station.startsWith("DR "))try{
   String id=lookup.channel(station);
   if(id!=null)song=Artwork.live(new JSONObject(Artwork.json(Artwork.DR+"/indexpoints/live/"+id)).getJSONArray("items"),System.currentTimeMillis()-7000);
  }catch(Exception ignored){}
  if(song.isEmpty()){
   song=incoming;
   if(song.isEmpty()&&!connected)song=Artwork.parse(station,Artwork.sampleRadio(origin));
  }
  update(song);
 }
 synchronized void update(String song){
  if(closed)return;
  Frame old=frame;
  if(old.song.equals(song)){
   if(old.id==0)initial.countDown();
   if(old.image==null&&old.id!=0&&song.contains(" — ")&&!busy)load(old);
   return;
  }
  frame=new Frame(song,null,null,old.id+1);
  if(song.contains(" — "))load(frame);else initial.countDown();
 }
 boolean busy;
 void load(Frame target){
  busy=true;
  updates.execute(()->{
   try{
    if(closed||frame!=target)return;
    Bitmap image=Artwork.online(target.song);
    if(image!=null)attach(target,image,TrackInfo.jpeg(image));
   }finally{
    synchronized(this){if(frame.song.equals(target.song))busy=false;}
    initial.countDown();
   }
  });
 }
 synchronized void attach(Frame target,Bitmap b,byte[] data){
  if(!closed&&frame==target&&data!=null)frame=new Frame(target.song,b,data,target.id+1);
 }
 static String clean(String s){
  return s.replaceAll("[\\p{Cntrl}]"," ").replace("'","’").replace(";"," ").trim();
 }
 static byte[] block(String song,String url){
  String t=clean(song);
  if(t.length()>480)t=t.substring(0,480);
  byte[] raw=("StreamTitle='"+t+"';StreamUrl='"+url+"';").getBytes(StandardCharsets.UTF_8);
  int units=(raw.length+15)/16;
  if(units>255)return new byte[]{0};
  byte[] padded=new byte[1+units*16];padded[0]=(byte)units;
  System.arraycopy(raw,0,padded,1,raw.length);return padded;
 }
 void accept(){
  try{
   while(!closed){
    Socket s=server.accept();
    if(closed||open.size()>=4||!peer.equals(s.getInetAddress())&&!local.equals(s.getInetAddress())){s.close();continue;}
    open.add(s);
    clients.execute(()->{
     try(Socket client=s){serve(client);}catch(Exception ignored){}
     finally{open.remove(s);}
    });
   }
  }catch(IOException|RejectedExecutionException ignored){}finally{close();}
 }
 static void reply(OutputStream out,String header)throws IOException{
  out.write(("HTTP/1.1 "+header+"\r\nCache-Control: no-store, max-age=0\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.UTF_8));
 }
 void serve(Socket client)throws Exception{
  client.setSoTimeout(6000);
  InputStream input=new BufferedInputStream(client.getInputStream());
  OutputStream out=client.getOutputStream();
  StringBuilder req=new StringBuilder();
  while(req.length()<8192){
   int b=input.read();if(b<0)return;req.append((char)b);
   if(b==10&&req.length()>=4&&req.substring(req.length()-4).equals("\r\n\r\n"))break;
  }
  String[] lines=req.toString().split("\r\n"),parts=lines[0].split(" ");
  if(parts.length!=3||!parts[0].matches("HEAD|GET")||!parts[1].startsWith(root)){reply(out,"404 Not Found");return;}
  boolean head="HEAD".equals(parts[0]),icy=false;
  for(String l:lines)if(l.matches("(?i)icy-metadata:\\s*1\\s*"))icy=true;
  String path=parts[1].substring(root.length());
  if(path.matches("(cover|[0-9]+)\\.jpg")){
   Frame f=frame;
   if(f.bytes==null&&path.equals("cover.jpg")){initial.await(2200,TimeUnit.MILLISECONDS);f=frame;}
   if(f.bytes==null||!path.equals("cover.jpg")&&!path.equals(f.id+".jpg")){reply(out,"404 Not Found");return;}
   reply(out,"200 OK\r\nContent-Type: image/jpeg\r\nContent-Length: "+f.bytes.length+"\r\ntransferMode.dlna.org: Interactive");
   if(!head){out.write(f.bytes);fetched=f.id;}
   return;
  }
  if(!peer.equals(client.getInetAddress())||!stream().equals(base+path)){reply(out,"404 Not Found");return;}
  String headers="\r\ntransferMode.dlna.org: Streaming\r\nicy-name: "+clean(station)+(icy?"\r\nicy-metaint: "+INTERVAL:"");
  if(head){reply(out,"200 OK\r\nContent-Type: "+mime+headers);return;}
  HttpURLConnection c=(HttpURLConnection)new URL(origin).openConnection();
  sources.add(c);
  try{
   c.setConnectTimeout(3500);c.setReadTimeout(9500);
   c.setRequestProperty("Icy-MetaData","1");c.setRequestProperty("Accept-Encoding","identity");
   c.setRequestProperty("User-Agent","HomeAudioPlayer/1.6.4");
   String type=c.getContentType();
   type=type==null?mime:type.split(";")[0].trim().toLowerCase(Locale.ROOT);
   int interval=c.getHeaderFieldInt("icy-metaint",0);
   if(!type.matches("audio/(mpeg|mp3|aac|aacp|x-aac)")||interval<0||interval>1048576){
    failed=true;reply(out,"415 Unsupported Media Type");return;
   }
   try(InputStream in=new BufferedInputStream(c.getInputStream())){
    reply(out,"200 OK\r\nContent-Type: "+type+headers);
    if(icy)icyRequested=true;
    pump(in,out,interval,icy);
   }
  }catch(IOException e){if(!connected&&!closed)failed=true;}
  finally{sources.remove(c);c.disconnect();}
 }
 void pump(InputStream in,OutputStream out,int interval,boolean icy)throws IOException{
  DataInputStream data=new DataInputStream(in);
  byte[] buf=new byte[8192];
  int left=interval,toTag=INTERVAL;
  long previous=-1;
  while(!closed){
   int want=interval==0?buf.length:Math.min(left,buf.length);
   if(icy)want=Math.min(want,toTag);
   int n=data.read(buf,0,want);
   if(n<0)return;
   out.write(buf,0,n);connected=true;
   if(interval>0&&(left-=n)==0){
    int len=data.readUnsignedByte()*16;
    if(len>0){
     data.readFully(buf,0,len);
     String meta=new String(buf,0,len,StandardCharsets.UTF_8);
     if(meta.contains("\ufffd"))meta=new String(buf,0,len,StandardCharsets.ISO_8859_1);
     int start=meta.indexOf("StreamTitle='"),end=meta.indexOf("';",start+13);
     if(start>=0&&end>=start+13){
      String now=Artwork.parse(station,meta.substring(start+13,end).trim());
      if(!now.equals(incoming)){
       incoming=now;
       if(!station.startsWith("DR ")||frame.song.isEmpty())update(now);
      }
     }
    }
    left=interval;
   }
   if(icy&&(toTag-=n)==0){
    Frame f=frame;
    if(previous==f.id)out.write(0);
    else{
     out.write(block(f.song.isEmpty()?station:f.song.replace(" — "," - "),f.bytes==null?"":cover(f)));
     previous=f.id;sent=f.id;
    }
    toTag=INTERVAL;
   }
  }
 }
 public synchronized void close(){
  if(closed)return;
  closed=true;initial.countDown();
  try{server.close();}catch(IOException ignored){}
  for(Socket s:open)try{s.close();}catch(IOException ignored){}
  clients.shutdownNow();updates.shutdownNow();
  if(!sources.isEmpty())new Thread(()->{
   for(HttpURLConnection c:sources)c.disconnect();
  },"RadioLink-close").start();
 }
}
