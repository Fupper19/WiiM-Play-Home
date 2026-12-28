// SPDX-License-Identifier: GPL-3.0-or-later
package dk.hduus.homeaudio;
import android.graphics.*;
import android.net.Uri;
import android.widget.*;
import android.app.AlertDialog;
import android.content.Intent;
import java.io.*;
import java.util.*;
import org.json.*;

final class Logos {
 final MainActivity a;
 final android.util.LruCache<String,Bitmap> images=new android.util.LruCache<>(32);
 final Set<String> pending=new HashSet<>();
 String selected;
 Logos(MainActivity a){this.a=a;}
 String key(String n){return UUID.nameUUIDFromBytes(n.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();}
 File file(String n,boolean manual){return new File(manual?a.getFilesDir():a.getCacheDir(),key(n)+".png");}
 void edit(String name){
  new AlertDialog.Builder(a).setTitle(name).setItems(new String[]{a.tr("Vælg logo","Choose logo","Logo wählen"),a.tr("Nulstil logo","Reset logo","Logo zurücksetzen")},(d,w)->{
   if(w==1){file(name,true).delete();images.remove(name);refresh(name);return;}
   selected=name;a.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),82);
  }).show();
 }
 void refresh(String n){
  if(a.page.equals("radio"))a.showRadio();
  if(n.equals(a.current)&&a.isStation()){a.refreshArt();a.refreshTools();}
 }
 void save(Uri uri){
  String n=selected;if(n==null)return;
  a.background.execute(()->{
   try(InputStream in=a.getContentResolver().openInputStream(uri)){
    Bitmap b=small(Artwork.decode(Artwork.read(in)));write(n,b,true);
    a.ui(()->{images.put(n,b);refresh(n);});
   }catch(Exception e){a.notice(a.tr("Billedet kunne ikke åbnes","Cannot open image","Bild nicht lesbar"));}
  });
 }
 Bitmap small(Bitmap b)throws Exception{
  if(b==null)throw new IOException();float ratio=Math.max(b.getWidth(),b.getHeight())/480f;
  return ratio<=1?b:Bitmap.createScaledBitmap(b,Math.max(1,(int)(b.getWidth()/ratio)),Math.max(1,(int)(b.getHeight()/ratio)),true);
 }
 void write(String n,Bitmap b,boolean manual)throws Exception{
  try(FileOutputStream out=new FileOutputStream(file(n,manual))){b.compress(Bitmap.CompressFormat.PNG,100,out);}
 }
 void bind(ImageView v,String n,boolean search){
  v.setTag(n);
  Bitmap b=images.get(n);
  if(b==null)for(boolean manual:new boolean[]{true,false}){
   File f=file(n,manual);if(!f.exists())continue;
   b=BitmapFactory.decodeFile(f.getPath());if(b!=null){images.put(n,b);break;}
  }
  if(b!=null){v.setImageBitmap(b);return;}
  if(!search||n.startsWith("DR ")||!a.prefs.getBoolean("logos",true)||!pending.add(n))return;
  for(String[] st:a.stations)if(n.equals(st[0])){
   String country=a.directory.custom(n)?a.directory.region(n):"";
   String[] codes={"DK","SE","NO","DE","GB","FR","NL","CH","US"};
   String[] examples={"Radio Als","SR P1","NRK P1","WDR 2","Radio Caroline","FIP","NPO 1","Radio Swiss Jazz","SomaFM Lush"};
   if(country.isEmpty())for(int i=0;i<codes.length;i++)if(a.stationCountry(n).equals(a.stationCountry(examples[i])))country=codes[i];
   String code=country;
   a.background.execute(()->{
    try{
     JSONArray rows=new JSONArray(Artwork.json("https://de1.api.radio-browser.info/json/stations/search?limit=32&name="+Uri.encode(n)));
     for(int i=0;i<rows.length();i++){
      JSONObject r=rows.getJSONObject(i);String icon=r.optString("favicon");
      if(!icon.startsWith("https://")||Room.privateIp(Uri.parse(icon).getHost()))continue;
      if(st[1].equals(r.optString("url_resolved"))||st[1].equals(r.optString("url"))||
         (!code.isEmpty()&&code.equalsIgnoreCase(r.optString("countrycode"))&&Artwork.norm(n).equals(Artwork.norm(r.optString("name"))))){
       Bitmap logo=small(Artwork.decode(Artwork.get(icon)));write(n,logo,false);
       a.ui(()->{if(file(n,true).exists())return;images.put(n,logo);
        if(n.equals(a.current)&&a.isStation()&&a.pictures.last.isEmpty())a.stationArt();
        if(a.page.equals("radio"))a.showRadio();
       });return;
      }
     }
    }catch(Exception ignored){}
   });break;
  }
 }
}
