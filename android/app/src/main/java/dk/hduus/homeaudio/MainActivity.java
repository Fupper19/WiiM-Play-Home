// SPDX-License-Identifier: GPL-3.0-or-later
package dk.hduus.homeaudio;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.Color;
import android.media.*;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.*;
import org.json.JSONObject;

public class MainActivity extends Activity {
 int mint=Color.rgb(85,230,198), bg=Color.rgb(9,14,17);
 final ExecutorService worker=Executors.newSingleThreadExecutor();
 final Handler handler=new Handler(Looper.getMainLooper());
 final ArrayList<String[]> stations=new ArrayList<>();
 final ArrayList<Uri> files=new ArrayList<>();
 final ArrayList<String> devices=new ArrayList<>();
 final Map<String,String> schemes=new ConcurrentHashMap<>();
 LinearLayout root, list; TextView status, title, output; EditText query; AudioManager audio; int lastPhoneVolume=-1; android.content.SharedPreferences prefs; final Set<String> favorites=new HashSet<>(); boolean favoritesOnly=false; String country=""; boolean repeat=false,shuffle=false; int remoteVolume=-1; String recentStation="";
 PlaybackService playback; boolean bound=false; Uri pendingAudio; String pendingTitle; String ip="", current=""; int index=-1; boolean disposed=false;
 int panel=Color.rgb(21,32,35), muted=Color.rgb(170,190,190);
 TextView cover, mini, volumeLabel; ImageView artImage; LinearLayout body; ScrollView scroll; View wave; String page="home"; boolean playing=false, remotePoll=false;
 int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
 android.graphics.drawable.GradientDrawable shape(int color,int radius){android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setPadding(dp(6),dp(5),dp(6),dp(5));return t;}
 Button button(String s,Runnable action){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(13);b.setTextColor(mint);b.setBackground(shape(panel,14));b.setMinHeight(dp(44));b.setMinimumHeight(0);b.setMinimumWidth(0);b.setPadding(dp(5),dp(4),dp(5),dp(4));b.setOnClickListener(v->action.run());return b;}
 LinearLayout row(){LinearLayout r=new LinearLayout(this);r.setOrientation(0);r.setGravity(Gravity.CENTER_VERTICAL);return r;}
 LinearLayout column(){LinearLayout r=new LinearLayout(this);r.setOrientation(1);return r;}
 void weighted(LinearLayout r,View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(48),1);p.setMargins(dp(3),dp(3),dp(3),dp(3));r.addView(v,p);}
 void report(String s){if(!disposed){status.setText(s);}}
 void ui(Runnable r){runOnUiThread(()->{if(!disposed)r.run();});}
 void active(boolean yes){playing=yes;if(wave!=null)wave.invalidate();if(mini!=null)mini.setText((yes?"▶  ":"Ⅱ  ")+title.getText());}
 int logoFor(String name){switch(name){case "DR P1":return R.drawable.drp1;
case "DR P2":return R.drawable.drp2;
case "DR P3":return R.drawable.drp3;
case "DR P4 Syd":return R.drawable.drp4;
case "DR P4 København":return R.drawable.drp4;
case "DR P5":return R.drawable.drp5;
case "DR P6 Beat":return R.drawable.drp6;
case "DR P8 Jazz":return R.drawable.drp8;
case "RADIO IIII":return R.drawable.radioiiii;
case "Radio Als":return R.drawable.radioals;
case "NOVA":return R.drawable.nova;
case "Radio 100":return R.drawable.radio100;
case "Radio Soft":return R.drawable.radiosoft;
case "Pop FM":return R.drawable.popfm;
case "myROCK":return R.drawable.myrock;
case "Classic Rock":return R.drawable.classicrock;
case "Classic FM":return R.drawable.classicfm;
case "Skala FM":return R.drawable.skalafm;
case "Julekanalen":return R.drawable.julekanalen;
case "SR P1":return R.drawable.p1;
case "SR P2":return R.drawable.p2;
case "SR P3":return R.drawable.p3;
case "SR P4 Göteborg":return R.drawable.p4gteborg;
case "SR P4 Plus":return R.drawable.p4plus;
case "SR P3 Din gata":return R.drawable.p3dingata;
case "NRK Nyheter":return R.drawable.nrknyheter;
case "NRK P1 Sogn og Fjordane":return R.drawable.nrkp1;
case "Deutschlandfunk":return R.drawable.deutschlandfunk;
case "1LIVE":return R.drawable.wdr1live;
case "WDR 3":return R.drawable.wdr3;
case "WDR 4":return R.drawable.wdr4;
case "WDR 5":return R.drawable.wdr5;
case "COSMO":return R.drawable.cosmo;
case "Radio Caroline":return R.drawable.radiocaroline;
case "France Inter":return R.drawable.franceinter;
case "franceinfo":return R.drawable.franceinfo;
case "France Musique":return R.drawable.francemusique;
case "France Culture":return R.drawable.franceculture;
case "FIP":return R.drawable.fip;
case "Mouv'":return R.drawable.mouv;
case "NPO Radio 1":return R.drawable.nporadio1;
case "NPO Radio 2":return R.drawable.nporadio2;
case "Radio Swiss Pop":return R.drawable.radioswisspop;
case "Radio Swiss Jazz":return R.drawable.radioswissjazz;
case "Radio Swiss Classic":return R.drawable.radioswissclassic;
case "SomaFM Groove Salad":return R.drawable.somagroovesalad;
case "SomaFM Drone Zone":return R.drawable.somadronezone;
case "SomaFM Secret Agent":return R.drawable.somasecretagent;
case "SomaFM Groove Salad Classic":return R.drawable.somagsclassic;
case "SomaFM Space Station":return R.drawable.somaspacestation;
case "SomaFM Lush":return R.drawable.somalush;
default:return 0;}}
 void refreshArt(){if(cover!=null){cover.setText(current.isEmpty()?"♫":current);cover.setVisibility(View.VISIBLE);}if(artImage!=null){artImage.setImageDrawable(null);artImage.setVisibility(View.GONE);artImage.setBackground(null);artImage.setPadding(0,0,0,0);
 int id=logoFor(current);
 if(id!=0){artImage.setBackground(shape(0xffffffff,24));artImage.setScaleType(ImageView.ScaleType.FIT_CENTER);artImage.setPadding(dp(16),dp(16),dp(16),dp(16));artImage.setImageResource(id);artImage.setVisibility(View.VISIBLE);cover.setVisibility(View.GONE);}}if(mini!=null)mini.setText((playing?"▶  ":"Ⅱ  ")+title.getText());}
 void about(){new AlertDialog.Builder(this).setTitle("Home Audio Player 1.3 Beta 4").setMessage("unofficial controller for wiim devices\n\n"+tr("Udviklet af HDUUS i samarbejde med ChatGPT","Developed by HDUUS with ChatGPT","Entwickelt von HDUUS mit ChatGPT")+"\nGPL v3+").setPositiveButton("OK",null).show();}
 @Override public void onCreate(Bundle b){super.onCreate(b);
  audio=(AudioManager)getSystemService(AUDIO_SERVICE);setVolumeControlStream(AudioManager.STREAM_MUSIC);
  prefs=getSharedPreferences("audio_settings",MODE_PRIVATE);appearance();country=tr("Alle lande","All countries","Alle Länder");favorites.addAll(prefs.getStringSet("favorites",Collections.emptySet()));repeat=prefs.getBoolean("repeat",false);shuffle=prefs.getBoolean("shuffle",false);recentStation=prefs.getString("recent","");
  getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
  root=column();int edge=Math.max(dp(12),(getResources().getDisplayMetrics().widthPixels-dp(900))/2);root.setPadding(edge,dp(8),edge,dp(6));root.setBackgroundColor(bg);setContentView(root);
  LinearLayout header=row();ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.logo);header.addView(logo,new LinearLayout.LayoutParams(dp(54),dp(54)));LinearLayout brand=column();brand.addView(text("Home Audio Player",22,mint));brand.addView(text("unofficial controller for wiim devices",11,muted));header.addView(brand,new LinearLayout.LayoutParams(0,-2,1));root.addView(header);
  output=text(tr("Lydudgang: Denne telefon","Output: This phone","Ausgabe: Dieses Telefon"),14,mint);output.setBackground(shape(panel,12));output.setOnClickListener(v->outputs());root.addView(output,new LinearLayout.LayoutParams(-1,dp(40)));
  scroll=new ScrollView(this);scroll.setFillViewport(true);body=column();scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  title=text(tr("Vælg musik eller radio","Choose music or radio","Musik oder Radio wählen"),23,ink);title.setGravity(Gravity.CENTER);title.setTypeface(null,1);
  status=text(tr("Klar","Ready","Bereit"),13,mint);status.setGravity(Gravity.CENTER);
  cover=text("♫",32,mint);cover.setGravity(Gravity.CENTER);cover.setTypeface(null,1);cover.setBackground(shape(tile,24));
  artImage=new ImageView(this);artImage.setScaleType(ImageView.ScaleType.CENTER_CROP);artImage.setVisibility(View.GONE);
  wave=new View(this){final android.graphics.Paint p=new android.graphics.Paint(3);protected void onDraw(android.graphics.Canvas canvas){super.onDraw(canvas);float w=getWidth()/35f,mid=getHeight()/2f;long now=SystemClock.uptimeMillis();p.setColor(mint);for(int i=0;i<35;i++){float h=playing?(float)(getHeight()*(.12+.78*Math.abs(Math.sin(now/210.0+i*.63)))*(.4+.6*Math.sin(Math.PI*(i+1)/36))):dp(3);canvas.drawRoundRect(i*w+w*.19f,mid-h/2,i*w+w*.81f,mid+h/2,dp(3),dp(3),p);}if(playing)postInvalidateDelayed(55);}};
  volumeLabel=text(tr("Telefonens lydstyrke","Phone volume","Telefonlautstärke"),15,mint);volumeLabel.setGravity(Gravity.CENTER);volumeLabel.setBackground(shape(panel,12));updateVolume();handler.post(volumeTick);
  mini=text("Ⅱ  "+tr("Vælg musik eller radio","Choose music or radio","Musik oder Radio wählen"),14,mint);mini.setSingleLine(true);mini.setEllipsize(android.text.TextUtils.TruncateAt.END);mini.setOnClickListener(v->home());LinearLayout miniRow=row();miniRow.setBackground(shape(panel,14));miniRow.addView(mini,new LinearLayout.LayoutParams(0,dp(46),1));miniRow.addView(button("▶ / Ⅱ",this::toggle),new LinearLayout.LayoutParams(dp(72),dp(44)));root.addView(miniRow);
  LinearLayout nav=row();weighted(nav,button(tr("⌂\nHjem","⌂\nHome","⌂\nStart"),this::home));weighted(nav,button("◉\nRadio",this::radio));weighted(nav,button(tr("♫\nMusik","♫\nMusic","♫\nMusik"),this::music));weighted(nav,button(tr("⚙\nIndstil.","⚙\nSettings","⚙\nOptionen"),this::settings));root.addView(nav);
  query=new EditText(this);query.setSingleLine();query.setHint(tr("Søg radio","Search radio","Sender suchen"));query.setTextColor(ink);query.setHintTextColor(muted);list=column();
  try(BufferedReader r=new BufferedReader(new InputStreamReader(getAssets().open("radio.txt"),"UTF-8"))){String line;while((line=r.readLine())!=null){String[] a=line.split("\\|",2);if(a.length==2)stations.add(a);}}catch(Exception e){report(e.toString());}
  query.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){showRadio();}public void afterTextChanged(android.text.Editable e){}});
  if(b!=null){
   ip=b.getString("ip","");devices.addAll(b.getStringArrayList("devices"));current=b.getString("track","");
   files.addAll(b.<Uri>getParcelableArrayList("files"));
   if(!ip.isEmpty()){output.setText(tr("Lydudgang: WiiM ","Output: WiiM ","Ausgabe: WiiM ")+ip);schemes.put(ip,b.getString("scheme","https"));if(!current.isEmpty())title.setText(current);refreshArt();}
  }
  scan(false);home();if(b!=null&&"settings".equals(b.getString("page")))settings();bindService(new Intent(this,PlaybackService.class),connection,Context.BIND_AUTO_CREATE);handler.postDelayed(poll,2500);
 }
 void attach(LinearLayout target,View v,LinearLayout.LayoutParams p){if(v.getParent() instanceof android.view.ViewGroup)((android.view.ViewGroup)v.getParent()).removeView(v);target.addView(v,p);}
 void reset(String p){page=p;body.removeAllViews();scroll.scrollTo(0,0);}
 void home(){reset("home");body.addView(text(tr("NU AFSPILLES","NOW PLAYING","AKTUELLE WIEDERGABE"),13,muted));eqButton=button(eqLabel(),this::profiles);body.addView(eqButton,new LinearLayout.LayoutParams(-1,dp(48)));FrameLayout artwork=new FrameLayout(this);int size=Math.min(dp(265),getResources().getDisplayMetrics().widthPixels-dp(48));if(cover.getParent() instanceof android.view.ViewGroup)((android.view.ViewGroup)cover.getParent()).removeView(cover);if(artImage.getParent() instanceof android.view.ViewGroup)((android.view.ViewGroup)artImage.getParent()).removeView(artImage);artwork.addView(cover,new FrameLayout.LayoutParams(-1,-1));artwork.addView(artImage,new FrameLayout.LayoutParams(-1,-1));LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(size,size);ap.gravity=Gravity.CENTER;LinearLayout deck=body;
 if(getResources().getConfiguration().screenWidthDp>=640){
  LinearLayout split=row();body.addView(split);split.addView(artwork,ap);deck=column();deck.setPadding(dp(20),0,0,0);split.addView(deck,new LinearLayout.LayoutParams(0,-2,1));
 }else body.addView(artwork,ap);attach(deck,title,new LinearLayout.LayoutParams(-1,-2));attach(deck,status,new LinearLayout.LayoutParams(-1,-2));attach(deck,wave,new LinearLayout.LayoutParams(-1,dp(48)));LinearLayout controls=row();weighted(controls,button("│◀",()->step(-1)));Button play=button("▶ / Ⅱ",this::toggle);play.setBackground(shape(mint,24));play.setTextColor(bg);weighted(controls,play);weighted(controls,button("■",this::stop));weighted(controls,button("▶│",()->step(1)));deck.addView(controls);attach(deck,volumeLabel,new LinearLayout.LayoutParams(-1,dp(48)));if(!recentStation.isEmpty()){for(String[] s:stations)if(s[0].equals(recentStation)){body.addView(button(tr("Senest: ","Recent: ","Zuletzt: ")+s[0],()->playRadio(s)));break;}}}
 void radio(){reset("radio");body.addView(text("Radio",26,ink));LinearLayout filters=row();weighted(filters,button(favoritesOnly?tr("♥ Favoritter","♥ Favorites","♥ Favoriten"):tr("♡ Alle stationer","♡ All stations","♡ Alle Sender"),()->{favoritesOnly=!favoritesOnly;radio();}));weighted(filters,button(country,this::chooseCountry));body.addView(filters);attach(body,query,new LinearLayout.LayoutParams(-1,-2));attach(body,list,new LinearLayout.LayoutParams(-1,-2));showRadio();}
 void showRadio(){list.removeAllViews();String q=query.getText().toString().toLowerCase(Locale.ROOT);for(String[] s:stations)if(s[0].toLowerCase(Locale.ROOT).contains(q)&&(!favoritesOnly||favorites.contains(s[0]))&&(country.equals(tr("Alle lande","All countries","Alle Länder"))||country.equals(stationCountry(s[0])))){LinearLayout line=row();line.setBackground(shape(panel,14));ImageView badge=new ImageView(this);badge.setBackground(shape(0xffffffff,10));badge.setPadding(5,5,5,5);badge.setImageResource(logoFor(s[0]));line.addView(badge,new LinearLayout.LayoutParams(dp(48),dp(48)));line.addView(text(s[0],17,ink),new LinearLayout.LayoutParams(0,-2,1));Button heart=button(favorites.contains(s[0])?"♥":"♡",()->{if(!favorites.add(s[0]))favorites.remove(s[0]);prefs.edit().putStringSet("favorites",new HashSet<>(favorites)).apply();showRadio();});heart.setContentDescription(tr("Favorit: ","Favorite: ","Favorit: ")+s[0]);line.addView(heart,new LinearLayout.LayoutParams(dp(42),dp(44)));line.addView(text("▶",20,mint));line.setPadding(dp(8),dp(6),dp(8),dp(6));line.setOnClickListener(v->{playRadio(s);home();});LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(4),0,dp(4));list.addView(line,lp);}}
 void music(){reset("music");body.addView(text(tr("Musik på telefon","Music on phone","Musik auf dem Telefon"),26,ink));body.addView(text(tr("Vælg lydudgang ovenfor. Hold telefonen på samme netværk som WiiM.","Select output above. Keep your phone on the same network as WiiM.","Ausgabe oben wählen. Telefon und WiiM im selben Netzwerk lassen."),14,muted));body.addView(button(tr("＋  Tilføj musikfiler","＋  Add music files","＋  Musikdateien hinzufügen"),this::pick));LinearLayout opts=row();weighted(opts,button(repeat?tr("Gentag: Til","Repeat: On","Wiederholen: An"):tr("Gentag: Fra","Repeat: Off","Wiederholen: Aus"),()->{repeat=!repeat;if(playback!=null)playback.repeat=repeat;prefs.edit().putBoolean("repeat",repeat).apply();music();}));weighted(opts,button(shuffle?tr("Bland: Til","Shuffle: On","Zufall: An"):tr("Bland: Fra","Shuffle: Off","Zufall: Aus"),()->{shuffle=!shuffle;if(playback!=null)playback.shuffle=shuffle;prefs.edit().putBoolean("shuffle",shuffle).apply();music();}));body.addView(opts);body.addView(button(tr("Gem musikliste","Save playlist","Wiedergabeliste speichern"),this::savePlaylist));body.addView(button(tr("Åbn musikliste","Open playlist","Wiedergabeliste öffnen"),this::loadPlaylist));for(int i=0;i<files.size();i++){final int n=i;body.addView(button(String.valueOf(files.get(i).getLastPathSegment()),()->{index=n;playFile();home();}));}attach(body,status,new LinearLayout.LayoutParams(-1,-2));}
 final Map<String,String> names=new ConcurrentHashMap<>(), ids=new ConcurrentHashMap<>();
 final ExecutorService scanner=Executors.newSingleThreadExecutor();
 boolean scanning,showResults;
 int ink=Color.WHITE, tile=Color.rgb(32,68,60);
 int language,theme;
 String tr(String da,String en,String de){return language==1?en:language==2?de:da;}
 void appearance(){
  language=prefs.getInt("language",0);
  theme=prefs.getInt("theme",0);
  if(theme==1 || (theme==0 && (getResources().getConfiguration().uiMode & 48)!=32)){
   setTheme(android.R.style.Theme_Material_Light_NoActionBar);
   getWindow().getDecorView().setSystemUiVisibility(8192|16);
   bg=0xffeff6f5;panel=0xffffffff;ink=0xff112d30;muted=0xff49656a;mint=0xff006958;tile=0xffd0eee7;
  }
 }
 void option(String key,String label,int value,String[] options){
  body.addView(button(label+"  ·  "+options[value],()->new AlertDialog.Builder(this).setTitle(label)
    .setSingleChoiceItems(options,value,(dialog,i)->{
     dialog.dismiss();prefs.edit().putInt(key,i).apply();recreate();
    }).show()));
 }
 String device(String a){return names.getOrDefault(a,"WiiM")+"  ·  "+a;}
 final Map<String,String> air=new LinkedHashMap<>();
 void outputs(){
  List<String> addresses=new ArrayList<>(devices);
  List<String> choices=new ArrayList<>(Arrays.asList(tr("Denne telefon","This phone","Dieses Telefon"),tr("Find WiiM / AirPlay","Discover WiiM / AirPlay","WiiM / AirPlay suchen"),tr("Indtast IP-adresse","Enter IP address","IP-Adresse eingeben"),tr("Multirum","Multiroom","Multiroom")));
  for(String a:addresses)choices.add(air.containsKey(a)?"AirPlay · "+air.get(a)+" · "+a:device(a));
  for(String a:air.keySet())if(!addresses.contains(a)){
   addresses.add(a);choices.add("AirPlay · "+air.get(a)+" · "+a+"  ?");
  }
  new AlertDialog.Builder(this).setTitle(tr("Vælg lydudgang","Choose output","Audioausgabe wählen")).setItems(choices.toArray(new String[0]),(d,w)->{
   if(w==0)select("");else if(w==1)discover();else if(w==2)manual();else if(w==3)rooms();else {
    String address=addresses.get(w-4);
    if(devices.contains(address))select(address);
    else worker.execute(()->{
     if(probe(address))ui(()->{if(!devices.contains(address))devices.add(address);select(address);});
     else notice(tr("AirPlay fundet, men WiiM-styring svarer ikke","AirPlay found, but WiiM control is unavailable","AirPlay gefunden, aber WiiM-Steuerung nicht verfügbar"));
    });
   }
  }).show();
 }
 void rooms(){
  if(ip.isEmpty()){Toast.makeText(this,tr("Vælg først en WiiM som hovedenhed","Select a WiiM leader first","Zuerst ein WiiM-Hauptgerät wählen"),Toast.LENGTH_LONG).show();outputsForLeader();return;}
  String leader=ip;
  List<String> others=new ArrayList<>(devices);others.remove(leader);
  List<String> labels=new ArrayList<>();
  for(String a:others)labels.add("＋  "+device(a));
  labels.add(tr("Forlad eller opløs gruppe","Leave or dissolve group","Gruppe verlassen oder auflösen"));
  new AlertDialog.Builder(this).setTitle(tr("Multirum · ","Multiroom · ","Multiroom · ")+device(leader)).setItems(labels.toArray(new String[0]),(d,w)->{
   boolean leave=w==others.size();
   String target=leave?leader:others.get(w);
   String cmd=leave?"multiroom:Ungroup":Room.join(leader,ids.get(leader));
   worker.execute(()->{
    try{
     String r=request(target,schemes.getOrDefault(target,"https"),cmd);
     boolean ok=r.equalsIgnoreCase("OK")||r.replace(" ","").contains("\"status\":\"OK\"");
     notice(ok?tr("Gruppekommando accepteret","Group command accepted","Gruppenbefehl akzeptiert"):tr("Gruppekommando afvist","Group command rejected","Gruppenbefehl abgelehnt"));
    }catch(Exception e){notice(tr("WiiM svarer ikke","WiiM not responding","WiiM antwortet nicht"));}
   });
  }).setNeutralButton(tr("Find WiiM","Find WiiM","WiiM suchen"),(d,w)->discover()).show();
 }
 void outputsForLeader(){
  if(devices.isEmpty()){discover();return;}
  String[] addresses=devices.toArray(new String[0]),labels=addresses.clone();
  for(int i=0;i<labels.length;i++)labels[i]=device(addresses[i]);
  new AlertDialog.Builder(this).setTitle(tr("Vælg WiiM","Choose WiiM","WiiM wählen")).setItems(labels,(d,w)->{select(addresses[w]);rooms();}).show();
 }
 void notice(String msg){ui(()->{report(msg);Toast.makeText(this,msg,Toast.LENGTH_LONG).show();});}
 void discoverSSDP(Set<String> candidates,long discoverUntil){
   WifiManager.MulticastLock lock=null;
   try{
    WifiManager wifi=(WifiManager)getApplicationContext().getSystemService(WIFI_SERVICE);
    if(wifi!=null){lock=wifi.createMulticastLock("homeaudio");lock.acquire();}
    try(DatagramSocket socket=new DatagramSocket()){
     socket.setSoTimeout(350);
     for(String type:new String[]{"urn:schemas-upnp-org:device:MediaRenderer:1","ssdp:all"}){
      byte[] q=("M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: "+type+"\r\n\r\n").getBytes("US-ASCII");
      socket.send(new DatagramPacket(q,q.length,InetAddress.getByName("239.255.255.250"),1900));
     }
     long end=discoverUntil;
     while(SystemClock.elapsedRealtime()<end&&candidates.size()<48&&!Thread.currentThread().isInterrupted()){
      try{
       DatagramPacket p=new DatagramPacket(new byte[4096],4096);socket.receive(p);
       String a=p.getAddress().getHostAddress();
       String reply=new String(p.getData(),0,p.getLength(),"US-ASCII").toLowerCase(Locale.ROOT);
       if(privateIp(a)&&(reply.contains("mediarenderer")||reply.contains("wiim")||reply.contains("linkplay")))candidates.add(a);
      }catch(SocketTimeoutException ignored){}
     }
    }
   }catch(Exception ignored){}finally{if(lock!=null&&lock.isHeld())lock.release();}
 }
 void discover(){scan(true);}
 void scan(boolean show){
  showResults|=show;
  if(show)report(tr("Søger på lokalnet...","Searching local network...","Suche im lokalen Netzwerk..."));
  if(scanning)return;
  scanning=true;
  scanner.execute(()->{
   LinkedHashSet<String> candidates=new LinkedHashSet<>();
   Map<String,String> discovered;
   try(AirPlay browser=new AirPlay(getSystemService(android.net.nsd.NsdManager.class))){
    long started=SystemClock.elapsedRealtime();
    discoverSSDP(candidates,started+4500);
    long left=started+4500-SystemClock.elapsedRealtime();
    if(left>0)SystemClock.sleep(left);
    if(Thread.currentThread().isInterrupted())return;
    discovered=browser.collect();
   }
   LinkedHashSet<String> merged=new LinkedHashSet<>(discovered.keySet());
   merged.addAll(candidates);
   ArrayList<String> found=new ArrayList<>();
   ui(()->{air.clear();air.putAll(discovered);
    if(showResults&&!air.isEmpty()){showResults=false;outputs();}
    if(ip.isEmpty()&&!air.isEmpty())output.setText(tr("Denne telefon","This phone","Dieses Telefon")+"  ·  AirPlay  "+air.size()+"  ▾");
   });
   for(String a:merged){
    if(Thread.currentThread().isInterrupted())return;
    if(probe(a)){found.add(a);ui(()->{if(!devices.contains(a))devices.add(a);});}
   }
   ui(()->{
    scanning=false;
    for(String a:found)if(!devices.contains(a))devices.add(a);
    if(ip.isEmpty())output.setText(tr("Lydudgang: Denne telefon","Output: This phone","Ausgabe: Dieses Telefon")+"   ·   WiiM  "+devices.size()+(air.isEmpty()?"":" · AirPlay "+air.size())+"  ▾");
    if(!showResults)return;
    showResults=false;
    if(found.isEmpty()&&air.isEmpty())notice(tr("Ingen WiiM fundet. Prøv IP-adresse.","No WiiM found. Try an IP address.","Kein WiiM gefunden. IP-Adresse eingeben."));else outputs();
   });
  });
 }
 void settings(){reset("settings");body.addView(text(tr("Indstillinger","Settings","Einstellungen"),26,ink));option("language",tr("Sprog","Language","Sprache"),language,new String[]{"Dansk","English","Deutsch"});
 option("theme",tr("Tema","Theme","Design"),theme,new String[]{tr("Automatisk","Automatic","Automatisch"),tr("Lyst","Light","Hell"),tr("Mørkt","Dark","Dunkel")});
 body.addView(button(tr("Multirum","Multiroom","Multiroom"),this::rooms));body.addView(button(tr("Vælg lydudgang","Choose output","Audioausgabe wählen"),this::outputs));body.addView(button(tr("Find WiiM","Find WiiM","WiiM suchen"),this::discover));body.addView(button(tr("IP-adresse","IP address","IP-Adresse"),this::manual));body.addView(button(tr("Søg efter opdateringer","Check for updates","Nach Updates suchen"),()->{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/Fupper19/WiiM-Play-Home/releases")));}));body.addView(button("Equalizer",this::profiles));body.addView(button(tr("Om Home Audio Player","About Home Audio Player","Über Home Audio Player"),this::about));attach(body,status,new LinearLayout.LayoutParams(-1,-2));body.addView(text(tr("Udviklet af HDUUS i samarbejde med ChatGPT","Developed by HDUUS with ChatGPT","Entwickelt von HDUUS mit ChatGPT"),13,muted));}
 final Runnable poll=new Runnable(){public void run(){if(disposed)return;if(!ip.isEmpty()&&!remotePoll){remotePoll=true;String a=ip;worker.execute(()->{try{JSONObject j=new JSONObject(request(a,schemes.getOrDefault(a,"https"),"getPlayerStatus"));String s=j.optString("status","").toLowerCase(Locale.ROOT);ui(()->{if(ip.equals(a)){try{remoteVolume=Integer.parseInt(j.optString("vol","-1"));}catch(Exception ignored){remoteVolume=-1;}updateVolume();active(s.equals("play")||s.equals("playing"));if(playing)report(tr("Afspiller","Playing","Wiedergabe"));else if(s.equals("pause"))report("Pause");else if(s.equals("stop"))report(tr("Stoppet","Stopped","Gestoppt"));}});}catch(Exception e){ui(()->{if(ip.equals(a)){remoteVolume=-1;updateVolume();active(false);report(tr("WiiM svarer ikke","WiiM not responding","WiiM antwortet nicht"));}});}finally{ui(()->remotePoll=false);}});}handler.postDelayed(this,3000);}};
 void select(String addr){release();ip=addr;if(eqButton!=null)eqButton.setText(eqLabel());remoteVolume=-1;lastPhoneVolume=phoneVolume();updateVolume();index=-1;current="";output.setText(addr.isEmpty()?tr("Lydudgang: Denne telefon","Output: This phone","Ausgabe: Dieses Telefon"):tr("Lydudgang: WiiM ","Output: WiiM ","Ausgabe: WiiM ")+addr);title.setText(tr("Vælg musik eller radio","Choose music or radio","Musik oder Radio wählen"));report(tr("Klar","Ready","Bereit"));active(false);refreshArt();}
 void playRadio(String[] s){if(streaming())playback.finish();index=-1;recentStation=s[0];prefs.edit().putString("recent",recentStation).apply();current=s[0];title.setText(current);refreshArt();if(ip.isEmpty())playLocal(Uri.parse(s[1]));else send("setPlayerCmd:play:"+s[1]);}
 void pick(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("audio/*");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);startActivityForResult(i,42);}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request!=42||result!=RESULT_OK||data==null)return;files.clear();if(data.getClipData()!=null){for(int i=0;i<data.getClipData().getItemCount();i++)rememberFile(data.getClipData().getItemAt(i).getUri());}else if(data.getData()!=null)rememberFile(data.getData());if(!files.isEmpty()){index=0;playFile();home();}}
 void playFile(){Uri u=files.get(index);String name=u.getLastPathSegment();try(android.database.Cursor c=getContentResolver().query(u,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())name=c.getString(0);}catch(Exception ignored){}title.setText(name);current=name;refreshArt();try(android.media.MediaMetadataRetriever mm=new android.media.MediaMetadataRetriever()){mm.setDataSource(this,u);byte[] image=mm.getEmbeddedPicture();if(image!=null){android.graphics.BitmapFactory.Options o=new android.graphics.BitmapFactory.Options();o.inJustDecodeBounds=true;android.graphics.BitmapFactory.decodeByteArray(image,0,image.length,o);o.inSampleSize=Math.max(1,Math.max(o.outWidth,o.outHeight)/800);o.inJustDecodeBounds=false;android.graphics.Bitmap bitmap=android.graphics.BitmapFactory.decodeByteArray(image,0,image.length,o);if(bitmap!=null){artImage.setImageBitmap(bitmap);artImage.setVisibility(View.VISIBLE);cover.setVisibility(View.GONE);}}}catch(Exception ignored){}if(ip.isEmpty())playLocal(u);
 else if(playback!=null){
  startService(new Intent(this,PlaybackService.class));
  playback.playOn(ip,schemes.getOrDefault(ip,"https"),files,index,repeat,shuffle);
 }else notice(tr("Prøv igen","Try again","Erneut versuchen"));}
 final ServiceConnection connection=new ServiceConnection(){
 public void onServiceConnected(ComponentName n,IBinder binder){playback=((PlaybackService.LocalBinder)binder).get();bound=true;playback.listener=()->syncPlayback();
 if(streaming()){
  ip=playback.destination;schemes.put(ip,playback.protocol);files.clear();files.addAll(playback.queue);
  output.setText("WiiM · "+ip);if(eqButton!=null)eqButton.setText(eqLabel());syncPlayback();return;
 }if(pendingAudio!=null){Uri u=pendingAudio;String t=pendingTitle;pendingAudio=null;beginPlayback(u,t);}else if(playback.player!=null&&ip.isEmpty()){files.clear();files.addAll(playback.queue);syncPlayback();}}
 public void onServiceDisconnected(ComponentName n){playback=null;bound=false;}
 };
 void syncPlayback(){if(disposed||playback==null||(!ip.isEmpty()&&!streaming()))return;index=playback.index;if(!playback.name.isEmpty()&&!playback.name.equals(current)){current=playback.name;title.setText(current);refreshArt();}active(playback.playing);report(playback.status);}
 boolean streaming(){return playback!=null&&playback.remote();}
 void release(){pendingAudio=null;active(false);if(playback!=null&&(playback.player!=null||playback.remote()))playback.stopPlayback();}
 void beginPlayback(Uri u,String name){try{startService(new Intent(this,PlaybackService.class));playback.begin(u,name,files,index,repeat,shuffle);}catch(Exception e){report(tr("Afspilningsfejl: ","Playback error: ","Wiedergabefehler: ")+e.getMessage());}}
 void playLocal(Uri u){if(playback==null){pendingAudio=u;pendingTitle=String.valueOf(title.getText());report(tr("Indlæser...","Loading...","Laden..."));return;}beginPlayback(u,String.valueOf(title.getText()));}
 void toggle(){if(!ip.isEmpty()){send("setPlayerCmd:onepause");return;}if(playback!=null)playback.toggle();}
 void stop(){if(streaming())playback.stopPlayback();else if(!ip.isEmpty())send("setPlayerCmd:stop");else{release();report(tr("Stoppet","Stopped","Gestoppt"));}}
 void step(int n){if(streaming()){playback.step(n);return;}if(!ip.isEmpty()){send("setPlayerCmd:"+(n>0?"next":"prev"));return;}if(playback!=null)playback.step(n);}
 Button eqButton;
 String eqLabel(){return "Equalizer  ·  "+prefs.getString("profile:"+ip,ip.isEmpty()?tr("Vælg","Choose","Wählen"):"WiiM")+"  ▾";}
 void saveProfile(String value){
  prefs.edit().putString("profile:"+ip,value).apply();
  if(eqButton!=null)eqButton.setText(eqLabel());
 }
 void profiles(){
  String off=tr("Fra","Off","Aus");
  if(ip.isEmpty()){
   List<String> options=new ArrayList<>(Arrays.asList(off,tr("Manuel","Manual","Manuell"),"Flat","Rock","Jazz","Pop","Bass","Vocal"));
   new AlertDialog.Builder(this).setTitle("Equalizer").setItems(options.toArray(new String[0]),(d,w)->{
    if(w==1){
     if(playback==null||playback.eq==null){equalizer();return;}
     saveProfile(options.get(1));equalizer();return;
    }
    prefs.edit().putInt("curve",w).putBoolean("eq_enabled",w>1).apply();
    saveProfile(options.get(w));
    if(playback!=null&&playback.eq!=null){
     try{playback.applyEq();}catch(Exception e){notice(tr("Profil ikke tilgængelig","Preset unavailable","Profil nicht verfügbar"));}
    }else if(playback!=null&&playback.player!=null&&playback.ready)equalizer();
   }).show();
   return;
  }
  String a=ip,scheme=schemes.getOrDefault(a,"https");
  worker.execute(()->{
   List<String> options=new ArrayList<>();options.add(off);
   try{
    Object data=new org.json.JSONTokener(request(a,scheme,"EQGetList")).nextValue();
    if(data instanceof JSONObject)for(String key:new String[]{"EQList","eq_list","list","presets","preset_list"}){
     org.json.JSONArray arr=((JSONObject)data).optJSONArray(key);
     if(arr!=null){data=arr;break;}
    }
    if(data instanceof org.json.JSONArray){
     org.json.JSONArray arr=(org.json.JSONArray)data;
     for(int i=0;i<arr.length();i++)if(arr.opt(i) instanceof String){
      String label=arr.optString(i).trim();
      if(!label.isEmpty()&&label.length()<100)options.add(label);
     }
    }
   }catch(Exception ignored){}
   if(options.size()==1)Collections.addAll(options,"Flat","Acoustic","Bass Booster","Classical","Dance","Jazz","Pop","Rock");
   ui(()->{
    if(!a.equals(ip))return;
    new AlertDialog.Builder(this).setTitle("Equalizer · "+device(a)).setItems(options.toArray(new String[0]),(d,w)->{
     worker.execute(()->{
      try{
       if(w>0&&!accepted(request(a,scheme,"EQLoad:"+options.get(w))))throw new IOException();
       if(!accepted(request(a,scheme,w==0?"EQOff":"EQOn")))throw new IOException();
       ui(()->{if(ip.equals(a))saveProfile(options.get(w));});
      }catch(Exception e){notice(tr("WiiM kunne ikke vælge profilen","WiiM could not apply preset","WiiM konnte Profil nicht laden"));}
     });
    }).show();
   });
  });
 }
 static boolean accepted(String result){
  if("OK".equalsIgnoreCase(result))return true;
  try{return "OK".equalsIgnoreCase(new JSONObject(result).optString("status"));}catch(Exception e){return false;}
 }
 void equalizer(){if(!ip.isEmpty()){report(tr("Equalizer gælder telefonens afspilning.","Equalizer applies to phone playback.","Equalizer nur für das Telefon."));return;}if(playback==null||playback.eq==null){report(tr("Start musik på telefonen først. Equalizer afhænger af telefonens lydsystem.","Play music on the phone first. Equalizer support depends on your phone.","Zuerst Musik auf dem Telefon abspielen. Equalizer je nach Gerät verfügbar."));return;}android.media.audiofx.Equalizer eq=playback.eq;LinearLayout layout=column();layout.setPadding(dp(16),dp(8),dp(16),dp(8));Switch enabled=new Switch(this);enabled.setText("Equalizer");enabled.setChecked(eq.getEnabled());layout.addView(enabled);enabled.setOnCheckedChangeListener((v,on)->{try{eq.setEnabled(on);prefs.edit().putBoolean("eq_enabled",on).apply();}catch(Exception ignored){}});SharedPreferences.Editor manual=prefs.edit().putInt("curve",1);
 for(short i=0;i<eq.getNumberOfBands();i++)manual.putInt("eq"+i,eq.getBandLevel(i));
 manual.apply();
 short[] range=eq.getBandLevelRange();for(short i=0;i<eq.getNumberOfBands();i++){final short band=i;TextView label=text((eq.getCenterFreq(i)/1000)+" Hz",14,ink);layout.addView(label);SeekBar slider=new SeekBar(this);slider.setMax(range[1]-range[0]);slider.setProgress(eq.getBandLevel(i)-range[0]);layout.addView(slider);slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}public void onProgressChanged(SeekBar s,int p,boolean user){if(user)try{short level=(short)(p+range[0]);eq.setBandLevel(band,level);prefs.edit().putInt("curve",1).putInt("eq"+band,level).apply();}catch(Exception ignored){}}});}ScrollView sc=new ScrollView(this);sc.addView(layout);new AlertDialog.Builder(this).setTitle("Equalizer").setView(sc).setPositiveButton(tr("Luk","Close","Schließen"),null).show();}
 int phoneVolume(){int max=audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);return max<=0?0:Math.round(100f*audio.getStreamVolume(AudioManager.STREAM_MUSIC)/max);}
 void updateVolume(){if(volumeLabel!=null)volumeLabel.setText(tr("Telefonens lydstyrke: ","Phone volume: ","Telefonlautstärke: ")+phoneVolume()+" %"+(ip.isEmpty()?"":remoteVolume>=0?"  ·  WiiM: "+remoteVolume+" %":"  ·  WiiM"));}
 final Runnable volumeTick=new Runnable(){public void run(){if(disposed)return;int v=phoneVolume();if(lastPhoneVolume>=0&&v!=lastPhoneVolume&&!ip.isEmpty()){send("setPlayerCmd:vol:"+v);}lastPhoneVolume=v;updateVolume();handler.postDelayed(this,450);}};
 String stationCountry(String n){if(n.startsWith("SR "))return tr("Sverige","Sweden","Schweden");if(n.startsWith("NRK"))return tr("Norge","Norway","Norwegen");if(n.startsWith("WDR")||n.equals("1LIVE")||n.equals("COSMO")||n.equals("Deutschlandfunk"))return tr("Tyskland","Germany","Deutschland");if(n.equals("Radio Caroline"))return tr("Storbritannien","United Kingdom","Großbritannien");if(n.startsWith("France")||n.equals("franceinfo")||n.equals("FIP")||n.startsWith("Mouv"))return tr("Frankrig","France","Frankreich");if(n.startsWith("NPO"))return tr("Nederlandene","Netherlands","Niederlande");if(n.startsWith("Radio Swiss"))return tr("Schweiz","Switzerland","Schweiz");if(n.startsWith("SomaFM"))return "USA";return tr("Danmark","Denmark","Dänemark");}
 void chooseCountry(){String[] a={tr("Alle lande","All countries","Alle Länder"),tr("Danmark","Denmark","Dänemark"),tr("Sverige","Sweden","Schweden"),tr("Norge","Norway","Norwegen"),tr("Tyskland","Germany","Deutschland"),tr("Storbritannien","United Kingdom","Großbritannien"),tr("Frankrig","France","Frankreich"),tr("Nederlandene","Netherlands","Niederlande"),tr("Schweiz","Switzerland","Schweiz"),"USA"};new AlertDialog.Builder(this).setTitle(tr("Vælg land","Select country","Land wählen")).setItems(a,(d,w)->{country=a[w];radio();}).show();}
 void rememberFile(Uri u){try{getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}files.add(u);}
 boolean advance(){if(files.isEmpty())return false;if(shuffle&&files.size()>1){index=(index+1+new Random().nextInt(files.size()-1))%files.size();return true;}if(index+1<files.size()){index++;return true;}if(repeat){index=0;return true;}return false;}
 void savePlaylist(){if(files.isEmpty()){report(tr("Tilføj musik først.","Add music first.","Zuerst Musik hinzufügen."));return;}EditText input=new EditText(this);input.setHint(tr("Navn på musikliste","Playlist name","Name der Wiedergabeliste"));new AlertDialog.Builder(this).setTitle(tr("Gem musikliste","Save playlist","Wiedergabeliste speichern")).setView(input).setNegativeButton(tr("Annuller","Cancel","Abbrechen"),null).setPositiveButton(tr("Gem","Save","Speichern"),(d,w)->{String n=input.getText().toString().trim();if(n.isEmpty())return;org.json.JSONArray a=new org.json.JSONArray();for(Uri u:files)a.put(u.toString());prefs.edit().putString("playlist:"+n,a.toString()).apply();report(tr("Musikliste gemt","Playlist saved","Wiedergabeliste gespeichert"));}).show();}
 void loadPlaylist(){ArrayList<String> names=new ArrayList<>();for(String k:prefs.getAll().keySet())if(k.startsWith("playlist:"))names.add(k.substring(9));Collections.sort(names);if(names.isEmpty()){report(tr("Ingen gemte musiklister","No saved playlists","Keine gespeicherten Listen"));return;}String[] a=names.toArray(new String[0]);new AlertDialog.Builder(this).setTitle(tr("Åbn musikliste","Open playlist","Wiedergabeliste öffnen")).setItems(a,(d,w)->{try{org.json.JSONArray j=new org.json.JSONArray(prefs.getString("playlist:"+a[w],"[]"));release();files.clear();index=-1;for(int i=0;i<j.length();i++)files.add(Uri.parse(j.getString(i)));music();report(tr("Musikliste åbnet","Playlist opened","Wiedergabeliste geöffnet"));}catch(Exception e){report(tr("Kunne ikke åbne musikliste","Could not open playlist","Öffnen fehlgeschlagen"));}}).setNeutralButton(tr("Slet liste","Delete list","Liste löschen"),(d,w)->new AlertDialog.Builder(this).setTitle(tr("Slet musikliste","Delete playlist","Wiedergabeliste löschen")).setItems(a,(dd,ww)->{prefs.edit().remove("playlist:"+a[ww]).apply();report(tr("Musikliste slettet","Playlist deleted","Liste gelöscht"));}).show()).show();}
 static boolean privateIp(String a){return Room.privateIp(a);}
 String request(String a,String scheme,String cmd)throws Exception{return http(a,scheme,cmd);}
 static String http(String a,String scheme,String cmd)throws Exception{if(!privateIp(a))throw new IOException("Local IPv4 only");URL url=new URL(scheme+"://"+a+"/httpapi.asp?command="+URLEncoder.encode(cmd,"UTF-8"));HttpURLConnection c=(HttpURLConnection)url.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(1800);c.setReadTimeout(2500);if(c instanceof HttpsURLConnection){SSLContext sc=SSLContext.getInstance("TLS");sc.init(null,new TrustManager[]{new X509TrustManager(){public java.security.cert.X509Certificate[] getAcceptedIssuers(){return new java.security.cert.X509Certificate[0];}public void checkClientTrusted(java.security.cert.X509Certificate[] c,String a){}public void checkServerTrusted(java.security.cert.X509Certificate[] c,String a){}}},null);HttpsURLConnection h=(HttpsURLConnection)c;h.setSSLSocketFactory(sc.getSocketFactory());h.setHostnameVerifier((host,session)->host.equals(a));}try(InputStream in=c.getInputStream();ByteArrayOutputStream o=new ByteArrayOutputStream()){byte[] b=new byte[2048];int n;while((n=in.read(b))!=-1){o.write(b,0,n);if(o.size()>131072)throw new IOException("Response too large");}return o.toString("UTF-8").trim();}finally{c.disconnect();}}
 boolean probe(String a){if(!privateIp(a))return false;for(String s:new String[]{"https","http"})try{JSONObject j=new JSONObject(request(a,s,"getStatusEx"));String id=j.toString().toLowerCase(Locale.ROOT);if((id.contains("wiim")||id.contains("linkplay"))&&(j.has("uuid")||j.has("firmware")||j.has("project"))){schemes.put(a,s);names.put(a,j.optString("DeviceName",j.optString("deviceName","WiiM")));ids.put(a,j.optString("uuid"));return true;}}catch(Exception ignored){}return false;}
 void send(String cmd){String a=ip;worker.execute(()->{try{String r=request(a,schemes.getOrDefault(a,"https"),cmd);boolean ok=r.equalsIgnoreCase("OK");if(!ok)try{ok=new JSONObject(r).optString("status").equalsIgnoreCase("OK");}catch(Exception ignored){}final String msg=ok?tr("Kommando sendt","Command sent","Befehl gesendet"):tr("WiiM afviste kommandoen: ","WiiM rejected command: ","WiiM lehnte Befehl ab: ")+r;ui(()->{if(ip.equals(a))report(msg);});}catch(Exception e){ui(()->report(tr("WiiM svarer ikke: ","WiiM not responding: ","WiiM antwortet nicht: ")+e.getMessage()));}});}
 void manual(){EditText input=new EditText(this);input.setInputType(3);input.setHint("192.168.1.100");new AlertDialog.Builder(this).setTitle(tr("WiiM IP-adresse","WiiM IP address","WiiM IP-Adresse")).setView(input).setNegativeButton(tr("Annuller","Cancel","Abbrechen"),null).setPositiveButton(tr("Forbind","Connect","Verbinden"),(d,w)->{String a=input.getText().toString().trim();report(tr("Søger...","Searching...","Suche..."));worker.execute(()->{boolean ok=probe(a);ui(()->{if(ok){if(!devices.contains(a))devices.add(a);select(a);}else notice(tr("WiiM ikke fundet på ","WiiM not found at ","Kein WiiM unter ")+a);});});}).show();}
 @Override protected void onSaveInstanceState(Bundle b){
  super.onSaveInstanceState(b);b.putString("ip",ip);b.putString("scheme",schemes.getOrDefault(ip,"https"));b.putString("page",page);b.putString("track",current);b.putStringArrayList("devices",devices);b.putParcelableArrayList("files",files);
 }
 @Override protected void onDestroy(){disposed=true;handler.removeCallbacksAndMessages(null);if(playback!=null)playback.listener=null;try{unbindService(connection);}catch(Exception ignored){}scanner.shutdownNow();worker.shutdownNow();super.onDestroy();}
}
