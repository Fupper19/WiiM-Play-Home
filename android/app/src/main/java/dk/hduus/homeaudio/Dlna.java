// SPDX-License-Identifier: GPL-3.0-or-later
package dk.hduus.homeaudio;
import java.io.*;
import java.util.*;
import java.net.*;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.app.AlertDialog;
import org.w3c.dom.*;
import javax.xml.parsers.DocumentBuilderFactory;

final class Dlna {
 static class Entry {
  String title,artist="",art="",id="",album="";
  Uri uri;
  String label(){return PlayerTools.song(artist,title);}
 }
 final MainActivity a;
 Dlna(MainActivity a){this.a=a;}
 static String local(URL base,String path)throws Exception{
  URL u=new URL(base,path.replace(" ","%20"));
  if(!Room.privateIp(u.getHost())||!u.getHost().equals(base.getHost())||u.getUserInfo()!=null||
     !u.getProtocol().matches("https?"))throw new IOException();
  return u.toString();
 }
 static Document xml(String data)throws Exception{
  if(data.contains("<!DOCTYPE")||data.contains("<!ENTITY"))throw new IOException();
  DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();
  f.setNamespaceAware(true);f.setExpandEntityReferences(false);
  return f.newDocumentBuilder().parse(new ByteArrayInputStream(data.getBytes("UTF-8")));
 }
 static NodeList nodes(Element e,String key){return e.getElementsByTagNameNS("*",key);}
 static String val(Element e,String key){
  Node n=nodes(e,key).item(0);return n==null?"":n.getTextContent().trim();
 }
 static List<Entry> parse(URL url,String data)throws Exception{
  List<Entry> list=new ArrayList<>();
  NodeList rows=xml(data).getDocumentElement().getChildNodes();
  for(int i=0;i<rows.getLength();i++){
   if(!(rows.item(i) instanceof Element))continue;
   Element row=(Element)rows.item(i);
   Entry t=new Entry();t.title=val(row,"title");t.id=row.getAttribute("id");
   t.artist=val(row,"artist");if(t.artist.isEmpty())t.artist=val(row,"creator");
   t.album=val(row,"album");
   String art=val(row,"albumArtURI");
   if(!art.isEmpty())try{t.art=local(url,art);}catch(Exception ignored){}
   if(row.getLocalName().equals("container")){if(!t.id.isEmpty())list.add(t);continue;}
   NodeList files=nodes(row,"res");
   for(int j=0;j<files.getLength();j++)try{
    Element res=(Element)files.item(j);
    String type=res.getAttribute("protocolInfo").toLowerCase(Locale.ROOT);
    String path=res.getTextContent().trim();if(path.isEmpty())continue;
    String src=local(url,path);
    if(type.contains(":image/")){if(t.art.isEmpty())t.art=src;}
    else if(t.uri==null&&(type.contains(":audio/")||(!type.contains(":video/")&&
      (val(row,"class").contains("audioItem")||path.matches("(?i).*\\.(mp3|wav|m4a|flac|ogg|aac|opus)(\\?.*)?")))))t.uri=Uri.parse(src);
   }catch(Exception ignored){}
   if(t.uri!=null){if(t.title.isEmpty())t.title=String.valueOf(t.uri.getLastPathSegment());list.add(t);}
  }
  return list;
 }
 static class Server {URL url;String service,name;}
 static Element request(URL u,String action,String body)throws Exception{
  HttpURLConnection c=(HttpURLConnection)u.openConnection();
  c.setConnectTimeout(2500);c.setReadTimeout(action!=null&&!action.endsWith("#Browse")?3200:7000);c.setInstanceFollowRedirects(false);
  try{
   if(body!=null){
    c.setDoOutput(true);c.setRequestProperty("Content-Type","text/xml; charset=\"utf-8\"");
    c.setRequestProperty("SOAPAction","\""+action+"\"");
    try(OutputStream out=c.getOutputStream()){out.write(body.getBytes("UTF-8"));}
   }
   try(InputStream in=c.getInputStream()){return xml(new String(Artwork.read(in),"UTF-8")).getDocumentElement();}
  }finally{c.disconnect();}
 }
 List<Server> discover()throws Exception{
  Set<String> locations=new LinkedHashSet<>();
  WifiManager wifi=(WifiManager)a.getApplicationContext().getSystemService("wifi");
  WifiManager.MulticastLock lock=wifi==null?null:wifi.createMulticastLock("audio:dlna");
  try(DatagramSocket socket=new DatagramSocket()){
   if(lock!=null)lock.acquire();
   socket.setSoTimeout(450);
   for(String st:new String[]{"device:MediaServer:1","service:ContentDirectory:1"}){
    byte[] b=("M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: urn:schemas-upnp-org:"+st+"\r\n\r\n").getBytes("US-ASCII");
    socket.send(new DatagramPacket(b,b.length,InetAddress.getByName("239.255.255.250"),1900));
   }
   long until=android.os.SystemClock.elapsedRealtime()+3200;
   while(android.os.SystemClock.elapsedRealtime()<until&&locations.size()<16){
    DatagramPacket p=new DatagramPacket(new byte[8192],8192);
    try{socket.receive(p);}catch(SocketTimeoutException timeout){continue;}
    for(String line:new String(p.getData(),0,p.getLength(),"UTF-8").split("\n")){
     if(line.regionMatches(true,0,"location:",0,9))try{
      URL u=new URL(line.substring(9).trim());
      if(u.getHost().equals(p.getAddress().getHostAddress()))locations.add(local(u,u.toString()));
     }catch(Exception ignored){}
    }
   }
  }finally{if(lock!=null&&lock.isHeld())lock.release();}
  List<Server> result=new ArrayList<>();
  for(String loc:locations)try{
   URL origin=new URL(loc);Element root=request(origin,null,null);
   String base=val(root,"URLBase");if(!base.isEmpty())origin=new URL(local(origin,base));
   NodeList services=nodes(root,"service");
   for(int i=0;i<services.getLength();i++){
    Element e=(Element)services.item(i);String type=val(e,"serviceType");
    if(!type.matches("urn:schemas-upnp-org:service:ContentDirectory:[0-9]+"))continue;
    Server s=new Server();s.name=val(root,"friendlyName")+" · "+origin.getHost();
    s.service=type;s.url=new URL(local(origin,val(e,"controlURL")));result.add(s);break;
   }
  }catch(Exception ignored){}
  return result;
 }
 List<Entry> browse(Server s,Entry folder)throws Exception{
  List<Entry> list=new ArrayList<>();
  Set<String> seen=new HashSet<>();
  for(int start=0;start<20000;){
   String body="<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\"><s:Body><u:Browse xmlns:u=\""+s.service+"\"><ObjectID>"+android.text.TextUtils.htmlEncode(folder.id)+"</ObjectID><BrowseFlag>BrowseDirectChildren</BrowseFlag><Filter>*</Filter><StartingIndex>"+start+"</StartingIndex><RequestedCount>100</RequestedCount><SortCriteria/></u:Browse></s:Body></s:Envelope>";
   Element response=request(s.url,s.service+"#Browse",body);
   int n=Integer.parseInt(val(response,"NumberReturned"));if(n<=0)break;
   String result=val(response,"Result");if(!seen.add(UUID.nameUUIDFromBytes(result.getBytes("UTF-8")).toString()))break;
   list.addAll(parse(s.url,result));start+=n;
   String count=val(response,"TotalMatches");
   if(!count.isEmpty()&&Integer.parseInt(count)>0&&start>=Integer.parseInt(count))break;
  }
  Map<String,String> albums=new HashMap<>();
  for(Entry t:list)if(t.uri!=null&&!t.album.isEmpty()&&!t.art.isEmpty())albums.put(t.album,t.art);
  for(Entry t:list)if(t.art.isEmpty())t.art=albums.getOrDefault(t.album,folder.art);
  return list;
 }
 int token;
 void show(Server s,Entry folder,Runnable parent){
  int id=++token;
  AlertDialog wait=new AlertDialog.Builder(a).setTitle("DLNA").setMessage(a.tr("Søger…","Searching…","Suche…"))
    .setNegativeButton(android.R.string.cancel,(d,w)->token++).setOnCancelListener(d->token++).show();
  a.background.execute(()->{
   try{
    List<Server> servers=s==null?discover():null;
    List<Entry> rows=s==null?null:browse(s,folder);
    String[] names=new String[s==null?servers.size():rows.size()];
    for(int i=0;i<names.length;i++)names[i]=s==null?servers.get(i).name:rows.get(i).uri==null?"▸  "+rows.get(i).title:rows.get(i).label();
    a.ui(()->{
     if(token!=id)return;wait.dismiss();
     Runnable again=()->show(s,folder,parent);
     AlertDialog.Builder dialog=new AlertDialog.Builder(a).setTitle(s==null?"DLNA":folder.title)
       .setNegativeButton(android.R.string.cancel,null).setPositiveButton("↻",(d,w)->again.run());
     if(parent!=null)dialog.setNeutralButton("‹",(d,w)->parent.run()).setOnCancelListener(d->parent.run());
     if(names.length==0)dialog.setMessage(s==null?a.tr("Ingen server fundet på netværket","No server found on network","Kein Server gefunden"):a.tr("Ingen musik","No music","Keine Musik"));
     else dialog.setItems(names,(d,w)->{
      if(s==null){Entry root=new Entry();root.id="0";root.title=names[w];show(servers.get(w),root,again);return;}
      Entry pick=rows.get(w);if(pick.uri==null){show(s,pick,again);return;}
      if(a.playback==null)return;
      a.files.clear();a.playback.tracks.clear();
      for(Entry t:rows)if(t.uri!=null){
       if(t==pick)a.index=a.files.size();
       a.files.add(t.uri);a.labels.put(t.uri,t.label());a.playback.tracks.put(t.uri,t);
      }
      a.queueStart=a.index/40*40;a.playFile();a.home();
     });
     dialog.show();
    });
   }catch(Exception e){a.ui(()->{if(token==id){wait.dismiss();a.notice(a.tr("DLNA kunne ikke åbnes","Cannot open DLNA","DLNA nicht verfügbar"));}});}
  });
 }
}
