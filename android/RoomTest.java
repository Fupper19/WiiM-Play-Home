package dk.hduus.homeaudio;
public class RoomTest {
 public static void main(String[] args) {
  assert PlayerTools.decode("42C3B8726B").equals("Børk");
  assert PlayerTools.song("A","B").equals("A — B");
  assert PlayerTools.version("android-1.3-beta10")>PlayerTools.version("android-1.3-beta5");
  assert PlayerTools.version("android-1.3")>PlayerTools.version("android-1.3-beta99");
  assert PlayerTools.version("linux-4.0")==-1;
  assert PlayerTools.move(2,2,1)==1;
  assert PlayerTools.move(2,1,2)==1;
  assert PlayerTools.move(2,3,2)==3;
  assert PlayerTools.seconds(30)==1800;
  assert PlayerTools.seconds(0)==-1;
  assert PlayerTools.matches("123","123","10.0.0.1","10.0.0.2");
  assert !PlayerTools.matches("123","other","10.0.0.1","10.0.0.1");
  assert Room.airName("AABBcc112233@Stue").equals("Stue");
  assert Room.airName("WiiM Mini").equals("WiiM Mini");
  assert Room.airName("Stue@Home").equals("Stue@Home");
  for(String a:new String[]{"192.168.1.1","172.16.0.2","172.31.0.1","10.0.0.3","169.254.1.1"}) assert Room.privateIp(a):a;
  for(String a:new String[]{"","127.0.0.1","172.32.0.1","192.168.2.256","10.0.0.01","10.1.2.3/","example.com","8.8.8.8"}) assert !Room.privateIp(a):a;
  assert Room.join("10.0.0.1","ABC-12").equals("multiroom:JoinGroup:IP=10.0.0.1:uuid=ABC-12");
  assert Room.join("10.0.0.1",null).equals("ConnectMasterAp:JoinGroupMaster:eth10.0.0.1:wifi0.0.0.0");
 }
}
