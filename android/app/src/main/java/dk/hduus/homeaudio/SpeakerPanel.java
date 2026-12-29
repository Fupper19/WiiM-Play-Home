// SPDX-License-Identifier: GPL-3.0-or-later
package dk.hduus.homeaudio;

import android.app.*;
import android.widget.*;
import android.content.DialogInterface;
import org.json.*;
import java.util.*;
import java.io.IOException;

final class SpeakerPanel {
 private final MainActivity a;
 private static final String PLUGIN="http://moddevices.com/plugins/caps/Eq10HP";
 private static final String[] BANDS={"band31hz","band63hz","band125hz","band4khz","band8khz","band16khz"};
 SpeakerPanel(MainActivity activity){a=activity;}
 private String t(String da,String en,String de){return a.tr(da,en,de);}
 private String rename(){return t("Omdøb højttaler","Rename speaker","Lautsprecher umbenennen");}
 private String sound(){return t("Bas, diskant og balance","Bass, treble and balance","Bass, Höhen und Balance");}
 private String cancel(){return t("Annuller","Cancel","Abbrechen");}
 private String save(){return t("Gem","Save","Speichern");}
 private String call(String ip,String cmd)throws Exception{
  return a.request(ip,a.schemes.getOrDefault(ip,"https"),cmd);
 }
 void open(String ip){
  if(ip.isEmpty()){a.outputs();return;}
  new AlertDialog.Builder(a).setTitle(a.device(ip)).setItems(new String[]{rename(),sound(),t("Enhedsinfo","Device info","Geräteinfo"),t("Lydindgang","Audio input","Audioeingang"),t("Lydstyrketrin","Volume step","Lautstärkeschritte")},(d,w)->{

   a.worker.execute(()->{
    String expected=a.ids.getOrDefault(ip,"");
    if(!a.probe(ip)||(!expected.isEmpty()&&!expected.equals(a.ids.get(ip)))){
     a.notice(t("Kontrollér højttaleren","Check speaker","Lautsprecher prüfen"));return;
    }
    if(w==0)a.ui(()->rename(ip));else if(w==1)readControls(ip);else if(w==2)status(ip);else if(w==3)a.ui(()->input(ip));else a.ui(()->step(ip));
   });
  }).show();
 }
 private void status(String ip){
  try{
   JSONObject j=new JSONObject(call(ip,"getStatusEx"));
   JSONObject player=new JSONObject(call(ip,"getPlayerStatus"));
   String source=Speaker.source(player.optString("mode"));
   String info=t("Model","Model","Modell")+"  ·  "+j.optString("project",j.optString("hardware","—"))+
    "\nFirmware  ·  "+j.optString("firmware","—")+"\nIP  ·  "+ip+
    "\n"+t("Kilde","Source","Quelle")+"  ·  "+(source.isEmpty()?"—":source)+
    "\n"+t("Lydstyrke","Volume","Lautstärke")+"  ·  "+player.optString("vol","—")+" %";
   a.ui(()->new AlertDialog.Builder(a).setTitle(a.device(ip)).setMessage(info).setPositiveButton("OK",null).show());
  }catch(Exception e){a.notice(t("Kan ikke læse status","Status unavailable","Status nicht verfügbar"));}
 }
 private void input(String ip){
  String[] modes={"wifi","bluetooth","line-in","optical","usb","hdmi"};
  String[] labels={"Wi-Fi","Bluetooth","Line In / AUX","Optical","USB","HDMI"};
  new AlertDialog.Builder(a).setTitle(t("Vælg indgang · afhænger af model","Input · depends on model","Eingang · modellabhängig"))
   .setItems(labels,(d,w)->{
    if(ip.equals(a.ip)&&a.streaming()){
     a.notice(t("Stop musikken før du skifter indgang","Stop playback before changing input","Erst Wiedergabe stoppen"));return;
    }
    a.worker.execute(()->{
     try{
      if(!MainActivity.accepted(call(ip,"setPlayerCmd:switchmode:"+modes[w])))throw new IOException();
      Thread.sleep(650);
      String actual=Speaker.source(new JSONObject(call(ip,"getPlayerStatus")).optString("mode"));
      a.notice(actual.isEmpty()?t("Indgang ikke bekræftet","Input not confirmed","Eingang nicht bestätigt"):a.device(ip)+" · "+actual);
     }catch(Exception e){a.notice(t("Indgang ikke tilgængelig","Input unavailable","Eingang nicht verfügbar"));}
    });
   }).show();
 }
 private void step(String ip){
  String key="volumeStep:"+ip;
  int[] steps={1,2,5,10};int current=a.prefs.getInt(key,2),selected=1;
  for(int i=0;i<steps.length;i++)if(steps[i]==current)selected=i;
  new AlertDialog.Builder(a).setTitle(t("Lydstyrketrin i appen","App volume step","Lautstärkeschritte"))
    .setSingleChoiceItems(new String[]{"1 %","2 %","5 %","10 %"},selected,(d,w)->{a.prefs.edit().putInt(key,steps[w]).apply();d.dismiss();}).show();
 }
 private void rename(String ip){
  EditText field=new EditText(a);field.setSingleLine();field.setText(a.names.get(ip));field.selectAll();
  AlertDialog dialog=new AlertDialog.Builder(a).setTitle(rename()).setView(field)
   .setMessage(t("Navnet ændres på selve højttaleren.","Changes the speaker name on the device.","Ändert den Namen direkt am Gerät."))
   .setNegativeButton(cancel(),null).setPositiveButton(save(),null).show();
  dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->{
   String next=field.getText().toString().trim();
   if(!Speaker.validName(next)){field.setError(t("Brug et kort navn uden specialtegn (32 byte)","Use a short name (32 bytes)","Kurzen Namen wählen (32 Bytes)"));return;}
   dialog.dismiss();
   a.worker.execute(()->{
    try{
     if(!MainActivity.accepted(call(ip,"setDeviceName:"+next)))throw new IOException();
     for(int i=0;i<3;i++){
      Thread.sleep(500);
      JSONObject j=new JSONObject(call(ip,"getStatusEx"));
      if(next.equals(j.optString("DeviceName",j.optString("deviceName")))){
       a.names.put(ip,next);
       a.ui(()->{if(ip.equals(a.ip))a.updateOutput();a.notice(a.device(ip));});
       return;
      }
     }
    }catch(Exception ignored){}
    a.notice(t("Navneændring kunne ikke bekræftes","Rename not confirmed","Umbenennung nicht bestätigt"));
   });
  });
 }
 private static class Tone {
  String source;boolean enabled;
  double[] gain=new double[6];
 }
 private Tone readTone(String ip)throws Exception{
  JSONObject raw=new JSONObject(call(ip,"EQGetLV2BandEx:"+PLUGIN));
  if(!PLUGIN.equals(raw.optString("pluginURI"))||!"Stereo".equals(raw.optString("channelMode"))||
     !"OK".equalsIgnoreCase(raw.optString("status"))||!raw.optString("EQStat").matches("(?i)on|off"))throw new IOException();
  Tone tone=new Tone();tone.enabled="on".equalsIgnoreCase(raw.optString("EQStat"));tone.source=raw.getString("source_name");
  if(tone.source.trim().isEmpty())throw new IOException();
  JSONArray bands=raw.getJSONArray("EQBand");
  for(int i=0;i<BANDS.length;i++){
   boolean found=false;
   for(int n=0;n<bands.length();n++){
    JSONObject band=bands.getJSONObject(n);
    if(BANDS[i].equals(band.optString("param_name"))){
     tone.gain[i]=Speaker.gain(band.getDouble("value"),0);found=true;break;
    }
   }
   if(!found)throw new IOException();
  }
  return tone;
 }
 private void writeTone(String ip,Tone before,int bass,int treble)throws Exception{
  Tone current=readTone(ip);
  if(!before.source.equals(current.source)||!Arrays.equals(before.gain,current.gain))throw new IOException();
  JSONObject data=new JSONObject().put("pluginURI",PLUGIN).put("channelMode","Stereo").put("source_name",before.source);
  JSONArray bands=new JSONArray();
  for(int i=0;i<BANDS.length;i++){
   int delta=i<3?bass:treble;
   if(delta==0)continue;
   current.gain[i]=Speaker.gain(before.gain[i],delta);
   bands.put(new JSONObject().put("param_name",BANDS[i]).put("value",current.gain[i]));
  }
  data.put("EQBand",bands);
  if(!MainActivity.accepted(call(ip,"EQSetLV2SourceBand:"+data.toString().replace("\\/","/"))))throw new IOException();
  Tone actual=readTone(ip);
  if(!actual.enabled||!before.source.equals(actual.source))throw new IOException();
  for(int i=0;i<6;i++)if(Math.abs(actual.gain[i]-current.gain[i])>0.1)throw new IOException();
 }
 private void readControls(String ip){
  Tone tone=null;Integer balance=null;
  try{balance=Speaker.balance(call(ip,"getChannelBalance"));}catch(Exception ignored){}
  try{tone=readTone(ip);}catch(Exception ignored){}
  Tone eq=tone;Integer value=balance;
  a.ui(()->controls(ip,eq,value));
 }
 private SeekBar slider(LinearLayout box,String name,int range,int value,String unit){
  TextView text=a.text("",16,a.ink);box.addView(text);
  SeekBar bar=new SeekBar(a);bar.setMax(2*range);
  bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onStartTrackingTouch(SeekBar s){}
   public void onStopTrackingTouch(SeekBar s){}
   public void onProgressChanged(SeekBar s,int p,boolean user){text.setText(name+"   "+(p>range?"+":"")+(p-range)+unit);}
  });
  bar.setProgress(value+range);text.setText(name+"   "+value+unit);box.addView(bar);return bar;
 }
 private void controls(String ip,Tone tone,Integer balance){
  String unavailable=t("Ikke tilgængelig","Unavailable","Nicht verfügbar");
  if(tone==null&&balance==null){a.notice(sound()+" · "+unavailable);return;}
  LinearLayout box=a.column();box.setPadding(a.dp(18),a.dp(10),a.dp(18),a.dp(10));
  if(tone!=null)box.addView(a.text(t("Ændring i dB fra nuværende lyd. Aktiverer grafisk EQ for ","Change in dB from current sound. Enables graphic EQ for ","Änderung in dB. Aktiviert Grafik-EQ für ")+tone.source,14,a.muted));
  else box.addView(a.text("EQ · "+unavailable,14,a.muted));
  SeekBar low=tone==null?null:slider(box,t("Bas","Bass","Bass"),6,0," dB");
  SeekBar high=tone==null?null:slider(box,t("Diskant","Treble","Höhen"),6,0," dB");
  SeekBar lr=balance==null?null:slider(box,t("Venstre ↔ højre","Left ↔ right","Links ↔ rechts"),100,balance," %");
  if(lr==null)box.addView(a.text("Balance · "+unavailable,14,a.muted));
  else box.addView(a.button(t("Centrér","Center","Mitte"),()->lr.setProgress(100)));
  ScrollView sc=new ScrollView(a);sc.addView(box);
  new AlertDialog.Builder(a).setTitle(a.device(ip)).setView(sc).setNegativeButton(cancel(),null).setPositiveButton(save(),(d,w)->{
   int bass=low==null?0:low.getProgress()-6,treble=high==null?0:high.getProgress()-6;
   int target=lr==null?0:lr.getProgress()-100;
   a.worker.execute(()->{
    List<String> failed=new ArrayList<>();
    if(bass!=0||treble!=0)try{
     writeTone(ip,tone,bass,treble);
     a.ui(()->{if(a.ip.equals(ip))a.saveProfile(t("Manuel","Manual","Manuell"));});
    }catch(Exception e){failed.add("EQ");}
    if(balance!=null&&balance!=target)try{
     if(!MainActivity.accepted(call(ip,"setChannelBalance:"+(target/100.0)))||
        Math.abs(Speaker.balance(call(ip,"getChannelBalance"))-target)>1)throw new IOException();
    }catch(Exception e){failed.add("Balance");}
    a.notice(failed.isEmpty()?t("Lyd gemt","Sound saved","Klang gespeichert"):t("Ikke bekræftet","Not confirmed","Nicht bestätigt")+" · "+String.join(", ",failed));
   });
  }).show();
 }
}
