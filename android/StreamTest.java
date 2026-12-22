package dk.hduus.homeaudio;
import java.io.*;
import java.net.*;
public class StreamTest {
 public static void main(String[] args)throws Exception{
  InetAddress local=InetAddress.getByName("127.0.0.1");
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
