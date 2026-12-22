package dk.hduus.homeaudio;
final class Room {
 static boolean renderer(String response){
  String r=response.toLowerCase(java.util.Locale.ROOT);
  return r.startsWith("http/1.")&&(r.contains("mediarenderer")||r.contains("wiim")||
    r.contains("linkplay")||r.contains(":avtransport:")||r.contains("muzo"));
 }
 static boolean compatible(String model,String uuid,boolean firmware,boolean named,boolean project){
  String m=model.toLowerCase(java.util.Locale.ROOT);
  boolean branded=m.contains("wiim")||m.contains("linkplay")||m.contains("muzo");
  return branded&&(!uuid.isEmpty()||firmware||project)||
    !uuid.isEmpty()&&firmware&&named&&project;
 }
 static String airName(String name){return name==null?"AirPlay":name.replaceFirst("^[0-9A-Fa-f]{12}@","");}
 static boolean privateIp(String a){if(a==null||!a.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}"))return false;String[] s=a.split("\\.");int[] n=new int[4];for(int i=0;i<4;i++){if(s[i].length()>1&&s[i].startsWith("0"))return false;n[i]=Integer.parseInt(s[i]);if(n[i]>255)return false;}return n[0]==10||(n[0]==192&&n[1]==168)||(n[0]==172&&n[1]>=16&&n[1]<=31)||(n[0]==169&&n[1]==254);}
 static String join(String leader,String uuid){
  if(!privateIp(leader))throw new IllegalArgumentException();
  if(uuid!=null&&uuid.matches("[A-Za-z0-9_-]{1,128}"))
   return "multiroom:JoinGroup:IP="+leader+":uuid="+uuid;
  return "ConnectMasterAp:JoinGroupMaster:eth"+leader+":wifi0.0.0.0";
 }
}
