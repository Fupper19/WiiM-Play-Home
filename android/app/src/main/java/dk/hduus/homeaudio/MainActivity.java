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
 final int mint=Color.rgb(85,230,198), bg=Color.rgb(9,14,17);
 final ExecutorService worker=Executors.newSingleThreadExecutor();
 final Handler handler=new Handler(Looper.getMainLooper());
 final ArrayList<String[]> stations=new ArrayList<>();
 final ArrayList<Uri> files=new ArrayList<>();
 final ArrayList<String> devices=new ArrayList<>();
 final HashMap<String,String> schemes=new HashMap<>();
 LinearLayout root, list; TextView status, title, output; EditText query; SeekBar volume;
 MediaPlayer player; String ip="", current=""; int index=-1; boolean disposed=false;
 TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setPadding(8,8,8,8);return t;}
 Button button(String s,Runnable action){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(mint);b.setOnClickListener(v->action.run());return b;}
 LinearLayout row(){LinearLayout r=new LinearLayout(this);r.setOrientation(0);return r;}
 void report(String s){if(!disposed)status.setText(s);}
 void ui(Runnable r){runOnUiThread(()->{if(!disposed)r.run();});}
 @Override public void onCreate(Bundle b){super.onCreate(b);
  root=new LinearLayout(this);root.setOrientation(1);root.setPadding(18,16,18,16);root.setBackgroundColor(bg);
  setContentView(root);
  LinearLayout header=row();ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.logo);header.addView(logo,new LinearLayout.LayoutParams(66,66));header.addView(text("Home Audio Player",23,mint));root.addView(header);
  root.addView(text("unofficial controller for wiim devices",12,Color.LTGRAY));
  output=text("Lydudgang: Denne telefon",16,mint);root.addView(output);
  LinearLayout out=row();out.addView(button("Telefon",()->select("")));out.addView(button("Find WiiM",this::discover));out.addView(button("IP-adresse",this::manual));root.addView(out);
  title=text("Vælg musik eller radio",24,Color.WHITE);root.addView(title);
  status=text("Klar",14,mint);root.addView(status);
  LinearLayout controls=row();controls.addView(button("Forrige",()->step(-1)));controls.addView(button("Play / pause",this::toggle));controls.addView(button("Stop",this::stop));controls.addView(button("Næste",()->step(1)));root.addView(controls);
  volume=new SeekBar(this);volume.setMax(100);volume.setProgress(50);root.addView(volume);
  volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){} public void onProgressChanged(SeekBar s,int p,boolean u){if(u&&ip.isEmpty()&&player!=null)player.setVolume(p/100f,p/100f);}public void onStopTrackingTouch(SeekBar s){if(!ip.isEmpty())send("setPlayerCmd:vol:"+s.getProgress());}});
  LinearLayout nav=row();nav.addView(button("Radio",this::showRadio));nav.addView(button("Musik på telefon",this::pick));nav.addView(button("Om",()->new AlertDialog.Builder(this).setTitle("Home Audio Player 1.0 beta").setMessage("Uofficiel WiiM-controller.\nScott Shumate (ShumaTech), original WiiM Play.\nHDUUS i samarbejde med ChatGPT.\nGPL v3 eller nyere.").setPositiveButton("OK",null).show()));root.addView(nav);
  query=new EditText(this);query.setSingleLine();query.setHint("Søg radio");root.addView(query);
  ScrollView scroll=new ScrollView(this);list=new LinearLayout(this);list.setOrientation(1);scroll.addView(list);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  try(BufferedReader r=new BufferedReader(new InputStreamReader(getAssets().open("radio.txt"),"UTF-8"))){String line;while((line=r.readLine())!=null){String[] a=line.split("\\|",2);if(a.length==2)stations.add(a);}}catch(Exception e){report(e.toString());}
  query.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){showRadio();}public void afterTextChanged(android.text.Editable e){}});
  showRadio();
 }
 void showRadio(){list.removeAllViews();String q=query.getText().toString().toLowerCase(Locale.ROOT);for(String[] s:stations)if(s[0].toLowerCase(Locale.ROOT).contains(q))list.addView(button(s[0],()->playRadio(s)));}
 void select(String addr){release();ip=addr;index=-1;current="";output.setText(addr.isEmpty()?"Lydudgang: Denne telefon":"Lydudgang: WiiM "+addr);title.setText("Vælg musik eller radio");report("Klar");}
 void playRadio(String[] s){index=-1;current=s[0];title.setText(current);if(ip.isEmpty())playLocal(Uri.parse(s[1]));else send("setPlayerCmd:play:"+s[1]);}
 void pick(){if(!ip.isEmpty()){report("Lokale filer afspilles på telefonen. Vælg Telefon først.");return;}Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("audio/*");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);startActivityForResult(i,42);}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request!=42||result!=RESULT_OK||data==null||!ip.isEmpty())return;files.clear();if(data.getClipData()!=null){for(int i=0;i<data.getClipData().getItemCount();i++)files.add(data.getClipData().getItemAt(i).getUri());}else if(data.getData()!=null)files.add(data.getData());if(!files.isEmpty()){index=0;playFile();}}
 void playFile(){Uri u=files.get(index);String name=u.getLastPathSegment();try(android.database.Cursor c=getContentResolver().query(u,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())name=c.getString(0);}catch(Exception ignored){}title.setText(name);playLocal(u);}
 void release(){if(player!=null){player.release();player=null;}}
 void playLocal(Uri u){release();try{MediaPlayer p=new MediaPlayer();player=p;p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());p.setDataSource(this,u);p.setVolume(volume.getProgress()/100f,volume.getProgress()/100f);p.setOnPreparedListener(m->{if(player==m){m.start();report("Afspiller");}});p.setOnCompletionListener(m->{if(player==m&&index>=0&&index+1<files.size()){index++;playFile();}else report("Færdig");});p.setOnErrorListener((m,a,b)->{report("Kunne ikke afspille lyd ("+a+"/"+b+")");return true;});p.prepareAsync();report("Indlæser...");}catch(Exception e){release();report("Afspilningsfejl: "+e.getMessage());}}
 void toggle(){if(!ip.isEmpty()){send("setPlayerCmd:onepause");return;}try{if(player!=null){if(player.isPlaying()){player.pause();report("Pause");}else{player.start();report("Afspiller");}}}catch(Exception e){report("Vent på indlæsning");}}
 void stop(){if(!ip.isEmpty())send("setPlayerCmd:stop");else{release();report("Stoppet");}}
 void step(int n){if(!ip.isEmpty()){send("setPlayerCmd:"+(n>0?"next":"prev"));return;}if(index>=0&&index+n>=0&&index+n<files.size()){index+=n;playFile();}}
 static boolean privateIp(String a){if(!a.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}"))return false;String[] s=a.split("\\.");int[] n=new int[4];for(int i=0;i<4;i++){n[i]=Integer.parseInt(s[i]);if(n[i]>255)return false;}return n[0]==10||(n[0]==192&&n[1]==168)||(n[0]==172&&n[1]>=16&&n[1]<=31)||(n[0]==169&&n[1]==254);}
 String request(String a,String scheme,String cmd)throws Exception{if(!privateIp(a))throw new IOException("Kun lokal IPv4");URL url=new URL(scheme+"://"+a+"/httpapi.asp?command="+URLEncoder.encode(cmd,"UTF-8"));HttpURLConnection c=(HttpURLConnection)url.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(1800);c.setReadTimeout(2500);if(c instanceof HttpsURLConnection){SSLContext sc=SSLContext.getInstance("TLS");sc.init(null,new TrustManager[]{new X509TrustManager(){public java.security.cert.X509Certificate[] getAcceptedIssuers(){return new java.security.cert.X509Certificate[0];}public void checkClientTrusted(java.security.cert.X509Certificate[] c,String a){}public void checkServerTrusted(java.security.cert.X509Certificate[] c,String a){}}},null);HttpsURLConnection h=(HttpsURLConnection)c;h.setSSLSocketFactory(sc.getSocketFactory());h.setHostnameVerifier((host,session)->host.equals(a));}try(InputStream in=c.getInputStream();ByteArrayOutputStream o=new ByteArrayOutputStream()){byte[] b=new byte[2048];int n;while((n=in.read(b))!=-1){o.write(b,0,n);if(o.size()>131072)throw new IOException("Svar for stort");}return o.toString("UTF-8").trim();}finally{c.disconnect();}}
 boolean probe(String a){if(!privateIp(a))return false;for(String s:new String[]{"https","http"})try{JSONObject j=new JSONObject(request(a,s,"getStatusEx"));String id=j.toString().toLowerCase(Locale.ROOT);if((id.contains("wiim")||id.contains("linkplay"))&&(j.has("uuid")||j.has("firmware")||j.has("project"))){schemes.put(a,s);return true;}}catch(Exception ignored){}return false;}
 void send(String cmd){String a=ip;worker.execute(()->{try{String r=request(a,schemes.getOrDefault(a,"https"),cmd);boolean ok=r.equalsIgnoreCase("OK");if(!ok)try{ok=new JSONObject(r).optString("status").equalsIgnoreCase("OK");}catch(Exception ignored){}final String msg=ok?"Kommando sendt":"WiiM afviste kommandoen: "+r;ui(()->{if(ip.equals(a))report(msg);});}catch(Exception e){ui(()->report("WiiM svarer ikke: "+e.getMessage()));}});}
 void manual(){EditText input=new EditText(this);input.setHint("192.168.1.100");new AlertDialog.Builder(this).setTitle("WiiM IP-adresse").setView(input).setNegativeButton("Annuller",null).setPositiveButton("Forbind",(d,w)->{String a=input.getText().toString().trim();report("Søger...");worker.execute(()->{boolean ok=probe(a);ui(()->{if(ok)select(a);else report("WiiM ikke fundet på "+a);});});}).show();}
 void discover(){report("Søger på lokalnet...");worker.execute(()->{LinkedHashSet<String> candidates=new LinkedHashSet<>();WifiManager.MulticastLock lock=null;try{WifiManager wifi=(WifiManager)getApplicationContext().getSystemService(WIFI_SERVICE);if(wifi!=null){lock=wifi.createMulticastLock("homeaudio");lock.acquire();}try(DatagramSocket socket=new DatagramSocket()){socket.setSoTimeout(350);byte[] q=("M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: ssdp:all\r\n\r\n").getBytes("US-ASCII");socket.send(new DatagramPacket(q,q.length,InetAddress.getByName("239.255.255.250"),1900));long end=SystemClock.elapsedRealtime()+3000;while(SystemClock.elapsedRealtime()<end&&candidates.size()<24){try{DatagramPacket p=new DatagramPacket(new byte[4096],4096);socket.receive(p);String a=p.getAddress().getHostAddress();if(privateIp(a))candidates.add(a);}catch(SocketTimeoutException ignored){}}}}catch(Exception ignored){}finally{if(lock!=null&&lock.isHeld())lock.release();}ArrayList<String> found=new ArrayList<>();for(String a:candidates)if(probe(a))found.add(a);ui(()->{if(found.isEmpty()){report("Ingen WiiM fundet. Prøv IP-adresse.");return;}String[] a=found.toArray(new String[0]);new AlertDialog.Builder(this).setTitle("Vælg WiiM").setItems(a,(d,w)->select(a[w])).show();report("Fundet "+a.length+" enheder");});});}
 @Override protected void onDestroy(){disposed=true;release();worker.shutdownNow();super.onDestroy();}
}
