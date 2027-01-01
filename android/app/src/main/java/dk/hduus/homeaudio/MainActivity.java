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
 TextView cover, mini, volumeLabel; ImageView artImage; LinearLayout body; ScrollView scroll; SpectrumView wave; String page="home"; boolean playing=false, remotePoll=false;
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
 final RadioDirectory directory=new RadioDirectory(this);
 static int logoFor(String name){switch(name){case "DR P1":return R.drawable.dr_p1;
case "DR P2":return R.drawable.dr_p2;
case "DR P3":return R.drawable.dr_p3;
case "DR P4 Syd":return R.drawable.dr_p4;
case "DR P4 København":return R.drawable.dr_p4;
case "DR P5":return R.drawable.dr_p5;
case "DR P6 Beat":return R.drawable.dr_p6_beat;
case "DR P8 Jazz":return R.drawable.dr_p8;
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
 final Logos logos=new Logos(this);
 ImageView miniLogo;
 final Artwork pictures=new Artwork(this);
 final Dlna dlna=new Dlna(this);
 void refreshArt(){artToken++;artworkUri=null;pictures.reset();stationArt();}
 void stationArt(){if(cover!=null){cover.setText(current.isEmpty()?"♫":current);cover.setVisibility(View.VISIBLE);}if(artImage!=null){artImage.setImageDrawable(null);artImage.setVisibility(View.GONE);artImage.setBackground(null);artImage.setPadding(0,0,0,0);
 int id=logoFor(current);
 if(isStation()&&id==0)id=R.drawable.logo;
 if(miniLogo!=null){
  miniLogo.setVisibility(id==0?View.GONE:View.VISIBLE);
  if(id!=0){miniLogo.setImageResource(id);logos.bind(miniLogo,current,false);}
 }
 if(id!=0){artImage.setBackground(shape(0xffffffff,24));artImage.setScaleType(ImageView.ScaleType.FIT_CENTER);artImage.setPadding(dp(16),dp(16),dp(16),dp(16));artImage.setImageResource(id);logos.bind(artImage,current,true);artImage.setVisibility(View.VISIBLE);cover.setVisibility(View.GONE);}
 android.graphics.drawable.Drawable art=artImage.getDrawable();
 accent(art instanceof android.graphics.drawable.BitmapDrawable?((android.graphics.drawable.BitmapDrawable)art).getBitmap():null);
 }if(mini!=null)mini.setText((playing?"▶  ":"Ⅱ  ")+title.getText());}
 void about(){new AlertDialog.Builder(this).setTitle("Home Audio Player 1.6.6").setMessage("unofficial controller for wiim devices\n\n"+tr("Udviklet af HDUUS i samarbejde med ChatGPT","Developed by HDUUS with ChatGPT","Entwickelt von HDUUS mit ChatGPT")+"\nGPL v3+").setPositiveButton("OK",null).show();}
 @Override public void onCreate(Bundle b){super.onCreate(b);
  audio=(AudioManager)getSystemService(AUDIO_SERVICE);setVolumeControlStream(AudioManager.STREAM_MUSIC);
  prefs=getSharedPreferences("audio_settings",MODE_PRIVATE);appearance();country=tr("Alle lande","All countries","Alle Länder");favorites.addAll(prefs.getStringSet("favorites",Collections.emptySet()));repeat=prefs.getBoolean("repeat",false);shuffle=prefs.getBoolean("shuffle",false);recentStation=prefs.getString("recent","");
  getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
  tablet=getResources().getConfiguration().smallestScreenWidthDp>=600&&getResources().getConfiguration().screenWidthDp>=600;
  normalFlags=getWindow().getDecorView().getSystemUiVisibility();baseAccent=mint;accent(null);
  shell=row();root=column();int edge=dp(12);root.setPadding(edge,dp(8),edge,dp(6));root.setBackgroundColor(bg);shell.addView(root,new LinearLayout.LayoutParams(0,-1,1));setContentView(shell);
  header=row();ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.logo);header.addView(logo,new LinearLayout.LayoutParams(dp(54),dp(54)));LinearLayout brand=column();brand.addView(text("Home Audio Player",22,mint));brand.addView(text("unofficial controller for wiim devices",11,muted));header.addView(brand,new LinearLayout.LayoutParams(0,-2,1));exitButton=button("⏻ "+tr("Luk","Exit","Ende"),this::exitApp);
  exitButton.setContentDescription(tr("Stop musikken og luk appen","Stop music and exit","Musik stoppen und beenden"));
  header.addView(exitButton,new LinearLayout.LayoutParams(dp(75),dp(48)));
  root.addView(header);
  if(Build.VERSION.SDK_INT>=33)installBackHandler();
  output=text(tr("Lydudgang: Denne telefon","Output: This phone","Ausgabe: Dieses Telefon"),14,mint);output.setBackground(shape(panel,12));output.setOnClickListener(v->outputs());root.addView(output,new LinearLayout.LayoutParams(-1,dp(40)));
  scroll=new ScrollView(this);scroll.setFillViewport(true);body=column();scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  title=text(tr("Vælg musik eller radio","Choose music or radio","Musik oder Radio wählen"),23,ink);title.setGravity(Gravity.CENTER);title.setTypeface(null,1);
  status=text(tr("Klar","Ready","Bereit"),13,mint);status.setGravity(Gravity.CENTER);
  cover=text("♫",32,mint);cover.setGravity(Gravity.CENTER);cover.setTypeface(null,1);cover.setBackground(shape(tile,24));
  artImage=new ImageView(this);artImage.setScaleType(ImageView.ScaleType.CENTER_CROP);artImage.setVisibility(View.GONE);
  wave=new SpectrumView(this);
  volumeLabel=text(tr("Telefonens lydstyrke","Phone volume","Telefonlautstärke"),15,mint);volumeLabel.setOnClickListener(v->volumeDialog());volumeLabel.setGravity(Gravity.CENTER);volumeLabel.setBackground(shape(panel,12));updateVolume();handler.post(volumeTick);
  mini=text("Ⅱ  "+tr("Vælg musik eller radio","Choose music or radio","Musik oder Radio wählen"),14,mint);mini.setSingleLine(true);mini.setEllipsize(android.text.TextUtils.TruncateAt.END);mini.setOnClickListener(v->home());miniRow=row();miniRow.setBackground(shape(panel,14));miniLogo=new ImageView(this);miniLogo.setVisibility(View.GONE);miniLogo.setBackground(shape(Color.WHITE,8));miniRow.addView(miniLogo,new LinearLayout.LayoutParams(dp(42),dp(42)));miniInfo=column();miniInfo.addView(mini,new LinearLayout.LayoutParams(-1,dp(32)));
  miniRow.addView(miniInfo,new LinearLayout.LayoutParams(0,-2,1));
  miniVolume=button("",this::volumeDialog);updateVolume();
  miniRow.addView(miniVolume,new LinearLayout.LayoutParams(dp(52),dp(44)));
  miniRow.addView(button("│◀",()->step(-1)),new LinearLayout.LayoutParams(dp(38),dp(44)));
  miniRow.addView(button("▶Ⅱ",this::toggle),new LinearLayout.LayoutParams(dp(42),dp(44)));
  miniRow.addView(button("▶│",()->step(1)),new LinearLayout.LayoutParams(dp(38),dp(44)));
  root.addView(miniRow);
  navigation();accent(null);
  query=new EditText(this);query.setSingleLine();query.setHint(tr("Søg radio","Search radio","Sender suchen"));query.setTextColor(ink);query.setHintTextColor(muted);list=column();
  try(BufferedReader r=new BufferedReader(new InputStreamReader(getAssets().open("radio.txt"),"UTF-8"))){String line;while((line=r.readLine())!=null){String[] a=line.split("\\|",2);if(a.length==2)stations.add(a);}}catch(Exception e){report(e.toString());}
  directory.load();
  query.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){showRadio();}public void afterTextChanged(android.text.Editable e){}});
  if(b!=null){
   if(b.getBoolean("full"))immersive(true);
   ip=b.getString("ip","");ArrayList<String> restored=b.getStringArrayList("devices");
   if(restored!=null)for(String device:restored)if(privateIp(device)&&!devices.contains(device))devices.add(device);
   current=b.getString("track","");
   ArrayList<Uri> savedFiles=b.getParcelableArrayList("files");
   if(savedFiles!=null)files.addAll(savedFiles);
   else if(getLastNonConfigurationInstance() instanceof ArrayList)for(Object item:(ArrayList<?>)getLastNonConfigurationInstance())if(item instanceof Uri)files.add((Uri)item);
   if(Renderer.other(ip)&&!Renderer.known.containsKey(ip))ip="";
   if(!ip.isEmpty()){output.setText(tr("Lydudgang: WiiM ","Output: WiiM ","Ausgabe: WiiM ")+ip);schemes.put(ip,b.getString("scheme","https"));if(!current.isEmpty())title.setText(current);refreshArt();}
  }
  if(!current.isEmpty()){title.setText(current);refreshArt();}
  autoConnect=ip.isEmpty()&&!prefs.getString("lastAddress","").isEmpty();
  home();if(b!=null&&"settings".equals(b.getString("page")))settings();
  bindService(new Intent(this,PlaybackService.class),connection,Context.BIND_AUTO_CREATE);
  handler.postDelayed(poll,900);
 }
 void attach(LinearLayout target,View v,LinearLayout.LayoutParams p){if(v.getParent() instanceof android.view.ViewGroup)((android.view.ViewGroup)v.getParent()).removeView(v);target.addView(v,p);}
 boolean autoConnect;
 final SpeakerPanel speakers=new SpeakerPanel(this);
 String source="";
 Button speakerButton;
 int failures;
 long nextRetry;
 void updateOutput(){
  if(!ip.isEmpty())output.setText(device(ip)+"  ▾");
  if(speakerButton!=null){
   speakerButton.setVisibility(ip.isEmpty()||Renderer.other(ip)?View.GONE:View.VISIBLE);
   speakerButton.setText("WiiM  ·  "+(source.isEmpty()?tr("Højttaler","Speaker","Lautsprecher"):source)+"   ⚙");
  }
 }
 void retryConnection(){
  if(!hasWindowFocus()||SystemClock.elapsedRealtime()<nextRetry||scanning)return;
  if(!autoConnect&&(ip.isEmpty()||failures<2))return;
  nextRetry=SystemClock.elapsedRealtime()+30000;
  scan(false);
 }
 void rememberOutput(String a){
  autoConnect=false;
  if(privateIp(a))prefs.edit().putString("knownWiiM",a).apply();
  String id=ids.getOrDefault(a,"");
  if(id.isEmpty()&&a.equals(prefs.getString("lastAddress","")))id=prefs.getString("lastId","");
  prefs.edit().putString("lastAddress",a).putString("lastId",id).apply();
 }
 void reconnect(String a){
  String expected=prefs.getString("lastId","");
  if(!ip.isEmpty()&&failures>=2&&!streaming()&&!expected.isEmpty()&&expected.equals(ids.get(a))){
   if(!a.equals(ip)){
    devices.remove(ip);
    if(prefs.contains("profile:"+ip))prefs.edit().putString("profile:"+a,prefs.getString("profile:"+ip,"")).apply();
   }
   ip=a;rememberOutput(a);failures=0;source="";updateOutput();return;
  }
  if(!autoConnect||!ip.isEmpty()||pendingAudio!=null||playback==null||playback.hasLocal()||playback.remote())return;
  if(PlayerTools.matches(prefs.getString("lastId",""),ids.get(a),prefs.getString("lastAddress",""),a))select(a);
 }
 void reconnectKnown(){
  if(!autoConnect)return;
  for(String a:devices)if(schemes.containsKey(a))reconnect(a);
  if(scanning||!autoConnect)return;
  nextRetry=SystemClock.elapsedRealtime()+30000;
  String last=prefs.getString("lastAddress","");
  if(privateIp(last))background.execute(()->{
   if(probe(last))ui(()->{if(!devices.contains(last))devices.add(last);reconnect(last);refreshOutputs();});
  });
  // Only reconnect after a fresh probe, never from a cached IP alone.
 }
 final MobileUpdates updates=new MobileUpdates(this);
 void checkUpdates(boolean manual){
  if(getPackageName().endsWith(".test166")){if(manual)notice(tr("Separat testudgave. Brug GitHub til opdatering.","Test edition. Update via GitHub.","Testversion. Aktualisierung über GitHub."));return;}
  updates.check(manual);
 }
 final ExecutorService background=Executors.newFixedThreadPool(3);
 final ArrayList<Uri> library=new ArrayList<>();
 final Map<Uri,String> labels=new HashMap<>();
 boolean loading,libraryShown;
 String permission(){return Build.VERSION.SDK_INT>=33?"android.permission.READ_MEDIA_AUDIO":"android.permission.READ_EXTERNAL_STORAGE";}
 boolean allowed(){return checkSelfPermission(permission())==android.content.pm.PackageManager.PERMISSION_GRANTED;}
 @Override public void onRequestPermissionsResult(int code,String[] p,int[] grants){
  super.onRequestPermissionsResult(code,p,grants);
  if(code==82){
   boolean granted=checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)==0;
   prefs.edit().putInt("spectrum",granted?1:0).apply();
   if(page.equals("settings"))settings();
   return;
  }
  if(code==51&&allowed())readLibrary(true);
 }
 void readLibrary(boolean show){
  libraryShown|=show;
  if(!allowed()){
   if(show)requestPermissions(new String[]{permission()},51);
   return;
  }
  if(loading)return;
  loading=true;
  background.execute(()->{
   LinkedHashMap<Uri,String> entries=new LinkedHashMap<>();
   Uri base=android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
   try(android.database.Cursor c=getContentResolver().query(base,new String[]{"_id","title","artist"},"is_music!=0",null,"title COLLATE NOCASE")){
    while(c!=null&&c.moveToNext()){
     String artist=c.getString(2);
     entries.put(ContentUris.withAppendedId(base,c.getLong(0)),PlayerTools.song(artist==null||artist.equals("<unknown>")?"":artist,String.valueOf(c.getString(1))));
    }
   }catch(Exception e){ui(()->{loading=false;libraryShown=false;notice(tr("Kan ikke læse bibliotek","Cannot read library","Bibliothek nicht verfügbar"));});return;}
   ui(()->{
    library.clear();library.addAll(entries.keySet());labels.putAll(entries);loading=false;
    if(page.equals("music"))music();
    if(libraryShown){libraryShown=false;openLibrary();}
   });
  });
 }
 String libraryTitle(){return tr("Musikbibliotek","Music library","Musikbibliothek");}
 void openLibrary(){
  if(library.isEmpty()){notice(tr("Ingen musik fundet","No songs found","Keine Musik gefunden"));return;}
  List<Uri> tracks=new ArrayList<>(library);
  ArrayList<String> names=new ArrayList<>();
  for(Uri u:tracks)names.add(labels.get(u));
  ListView rows=new ListView(this);
  ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,names);
  rows.setAdapter(adapter);
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle(libraryTitle()+" · "+tracks.size()).setView(rows)
   .setPositiveButton(tr("Afspil alle","Play all","Alle spielen"),(d,w)->{
    files.clear();files.addAll(tracks);index=0;playFile();home();
   }).setNegativeButton(tr("Luk","Close","Schließen"),null).show();
  rows.setOnItemClickListener((v,item,pos,id)->{
   Uri track=tracks.get(pos);
   new AlertDialog.Builder(this).setTitle(labels.get(track)).setItems(new String[]{tr("Afspil nu","Play now","Jetzt spielen"),tr("Føj til kø","Add to queue","In Warteschlange")},(d,w)->{
    files.add(track);
    if(w==0){dialog.dismiss();index=files.size()-1;playFile();home();}
    else{syncQueue();if(page.equals("music"))music();}
   }).show();
  });
 }
 boolean filePlaying(){return playback!=null&&playback.index>=0&&(streaming()||playback.player!=null);}
 void syncQueue(){
  if(playback!=null){playback.queue=new ArrayList<>(files);if(filePlaying())playback.index=index;}
 }
 void reorder(int from,int to){
  if(to<0||to>=files.size())return;
  queueStart=to/40*40;files.add(to,files.remove(from));index=PlayerTools.move(index,from,to);syncQueue();music();
 }
 String queueLabel(){return tr("Kø","Queue","Liste")+" · "+files.size();}
 int queueStart;
 void queueView(){
  body.addView(text(queueLabel(),18,mint));
  queueStart=Math.max(0,Math.min(queueStart,Math.max(0,files.size()-1)/40*40));
  LinearLayout pages=row();
  if(queueStart>0)weighted(pages,button("‹ 40",()->{queueStart-=40;music();}));
  if(queueStart+40<files.size())weighted(pages,button("40 ›",()->{queueStart+=40;music();}));
  body.addView(pages);
  for(int i=queueStart;i<Math.min(files.size(),queueStart+40);i++){
   int pos=i;Uri u=files.get(i);
   LinearLayout line=row();
   Button name=button((i==index?"▶  ":"")+(i+1)+"  "+labels.getOrDefault(u,String.valueOf(u.getLastPathSegment())),()->{index=pos;playFile();home();});
   name.setMaxLines(2);name.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);weighted(line,name);
   line.addView(button("↑",()->reorder(pos,pos-1)),new LinearLayout.LayoutParams(dp(42),dp(48)));
   line.addView(button("↓",()->reorder(pos,pos+1)),new LinearLayout.LayoutParams(dp(42),dp(48)));
   line.addView(button("×",()->{
    if(pos==index){release();index=-1;}else if(pos<index)index--;
    files.remove(pos);syncQueue();music();
   }),new LinearLayout.LayoutParams(dp(42),dp(48)));
   body.addView(line);
  }
 }
 TextView songLine,timeLine,qualityLine;
 String wiimQuality="";
 String quality(JSONObject info){
  String format=info.optString("codec",info.optString("audioCodec",info.optString("format","")));
  if(format.matches("[0-9]+")||format.length()>18)format="";
  return RadioData.quality(format,info.optInt("bitRate",info.optInt("bitrate")),info.optInt("sampleRate",info.optInt("samplerate")),info.optInt("channels"));
 }

 SeekBar seek;
 Button timerButton,queueButton;
 long duration,position;
 boolean dragging;
 boolean metaBusy;
 long nextMeta;
 String remoteSong="",extraSong="";
 String clock(long millis){return String.format(Locale.ROOT,"%d:%02d",millis/60000,millis/1000%60);}
 void timeline(LinearLayout deck){
  songLine=text("",16,mint);songLine.setGravity(Gravity.CENTER);deck.addView(songLine);
  qualityLine=text("",13,muted);qualityLine.setGravity(Gravity.CENTER);deck.addView(qualityLine);
  seek=new SeekBar(this);seek.setMax(1000);deck.addView(seek);
  timeLine=text("",13,muted);timeLine.setGravity(Gravity.CENTER);deck.addView(timeLine);
  seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onStartTrackingTouch(SeekBar s){dragging=true;}
   public void onProgressChanged(SeekBar s,int p,boolean user){if(user)timeLine.setText(clock(duration*p/1000)+" / "+clock(duration));}
   public void onStopTrackingTouch(SeekBar s){
    dragging=false;long target=duration*s.getProgress()/1000;
    if(!ip.isEmpty())send("setPlayerCmd:seek:"+target/1000);
    else if(playback!=null&&playback.ready&&playback.player!=null)playback.player.seekTo((int)target);
   }
  });
 }
 void homeTools(){
  LinearLayout shortcuts=row();
  timerButton=button("",this::timer);weighted(shortcuts,timerButton);
  queueButton=button(queueLabel(),this::music);weighted(shortcuts,queueButton);
  weighted(shortcuts,button(tr("Rum","Rooms","Räume"),this::mixer));
  body.addView(shortcuts);
  if(!favorites.isEmpty()){
   body.addView(text(tr("♥  Favoritter","♥  Favorites","♥  Favoriten"),17,mint));
   LinearLayout line=null;
   int count=0;
   for(String[] station:stations)if(favorites.contains(station[0])){
    if(count++%2==0){line=row();body.addView(line);}
    Button fav=button(station[0],()->playRadio(station));
    ImageView favIcon=new ImageView(this);logos.bind(favIcon,station[0],false);
    android.graphics.drawable.Drawable icon=favIcon.getDrawable();
    if(icon==null)icon=getDrawable(directory.custom(station[0])?R.drawable.logo:logoFor(station[0]));
    if(icon!=null){icon.setBounds(0,0,dp(40),dp(40));fav.setCompoundDrawables(icon,null,null,null);}
    weighted(line,fav);
   }
  }
  refreshTools();
 }
 void refreshTools(){
  if(foregroundUI)wave.sync();
  boolean remoteRadio=playingRadioOnWiiM();
  String track=remoteRadio?wiimRadioSong():remoteSong;
  if(!page.equals("home")||songLine==null)return;
  if(ip.isEmpty()){
   duration=0;position=0;track=playback==null?"":playback.song;
   if(playback!=null&&playback.ready&&playback.player!=null&&playback.index>=0)try{
    duration=playback.player.getDuration();position=playback.player.getCurrentPosition();
   }catch(IllegalStateException ignored){}
  }
  String streamInfo="";
  if(isStation()){
   streamInfo=ip.isEmpty()?(playback==null?"":playback.radioQuality()):wiimQuality;
   String catalog=directory.quality(current);
   if(!catalog.isEmpty()&&!streamInfo.contains("kbps")&&catalog.contains("kbps"))
    streamInfo+=(streamInfo.isEmpty()?"":"\n")+"Radio Browser · "+catalog;
   if(streamInfo.isEmpty()&&playing)streamInfo=tr("Lydkvalitet ikke oplyst","Quality unavailable","Audioqualität unbekannt");
  }
  qualityLine.setText(streamInfo);qualityLine.setVisibility(streamInfo.isEmpty()?View.GONE:View.VISIBLE);
  boolean watching=privateIp(ip)&&!streaming();
  if(!remoteRadio&&(isStation()||watching))track=pictures.radio(track);
  if(watching&&current.isEmpty())title.setText(device(ip));
  else if(!isStation()&&!pictures.localTitle.isEmpty()&&!pictures.localTitle.equals(current))track=pictures.localTitle;
  if(isStation()&&playing&&track.isEmpty())track=tr("Ingen sangoplysninger","No song information","Keine Titelinformationen");
  if(isStation()&&pictures.retry>0)track+="  ·  "+tr("Prøver cover igen","Retrying cover","Cover wird erneut gesucht");
  songLine.setText(track);songLine.setVisibility(track.isEmpty()?View.GONE:View.VISIBLE);
  boolean canSeek=duration>0&&!isStation();
  seek.setVisibility(canSeek?View.VISIBLE:View.GONE);timeLine.setVisibility(seek.getVisibility());
  if(canSeek&&!dragging){
   seek.setProgress((int)(position*1000/duration));timeLine.setText(clock(position)+" / "+clock(duration));
  }
  long left=(ip.isEmpty()||Renderer.other(ip))?(playback==null?0:playback.deadline-SystemClock.elapsedRealtime()):prefs.getLong("sleep:"+ip,0)-System.currentTimeMillis();
  if(full||timerButton==null)return;
  timerButton.setText("☾  "+(left>0?clock(left):"Timer"));
  queueButton.setText(queueLabel());
 }
 boolean isStation(){for(String[] s:stations)if(s[0].equals(current))return true;return false;}
 String observed="",remoteStation="";
 String stationFor(String host,String track){
  for(String[] row:stations)if(row[0].equalsIgnoreCase(track))return row[0];
  return host.equals(ip)&&streaming()&&playback.index<0&&isStation()?current:"";
 }
 boolean playingRadioOnWiiM(){
  return streaming()&&playback.index<0&&playback.source!=null&&privateIp(playback.destination);
 }
 String wiimRadioSong(){
  RadioLink link=playback.radioLink();
  if(link!=null)return pictures.linked(link);
  return pictures.radio(playback.name,remoteSong,playback.source.toString(),playback.playing);
 }
 void reflect(String state){
  if(playback==null||!privateIp(ip))return;
  if(streaming()){if(playingRadioOnWiiM())wiimRadioSong();else playback.externalSong(ip,remoteSong,remoteStation);return;}
  if(wiiMView!=null)return;
  if(!state.equals("play")&&!state.equals("playing")&&!state.equals("pause")){playback.unfollow();return;}
  String[] pair=remoteSong.split(" — | - ",2);
  String line=pair[pair.length-1];
  playback.follow(ip,schemes.getOrDefault(ip,"https"),line.isEmpty()?(current.isEmpty()?device(ip):current):line,pair.length>1?pair[0]:device(ip),!state.equals("pause"),null,remoteStation);
 }
 void remoteInfo(JSONObject j){
  String info=quality(j);if(!info.isEmpty())wiimQuality=info;
  duration=j.optLong("totlen",0);position=j.optLong("curpos",0);
  // Don't feed the initial DLNA title back into the live radio lookup.
  if(playingRadioOnWiiM()&&playback.radioLink()!=null){
   remoteStation=playback.name;remoteSong=wiimRadioSong();return;
  }
  String track=WiiMView.track(j);
  String artist=WiiMView.artistName(j);
  remoteSong=track.equals(current)||"stop".equals(j.optString("status"))?"":PlayerTools.song(artist,track);
  String state=WiiMView.value(j,"status").toLowerCase(Locale.ROOT);
  String statusStation=WiiMView.channel(j);
  if(statusStation.isEmpty())statusStation=stationFor(ip,track);
  String identity=ip+"|"+statusStation+"|"+track+"|"+artist+"|"+state+"|"+j.optString("mode");
  if(!identity.equals(observed)){
   observed=identity;remoteStation=statusStation;extraSong="";nextMeta=0;
   if(privateIp(ip)&&(!streaming()||playback.index<0)){refreshArt();if(playback!=null&&wiiMView==null)playback.clearImage();}
  }
  if(!Renderer.other(ip)&&(!streaming()||playback.index<0)&&!"stop".equals(j.optString("status"))){
   final String stationHint=statusStation;
   String fromStatus=WiiMView.safeArt(ip,WiiMView.cover(j));
   if(!fromStatus.isEmpty()&&pictures.wiimArt.isEmpty())pictures.wiimArt=fromStatus;
   int token=artToken;
   String a=ip,station=current;
   if(!metaBusy&&SystemClock.elapsedRealtime()>=nextMeta){
    metaBusy=true;nextMeta=SystemClock.elapsedRealtime()+3000;
    background.execute(()->{
     try{
      JSONObject m=WiiMView.metadata(new JSONObject(request(a,schemes.getOrDefault(a,"https"),"getMetaInfo")));
      if(m!=null){
       String q=quality(m);
       String title=WiiMView.track(m);
       String song=PlayerTools.song(WiiMView.artistName(m),title);
       String coverURL=WiiMView.cover(m);
       ui(()->{if(token==artToken&&identity.equals(observed)&&a.equals(ip)&&current.equals(station)&&playing){
        String channel=WiiMView.channel(m);
        remoteStation=channel.isEmpty()?stationHint:channel;
        if(remoteStation.isEmpty())remoteStation=stationFor(a,PlayerTools.decode(title));
        extraSong=title.equals(station)?"":song;
        String valid=WiiMView.safeArt(a,coverURL);
        pictures.wiimArt=valid.isEmpty()?fromStatus:valid;
        if(!extraSong.isEmpty()&&(remoteSong.isEmpty()||!remoteSong.contains(" — ")))remoteSong=extraSong;
        if(!q.isEmpty())wiimQuality=q;
        reflect(state);
       }});
      }
     }catch(Exception ignored){}finally{ui(()->metaBusy=false);}
    });
   }
   if(!extraSong.isEmpty()&&(remoteSong.isEmpty()||artist.isEmpty()&&(extraSong.endsWith(track)||!remoteSong.contains(" — ")&&extraSong.contains(" — "))))remoteSong=extraSong;
  }else {extraSong="";pictures.wiimArt="";}
  reflect(state);
 }
 void timer(){
  int[] times={0,15,30,45,60,90};
  String[] labels={tr("Slå fra","Off","Aus"),"15 min","30 min","45 min","60 min","90 min"};
  new AlertDialog.Builder(this).setTitle("Sleep timer · "+(ip.isEmpty()?tr("Telefon","Phone","Telefon"):device(ip))).setItems(labels,(d,w)->{
   int min=times[w];String a=ip;
   if(a.isEmpty()||Renderer.other(a)){
    if(playback!=null){playback.sleep(min);refreshTools();}
   }else worker.execute(()->{
    try{
     if(!accepted(request(a,schemes.getOrDefault(a,"https"),"setShutdown:"+PlayerTools.seconds(min))))throw new IOException();
     prefs.edit().putLong("sleep:"+a,min==0?0:System.currentTimeMillis()+min*60000L).apply();
     ui(this::refreshTools);
    }catch(Exception e){notice(tr("WiiM afviste timeren","WiiM rejected timer","Timer abgelehnt"));}
   });
  }).show();
 }
 void mixer(){
  if(Renderer.other(ip)){volumeDialog();return;}
  if(ip.isEmpty()){outputs();return;}
  String leader=ip;
  worker.execute(()->{
   LinkedHashMap<String,Integer> levels=new LinkedHashMap<>();
   try{
    String scheme=schemes.getOrDefault(leader,"https");
    JSONObject group=new JSONObject(request(leader,scheme,"multiroom:getSlaveList"));
    org.json.JSONArray list=group.optJSONArray("slave_list");
    levels.put(leader,new JSONObject(request(leader,scheme,"getPlayerStatus")).getInt("vol"));
    if(list!=null)for(int i=0;i<list.length();i++){
     JSONObject member=list.getJSONObject(i);
     String a=member.optString("ip");
     if(!privateIp(a)||levels.containsKey(a))continue;
     try{
      String label=member.optString("name","");
      if(!label.isEmpty())names.put(a,label);
      int v=member.optInt("volume",member.optInt("vol",-1));
      if(v<0||v>100){
       if(!schemes.containsKey(a)&&!probe(a))continue;
       v=new JSONObject(request(a,schemes.get(a),"getPlayerStatus")).getInt("vol");
      }
      if(v>=0&&v<=100)levels.put(a,v);
     }catch(Exception ignored){}
    }
    boolean partial=list!=null&&levels.size()-1<list.length();
    ui(()->{if(ip.equals(leader))showMixer(leader,levels,partial);});
   }catch(Exception e){notice(tr("Vælg gruppens hovedenhed","Select group leader","Hauptgerät wählen"));}
  });
 }
 static int shiftLevel(int level,int delta){return Math.max(0,Math.min(100,level+delta));}
 void showMixer(String leader,Map<String,Integer> levels,boolean partial){
  LinearLayout box=column();box.setPadding(dp(18),0,dp(18),0);
  AlertDialog dialog=new AlertDialog.Builder(this).create();
  Map<String,SeekBar> sliders=new LinkedHashMap<>();
  if(partial)box.addView(text(tr("Nogle rum er utilgængelige","Some rooms are unavailable","Einige Räume nicht erreichbar"),14,muted));
  List<String> keys=new ArrayList<>(levels.keySet());
  if(keys.size()>1)keys.add(0,"");
  final int[] groupLevel={Collections.max(levels.values())};
  for(String key:keys){
   String label=key.isEmpty()?tr("Fælles","Group","Gruppe"):device(key);
   TextView value=text("",15,ink);
   if(key.isEmpty())box.addView(value);
   else{
    LinearLayout line=row();line.addView(value,new LinearLayout.LayoutParams(0,-2,1));
    Button edit=button("⚙",()->{dialog.dismiss();speakers.open(key);});
    edit.setContentDescription(tr("Højttaler og lyd","Speaker and sound","Lautsprecher und Klang")+" · "+label);
    line.addView(edit,new LinearLayout.LayoutParams(dp(48),dp(48)));box.addView(line);
   }
   SeekBar bar=new SeekBar(this);bar.setMax(100);bar.setKeyProgressIncrement(prefs.getInt("volumeStep:"+(key.isEmpty()?leader:key),2));sliders.put(key,bar);
   int initial=key.isEmpty()?Collections.max(levels.values()):levels.get(key);
   bar.setProgress(initial);value.setText(label+"  "+initial+" %");box.addView(bar);
   bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
    public void onStartTrackingTouch(SeekBar b){}
    public void onProgressChanged(SeekBar b,int v,boolean user){
     value.setText(label+"  "+v+" %");
     if(user&&key.isEmpty()){
      int delta=v-groupLevel[0];
      for(String a:levels.keySet())sliders.get(a).setProgress(shiftLevel(sliders.get(a).getProgress(),delta));
      groupLevel[0]=v;
     }
     
    }
    public void onStopTrackingTouch(SeekBar b){
     int v=b.getProgress();
     for(String a:levels.keySet())if(key.isEmpty()||key.equals(a)){
      int target=sliders.get(a).getProgress();if(target==levels.get(a))continue;
      levels.put(a,target);
      worker.execute(()->{
       try{
        boolean ok=false;
        try{ok=accepted(request(leader,schemes.getOrDefault(leader,"https"),Speaker.volume(leader,a,target)));}catch(Exception ignored){}
        if(!ok&&!leader.equals(a)&&probe(a))
         ok=accepted(request(a,schemes.get(a),Speaker.volume(a,a,target)));
        if(!ok)throw new IOException();
       }catch(Exception e){notice(device(a)+" · "+tr("Lydstyrke afvist","Volume rejected","Lautstärke abgelehnt"));}
      });
     }
     if(sliders.containsKey("")){groupLevel[0]=Collections.max(levels.values());sliders.get("").setProgress(groupLevel[0]);}
    }
   });
  }
  ScrollView sc=new ScrollView(this);sc.addView(box);
  dialog.setTitle(tr("Multirum · fælles lyd bevarer forskellen","Rooms · relative volume","Räume · relative Lautstärke"));dialog.setView(sc);
  dialog.setButton(DialogInterface.BUTTON_NEUTRAL,tr("Gruppér","Group","Gruppieren"),(d,w)->rooms());
  dialog.setButton(DialogInterface.BUTTON_POSITIVE,"OK",(d,w)->d.dismiss());dialog.show();
 }
 boolean tablet,full,foregroundUI;
 LinearLayout shell,header,miniRow,nav,miniInfo;
 Button miniVolume;
 Button playButton;
 int baseAccent,normalFlags,artToken;
 Uri artworkUri;
 final int[] accents={0,0xff55e6c6,0xff6eb4ff,0xffffad55,0xffcb98ff,0xffff7897,0xff94d574};
 int readable(int color){
  float[] hsv=new float[3];Color.colorToHSV(color,hsv);
  boolean light=Color.luminance(bg)>.5;
  hsv[1]=Math.max(light?.78f:.43f,Math.min(light?1f:.68f,hsv[1]));
  hsv[2]=light?.55f:1f;
  int result=Color.HSVToColor(hsv);
  for(int i=0;i<20;i++){
   double a=Color.luminance(panel)+.05,b=Color.luminance(result)+.05;
   if(Math.max(a,b)/Math.min(a,b)>=4.7)break;
   if(light)hsv[2]*=.94f;else hsv[1]*=.91f;
   result=Color.HSVToColor(hsv);
  }
  return result;
 }
 void recolor(View v,int old){
  if(v instanceof TextView&&((TextView)v).getCurrentTextColor()==old)((TextView)v).setTextColor(mint);
  if(v instanceof ViewGroup){
   ViewGroup group=(ViewGroup)v;
   for(int i=0;i<group.getChildCount();i++)recolor(group.getChildAt(i),old);
  }
 }
 void accent(android.graphics.Bitmap bitmap){
  int pick=prefs.getInt("accent",0),color=pick==0?baseAccent:accents[pick];
  if(pick==0&&bitmap!=null){
   android.graphics.Bitmap thumb=android.graphics.Bitmap.createScaledBitmap(bitmap,36,36,true);
   int[] pixels=new int[1296];thumb.getPixels(pixels,0,36,0,0,36,36);
   color=VisualMath.dominant(pixels,baseAccent);
  }
  int old=mint;mint=readable(color);
  if(shell==null)return;
  recolor(shell,old);
  for(TextView v:new TextView[]{status,cover,volumeLabel,mini,output})if(v!=null)v.setTextColor(mint);
  if(playButton!=null)playButton.setBackground(shape(mint,24));
  if(wave!=null)wave.invalidate();
  if(seek!=null)tintSeek();
  android.graphics.drawable.GradientDrawable wash=new android.graphics.drawable.GradientDrawable(
   android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
   new int[]{Color.rgb((6*Color.red(bg)+Color.red(mint))/7,(6*Color.green(bg)+Color.green(mint))/7,(6*Color.blue(bg)+Color.blue(mint))/7),bg,bg});
  root.setBackground(wash);
  highlight();
 }
 void tintSeek(){
  android.content.res.ColorStateList tint=android.content.res.ColorStateList.valueOf(mint);
  seek.setProgressTintList(tint);seek.setThumbTintList(tint);
 }
 void loadCover(Uri uri){pictures.file(uri);}
 String[] styles(){return new String[]{tr("Søjler","Bars","Balken"),tr("Spejl","Mirror","Spiegel"),tr("Bølger","Waves","Wellen"),tr("Prikker","Dots","Punkte"),tr("VU · Rav","VU · Amber","VU · Bernstein"),tr("VU · Nat","VU · Night","VU · Nacht")};}
 Button visuals(){return button("≋  "+styles()[prefs.getInt("visual",4)],()->new AlertDialog.Builder(this).setTitle(tr("Lydgrafik","Visualizer","Visualisierung")).setSingleChoiceItems(styles(),prefs.getInt("visual",4),(d,w)->{
  prefs.edit().putInt("visual",w).apply();d.dismiss();if(page.equals("home"))home();else settings();
 }).show());}
 SeekBar level;
 void volumeDialog(){
  boolean local=ip.isEmpty();String dest=ip;
  SeekBar bar=new SeekBar(this);level=bar;bar.setMax(local?audio.getStreamMaxVolume(3):100);
  if(!local)bar.setKeyProgressIncrement(prefs.getInt("volumeStep:"+dest,2));
  updateVolume();
  bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onStartTrackingTouch(SeekBar b){}
   public void onProgressChanged(SeekBar b,int v,boolean user){if(user&&local)audio.setStreamVolume(3,v,0);}
   public void onStopTrackingTouch(SeekBar b){if(!local&&dest.equals(ip)){remoteVolume=b.getProgress();send("setPlayerCmd:vol:"+remoteVolume);}}
  });
  LinearLayout range=row();
  if(!local){
   int step=prefs.getInt("volumeStep:"+dest,2);
   for(int sign:new int[]{-1,1}){
    if(sign==1)range.addView(bar,new LinearLayout.LayoutParams(0,dp(54),1));
    range.addView(button((sign<0?"−":"+")+step,()->{
     if(dest.equals(ip)){
      remoteVolume=shiftLevel(bar.getProgress(),sign*step);
      bar.setProgress(remoteVolume);send("setPlayerCmd:vol:"+remoteVolume);
     }
    }),new LinearLayout.LayoutParams(dp(65),dp(52)));
   }
  }
  new AlertDialog.Builder(this).setTitle(local?tr("Medielyd","Media volume","Medienlautstärke"):device(ip)).setView(local?bar:range)
   .setNeutralButton(tr("Lyd til/fra","Mute / unmute","Stumm / Ton"),(d,w)->{
    if(local)audio.adjustStreamVolume(3,AudioManager.ADJUST_TOGGLE_MUTE,0);
    else if(dest.equals(ip))send("setPlayerCmd:mute:"+(wiimMuted?0:1));
   }).setPositiveButton("OK",null).setOnDismissListener(d->level=null).show();
 }
 boolean wiimMuted;
 void navigation(){
  nav=tablet?column():row();
  String[] labels={tr("Hjem","Home","Start"),"Radio",tr("Musik","Music","Musik"),tr("Indstil.","Settings","Optionen")};
  String[] icons={"⌂","◉","♫","⚙"};
  Runnable[] actions={this::home,this::radio,this::music,this::settings};
  for(int i=0;i<4;i++){
   Button item=button(icons[i]+(tablet?"   ":"\n")+labels[i],actions[i]);
   if(tablet){
    item.setTextSize(15);item.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);item.setPadding(dp(14),0,0,0);
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(56));lp.setMargins(0,dp(4),0,dp(4));nav.addView(item,lp);
   }else weighted(nav,item);
  }
  if(tablet){
   nav.setPadding(dp(8),dp(26),dp(8),dp(12));nav.setBackgroundColor(bg);
   shell.addView(nav,0,new LinearLayout.LayoutParams(dp(145),-1));
  }else root.addView(nav);
 }
 void highlight(){
  if(nav==null)return;
  int index=Arrays.asList("home","radio","music","settings").indexOf(page);
  for(int i=0;i<4;i++){
   Button b=(Button)nav.getChildAt(i);b.setSelected(i==index);
   b.setBackground(shape(i==index?mint:panel,14));b.setTextColor(i==index?bg:mint);
  }
 }
 void immersive(boolean enabled){
  full=enabled;int visibility=full?View.GONE:View.VISIBLE;
  header.setVisibility(visibility);output.setVisibility(visibility);miniRow.setVisibility(visibility);nav.setVisibility(visibility);
  getWindow().getDecorView().setSystemUiVisibility(full?normalFlags|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION:normalFlags);
 }
 void expand(){immersive(!full);home();}
 Button exitButton;
 boolean exiting;
 @android.annotation.TargetApi(33)
 void installBackHandler(){
  getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,this::onBackPressed);
 }
 @Override public void onBackPressed(){if(full)expand();else exitApp();}
 void exitApp(){
  if(exiting)return;
  exiting=true;disposed=true;cast.attempt++;pendingAudio=null;
  handler.removeCallbacksAndMessages(null);
  if(playback!=null){
   playback.listener=null;
   playback.exitPlayer();
  }else{
   // A previous playback service can still be running while the UI binds.
   startService(new Intent(this,PlaybackService.class).setAction(PlaybackService.EXIT));
  }
  finishAndRemoveTask();
 }
 @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus&&full)immersive(true);}
 // Draw and bind the player before any optional discovery work.
 boolean discoveryStarted;
 final Runnable startDiscovery=()->{
  if(disposed||exiting||!foregroundUI||discoveryStarted)return;
  discoveryStarted=true;
  if(!this.scanning)scan(false);
  handler.postDelayed(()->{if(!disposed&&!exiting){readLibrary(false);checkUpdates(false);}},850);
 };
 @Override protected void onResume(){
  super.onResume();foregroundUI=true;
  if(!discoveryStarted){
   handler.removeCallbacks(startDiscovery);
   handler.postDelayed(startDiscovery,500);
  }
  updates.install(false);
 }
 @Override protected void onPause(){handler.removeCallbacks(startDiscovery);foregroundUI=false;if(wave!=null)wave.release();super.onPause();}
 void design(){
  body.addView(text(tr("Farver","Colors","Farben"),18,ink));
  String[] colors={tr("Fra cover","Cover","Cover"),"Mint",tr("Blå","Blue","Blau"),"Orange",tr("Lilla","Purple","Violett"),"Pink",tr("Grøn","Green","Grün")};
  LinearLayout line=null;
  for(int i=0;i<colors.length;i++){
   if(i%3==0){line=row();body.addView(line);}
   int id=i;
   Button swatch=button((prefs.getInt("accent",0)==i?"✓ ":"")+colors[i],()->{
    prefs.edit().putInt("accent",id).apply();
    android.graphics.drawable.Drawable art=artImage.getDrawable();
    accent(art instanceof android.graphics.drawable.BitmapDrawable?((android.graphics.drawable.BitmapDrawable)art).getBitmap():null);
    settings();
   });
   swatch.setTextColor(i==0?mint:readable(accents[i]));weighted(line,swatch);
  }
  String[] modes={tr("Animation","Animation","Animation"),tr("Følg telefonens lyd","Follow phone audio","Telefon-Audio folgen"),tr("Fra","Off","Aus")};
  body.addView(button(tr("Lydspektrum","Spectrum","Spektrum")+" · "+modes[prefs.getInt("spectrum",0)],()->
   new AlertDialog.Builder(this).setTitle(tr("Lydspektrum","Spectrum","Spektrum")).setItems(modes,(d,i)->{
    if(i==1&&checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=0){
     new AlertDialog.Builder(this).setMessage(tr("Android kræver mikrofontilladelse til at analysere afspillerens lyd. Mikrofonen bruges ikke. Ved WiiM vises en animation.","Android requires microphone permission to analyze player audio. The microphone is not used. WiiM shows an animation.","Android benötigt Mikrofonzugriff für das Audiosignal des Players. Das Mikrofon wird nicht genutzt. Bei WiiM läuft eine Animation."))
      .setPositiveButton("OK",(dd,w)->requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},82))
      .setNegativeButton(android.R.string.cancel,null).show();
    }else{prefs.edit().putInt("spectrum",i).apply();settings();}
   }).show()));
 }
 void reset(String p){if(full&&!p.equals("home"))immersive(false);page=p;highlight();body.removeAllViews();scroll.scrollTo(0,0);
  if(!p.equals("home")){
   wave.setVisibility(prefs.getInt("spectrum",0)==2?View.GONE:View.VISIBLE);
   attach(miniInfo,wave,new LinearLayout.LayoutParams(-1,dp(22)));
  }}
 WiiMView wiiMView;
 void home(){
  reset("home");dragging=false;
  LinearLayout top=row();
  top.addView(text(tr("NU AFSPILLES","NOW PLAYING","AKTUELLE WIEDERGABE"),13,muted),new LinearLayout.LayoutParams(0,-2,1));
  Button toggle=button(full?"×":"⛶",this::expand);
  toggle.setTextSize(22);toggle.setContentDescription(full?tr("Luk fuldskærm","Exit fullscreen","Vollbild beenden"):tr("Fuldskærm","Fullscreen","Vollbild"));
  top.addView(visuals());top.addView(toggle,new LinearLayout.LayoutParams(dp(48),dp(44)));body.addView(top);
  LinearLayout options=row();
  speakerButton=button("",()->{if(Renderer.other(ip))volumeDialog();else speakers.open(ip);});weighted(options,speakerButton);updateOutput();
  eqButton=button(eqLabel(),this::profiles);weighted(options,eqButton);
  if(!full)body.addView(options);
  android.content.res.Configuration config=getResources().getConfiguration();
  int available=config.screenWidthDp-24-(tablet&&!full?145:0);
  boolean side=available>=590||available>=500&&config.screenHeightDp<480;
  int size=dp(VisualMath.cover(available,config.screenHeightDp,side,full));
  if(!side&&prefs.getInt("visual",4)>=4&&prefs.getInt("spectrum",0)!=2)
   size=Math.min(size,dp(Math.max(120,config.screenHeightDp-(full?400:580))));
  FrameLayout artwork=new FrameLayout(this);
  for(View view:new View[]{cover,artImage}){
   if(view.getParent()!=null)((ViewGroup)view.getParent()).removeView(view);
   artwork.addView(view,new FrameLayout.LayoutParams(-1,-1));
  }
  artwork.setOnClickListener(v->expand());artwork.setContentDescription(toggle.getContentDescription());
  artwork.setBackground(shape(panel,24));artwork.setClipToOutline(true);artwork.setElevation(dp(5));
  LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(size,size);ap.gravity=Gravity.CENTER;
  ap.setMargins(0,dp(9),0,dp(9));
  LinearLayout deck=body;
  if(side){
   LinearLayout split=row();body.addView(split,new LinearLayout.LayoutParams(-1,-2));
   split.addView(artwork,ap);deck=column();deck.setPadding(dp(18),0,0,0);
   split.addView(deck,new LinearLayout.LayoutParams(0,-2,1));
  }else body.addView(artwork,ap);
  title.setTextSize(full?28:22);title.setMaxLines(2);title.setEllipsize(android.text.TextUtils.TruncateAt.END);
  attach(deck,title,new LinearLayout.LayoutParams(-1,-2));timeline(deck);tintSeek();
  attach(deck,status,new LinearLayout.LayoutParams(-1,-2));
  wave.setVisibility(prefs.getInt("spectrum",0)==2?View.GONE:View.VISIBLE);
  boolean analog=prefs.getInt("visual",4)>=4;
  attach(deck,wave,new LinearLayout.LayoutParams(-1,dp(analog?(full?128:100):(full?66:44))));
  LinearLayout controls=row();
  weighted(controls,button("│◀",()->step(-1)));
  playButton=button("▶ / Ⅱ",this::toggle);playButton.setBackground(shape(mint,24));playButton.setTextColor(bg);
  weighted(controls,playButton);weighted(controls,button("■",this::stop));weighted(controls,button("▶│",()->step(1)));
  deck.addView(controls);attach(deck,volumeLabel,new LinearLayout.LayoutParams(-1,dp(48)));
  if(full){refreshTools();return;}
  Button wiim=button(tr("WiiM   ·   Se hvad der spiller","WiiM   ·   Now playing in all rooms","WiiM   ·   Aktuelle Wiedergabe"),()->{if(wiiMView==null)wiiMView=new WiiMView(this);});
  body.addView(wiim,new LinearLayout.LayoutParams(-1,dp(48)));
  homeTools();
  for(String[] s:stations)if(s[0].equals(recentStation)){
   body.addView(button(tr("Senest: ","Recent: ","Zuletzt: ")+s[0],()->playRadio(s)));break;
  }
 }
 void radio(){reset("radio");body.addView(text("Radio",26,ink));
  body.addView(text(tr("Hold en station nede for at vælge logo","Hold a station to choose a logo","Sender für Logowahl gedrückt halten"),12,muted));
  LinearLayout discover=row();
  weighted(discover,button("◎  Radio Browser",directory::search));
  weighted(discover,button(tr("＋ Tilføj station","＋ Add station","＋ Sender hinzufügen"),directory::manual));
  body.addView(discover);LinearLayout filters=row();weighted(filters,button(favoritesOnly?tr("♥ Favoritter","♥ Favorites","♥ Favoriten"):tr("♡ Alle stationer","♡ All stations","♡ Alle Sender"),()->{favoritesOnly=!favoritesOnly;radio();}));weighted(filters,button(country,this::chooseCountry));body.addView(filters);attach(body,query,new LinearLayout.LayoutParams(-1,-2));attach(body,list,new LinearLayout.LayoutParams(-1,-2));showRadio();}
 void showRadio(){list.removeAllViews();String q=query.getText().toString().toLowerCase(Locale.ROOT);for(String[] s:stations)if(s[0].toLowerCase(Locale.ROOT).contains(q)&&(!favoritesOnly||favorites.contains(s[0]))&&(country.equals(tr("Alle lande","All countries","Alle Länder"))||country.equals(stationCountry(s[0])))){LinearLayout line=row();line.setBackground(shape(panel,14));ImageView badge=new ImageView(this);badge.setBackground(shape(0xffffffff,10));badge.setPadding(5,5,5,5);badge.setImageResource(directory.custom(s[0])?R.drawable.logo:logoFor(s[0]));logos.bind(badge,s[0],false);line.setOnLongClickListener(v->{logos.edit(s[0]);return true;});line.addView(badge,new LinearLayout.LayoutParams(dp(tablet?80:64),dp(tablet?80:64)));LinearLayout info=column();info.addView(text(s[0],17,ink));
  String detail=directory.details(s[0]);
  if(!detail.isEmpty())info.addView(text(detail,12,muted));
  line.addView(info,new LinearLayout.LayoutParams(0,-2,1));
  if(directory.custom(s[0])){
   Button remove=button("×",()->directory.remove(s));
   remove.setContentDescription(tr("Fjern ","Remove ","Entfernen ")+s[0]);
   line.addView(remove,new LinearLayout.LayoutParams(dp(40),dp(44)));
  }
  Button heart=button(favorites.contains(s[0])?"♥":"♡",()->{if(!favorites.add(s[0]))favorites.remove(s[0]);prefs.edit().putStringSet("favorites",new HashSet<>(favorites)).apply();showRadio();});heart.setContentDescription(tr("Favorit: ","Favorite: ","Favorit: ")+s[0]);line.addView(heart,new LinearLayout.LayoutParams(dp(42),dp(44)));line.addView(text("▶",20,mint));line.setPadding(dp(8),dp(6),dp(8),dp(6));line.setOnClickListener(v->{playRadio(s);});LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(4),0,dp(4));list.addView(line,lp);}}
 void music(){reset("music");
 body.addView(button(tr("DLNA  ·  Find musikserver","DLNA  ·  Find music server","DLNA  ·  Musikserver suchen"),()->dlna.show(null,null,null)));
 body.addView(button(tr("Gentag ét nummer","Repeat one","Titel wiederholen")+(prefs.getBoolean("one",false)?"  ✓":""),()->{
  boolean one=!prefs.getBoolean("one",false);prefs.edit().putBoolean("one",one).apply();if(playback!=null)playback.repeatOne=one;music();
 }));
 body.addView(text(tr("Musik på telefon","Music on phone","Musik auf dem Telefon"),26,ink));body.addView(text(tr("Vælg lydudgang ovenfor. Brug samme Wi-Fi som afspilleren.","Select output above. Use the same Wi-Fi as the player.","Ausgabe oben wählen. Dasselbe WLAN wie der Player verwenden."),14,muted));body.addView(button(libraryTitle()+"  ·  "+library.size(),()->readLibrary(true)));body.addView(button(tr("＋  Tilføj musikfiler","＋  Add music files","＋  Musikdateien hinzufügen"),this::pick));LinearLayout opts=row();weighted(opts,button(repeat?tr("Gentag: Til","Repeat: On","Wiederholen: An"):tr("Gentag: Fra","Repeat: Off","Wiederholen: Aus"),()->{repeat=!repeat;if(playback!=null)playback.repeat=repeat;prefs.edit().putBoolean("repeat",repeat).apply();music();}));weighted(opts,button(shuffle?tr("Bland: Til","Shuffle: On","Zufall: An"):tr("Bland: Fra","Shuffle: Off","Zufall: Aus"),()->{shuffle=!shuffle;if(playback!=null)playback.shuffle=shuffle;prefs.edit().putBoolean("shuffle",shuffle).apply();music();}));body.addView(opts);body.addView(button(tr("Gem musikliste","Save playlist","Wiedergabeliste speichern"),this::savePlaylist));body.addView(button(tr("Åbn musikliste","Open playlist","Wiedergabeliste öffnen"),this::loadPlaylist));queueView();attach(body,status,new LinearLayout.LayoutParams(-1,-2));}
 final Map<String,String> names=new ConcurrentHashMap<>(), ids=new ConcurrentHashMap<>();
 final ExecutorService scanner=Executors.newSingleThreadExecutor();
 boolean scanning;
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
 final Set<String> renderers=new LinkedHashSet<>();
 final CastOutput.Browser cast=new CastOutput.Browser(this);
 String device(String a){if(Renderer.other(a))return Renderer.label(a);return names.getOrDefault(a,"WiiM")+"  ·  "+a;}
 final Map<String,String> air=new LinkedHashMap<>();
 AlertDialog outputDialog;
 final List<String> outputAddresses=new ArrayList<>();
 ArrayAdapter<String> outputAdapter;
 String searchHint="";
 void refreshOutputs(){
  if(outputDialog==null||!outputDialog.isShowing())return;
  outputAddresses.clear();outputAddresses.addAll(devices);
  List<String> choices=new ArrayList<>(Arrays.asList(
    tr("Denne telefon","This phone","Dieses Telefon"),
    scanning?tr("Søger på netværket…","Scanning network…","Netzwerk durchsuchen…"):tr("Find enheder · DLNA / Cast / WiiM","Find devices · DLNA / Cast / WiiM","Geräte suchen · DLNA / Cast / WiiM"),
    "WiiM · IP",
    tr("WiiM · Multirum","WiiM · Multiroom","WiiM · Multiroom")));
  for(String a:devices)choices.add(device(a)+(air.containsKey(a)?" · AirPlay":""));
  for(String a:renderers){outputAddresses.add(a);choices.add(device(a));}
  for(String a:cast.routes.keySet()){outputAddresses.add(a);choices.add(device(a));}
  for(String a:air.keySet())if(!outputAddresses.contains(a)&&renderers.stream().noneMatch(k->Renderer.known.get(k).host.equals(a))){
   outputAddresses.add(a);choices.add("AirPlay · "+air.get(a)+" · "+a+" · "+tr("Kun registreret","Detection only","Nur erkannt"));
  }
  outputAdapter.setNotifyOnChange(false);
  outputAdapter.clear();outputAdapter.addAll(choices);outputAdapter.notifyDataSetChanged();
  outputDialog.setTitle(searchHint.isEmpty()?tr("Vælg lydudgang","Choose output","Audioausgabe wählen"):searchHint);
 }
 void outputs(){
  cast.start();
  if(outputDialog!=null&&outputDialog.isShowing()){refreshOutputs();return;}
  outputAdapter=new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,new ArrayList<String>());
  ListView rows=new ListView(this);rows.setAdapter(outputAdapter);
  outputDialog=new AlertDialog.Builder(this).setTitle(tr("Vælg lydudgang","Choose output","Audioausgabe wählen"))
    .setView(rows).setNegativeButton(android.R.string.cancel,null).show();
  rows.setOnItemClickListener((parent,view,w,id)->{
   if(w==1){discover();return;}
   outputDialog.dismiss();
   cast.attempt++;
   if(w==0)select("");else if(w==2)manual();else if(w==3)rooms();else{
    String address=outputAddresses.get(w-4);
    if(address.startsWith("cast:"))cast.choose(address);
    else if(devices.contains(address)||renderers.contains(address))select(address);
    else notice(tr("AirPlay kræver en separat sender. Vælg DLNA eller Cast, hvis enheden tilbyder det.","Select DLNA or Cast if supported. AirPlay requires a separate sender.","DLNA oder Cast wählen. AirPlay benötigt einen separaten Sender."));
   }
  });
  refreshOutputs();
 }
 void connectAddress(String a){
  notice(tr("Forbinder til ","Connecting to ","Verbindung mit ")+a);
  background.execute(()->{
   boolean ok=probe(a);
   ui(()->{
    if(ok){
     if(!devices.contains(a))devices.add(a);
     select(a);updateOutput();searchHint="";
    }else notice(tr("WiiM svarer ikke på ","WiiM not responding at ","WiiM antwortet nicht unter ")+a);
   });
  });
 }
 void manual(){
  EditText input=new EditText(this);
  input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);
  input.setSingleLine();input.setHint("192.168.1.100");
  input.setText(prefs.getString("knownWiiM",""));input.selectAll();
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle(tr("WiiM IP-adresse","WiiM IP address","WiiM IP-Adresse"))
    .setMessage(tr("Find adressen i WiiM Home under enhedens netværksoplysninger.","Find the address in WiiM Home under device network details.","Adresse in den Netzwerkinformationen der WiiM Home App nachsehen."))
    .setView(input).setNegativeButton(android.R.string.cancel,null).setPositiveButton(tr("Forbind","Connect","Verbinden"),null).show();
  dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->{
   String a=input.getText().toString().trim();
   if(!privateIp(a)){input.setError(tr("Angiv en lokal IPv4-adresse","Enter a local IPv4 address","Lokale IPv4-Adresse eingeben"));return;}
   dialog.dismiss();connectAddress(a);
  });
 }
 void rooms(){
  if(ip.isEmpty()||Renderer.other(ip)){outputsForLeader();return;}
  String leader=ip;
  worker.execute(()->{
   try{
    Set<String> members=members(leader);
    ui(()->{if(leader.equals(ip))manageRooms(leader,members);});
   }catch(Exception e){notice(tr("Kan ikke læse gruppen. Vælg hovedenheden.","Select the group leader","Hauptgerät auswählen"));}
  });
 }
 Set<String> members(String leader)throws Exception{
  JSONObject g=new JSONObject(request(leader,schemes.getOrDefault(leader,"https"),"multiroom:getSlaveList"));
  org.json.JSONArray list=g.optJSONArray("slave_list");
  if(list==null&&g.optInt("slaves",-1)!=0)throw new IOException();
  Set<String> result=new LinkedHashSet<>();
  for(int i=0;list!=null&&i<list.length();i++){
   JSONObject m=list.getJSONObject(i);
   String address=m.optString("ip");
   if(!privateIp(address)||leader.equals(address))continue;
   result.add(address);
   if(!m.optString("name").isEmpty())names.put(address,m.optString("name"));
  }
  return result;
 }
 void manageRooms(String leader,Set<String> members){
  List<String> targets=new ArrayList<>(members);
  for(String d:devices)if(!leader.equals(d)&&privateIp(d)&&!members.contains(d))targets.add(d);
  List<String> labels=new ArrayList<>();
  labels.add(tr("Lydstyrke i hvert rum","Room volumes","Raumlautstärke"));
  labels.add(tr("Indstil hovedenhed","Leader settings","Hauptgerät einstellen"));
  for(String target:targets)labels.add((members.contains(target)?tr("− Fjern  ","− Remove  ","− Entfernen  "):tr("+ Tilføj  ","+ Add  ","+ Hinzufügen  "))+device(target));
  labels.add(tr("Forlad eller opløs gruppe","Leave or dissolve group","Gruppe verlassen oder auflösen"));
  new AlertDialog.Builder(this).setTitle(tr("Multirum","Multiroom","Multiroom")+" · "+names.getOrDefault(leader,leader)+" · "+(1+members.size()))
   .setItems(labels.toArray(new String[0]),(d,w)->{
    if(!ip.equals(leader))return;
    if(w==0){mixer();return;}
    if(w==1){speakers.open(leader);return;}
    if(w==targets.size()+2){
     new AlertDialog.Builder(this).setTitle(labels.get(w)+"?").setNegativeButton(android.R.string.cancel,null)
      .setPositiveButton("OK",(dd,ww)->changeGroup(leader,leader,false)).show();
    }else changeGroup(leader,targets.get(w-2),members.contains(targets.get(w-2)));
   }).setNeutralButton(tr("Søg igen","Rescan","Erneut suchen"),(d,w)->discover()).show();
 }
 void changeGroup(String leader,String target,boolean remove){
  boolean all=target.equals(leader);
  worker.execute(()->{
   try{
    String address=remove||all?leader:target;
    String cmd=all?"multiroom:Ungroup":remove?"multiroom:SlaveKickout:"+target:Room.join(leader,ids.get(leader));
    if(!accepted(request(address,schemes.getOrDefault(address,"https"),cmd)))throw new IOException();
    Set<String> result=Collections.emptySet();
    for(int i=0;i<3;i++){
     Thread.sleep(650);
     result=members(leader);
     if(all?result.isEmpty():result.contains(target)!=remove)break;
    }
    Set<String> confirmed=result;
    boolean success=all?result.isEmpty():result.contains(target)!=remove;
    ui(()->{if(ip.equals(leader)){
     if(!success)notice(tr("Ændringen kunne ikke bekræftes","Change not confirmed","Änderung nicht bestätigt"));
     manageRooms(leader,confirmed);
    }});
   }catch(Exception e){notice(tr("Gruppen kunne ikke ændres","Group change failed","Gruppe nicht geändert"));}
  });
 }
 void outputsForLeader(){
  if(devices.isEmpty()){discover();return;}
  String[] addresses=devices.toArray(new String[0]),labels=addresses.clone();
  for(int i=0;i<labels.length;i++)labels[i]=device(addresses[i]);
  new AlertDialog.Builder(this).setTitle(tr("Vælg WiiM","Choose WiiM","WiiM wählen")).setItems(labels,(d,w)->{select(addresses[w]);rooms();}).show();
 }
 void notice(String msg){ui(()->{report(msg);Toast.makeText(this,msg,Toast.LENGTH_LONG).show();});}
 final ExecutorService deviceChecks=Executors.newFixedThreadPool(5);
 void discover(){outputs();scan(true);}
 void candidate(String address,Set<String> submitted,List<Future<?>> checks,Set<String> found){
  if(!privateIp(address)||!submitted.add(address)||submitted.size()>64)return;
  checks.add(deviceChecks.submit(()->{
   if(!probe(address)||Thread.currentThread().isInterrupted())return;
   found.add(address);
   ui(()->{
    if(!devices.contains(address))devices.add(address);
    searchHint="";reconnect(address);refreshOutputs();
   });
  }));
 }
 void scan(boolean show){
  if(scanning||disposed)return;
  if(show)cast.start();
  renderers.removeIf(k->!k.equals(ip));
  scanning=true;searchHint="";refreshOutputs();
  if(show)report(tr("Søger på lokalnet…","Searching local network…","Suche im lokalen Netzwerk…"));
  String known=prefs.getString("knownWiiM",prefs.getString("lastAddress",""));
  scanner.execute(()->{
   Set<String> submitted=new LinkedHashSet<>(),found=ConcurrentHashMap.newKeySet();
   List<Future<?>> checks=new ArrayList<>();
   WifiManager.MulticastLock lock=null;
   try{
    candidate(known,submitted,checks,found);
    try{
     WifiManager wifi=(WifiManager)getApplicationContext().getSystemService(WIFI_SERVICE);
     if(wifi!=null){lock=wifi.createMulticastLock("homeaudio");lock.acquire();}
    }catch(RuntimeException ignored){}
    long end=SystemClock.elapsedRealtime()+5500;
    try(AirPlay browser=new AirPlay(getSystemService(android.net.nsd.NsdManager.class))){
     Set<String> visited=new HashSet<>();
     discoverSSDP(a->candidate(a,submitted,checks,found),end,url->{
      if(visited.size()>=64||!visited.add(url.toString()))return;
      checks.add(background.submit(()->{
       try{
        Renderer r=Renderer.describe(url,Dlna.request(url,null,null));
        ui(()->{
         Renderer.known.put(r.key,r);renderers.add(r.key);schemes.put(r.key,"dlna");
         searchHint="";refreshOutputs();reconnect(r.key);
        });
       }catch(Exception ignored){}
      }));
     });
     long left=end-SystemClock.elapsedRealtime();
     if(left>0)Thread.sleep(left);
     Map<String,String> announced=browser.collect();
     Map<String,String> apple=browser.apple();
     ui(()->{air.clear();air.putAll(apple);refreshOutputs();});
     for(String a:announced.keySet())candidate(a,submitted,checks,found);
    }
    long deadline=SystemClock.elapsedRealtime()+11000;
    for(Future<?> check:checks)try{
     check.get(Math.max(1,deadline-SystemClock.elapsedRealtime()),TimeUnit.MILLISECONDS);
    }catch(ExecutionException|TimeoutException ignored){}
   }catch(InterruptedException e){Thread.currentThread().interrupt();}
   finally{
    for(Future<?> check:checks)if(!check.isDone())check.cancel(true);
    if(lock!=null&&lock.isHeld())lock.release();
    ui(()->{
     scanning=false;
     int total=devices.size()+renderers.size()+cast.routes.size();
     if(ip.isEmpty())output.setText(tr("Denne telefon","This phone","Dieses Telefon")+"  ·  "+tr("Netværk","Network","Netzwerk")+" "+total+"  ▾");
     if(total==0){
      searchHint=tr("Ingen afspillere fundet. Tjek Wi-Fi.","No players found. Check Wi-Fi.","Keine Geräte. WLAN prüfen.");
     }else searchHint="";
     if(show)report(total==0?searchHint:tr("Afspillere","Players","Geräte")+" · "+total);
     refreshOutputs();
    });
   }
  });
 }
 void discoverSSDP(java.util.function.Consumer<String> found,long end,java.util.function.Consumer<URL> renderer){
  try(DatagramSocket socket=new DatagramSocket()){
   // Prefer Wi-Fi for multicast even if Android selected mobile data as its default route.
   try{
    android.net.ConnectivityManager cm=getSystemService(android.net.ConnectivityManager.class);
    for(android.net.Network network:cm.getAllNetworks()){
     android.net.NetworkCapabilities cap=cm.getNetworkCapabilities(network);
     if(cap!=null&&cap.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)){
      network.bindSocket(socket);break;
     }
    }
   }catch(Exception ignored){}
   socket.setSoTimeout(300);
   long next=0;
   while(SystemClock.elapsedRealtime()<end&&!Thread.currentThread().isInterrupted()){
    if(SystemClock.elapsedRealtime()>=next){
     next=SystemClock.elapsedRealtime()+2150;
     for(String type:new String[]{"urn:schemas-upnp-org:device:MediaRenderer:1","ssdp:all","urn:schemas-upnp-org:service:AVTransport:1"}){
      byte[] q=("M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: "+type+"\r\n\r\n").getBytes("US-ASCII");
      socket.send(new DatagramPacket(q,q.length,InetAddress.getByName("239.255.255.250"),1900));
     }
    }
    try{
     DatagramPacket packet=new DatagramPacket(new byte[4096],4096);socket.receive(packet);
     String data=new String(packet.getData(),0,packet.getLength(),"US-ASCII");
     if(Room.renderer(data)){
      String peer=packet.getAddress().getHostAddress();
      try{renderer.accept(Renderer.location(peer,data));}catch(Exception ignored){}
      found.accept(peer);
     }
    }catch(SocketTimeoutException ignored){}
   }
  }catch(IOException|SecurityException ignored){}
 }
 boolean probe(String a){
  if(!privateIp(a))return false;
  for(String scheme:new String[]{"https","http","https4443"}){
   for(String cmd:new String[]{"getStatusEx","getStatus"}){
    if(Thread.currentThread().isInterrupted())return false;
    try{
     JSONObject j=new JSONObject(request(a,scheme,cmd));
     String id=j.optString("uuid",j.optString("UUID","")).trim();
     String name=j.optString("DeviceName",j.optString("deviceName","")).trim();
     String model=j.optString("project")+" "+j.optString("project_build_name")+" "+j.optString("brand")+" "+j.optString("hardware")+" "+name;
     if(!Room.compatible(model,id,j.has("firmware"),!name.isEmpty(),j.has("project")))continue;
     schemes.put(a,scheme);names.put(a,name.isEmpty()?"WiiM":name);ids.put(a,id);return true;
    }catch(java.net.ConnectException|java.net.SocketTimeoutException|javax.net.ssl.SSLException e){break;}
    catch(Exception ignored){}
   }
  }
  return false;
 }
 void settings(){reset("settings");body.addView(text(tr("Indstillinger","Settings","Einstellungen"),26,ink));option("language",tr("Sprog","Language","Sprache"),language,new String[]{"Dansk","English","Deutsch"});
 option("theme",tr("Tema","Theme","Design"),theme,new String[]{tr("Automatisk","Automatic","Automatisch"),tr("Lyst","Light","Hell"),tr("Mørkt","Dark","Dunkel")});
 body.addView(button(tr("Automatisk tjek for Android-opdateringer","Check for Android updates automatically","Android-Updates automatisch prüfen")+(prefs.getBoolean("autoUpdates",true)?"  ✓":"  ×"),()->{
  prefs.edit().putBoolean("autoUpdates",!prefs.getBoolean("autoUpdates",true)).apply();settings();
 }));
 design();
 body.addView(visuals());
 body.addView(text(tr("VU · LIVE følger appens lyd. DEMO er en animation, også ved netværksafspilning.","LIVE uses app audio. DEMO is animated, including remote playback.","LIVE nutzt App-Ton. DEMO ist animiert, auch bei Netzwerkgeräten."),14,muted));
 body.addView(button("Radio Browser · "+tr("Automatiske logoer","Automatic logos","Automatische Logos")+(prefs.getBoolean("logos",true)?"  ✓":"  ×"),()->{prefs.edit().putBoolean("logos",!prefs.getBoolean("logos",true)).apply();settings();}));
 body.addView(button(tr("Cast · Opdatér ved sangskift","Cast · Refresh on song change","Cast · Bei Titelwechsel aktualisieren")+(prefs.getBoolean("castReload",false)?"  ✓":"  ×"),()->{
  prefs.edit().putBoolean("castReload",!prefs.getBoolean("castReload",false)).apply();settings();
 }));
 body.addView(text(tr("Test til Nest Hub og Google Home. Ved sangskift genstarter radiostreamen kort. Slå fra for uafbrudt lyd og oplysninger ved start.","Test for Nest Hub and Google Home. Song changes briefly restart the radio stream. Turn off for uninterrupted audio and details at start.","Test für Nest Hub und Google Home. Bei Titelwechsel startet der Stream kurz neu. Aus für unterbrechungsfreien Ton und Infos beim Start."),13,muted));
 body.addView(button(tr("Cover til WiiM Home","Artwork for WiiM Home","Cover für WiiM Home")+(prefs.getBoolean("wiimRadio164",true)?"  ✓":"  ×"),()->{
  prefs.edit().putBoolean("wiimRadio164",!prefs.getBoolean("wiimRadio164",true)).apply();settings();
 }));
 body.addView(text(tr("Test med netradio via Android. Kræver onlinecovers og samme wi-fi. Vælg kanalen igen efter ændring. Slå fra for direkte afspilning.","Test internet radio via Android. Requires online covers and the same Wi-Fi. Reselect the station after changing. Turn off for direct playback.","Internetradio über Android testen. Erfordert Online-Cover und dasselbe WLAN. Sender nach Änderung neu wählen. Ausschalten für direkte Wiedergabe."),13,muted));
 body.addView(button(tr("Onlinecovers og DR-info","Online covers and DR info","Online-Cover und DR-Info")+(pictures.enabled()?"  ✓":"  ×"),()->{
  prefs.edit().putBoolean("onlineArt",!pictures.enabled()).apply();refreshArt();if(index>=0&&playback!=null)loadCover(playback.source);settings();
 }));
 body.addView(text(tr("Kunstner og titel bruges til covers hos Apple og MusicBrainz.","Artist and title are used to find covers on Apple and MusicBrainz.","Interpret und Titel für Cover bei Apple und MusicBrainz."),12,muted));
 body.addView(button(tr("WiiM · Højttaler og lyd","WiiM · Speaker and sound","WiiM · Lautsprecher und Klang"),()->{if(Renderer.other(ip))volumeDialog();else speakers.open(ip);}));
 body.addView(button(tr("Multirum","Multiroom","Multiroom"),this::rooms));body.addView(button(tr("Vælg lydudgang","Choose output","Audioausgabe wählen"),this::outputs));body.addView(button(tr("Find afspillere","Find players","Geräte suchen"),this::discover));body.addView(button(tr("IP-adresse","IP address","IP-Adresse"),this::manual));body.addView(button(tr("Søg efter opdateringer","Check for updates","Nach Updates suchen"),()->checkUpdates(true)));body.addView(button("Equalizer",this::profiles));body.addView(button(tr("Om Home Audio Player","About Home Audio Player","Über Home Audio Player"),this::about));attach(body,status,new LinearLayout.LayoutParams(-1,-2));body.addView(text(tr("Udviklet af HDUUS i samarbejde med ChatGPT","Developed by HDUUS with ChatGPT","Entwickelt von HDUUS mit ChatGPT"),13,muted));}
 final Runnable poll=new Runnable(){public void run(){if(disposed)return;retryConnection();if(!ip.isEmpty()&&!remotePoll){remotePoll=true;String a=ip;worker.execute(()->{try{JSONObject j=new JSONObject(request(a,schemes.getOrDefault(a,"https"),"getPlayerStatus"));String s=j.optString("status","").toLowerCase(Locale.ROOT);ui(()->{if(ip.equals(a)){failures=0;source=Renderer.other(a)?outputType():Speaker.source(j.optString("mode"));
 if("stop".equals(s)||"0".equals(j.optString("mode")))source=tr("Inaktiv","Idle","Inaktiv");
 else if(source.isEmpty())source=tr("Ukendt kilde","Unknown source","Unbekannte Quelle");
 updateOutput();remoteInfo(j);wiimMuted="1".equals(j.optString("mute"));try{remoteVolume=Integer.parseInt(j.optString("vol","-1"));}catch(Exception ignored){remoteVolume=-1;}updateVolume();active(s.equals("play")||s.equals("playing"));if(playing)report(tr("Afspiller","Playing","Wiedergabe"));else if(s.equals("pause"))report("Pause");else if(s.equals("stop"))report(tr("Stoppet","Stopped","Gestoppt"));}});}catch(Exception e){ui(()->{if(ip.equals(a)){failures++;if(failures>=2&&playback!=null&&wiiMView==null)playback.unfollow();source=tr("Ingen forbindelse","Offline","Offline");updateOutput();remoteVolume=-1;updateVolume();active(false);report(tr("Enheden svarer ikke","Device not responding","Gerät antwortet nicht"));}});}finally{ui(()->remotePoll=false);}});}handler.postDelayed(this,foregroundUI?1800:4500);}};
 void showDestination(String addr){
  if(playback!=null)playback.unfollow();observed="";
  source="";failures=0;rememberOutput(addr);observed="";remoteStation="";remoteSong="";extraSong="";wiimQuality="";nextMeta=0;duration=position=0;
  ip=addr;if(eqButton!=null)eqButton.setText(eqLabel());remoteVolume=-1;wiimMuted=false;
  lastPhoneVolume=phoneVolume();updateVolume();
  output.setText(addr.isEmpty()?tr("Lydudgang: Denne telefon","Output: This phone","Ausgabe: Dieses Telefon"):tr("Lydudgang: WiiM ","Output: WiiM ","Ausgabe: WiiM ")+addr);
  updateOutput();
 }
 void select(String addr){
  if(addr.startsWith("cast:"))schemes.put(addr,"cast");
  if(playback!=null&&playback.transferring)return;
  if(addr.equals(ip)){rememberOutput(addr);return;}
  if(playback!=null&&playback.playing&&playback.source!=null&&
      (ip.isEmpty()&&playback.hasLocal()||streaming())){
   report(tr("Skifter lydudgang…","Switching output…","Ausgabewechsel…"));
   playback.switchOutput(addr,schemes.getOrDefault(addr,"https"));return;
  }
  if(playback!=null)playback.sleep(0);
  release();showDestination(addr);index=-1;current="";
  title.setText(tr("Vælg musik eller radio","Choose music or radio","Musik oder Radio wählen"));
  report(tr("Klar","Ready","Bereit"));active(false);refreshArt();
 }
 void playRadio(String[] s){cast.attempt++;if(!page.equals("home"))home();else scroll.scrollTo(0,0);rememberOutput(ip);observed="";remoteStation="";remoteSong="";extraSong="";wiimQuality="";nextMeta=0;duration=0;if(streaming())playback.finish();index=-1;recentStation=s[0];prefs.edit().putString("recent",recentStation).apply();current=s[0];title.setText(current);refreshArt();if(ip.isEmpty())playLocal(Uri.parse(s[1]));
 else if(playback!=null){
  startService(new Intent(this,PlaybackService.class));
  playback.playRemote(ip,schemes.getOrDefault(ip,"https"),files,-1,repeat,shuffle,Uri.parse(s[1]),s[0]);
 }else notice(tr("Prøv igen","Try again","Erneut versuchen"));}
 void pick(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("audio/*");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);startActivityForResult(i,42);}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==82&&result==RESULT_OK&&data!=null&&data.getData()!=null){logos.save(data.getData());return;}if(request!=42||result!=RESULT_OK||data==null)return;files.clear();if(data.getClipData()!=null){for(int i=0;i<data.getClipData().getItemCount();i++)rememberFile(data.getClipData().getItemAt(i).getUri());}else if(data.getData()!=null)rememberFile(data.getData());if(!files.isEmpty()){index=0;playFile();home();}}
 void playFile(){cast.attempt++;rememberOutput(ip);observed="";remoteStation="";remoteSong="";extraSong="";wiimQuality="";nextMeta=0;duration=0;Uri u=files.get(index);String name=u.getLastPathSegment();try(android.database.Cursor c=getContentResolver().query(u,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())name=c.getString(0);}catch(Exception ignored){}if(playback!=null&&playback.tracks.containsKey(u))name=playback.displayName(u);title.setText(name);current=name;refreshArt();loadCover(u);if(ip.isEmpty())playLocal(u);
 else if(playback!=null){
  startService(new Intent(this,PlaybackService.class));
  playback.playOn(ip,schemes.getOrDefault(ip,"https"),files,index,repeat,shuffle);
 }else notice(tr("Prøv igen","Try again","Erneut versuchen"));}
 final ServiceConnection connection=new ServiceConnection(){
 public void onServiceConnected(ComponentName n,IBinder binder){if(disposed||exiting)return;playback=((PlaybackService.LocalBinder)binder).get();bound=true;if(exiting)return;playback.repeatOne=prefs.getBoolean("one",false);for(Dlna.Entry t:playback.tracks.values())labels.put(t.uri,t.label());playback.listener=()->syncPlayback();if(!streaming()&&!playback.hasLocal()&&discoveryStarted)reconnectKnown();
 if(streaming()){
  ip=playback.destination;schemes.put(ip,playback.protocol);files.clear();files.addAll(playback.queue);
  updateOutput();if(eqButton!=null)eqButton.setText(eqLabel());syncPlayback();return;
 }if(pendingAudio!=null){Uri u=pendingAudio;String t=pendingTitle;pendingAudio=null;beginPlayback(u,t);}else if(playback.hasLocal()){if(playback.index>=0||files.isEmpty()){files.clear();files.addAll(playback.queue);}syncPlayback();}}
 public void onServiceDisconnected(ComponentName n){playback=null;bound=false;}
 };
 void syncPlayback(){
 if(disposed||playback==null)return;
 if((streaming()||playback.hasLocal())&&!ip.equals(playback.destination)){
  schemes.put(playback.destination,playback.protocol);showDestination(playback.destination);
 }
 if(!ip.isEmpty()&&!streaming())return;index=playback.index;if(!playback.name.isEmpty()&&!playback.name.equals(current)){current=playback.name;title.setText(current);refreshArt();}if(index>=0){if(artworkUri!=null&&!artworkUri.equals(playback.source))refreshArt();loadCover(playback.source);}active(playback.playing);report(playback.status);}
 boolean streaming(){return playback!=null&&playback.remote();}
 void release(){pendingAudio=null;active(false);if(playback!=null&&(playback.hasLocal()||playback.remote()))playback.stopPlayback();}
 void beginPlayback(Uri u,String name){try{startService(new Intent(this,PlaybackService.class));playback.begin(u,name,files,index,repeat,shuffle);}catch(Exception e){report(tr("Afspilningsfejl: ","Playback error: ","Wiedergabefehler: ")+e.getMessage());}}
 void playLocal(Uri u){if(playback==null){pendingAudio=u;pendingTitle=String.valueOf(title.getText());report(tr("Indlæser...","Loading...","Laden..."));return;}beginPlayback(u,String.valueOf(title.getText()));}
 void toggle(){if(streaming()){playback.toggle();return;}if(!ip.isEmpty()){send("setPlayerCmd:onepause");return;}if(playback!=null)playback.toggle();}
 void stop(){cast.attempt++;if(streaming()){playback.stopPlayback();active(false);report(tr("Stoppet","Stopped","Gestoppt"));}else if(!ip.isEmpty())send("setPlayerCmd:stop");else{release();report(tr("Stoppet","Stopped","Gestoppt"));}}
 void step(int n){if(streaming()){playback.step(n);return;}if(!ip.isEmpty()){send("setPlayerCmd:"+(n>0?"next":"prev"));return;}if(playback!=null)playback.step(n);}
 Button eqButton;
 String eqLabel(){if(Renderer.other(ip))return tr("Lydstyrke","Volume","Lautstärke");return "Equalizer  ·  "+prefs.getString("profile:"+ip,ip.isEmpty()?tr("Vælg","Choose","Wählen"):"WiiM")+"  ▾";}
 void saveProfile(String value){
  prefs.edit().putString("profile:"+ip,value).apply();
  if(eqButton!=null)eqButton.setText(eqLabel());
 }
 void profiles(){if(Renderer.other(ip)){volumeDialog();return;}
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
    }else if(playback!=null&&playback.hasLocal()&&playback.ready)equalizer();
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
 String outputType(){return ip.startsWith("dlna:")?"DLNA":ip.startsWith("cast:")?"Cast":"WiiM";}
 void updateVolume(){
  if(miniVolume!=null)miniVolume.setText(ip.isEmpty()?(audio.isStreamMute(3)?"🔇":phoneVolume()+"%"):(wiimMuted?"🔇":remoteVolume<0?"♪":remoteVolume+"%"));
  if(level!=null&&!level.isPressed())level.setProgress(ip.isEmpty()?audio.getStreamVolume(3):Math.max(0,remoteVolume));if(volumeLabel!=null)volumeLabel.setText(tr("Telefonens lydstyrke: ","Phone volume: ","Telefonlautstärke: ")+phoneVolume()+" %"+(ip.isEmpty()?"":remoteVolume>=0?"  ·  "+outputType()+": "+remoteVolume+" %"+(wiimMuted?" 🔇":""):"  ·  "+outputType()));}
 final Runnable volumeTick=new Runnable(){public void run(){if(disposed)return;int v=phoneVolume();lastPhoneVolume=v;updateVolume();refreshTools();handler.postDelayed(this,450);}};
 String stationCountry(String n){if(directory.custom(n))return directory.region(n);if(n.startsWith("SR "))return tr("Sverige","Sweden","Schweden");if(n.startsWith("NRK"))return tr("Norge","Norway","Norwegen");if(n.startsWith("WDR")||n.equals("1LIVE")||n.equals("COSMO")||n.equals("Deutschlandfunk"))return tr("Tyskland","Germany","Deutschland");if(n.equals("Radio Caroline"))return tr("Storbritannien","United Kingdom","Großbritannien");if(n.startsWith("France")||n.equals("franceinfo")||n.equals("FIP")||n.startsWith("Mouv"))return tr("Frankrig","France","Frankreich");if(n.startsWith("NPO"))return tr("Nederlandene","Netherlands","Niederlande");if(n.startsWith("Radio Swiss"))return tr("Schweiz","Switzerland","Schweiz");if(n.startsWith("SomaFM"))return "USA";return tr("Danmark","Denmark","Dänemark");}
 void chooseCountry(){String[] a={tr("Alle lande","All countries","Alle Länder"),tr("Danmark","Denmark","Dänemark"),tr("Sverige","Sweden","Schweden"),tr("Norge","Norway","Norwegen"),tr("Tyskland","Germany","Deutschland"),tr("Storbritannien","United Kingdom","Großbritannien"),tr("Frankrig","France","Frankreich"),tr("Nederlandene","Netherlands","Niederlande"),tr("Schweiz","Switzerland","Schweiz"),"USA"};LinkedHashSet<String> countries=new LinkedHashSet<>(Arrays.asList(a));
 for(String[] station:stations){String c=stationCountry(station[0]);if(!c.isEmpty())countries.add(c);}
 String[] choices=countries.toArray(new String[0]);
 new AlertDialog.Builder(this).setTitle(tr("Vælg land","Select country","Land wählen")).setItems(choices,(d,w)->{country=choices[w];radio();}).show();}
 void rememberFile(Uri u){try{getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}files.add(u);}
 boolean advance(){if(files.isEmpty())return false;if(shuffle&&files.size()>1){index=(index+1+new Random().nextInt(files.size()-1))%files.size();return true;}if(index+1<files.size()){index++;return true;}if(repeat){index=0;return true;}return false;}
 void savePlaylist(){if(files.isEmpty()){report(tr("Tilføj musik først.","Add music first.","Zuerst Musik hinzufügen."));return;}EditText input=new EditText(this);input.setHint(tr("Navn på musikliste","Playlist name","Name der Wiedergabeliste"));new AlertDialog.Builder(this).setTitle(tr("Gem musikliste","Save playlist","Wiedergabeliste speichern")).setView(input).setNegativeButton(tr("Annuller","Cancel","Abbrechen"),null).setPositiveButton(tr("Gem","Save","Speichern"),(d,w)->{String n=input.getText().toString().trim();if(n.isEmpty())return;org.json.JSONArray a=new org.json.JSONArray();for(Uri u:files){
 Dlna.Entry t=playback==null?null:playback.tracks.get(u);
 if(t==null)a.put(u.toString());
 else a.put(new org.json.JSONArray().put(u.toString()).put(t.title).put(t.artist).put(t.art).put(t.album));
 }prefs.edit().putString("playlist:"+n,a.toString()).apply();report(tr("Musikliste gemt","Playlist saved","Wiedergabeliste gespeichert"));}).show();}
 void loadPlaylist(){ArrayList<String> names=new ArrayList<>();for(String k:prefs.getAll().keySet())if(k.startsWith("playlist:"))names.add(k.substring(9));Collections.sort(names);if(names.isEmpty()){report(tr("Ingen gemte musiklister","No saved playlists","Keine gespeicherten Listen"));return;}String[] a=names.toArray(new String[0]);new AlertDialog.Builder(this).setTitle(tr("Åbn musikliste","Open playlist","Wiedergabeliste öffnen")).setItems(a,(d,w)->{try{org.json.JSONArray j=new org.json.JSONArray(prefs.getString("playlist:"+a[w],"[]"));release();files.clear();index=-1;for(int i=0;i<j.length();i++){
 org.json.JSONArray data=j.optJSONArray(i);
 if(data==null){files.add(Uri.parse(j.getString(i)));continue;}
 Dlna.Entry track=new Dlna.Entry();track.uri=Uri.parse(data.getString(0));track.title=data.getString(1);track.artist=data.getString(2);track.art=data.getString(3);track.album=data.getString(4);
 files.add(track.uri);labels.put(track.uri,track.label());if(playback!=null)playback.tracks.put(track.uri,track);
 }music();report(tr("Musikliste åbnet","Playlist opened","Wiedergabeliste geöffnet"));}catch(Exception e){report(tr("Kunne ikke åbne musikliste","Could not open playlist","Öffnen fehlgeschlagen"));}}).setNeutralButton(tr("Slet liste","Delete list","Liste löschen"),(d,w)->new AlertDialog.Builder(this).setTitle(tr("Slet musikliste","Delete playlist","Wiedergabeliste löschen")).setItems(a,(dd,ww)->{prefs.edit().remove("playlist:"+a[ww]).apply();report(tr("Musikliste slettet","Playlist deleted","Liste gelöscht"));}).show()).show();}
 static boolean privateIp(String a){return Room.privateIp(a);}
 String request(String a,String scheme,String cmd)throws Exception{return http(a,scheme,cmd);}
 static String http(String a,String scheme,String cmd)throws Exception{if(Renderer.other(a))return Renderer.dispatch(a,cmd);if(!privateIp(a))throw new IOException("Local IPv4 only");URL url=new URL((scheme.equals("https4443")?"https://"+a+":4443":scheme+"://"+a)+"/httpapi.asp?command="+URLEncoder.encode(cmd,"UTF-8").replace("+","%20"));HttpURLConnection c=(HttpURLConnection)url.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(1800);c.setReadTimeout(2500);if(c instanceof HttpsURLConnection){SSLContext sc=SSLContext.getInstance("TLS");sc.init(null,new TrustManager[]{new X509TrustManager(){public java.security.cert.X509Certificate[] getAcceptedIssuers(){return new java.security.cert.X509Certificate[0];}public void checkClientTrusted(java.security.cert.X509Certificate[] c,String a){}public void checkServerTrusted(java.security.cert.X509Certificate[] c,String a){}}},null);HttpsURLConnection h=(HttpsURLConnection)c;h.setSSLSocketFactory(sc.getSocketFactory());h.setHostnameVerifier((host,session)->host.equals(a));}try(InputStream in=c.getInputStream();ByteArrayOutputStream o=new ByteArrayOutputStream()){byte[] b=new byte[2048];int n;while((n=in.read(b))!=-1){o.write(b,0,n);if(o.size()>131072)throw new IOException("Response too large");}return o.toString("UTF-8").trim();}finally{c.disconnect();}}
 void send(String cmd){String a=ip;worker.execute(()->{try{String r=request(a,schemes.getOrDefault(a,"https"),cmd);boolean ok=r.equalsIgnoreCase("OK");if(!ok)try{ok=new JSONObject(r).optString("status").equalsIgnoreCase("OK");}catch(Exception ignored){}final String msg=ok?tr("Kommando sendt","Command sent","Befehl gesendet"):tr("Enheden afviste kommandoen: ","Command rejected: ","Befehl abgelehnt: ")+r;ui(()->{if(ip.equals(a))report(msg);});}catch(Exception e){ui(()->report(tr("Enheden svarer ikke: ","Device not responding: ","Gerät antwortet nicht: ")+e.getMessage()));}});}
 @Override public Object onRetainNonConfigurationInstance(){return new ArrayList<>(files);}
 @Override protected void onSaveInstanceState(Bundle b){
  super.onSaveInstanceState(b);b.putBoolean("full",full);b.putString("ip",ip);b.putString("scheme",schemes.getOrDefault(ip,"https"));b.putString("page",page);b.putString("track",current);b.putStringArrayList("devices",devices);if(files.size()<100)b.putParcelableArrayList("files",files);
 }
 @Override protected void onDestroy(){if(wiiMView!=null)wiiMView.screen.dismiss();disposed=true;cast.close();handler.removeCallbacksAndMessages(null);if(playback!=null)playback.listener=null;try{unbindService(connection);}catch(Exception ignored){}if(outputDialog!=null)outputDialog.dismiss();background.shutdownNow();scanner.shutdownNow();deviceChecks.shutdownNow();worker.shutdownNow();super.onDestroy();}
}
