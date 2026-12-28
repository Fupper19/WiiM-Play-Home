// SPDX-License-Identifier: GPL-3.0-or-later
package dk.hduus.homeaudio;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** A single read-only URL restricted to one player and one track. */
final class TrackServer implements Closeable {
 interface Source { InputStream open() throws IOException; }
 private final ServerSocket server;
 private final InetAddress peer;
 private final Source source;
 private final long size;
 private final String path, mime;
 private final Set<Socket> clients=ConcurrentHashMap.newKeySet();
 private final ExecutorService pool=Executors.newFixedThreadPool(4);
 volatile boolean downloaded;

 TrackServer(InetAddress local, InetAddress peer, Source source, long size, String type, String name) throws IOException {
  this.peer=peer; this.source=source; this.size=size;
  mime="image/jpeg".equals(type)?type:type!=null&&type.matches("audio/[a-zA-Z0-9.+_-]+")?type:"application/octet-stream";
  String suffix=name.substring(name.lastIndexOf('.')+1);
  path="/"+UUID.randomUUID()+(suffix.matches("[A-Za-z0-9]{1,6}")?"."+suffix:"");
  server=new ServerSocket(0,4,local);
  pool.execute(this::accept);
 }
 String url(){return "http://"+server.getInetAddress().getHostAddress()+":"+server.getLocalPort()+path;}
 private void accept(){
  try{
   while(!server.isClosed()){
    Socket s=server.accept();
    if(!peer.equals(s.getInetAddress())||clients.size()>=3){s.close();continue;}
    clients.add(s);
    if(server.isClosed()){s.close();break;}
    pool.execute(()->{
     try(Socket client=s){serve(client);}
     catch(IOException|RuntimeException ignored){}
     finally{clients.remove(s);}
    });
   }
  }catch(IOException|RejectedExecutionException ignored){}finally{close();}
 }
 private static void reply(OutputStream out,String header)throws IOException{
  out.write(("HTTP/1.1 "+header+"\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
 }
 private void serve(Socket client)throws IOException{
  client.setSoTimeout(7000);
  InputStream input=new BufferedInputStream(client.getInputStream());
  OutputStream out=client.getOutputStream();
  StringBuilder header=new StringBuilder();
  while(header.length()<8192){
   int b=input.read();if(b<0)return;
   header.append((char)b);
   if(b==10&&header.length()>=4&&header.substring(header.length()-4).equals("\r\n\r\n"))break;
  }
  String[] lines=header.toString().split("\r\n");
  String[] req=lines[0].split(" ");
  if(req.length!=3||!req[1].equals(path)){
   reply(out,"404 Not Found");return;
  }
  if(req[0].equals("OPTIONS")){
   reply(out,"204 No Content\r\nAccess-Control-Allow-Origin: *\r\nAccess-Control-Allow-Methods: GET, HEAD, OPTIONS\r\nAccess-Control-Allow-Headers: Range, Content-Type");return;
  }
  if(!req[0].equals("HEAD")&&!req[0].equals("GET")){reply(out,"405 Method Not Allowed");return;}
  boolean jpeg="image/jpeg".equals(mime);
  long size=this.size;
  if(jpeg){
   // The JPEG source is a cached byte array, including for HEAD and range requests.
   try(InputStream image=source.open()){
    if(image==null){reply(out,"503 Service Unavailable\r\nRetry-After: 6\r\nCache-Control: no-store");return;}
    size=image.available();
   }
  }
  long start=0,end=size-1;
  boolean partial=false;
  for(String line:lines)if(size>=0&&line.regionMatches(true,0,"Range:",0,6)){
   try{
    String range=line.substring(6).trim();
    if(!range.matches("bytes=[0-9]*-[0-9]*"))throw new NumberFormatException();
    String[] pair=range.substring(6).split("-",2);
    if(pair[0].isEmpty())start=Math.max(0,size-Long.parseLong(pair[1]));
    else{
     start=Long.parseLong(pair[0]);
     if(!pair[1].isEmpty())end=Math.min(end,Long.parseLong(pair[1]));
    }
    if(start>end)throw new NumberFormatException();
    partial=true;
   }catch(NumberFormatException e){reply(out,"416 Range Not Satisfiable\r\nContent-Range: bytes */"+size);return;}
  }
  long left=size<0?Long.MAX_VALUE:end-start+1;
  String response=(partial?"206 Partial Content":"200 OK")+"\r\nContent-Type: "+mime+"\r\nAccess-Control-Allow-Origin: *";
  if(jpeg)response+="\r\nCache-Control: private, max-age=300\r\ntransferMode.dlna.org: Interactive\r\nAccess-Control-Expose-Headers: Content-Length, Content-Range, Accept-Ranges";
  else response+="\r\ntransferMode.dlna.org: Streaming\r\ncontentFeatures.dlna.org: DLNA.ORG_OP=01;DLNA.ORG_CI=0";
  if(size>=0)response+="\r\nAccept-Ranges: bytes\r\nContent-Length: "+left;
  if(partial)response+="\r\nContent-Range: bytes "+start+"-"+end+"/"+size;
  if(req[0].equals("HEAD")){reply(out,response);return;}
  try(InputStream file=source.open()){
   if(file==null){reply(out,"404 Not Found");return;}
   while(start>0){
    long n=file.skip(start);
    if(n==0){if(file.read()<0)return;n=1;}
    start-=n;
   }
   reply(out,response);
   byte[] buffer=new byte[65536];
   while(left>0){
    int n=file.read(buffer,0,(int)Math.min(buffer.length,left));
    if(n<0)break;
    out.write(buffer,0,n);left-=n;
   }
   if(size<0||(left==0&&end==size-1))downloaded=true;
  }
 }
 public void close(){
  try{server.close();}catch(IOException ignored){}
  for(Socket s:clients)try{s.close();}catch(IOException ignored){}
  pool.shutdownNow();
 }
}
