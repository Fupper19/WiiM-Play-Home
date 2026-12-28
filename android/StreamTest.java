package dk.hduus.homeaudio;
import java.io.*;
import java.net.*;
public class StreamTest {
 public static void main(String[] args)throws Exception{
  InetAddress local=InetAddress.getByName("127.0.0.1");
  byte[] image={(byte)255,(byte)216,1,2,(byte)255,(byte)217};
  try(TrackServer pic=new TrackServer(local,local,()->new ByteArrayInputStream(image),-1,"image/jpeg","cover.jpg")){
   HttpURLConnection meta=open(pic.url());meta.setRequestMethod("HEAD");
   assert "image/jpeg".equals(meta.getContentType());
   assert meta.getContentLength()==image.length;
   assert java.util.Arrays.equals(image,open(pic.url()).getInputStream().readAllBytes());
   HttpURLConnection part=open(pic.url());part.setRequestProperty("Range","bytes=1-3");
   assert part.getResponseCode()==206;
   assert java.util.Arrays.equals(java.util.Arrays.copyOfRange(image,1,4),part.getInputStream().readAllBytes());
   HttpURLConnection cors=open(pic.url());cors.setRequestMethod("OPTIONS");assert cors.getResponseCode()==204;
   assert open(pic.url()+"invalid").getResponseCode()==404;
  }
  java.util.concurrent.atomic.AtomicBoolean ready=new java.util.concurrent.atomic.AtomicBoolean();
  try(TrackServer pic=new TrackServer(local,local,()->ready.get()?new ByteArrayInputStream(image):null,-1,"image/jpeg","cover.jpg")){
   HttpURLConnection pending=open(pic.url());
   assert pending.getResponseCode()==503;
   assert "no-store".equals(pending.getHeaderField("Cache-Control"));
   ready.set(true);
   assert java.util.Arrays.equals(image,open(pic.url()).getInputStream().readAllBytes());
  }
  try(TrackServer server=new TrackServer(local,local,()->new ByteArrayInputStream("abcdef".getBytes()),6,"audio/mpeg","sample.mp3")){
   String url=server.url();
   assert url.endsWith(".mp3");
   HttpURLConnection head=open(url);
   head.setRequestMethod("HEAD");
   assert head.getResponseCode()==200&&head.getContentLength()==6;
   assert open(url+"x").getResponseCode()==404;
   HttpURLConnection part=open(url);
   part.setRequestProperty("Range","bytes=1-3");
   assert part.getResponseCode()==206;
   assert new String(part.getInputStream().readAllBytes()).equals("bcd");
   HttpURLConnection invalid=open(url);
   invalid.setRequestProperty("Range","bytes=7-");
   assert invalid.getResponseCode()==416;
   assert new String(open(url).getInputStream().readAllBytes()).equals("abcdef");
  }
 }
 static HttpURLConnection open(String url)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
  c.setReadTimeout(3000);return c;
 }
}
