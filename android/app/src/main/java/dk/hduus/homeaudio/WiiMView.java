// SPDX-License-Identifier: GPL-3.0-or-later
package dk.hduus.homeaudio;

import android.app.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

final class WiiMView {
 final MainActivity a;
 final Dialog screen;
 final ImageView image;
 final TextView room,title,artist,details;
 final Button picker;
 final ExecutorService pool=Executors.newFixedThreadPool(5);
 final Set<String> pending=new HashSet<>();
 final Map<String,State> rooms=new LinkedHashMap<>();
 String pinned="",selected="",artKey="";
 long sequence,refresh;
 int generation;
 boolean closed;
 static class State {
  boolean playing;
  long started;
  String track="",artist="",quality="",url="",station="",source="";
  Map<String,String> members=new LinkedHashMap<>();
 }
 static String value(JSONObject m,String... keys){
  for(String key:keys)for(Iterator<String> it=m.keys();it.hasNext();){
   String k=it.next();
   if(key.equalsIgnoreCase(k.trim())&&!m.isNull(k)){
    String s=m.optString(k,"").trim();
    if(!s.isEmpty()&&!"null".equalsIgnoreCase(s))return s;
   }
  }
  return "";
 }
 static JSONObject metadata(JSONObject data){
  for(java.util.Iterator<String> it=data.keys();it.hasNext();){
   String key=it.next();
   if("metadata".equalsIgnoreCase(key.trim())&&data.optJSONObject(key)!=null)return data.optJSONObject(key);
  }
  return data;
 }
 static String safeArt(String host,String raw){
  String url=raw.trim().replace("&amp;","&");
  if(url.startsWith("/")&&!url.startsWith("//"))url="http://"+host+url;
  try{
   java.net.URL u=new java.net.URL(url);
   if(u.getUserInfo()!=null)return "";
   if("https".equals(u.getProtocol())||("http".equals(u.getProtocol())&&host.equals(u.getHost())))return url;
   if("http".equals(u.getProtocol())&&!Room.privateIp(u.getHost()))return "https:"+url.substring(5);
  }catch(Exception ignored){}
  return "";
 }
 static String channel(JSONObject data){
  String raw=value(data,"stationName","radioName","station","radioStation","icy-name");
  String label=PlayerTools.decode(raw).replaceAll("[\\r\\n\\t]+"," ").trim();
  if(label.isEmpty()||"unknown".equalsIgnoreCase(label)||label.contains("://")||"0".equals(label))return "";
  return label;
 }
 static String cover(JSONObject m){return value(m,"albumArtURL","albumArtURI","artUrl","coverUrl","picurl");}
 static String choose(Map<String,State> map,String pin,String previous){
  Map<String,String> leaders=new HashMap<>();
  for(Map.Entry<String,State> e:map.entrySet())if(e.getValue().playing)
   for(String member:e.getValue().members.keySet())leaders.put(member,e.getKey());
  if(!pin.isEmpty())return leaders.getOrDefault(pin,pin);
  String best="";long newest=-1;
  for(Map.Entry<String,State> e:map.entrySet()){
   State s=e.getValue();
   if(s.playing&&!leaders.containsKey(e.getKey())&&(s.started>newest||s.started==newest&&previous.equals(e.getKey()))){
    newest=s.started;best=e.getKey();
   }
  }
  return best;
 }
 String t(String da,String en,String de){return a.tr(da,en,de);}
 WiiMView(MainActivity host){
  a=host;
  screen=new Dialog(a,android.R.style.Theme_Material_NoActionBar_Fullscreen);
  boolean wide=a.getResources().getConfiguration().screenWidthDp>=a.getResources().getConfiguration().screenHeightDp;
  LinearLayout root=wide?a.row():a.column();root.setBackgroundColor(Color.rgb(8,19,29));root.setGravity(Gravity.CENTER_VERTICAL);
  int pad=a.dp(wide?12:18);root.setPadding(pad,pad,pad,pad);
  image=new ImageView(a);image.setScaleType(ImageView.ScaleType.FIT_CENTER);
  root.addView(image,wide?new LinearLayout.LayoutParams(0,-1,42):new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout info=a.column();info.setGravity(Gravity.CENTER_VERTICAL);info.setPadding(wide?pad:0,wide?0:pad,0,0);
  ScrollView scroll=new ScrollView(a);scroll.setFillViewport(true);scroll.addView(info);
  root.addView(scroll,wide?new LinearLayout.LayoutParams(0,-1,58):new LinearLayout.LayoutParams(-1,0,1));
  room=a.text("",16,a.mint);title=a.text("",wide?25:28,Color.WHITE);title.setTypeface(null,1);
  artist=a.text("",22,Color.WHITE);details=a.text("",15,Color.LTGRAY);
  for(TextView v:new TextView[]{room,title,artist,details}){
   v.setMaxLines(v==title||v==room?2:1);v.setEllipsize(android.text.TextUtils.TruncateAt.END);info.addView(v);
  }
  picker=a.button("",this::pick);info.addView(picker);
  info.addView(a.button(t("Søg efter WiiM","Scan for WiiM","WiiM suchen"),()->a.scan(false)));
  info.addView(a.button(t("Luk","Close","Schließen"),screen::dismiss));
  pinned=a.prefs.getString("viewRoom16","");
  screen.setContentView(root);
  screen.setOnDismissListener(d->{closed=true;a.wiiMView=null;if(a.playback!=null){a.playback.unfollow();if(MainActivity.privateIp(a.ip)&&!a.streaming())a.refreshArt();}a.handler.removeCallbacks(tick);pool.shutdownNow();generation++;});
  screen.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  screen.show();picker.requestFocus();render();tick.run();
 }
 String name(String ip){return a.names.getOrDefault(ip,ip);}
 Set<String> addresses(){
  Set<String> set=new LinkedHashSet<>(a.devices);
  if(MainActivity.privateIp(a.ip))set.add(a.ip);
  set.removeIf(x->!MainActivity.privateIp(x));return set;
 }
 void pick(){
  List<String> ids=new ArrayList<>(addresses());
  for(State s:rooms.values())for(String id:s.members.keySet())if(!ids.contains(id))ids.add(id);
  ids.add(0,"");
  List<String> labels=new ArrayList<>();labels.add(t("Automatisk","Automatic","Automatisch"));
  for(String id:ids.subList(1,ids.size())){
   State s=rooms.get(choose(rooms,id,selected));
   labels.add((s!=null&&s.playing?"▶  ":"")+a.device(id));
  }
  new AlertDialog.Builder(a).setSingleChoiceItems(labels.toArray(new String[0]),ids.indexOf(pinned),
   (d,i)->{pinned=ids.get(i);a.prefs.edit().putString("viewRoom16",pinned).apply();d.dismiss();render();}).show();
 }
 JSONObject read(String id,String cmd)throws Exception{
  return new JSONObject(a.request(id,a.schemes.getOrDefault(id,"https"),cmd));
 }
 State fetch(String id){
  State s=new State();
  try{
   JSONObject j=read(id,"getPlayerStatus");
   String status=value(j,"status");
   s.playing="play".equalsIgnoreCase(status)||"playing".equalsIgnoreCase(status);
   if(!s.playing)return s;
   s.source=Speaker.source(j.optString("mode"));
   JSONObject m=null;
   try{JSONObject data=read(id,"getMetaInfo");m=metadata(data);}catch(Exception ignored){}
   if(m==null)m=new JSONObject();
   s.track=PlayerTools.decode(value(m,"title"));
   if(s.track.isEmpty())s.track=PlayerTools.decode(value(j,"title"));
   s.artist=PlayerTools.decode(value(m,"artist"));
   if(s.artist.isEmpty())s.artist=PlayerTools.decode(value(j,"artist"));
   s.station=channel(m);
   if(s.station.isEmpty())s.station=channel(j);
   s.url=cover(m);if(s.url.isEmpty())s.url=cover(j);
   s.quality=a.quality(m);if(s.quality.isEmpty())s.quality=a.quality(j);
   String bits=value(m,"bitDepth");if(bits.matches("[1-9][0-9]?"))s.quality+="  "+bits+" bit";
   if(s.artist.isEmpty()){
    String[] p=Artwork.parse(s.station,s.track).split(" — ",2);
    if(p.length==2){s.artist=p[0];s.track=p[1];}
   }
   JSONArray list=read(id,"multiroom:getSlaveList").optJSONArray("slave_list");
   if(list!=null)for(int i=0;i<list.length();i++){
    JSONObject member=list.getJSONObject(i);String ip=member.optString("ip");
    if(MainActivity.privateIp(ip)&&!id.equals(ip))s.members.put(ip,member.optString("name",ip));
   }
  }catch(Exception ignored){}
  return s;
 }
 final Runnable tick=new Runnable(){
  public void run(){
   if(closed)return;
   if(a.foregroundUI||((android.app.KeyguardManager)a.getSystemService(android.content.Context.KEYGUARD_SERVICE)).isKeyguardLocked()){
    long round=++sequence;
    Set<String> ids=addresses();
    rooms.keySet().retainAll(ids);
    for(String id:ids)if(pending.add(id))pool.execute(()->{
     State fresh=fetch(id);
     a.ui(()->{
      if(closed)return;
      pending.remove(id);
      State old=rooms.get(id);
      fresh.started=old!=null&&old.playing?old.started:round;
      rooms.put(id,fresh);a.names.putAll(fresh.members);render();
     });
    });
    render();
   }
   a.handler.postDelayed(this,a.foregroundUI?2200:5500);
  }
 };
 void render(){
  selected=choose(rooms,pinned,selected);
  State s=rooms.get(selected);
  picker.setText(t("Vælg rum","Choose room","Raum wählen")+"   ·   "+(pinned.isEmpty()?t("Automatisk","Automatic","Automatisch"):name(pinned)));
  if(s==null||!s.playing){
   if(a.playback!=null)a.playback.unfollow();
   room.setText(pinned.isEmpty()?"WiiM":name(pinned));
   title.setText(t("Venter på musik","Waiting for music","Warte auf Musik"));
   artist.setText("");details.setText(t("Fundet","Found","Gefunden")+"  ·  "+addresses().size());
   if(!artKey.equals("idle")){generation++;artKey="idle";image.setImageResource(R.drawable.logo);}
   return;
  }
  room.setText(name(selected)+(s.members.isEmpty()?"":"  +  "+String.join("  +  ",s.members.values())));
  final String station=s.station.isEmpty()?a.stationFor(selected,s.track):s.station;
  boolean sameOutput=selected.equals(a.ip)||s.members.containsKey(a.ip);
  String fallback=sameOutput?a.pictures.last:"";
  String[] pair=fallback.split(" — ",2);
  boolean useSong=pair.length==2&&(s.track.isEmpty()||s.track.equals(station));
  String shown=useSong?pair[1]:s.track;
  String performer=useSong?pair[0]:s.artist;
  title.setText(shown.isEmpty()?(station.isEmpty()?t("Afspiller","Playing","Wiedergabe"):station):shown);
  artist.setText(performer);details.setText((s.source+"   "+s.quality).trim());
  String key=selected+"\n"+shown+"\n"+performer+"\n"+s.url+"\n"+station;
  if(a.playback!=null&&!key.equals(artKey)&&!a.playback.hasLocal()&&!a.playback.remote())a.playback.clearImage();
  if(a.playback!=null)a.playback.follow(selected,a.schemes.getOrDefault(selected,"https"),title.getText().toString(),performer.isEmpty()?name(selected):performer,true,null,station);
  if(key.equals(artKey)&&android.os.SystemClock.elapsedRealtime()<refresh)return;
  artKey=key;refresh=Long.MAX_VALUE;int ticket=++generation;
  int logo=a.logoFor(station);if(logo==0)logo=a.logoFor(s.track);
  image.setImageResource(logo==0?R.drawable.logo:logo);
  if(!a.pictures.enabled())return;
  String host=selected;
  boolean radio=!station.isEmpty();
  a.background.execute(()->{
   Bitmap result=Artwork.resolve(PlayerTools.song(performer,shown),safeArt(host,s.url),radio);
   a.ui(()->{if(!closed&&ticket==generation){
    if(result!=null){image.setImageBitmap(result);if(a.playback!=null)a.playback.follow(host,a.schemes.getOrDefault(host,"https"),title.getText().toString(),performer.isEmpty()?name(host):performer,true,result,station);}else refresh=android.os.SystemClock.elapsedRealtime()+60000;
   }});
  });
 }
}
