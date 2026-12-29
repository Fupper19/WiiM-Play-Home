package dk.hduus.homeaudio;
import java.net.*;
import java.util.*;
import java.nio.file.*;
import java.io.*;
public class AirReceiver {
 native long openNative(byte[] id,String file);
 native void closeNative(long handle);
 native void playSample(long handle,byte[] buf);
 int port;byte[] audio;Map<String,String> a,b;
 void onEvent(int kind,byte[] bytes,float n){
  if(kind==8){a=AirData.txt(bytes);port=(int)n;}
  if(kind==9)b=AirData.txt(bytes);
  if(kind==1)audio=bytes;
 }
 public static void main(String[] args)throws Exception{
  System.loadLibrary("hapair");
  for(int i=0;i<2;i++){
   AirReceiver receiver=new AirReceiver();
   long id=receiver.openNative(new byte[]{2,1,2,3,4,5},"test-device.pem");
   assert id!=0&&receiver.port>0;
   assert receiver.a.get("sr").equals("44100")&&receiver.a.get("pk").equals(receiver.b.get("pk"));
   receiver.playSample(id,Files.readAllBytes(Path.of("sample.alac")));
   assert receiver.audio!=null;
   assert Arrays.equals(receiver.audio,Files.readAllBytes(Path.of("expected.pcm")));
   System.out.println("ALAC to PCM verified: "+receiver.audio.length+" bytes");
   try(Socket socket=new Socket("127.0.0.1",receiver.port)){
    socket.setSoTimeout(3500);
    socket.getOutputStream().write("OPTIONS * RTSP/1.0\r\nCSeq: 1\r\nUser-Agent: ReceiverTest/1\r\n\r\n".getBytes());
    String first=new BufferedReader(new InputStreamReader(socket.getInputStream())).readLine();
    System.out.println(first);
    assert first.contains("200");
   }
   receiver.closeNative(id);
   System.out.println("Receiver and shutdown OK");
  }
 }
}
