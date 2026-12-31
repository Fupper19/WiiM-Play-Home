// SPDX-License-Identifier: GPL-3.0-or-later
package dk.hduus.homeaudio;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import androidx.core.content.FileProvider;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.*;
import org.json.*;

final class MobileUpdates {
 static final String REPO="Fupper19/WiiM-Play-Home";
 static final String BASE="https://github.com/"+REPO+"/releases/download/";
 static final Pattern TAG=Pattern.compile("android-([0-9]{1,3})[.]([0-9]{1,3})(?:[.]([0-9]{1,3}))?");
 static final int LIMIT=80*1024*1024;
 final MainActivity a;
 boolean busy;
 File pending;
 MobileUpdates(MainActivity owner){a=owner;}
 String t(String da,String en,String de){return a.tr(da,en,de);}
 static long version(String tag){
  Matcher m=TAG.matcher(tag);
  if(!m.matches())return -1;
  return Long.parseLong(m.group(1))*1000000+Long.parseLong(m.group(2))*1000+(m.group(3)==null?0:Long.parseLong(m.group(3)));
 }
 static class Release {
  String tag,file,url,digest;
  long size;
 }
 static Release latest(JSONArray releases,long installed)throws Exception{
  Release best=null;
  for(int i=0;i<releases.length();i++){
   JSONObject r=releases.getJSONObject(i);
   String tag=r.optString("tag_name");
   if(r.optBoolean("draft")||r.optBoolean("prerelease")||version(tag)<=installed)continue;
   String name="Home-Audio-Player-Android-"+tag.substring(8)+".apk";
   JSONArray assets=r.optJSONArray("assets");if(assets==null)continue;
   for(int k=0;k<assets.length();k++){
    JSONObject asset=assets.getJSONObject(k);
    if(!name.equals(asset.optString("name"))||!(BASE+tag+"/"+name).equals(asset.optString("browser_download_url")))continue;
    long size=asset.optLong("size");if(size<1||size>LIMIT)continue;
    best=new Release();best.tag=tag;best.file=name;best.url=BASE+tag+"/"+name;best.size=size;
    best.digest=asset.optString("digest","").replaceFirst("^sha256:","");
    installed=version(tag);
   }
  }
  return best;
 }
 static void fetch(String address,OutputStream out,long limit)throws Exception{
  URL u=new URL(address);
  for(int i=0;i<5;i++){
   String h=u.getHost();
   if(!"https".equals(u.getProtocol())||!(h.equals("github.com")||h.equals("api.github.com")||h.endsWith(".githubusercontent.com")))throw new IOException();
   HttpURLConnection c=(HttpURLConnection)u.openConnection();
   c.setConnectTimeout(6000);c.setReadTimeout(14000);c.setInstanceFollowRedirects(false);
   c.setRequestProperty("User-Agent","HomeAudioPlayerAndroid/1.6");
   try{
    int code=c.getResponseCode();
    if(code>=300&&code<400){u=new URL(u,c.getHeaderField("Location"));continue;}
    if(code!=200)throw new IOException();
    try(InputStream in=c.getInputStream()){
     byte[] b=new byte[32768];int n;long size=0;
     while((n=in.read(b))!=-1){if((size+=n)>limit||Thread.currentThread().isInterrupted())throw new IOException();out.write(b,0,n);}
    }
    return;
   }finally{c.disconnect();}
  }
  throw new IOException();
 }
 static String text(String address,int limit)throws Exception{
  ByteArrayOutputStream out=new ByteArrayOutputStream();fetch(address,out,limit);return out.toString("UTF-8");
 }
 void check(boolean manual){
  long now=System.currentTimeMillis();
  if(busy||!manual&&(!a.prefs.getBoolean("autoUpdates",true)||now-a.prefs.getLong("appChecked",0)<86400000))return;
  busy=true;
  if(manual)a.notice(t("Søger efter Android-opdateringer…","Checking Android updates…","Suche Android-Updates…"));
  a.background.execute(()->{
   try{
    String current=a.getPackageManager().getPackageInfo(a.getPackageName(),0).versionName;
    Release r=latest(new JSONArray(text("https://api.github.com/repos/"+REPO+"/releases?per_page=100",6000000)),version("android-"+current));
    a.ui(()->{
     busy=false;
     if(!a.foregroundUI)return;
     a.prefs.edit().putLong("appChecked",now).apply();
     if(r==null){if(manual)a.notice(t("Ingen nyere Android-version","No newer Android release","Keine neuere Android-Version"));return;}
     new AlertDialog.Builder(a).setTitle("Home Audio Player Android "+r.tag.substring(8))
      .setMessage(t("Hent opdateringen fra GitHub? Du godkender installationen på Android.","Download from GitHub? Confirm installation on your Android.","Von GitHub laden? Installation am Android bestätigen."))
      .setPositiveButton(t("Opdater nu","Update now","Jetzt aktualisieren"),(d,w)->download(r))
      .setNegativeButton(t("Senere","Later","Später"),null).show();
    });
   }catch(Exception e){a.ui(()->{busy=false;if(manual)a.notice(t("GitHub kunne ikke kontaktes","GitHub unavailable","GitHub nicht erreichbar"));});}
  });
 }
 static String checksum(String sums,String name)throws IOException{
  for(String row:sums.split("\n")){
   String[] fields=row.trim().split("\\s+",2);
   if(fields.length==2&&fields[1].equals(name)&&fields[0].matches("[a-fA-F0-9]{64}"))return fields[0];
  }
  throw new IOException();
 }
 boolean signedUpdate(File apk)throws Exception{
  PackageManager pm=a.getPackageManager();
  PackageInfo current=pm.getPackageInfo(a.getPackageName(),PackageManager.GET_SIGNATURES);
  PackageInfo next=pm.getPackageArchiveInfo(apk.getAbsolutePath(),PackageManager.GET_SIGNATURES);
  return next!=null&&a.getPackageName().equals(next.packageName)&&next.versionCode>current.versionCode&&
    current.signatures!=null&&current.signatures.length>0&&Arrays.equals(current.signatures,next.signatures);
 }
 void download(Release r){
  if(busy)return;busy=true;
  a.notice(t("Henter og kontrollerer opdatering…","Downloading and verifying…","Update wird geprüft…"));
  a.background.execute(()->{
   File dir=new File(a.getCacheDir(),"app-updates"),file=new File(dir,"player.apk");
   try{
    dir.mkdirs();
    String hash=r.digest.matches("[a-f0-9]{64}")?r.digest:checksum(text(BASE+r.tag+"/SHA256SUMS",65536),r.file);
    MessageDigest md=MessageDigest.getInstance("SHA-256");
    try(OutputStream out=new java.security.DigestOutputStream(new FileOutputStream(file),md)){fetch(r.url,out,r.size);}
    StringBuilder actual=new StringBuilder();for(byte b:md.digest())actual.append(String.format(Locale.ROOT,"%02x",b&255));
    if(file.length()!=r.size||!hash.equalsIgnoreCase(actual.toString())||!signedUpdate(file))throw new IOException();
    a.ui(()->{busy=false;pending=file;install(true);});
   }catch(Exception e){file.delete();a.ui(()->{busy=false;a.notice(t("Opdateringen kunne ikke hentes eller godkendes","Could not download or verify update","Update konnte nicht geprüft werden"));});}
  });
 }
 void install(boolean ask){
  if(pending==null||!a.foregroundUI)return;
  try{
   if(!a.getPackageManager().canRequestPackageInstalls()){
    if(ask)a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())));
    else{pending=null;a.notice(t("Installation er ikke tilladt","Installation not allowed","Installation nicht erlaubt"));}
    return;
   }
   Uri u=FileProvider.getUriForFile(a,a.getPackageName()+".updates",pending);
   pending=null;
   a.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(u,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
  }catch(Exception e){pending=null;a.notice(t("Android kan ikke starte installationen","Cannot start installer","Installation nicht möglich"));}
 }
}
