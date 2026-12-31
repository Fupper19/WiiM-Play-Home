// SPDX-License-Identifier: GPL-3.0-or-later
package dk.hduus.homeaudio;
import java.net.*;
import java.util.*;
import java.io.*;
import java.util.concurrent.ConcurrentHashMap;
import org.w3c.dom.*;
import org.json.JSONObject;

class Renderer {
 static final Map<String,Renderer> known=new ConcurrentHashMap<>();
 String name,host,key,transport,volume;
 volatile boolean live;
 URL av,rc;
 static boolean other(String id){return id.startsWith("dlna:")||id.startsWith("cast:");}
 static String address(String id)throws IOException{
  if(!other(id))return id;
  Renderer r=known.get(id);
  if(r==null||!Room.privateIp(r.host))throw new IOException();
  return r.host;
 }
 static String label(String id){
  Renderer r=known.get(id);
  return r==null?id:r.name+" · "+r.host;
 }
 static String dispatch(String id,String cmd)throws Exception{
  Renderer r=known.get(id);if(r==null)throw new IOException("Offline");
  return r.command(cmd);
 }
 static URL location(String peer,String data)throws Exception{
  if(!Room.privateIp(peer)||!data.startsWith("HTTP/1."))throw new IOException();
  for(String line:data.split("\n"))if(line.regionMatches(true,0,"location:",0,9)){
   URL u=new URL(line.substring(9).trim());
   if(peer.equals(u.getHost()))return new URL(Dlna.local(u,u.toString()));
  }
  throw new IOException();
 }
 static Renderer describe(URL origin,Element root)throws Exception{
  String base=Dlna.val(root,"URLBase");
  if(!base.isEmpty())origin=new URL(Dlna.local(origin,base));
  NodeList devices=Dlna.nodes(root,"device");
  for(int i=0;i<devices.getLength();i++){
   Element d=(Element)devices.item(i);
   Renderer r=new Renderer();r.host=origin.getHost();
   r.name="DLNA · "+Dlna.val(d,"friendlyName");
   NodeList services=Dlna.nodes(d,"service");
   for(int k=0;k<services.getLength();k++){
    Element service=(Element)services.item(k);
    if(service.getParentNode().getParentNode()!=d)continue;
    String type=Dlna.val(service,"serviceType"),path=Dlna.val(service,"controlURL");
    if(path.isEmpty()||!type.matches("urn:schemas-upnp-org:service:(AVTransport|RenderingControl):[0-9]+"))continue;
    URL url=new URL(Dlna.local(origin,path));
    if(type.contains(":AVTransport:")){r.av=url;r.transport=type;}
    else{r.rc=url;r.volume=type;}
   }
   if(r.av!=null){r.key="dlna:"+r.av.toString();return r;}
  }
  throw new IOException("No AVTransport");
 }
 static String esc(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&apos;");}
 static String tag(String key,String text){return "<"+key+">"+esc(text)+"</"+key+">";}
 static String envelope(String type,String action,String args){
  return "<?xml version=\"1.0\" encoding=\"utf-8\"?><s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\"><s:Body><u:"+action+" xmlns:u=\""+type+"\"><InstanceID>0</InstanceID>"+args+"</u:"+action+"></s:Body></s:Envelope>";
 }
 Element call(String action,String args)throws Exception{
  boolean control=action.endsWith("Mute")||action.endsWith("Volume");
  URL url=control?rc:av;String type=control?volume:transport;
  if(url==null)throw new IOException("Unsupported control");
  Element root=Dlna.request(url,type+"#"+action,envelope(type,action,args));
  if(Dlna.nodes(root,"Fault").getLength()>0)throw new IOException(action);
  return root;
 }
 static long millis(String t){
  try{
   String[] parts=t.split(":");if(parts.length!=3)return 0;
   return 3600000L*Long.parseLong(parts[0])+60000L*Long.parseLong(parts[1])+Math.round(1000*Double.parseDouble(parts[2]));
  }catch(Exception e){return 0;}
 }
 static String time(int seconds){
  return String.format(Locale.ROOT,"%02d:%02d:%02d",seconds/3600,seconds/60%60,seconds%60);
 }
 static String mime(String link){
  String path=android.net.Uri.parse(link).getLastPathSegment();
  if(path==null)return "audio/mpeg";
  String ext=path.substring(path.lastIndexOf('.')+1).toLowerCase(Locale.ROOT);
  switch(ext){
   case "flac":return "audio/flac";case "aac":return "audio/aac";case "alac":case "m4a":case "mp4":return "audio/mp4";
   case "ogg":case "opus":return "audio/ogg";case "wav":return "audio/wav";case "m3u8":return "application/x-mpegURL";
   default:return "audio/mpeg";
  }
 }
 static Renderer receiver(String id){
  if(other(id))return known.get(id);
  for(Renderer r:known.values())if(id.equals(r.host)&&r.av!=null)return r;
  return null;
 }
 static Renderer forRadio(String host){
  Renderer found=receiver(host);
  if(found!=null||!Room.privateIp(host))return found;
  // A remembered WiiM may be selected before multicast discovery finishes.
  try{
   URL url=new URL("http://"+host+":49152/description.xml");
   Renderer r=describe(url,Dlna.request(url,null,null));
   known.put(r.key,r);return r;
  }catch(Exception ignored){return null;}
 }
 synchronized void startRadio(TrackInfo info)throws Exception{
  String link=info.radio.stream();
  call("SetAVTransportURI",tag("CurrentURI",link)+tag("CurrentURIMetaData",didl(link,info)));
  call("Play","<Speed>1</Speed>");
 }
 static String didl(String link,TrackInfo info){
  boolean radio=info!=null&&info.radio!=null;
  String fields=tag("dc:title",info==null?"Home Audio Player":info.title);
  if(radio)fields+=tag("upnp:channelName",info.album);
  if(info!=null){
   if(!info.artist.isEmpty())fields+=tag("dc:creator",info.artist)+tag("upnp:artist",info.artist);
   if(!info.album.isEmpty())fields+=tag("upnp:album",info.album);
   if(!info.cover.isEmpty())fields+=tag("upnp:albumArtURI",info.cover);
  }
  return "<DIDL-Lite xmlns=\"urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/\" xmlns:dc=\"http://purl.org/dc/elements/1.1/\" xmlns:upnp=\"urn:schemas-upnp-org:metadata-1-0/upnp/\"><item id=\"1\" parentID=\"0\" restricted=\"1\">"+fields+"<upnp:class>object.item.audioItem."+(radio?"audioBroadcast":"musicTrack")+"</upnp:class><res protocolInfo=\"http-get:*:"+mime(link)+":*\">"+esc(link)+"</res></item></DIDL-Lite>";
 }
 String state()throws Exception{
  String s=Dlna.val(call("GetTransportInfo",""),"CurrentTransportState");
  if("PLAYING".equals(s))return "play";
  if(s.startsWith("PAUSED"))return "pause";
  if("STOPPED".equals(s)||"NO_MEDIA_PRESENT".equals(s))return "stop";
  return "buffering";
 }
 static final String MASTER="<Channel>Master</Channel>";
 long volumeAt;
 int vol=-1,mute;
 JSONObject status()throws Exception{
  JSONObject info=new JSONObject().put("status",state());
  try{
   Element pos=call("GetPositionInfo","");
   info.put("curpos",millis(Dlna.val(pos,"RelTime"))).put("totlen",millis(Dlna.val(pos,"TrackDuration")));
   String data=Dlna.val(pos,"TrackMetaData");
   if(data.startsWith("<")){
    Element item=Dlna.xml(data).getDocumentElement();
    String title=Dlna.val(item,"title");if(!"Home Audio Player".equals(title))info.put("Title",title);
    info.put("Artist",Dlna.val(item,"artist"));
   }
  }catch(Exception ignored){}
  if(rc!=null&&System.currentTimeMillis()>=volumeAt){
   volumeAt=System.currentTimeMillis()+4000;
   try{vol=Integer.parseInt(Dlna.val(call("GetVolume",MASTER),"CurrentVolume"));}catch(Exception ignored){}
   try{String m=Dlna.val(call("GetMute",MASTER),"CurrentMute");mute="1".equals(m)||"true".equalsIgnoreCase(m)?1:0;}catch(Exception ignored){}
  }
  return info.put("vol",vol).put("mute",mute);
 }
 String command(String cmd)throws Exception{return command(cmd,null);}
 synchronized String command(String cmd,TrackInfo info)throws Exception{
  if(cmd.equals("getPlayerStatus"))return status().toString();
  if(!cmd.startsWith("setPlayerCmd:"))throw new IOException("Unsupported");
  String action=cmd.substring("setPlayerCmd:".length());
  if(action.startsWith("play:")){
   String link=action.substring(5);
   String uri=tag("CurrentURI",link);
   try{call("SetAVTransportURI",uri+tag("CurrentURIMetaData",didl(link,info)));}
   catch(IOException e){
    // A busy renderer may reject metadata during a track change.
    if(info!=null&&!info.cover.isEmpty()){
     Thread.sleep(250);
     try{call("SetAVTransportURI",uri+tag("CurrentURIMetaData",didl(link,info)));}
     catch(IOException rejected){call("SetAVTransportURI",uri+"<CurrentURIMetaData/>");}
    }else call("SetAVTransportURI",uri+"<CurrentURIMetaData/>");
   }
   call("Play","<Speed>1</Speed>");
  }else if(action.startsWith("seek:")){
   String target=tag("Target",time(Integer.parseInt(action.substring(5))));
   try{call("Seek","<Unit>REL_TIME</Unit>"+target);}catch(IOException e){call("Seek","<Unit>ABS_TIME</Unit>"+target);}
  }else if(action.startsWith("vol:")){
   int value=Math.max(0,Math.min(100,Integer.parseInt(action.substring(4))));
   call("SetVolume",MASTER+tag("DesiredVolume",""+value));vol=value;
  }else if(action.startsWith("mute:")){
   int value=action.endsWith(":1")?1:0;call("SetMute",MASTER+tag("DesiredMute",""+value));mute=value;
  }else{
   if(action.equals("onepause"))action="play".equals(state())?"pause":"resume";
   switch(action){
    case "stop":call("Stop","");break;case "resume":call("Play","<Speed>1</Speed>");break;
    case "pause":call("Pause","");break;case "prev":call("Previous","");break;case "next":call("Next","");break;
    default:throw new IOException("Unsupported");
   }
  }
  return "OK";
 }
}
