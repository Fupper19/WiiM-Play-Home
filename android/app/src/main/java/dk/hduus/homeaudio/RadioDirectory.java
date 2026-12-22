// SPDX-License-Identifier: GPL-3.0-or-later
package dk.hduus.homeaudio;

import android.app.*;
import android.content.DialogInterface;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.net.*;
import java.io.*;
import org.json.*;

final class RadioDirectory {
 private final MainActivity a;
 private final Map<String,String[]> saved=new LinkedHashMap<>();
 private String name="",code="",tag="";
 private final List<String> codes=new ArrayList<>();
 private int generation;

 RadioDirectory(MainActivity activity){a=activity;}
 private String t(String da,String en,String de){return a.tr(da,en,de);}
 private String cancel(){return t("Annuller","Cancel","Abbrechen");}
 private String add(){return t("Gem station","Save station","Sender speichern");}
 private String all(){return t("Alle lande","All countries","Alle Länder");}
 private String country(String iso){
  if(iso.isEmpty())return "";
  return new Locale("",iso).getDisplayCountry(new Locale(new String[]{"da","en","de"}[a.language]));
 }
 boolean custom(String n){return saved.containsKey(n);}
 String region(String n){return country(saved.get(n)[2]);}
 String quality(String n){return custom(n)?saved.get(n)[3]:"";}
 String details(String n){
  if(!custom(n))return "";
  String result=region(n);
  if(!quality(n).isEmpty())result+=(result.isEmpty()?"":" · ")+quality(n);
  return result;
 }
 void load(){
  try{
   JSONArray data=new JSONArray(a.prefs.getString("stations","[]"));
   for(int i=0;i<data.length();i++){
    JSONArray row=data.getJSONArray(i);
    String[] s={row.getString(0),row.getString(1),row.optString(2),row.optString(3)};
    if(RadioData.valid(s[1],false)){saved.put(s[0],s);a.stations.add(s);}
   }
  }catch(JSONException ignored){}
 }
 private void persist(){
  JSONArray data=new JSONArray();
  for(String[] s:saved.values())data.put(new JSONArray(Arrays.asList(s)));
  a.prefs.edit().putString("stations",data.toString()).putStringSet("favorites",new HashSet<>(a.favorites)).apply();
 }
 private void save(String[] s,boolean favorite,boolean play){
  for(String[] item:a.stations)if(s[1].equals(item[1])){s=item;break;}
  if(!a.stations.contains(s)){
   s[0]=RadioData.unique(s[0],a.stations);
   saved.put(s[0],s);a.stations.add(s);
  }
  if(favorite)a.favorites.add(s[0]);
  persist();
  a.country=all();a.favoritesOnly=false;a.query.setText("");
  if(play){a.playRadio(s);a.home();}
  else{a.radio();a.notice(t("Gemt","Saved","Gespeichert")+" · "+s[0]);}
 }
 void remove(String[] s){
  new AlertDialog.Builder(a).setTitle(s[0]).setMessage(t("Fjern stationen?","Remove station?","Sender entfernen?"))
    .setNegativeButton(cancel(),null).setPositiveButton(t("Fjern","Remove","Entfernen"),(d,w)->{
     saved.remove(s[0]);a.stations.remove(s);a.favorites.remove(s[0]);
     if(a.recentStation.equals(s[0])){a.recentStation="";a.prefs.edit().remove("recent").apply();}
     persist();a.country=all();a.radio();
    }).show();
 }
 private LinearLayout box(){
  LinearLayout b=a.column();int p=a.dp(18);b.setPadding(p,p/2,p,p/2);return b;
 }
 private EditText field(LinearLayout b,String hint,String value){
  EditText e=new EditText(a);e.setSingleLine();e.setHint(hint);e.setText(value);b.addView(e);return e;
 }
 private CheckBox heart(LinearLayout b){
  CheckBox h=new CheckBox(a);h.setText(t("♥ På Hjem","♥ On Home","♥ Auf Startseite"));b.addView(h);return h;
 }
 private ScrollView scroll(View v){ScrollView sc=new ScrollView(a);sc.addView(v);return sc;}
 void manual(){
  LinearLayout b=box();
  EditText title=field(b,t("Stationens navn","Station name","Sendername"),"");
  EditText url=field(b,"https://…/stream","");
  url.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);
  b.addView(a.text(t("Brug et direkte link til lydstrømmen.","Use a direct audio stream URL.","Direkte Stream-URL eingeben."),14,a.muted));
  CheckBox fav=heart(b);
  AlertDialog dialog=new AlertDialog.Builder(a).setTitle(add()).setView(scroll(b)).setNegativeButton(cancel(),null).setPositiveButton(t("Gem og spil","Save and play","Speichern & spielen"),null).show();
  dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->{
   String n=title.getText().toString().trim(),u=url.getText().toString().trim();
   if(n.isEmpty()||n.length()>100){title.setError(t("Skriv 1–100 tegn","Enter 1–100 characters","1–100 Zeichen eingeben"));return;}
   if(!RadioData.valid(u,false)){url.setError(t("Ugyldig HTTP/HTTPS-adresse","Invalid HTTP/HTTPS URL","Ungültige HTTP/HTTPS-Adresse"));return;}
   dialog.dismiss();save(new String[]{n,u,"",""},fav.isChecked(),true);
  });
 }
 void search(){
  LinearLayout b=box();
  EditText station=field(b,t("Stationsnavn","Station name","Sendername"),name);
  EditText genre=field(b,t("Genre, fx jazz","Genre, e.g. jazz","Genre, z. B. Jazz"),tag);
  codes.clear();Collections.addAll(codes,Locale.getISOCountries());codes.sort(Comparator.comparing(this::country));codes.add(0,"");
  List<String> labels=new ArrayList<>();
  for(String c:codes)labels.add(c.isEmpty()?all():country(c));
  Spinner selector=new Spinner(a);selector.setAdapter(new ArrayAdapter<>(a,android.R.layout.simple_spinner_dropdown_item,labels));
  selector.setSelection(Math.max(0,codes.indexOf(code)));b.addView(selector);
  b.addView(a.text(t("Lad felterne stå tomme for populære stationer.","Leave fields blank for popular stations.","Leere Felder zeigen beliebte Sender."),14,a.muted));
  new AlertDialog.Builder(a).setTitle("Radio Browser").setView(scroll(b)).setNegativeButton(cancel(),null)
    .setPositiveButton(t("Søg","Search","Suchen"),(d,w)->{
     name=station.getText().toString().trim();tag=genre.getText().toString().trim();
     code=codes.get(selector.getSelectedItemPosition());browse(0);
    }).show();
 }
 private JSONArray fetch(String server,String params)throws Exception{
  HttpURLConnection conn=(HttpURLConnection)new URL("https://"+server+".api.radio-browser.info/json/stations/search?"+params).openConnection();
  conn.setConnectTimeout(5000);conn.setReadTimeout(7000);
  conn.setRequestProperty("User-Agent","HomeAudioPlayer/1.3-beta6 (Android)");
  try(Reader in=new InputStreamReader(conn.getInputStream(),"UTF-8")){
   char[] buf=new char[4096];int n;StringBuilder json=new StringBuilder();
   while((n=in.read(buf))!=-1){json.append(buf,0,n);if(json.length()>1500000)throw new IOException();}
   return new JSONArray(json.toString());
  }finally{conn.disconnect();}
 }
 private void browse(int offset){
  int token=++generation;
  String query="limit=41&offset="+offset+"&hidebroken=true&order=votes&reverse=true";
  try{
   if(!name.isEmpty())query+="&name="+URLEncoder.encode(name,"UTF-8");
   if(!tag.isEmpty())query+="&tag="+URLEncoder.encode(tag,"UTF-8");
   if(!code.isEmpty())query+="&countrycode="+code;
  }catch(UnsupportedEncodingException impossible){return;}
  String params=query;
  AlertDialog busy=new AlertDialog.Builder(a).setTitle("Radio Browser").setView(new ProgressBar(a))
   .setOnCancelListener(d->generation++).setNegativeButton(cancel(),(d,w)->generation++).show();
  a.background.execute(()->{
   for(String server:new String[]{"de1","at1","nl1"})try{
    JSONArray items=fetch(server,params);
    ArrayList<String[]> stations=new ArrayList<>();
    for(int i=0;i<Math.min(40,items.length());i++){
     JSONObject j=items.getJSONObject(i);
     String stream=j.optString("url_resolved").trim();
     if(!RadioData.valid(stream,true))stream=j.optString("url").trim();
     String n=j.optString("name").trim();
     if(n.isEmpty()||!RadioData.valid(stream,true))continue;
     stations.add(new String[]{n,stream,j.optString("countrycode"),RadioData.quality(j.optString("codec"),j.optInt("bitrate"),0,0)});
    }
    a.ui(()->{if(token==generation){busy.dismiss();results(offset,stations,items.length()>40);}});
    return;
   }catch(Exception ignored){}
   a.ui(()->{if(token==generation){busy.dismiss();a.notice(t("Radio Browser svarer ikke","Radio Browser unavailable","Radio Browser nicht erreichbar"));}});
  });
 }
 private void results(int offset,List<String[]> items,boolean more){
  String[] rows=new String[items.size()];
  for(int i=0;i<rows.length;i++){
   String[] s=items.get(i);rows[i]=s[0]+"\n"+country(s[2])+"  "+s[3];
  }
  AlertDialog.Builder dialog=new AlertDialog.Builder(a).setTitle("Radio Browser · "+(1+offset/40))
   .setNeutralButton(t("Søg","Search","Suchen"),(d,w)->search());
  if(rows.length==0)dialog.setMessage(t("Ingen stationer fundet","No stations found","Keine Sender gefunden"));
  else dialog.setItems(rows,(d,i)->{
   String[] s=items.get(i);LinearLayout b=box();
   b.addView(a.text(country(s[2])+"  "+s[3]+"\n"+URI.create(s[1]).getHost(),15,a.muted));
   CheckBox fav=heart(b);
   new AlertDialog.Builder(a).setTitle(s[0]).setView(b)
    .setNegativeButton(t("Tilbage","Back","Zurück"),(dd,w)->results(offset,items,more))
    .setNeutralButton(add(),(dd,w)->save(s,fav.isChecked(),false))
    .setPositiveButton(t("Gem og spil","Save and play","Speichern & spielen"),(dd,w)->save(s,fav.isChecked(),true)).show();
  });
  if(offset>0)dialog.setNegativeButton("‹",(d,w)->browse(offset-40));
  if(more)dialog.setPositiveButton("›",(d,w)->browse(offset+40));
  dialog.show();
 }
}
