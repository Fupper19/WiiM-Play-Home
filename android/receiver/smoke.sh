#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
set -euo pipefail
app=dk.hduus.homeaudio.tv.airtest
adb install --no-incremental -r android/app/build/outputs/apk/debug/app-debug.apk
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
mkdir -p /tmp/test/classes /tmp/test/dex
cd /tmp/test
cat > AndroidManifest.xml <<'XML'
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="dk.hduus.tvcheck">
<uses-sdk android:minSdkVersion="26" android:targetSdkVersion="31"/>
<application android:hasCode="true"/>
<instrumentation android:name=".Check" android:targetPackage="dk.hduus.homeaudio.tv.airtest"/>
</manifest>
XML
cat > Check.java <<'JAVA'
package dk.hduus.tvcheck;
import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.view.accessibility.*;
public class Check extends Instrumentation {
 public void onCreate(Bundle b){super.onCreate(b);start();}
 String content(AccessibilityNodeInfo node){
   if(node==null)return "";
   StringBuilder b=new StringBuilder();
   if(node.getText()!=null)b.append(node.getText()).append("|");
   for(int i=0;i<node.getChildCount();i++)b.append(content(node.getChild(i)));
   return b.toString();
 }
 AccessibilityNodeInfo find(AccessibilityNodeInfo node){
   if(node==null)return null;
   if("AirPlay".contentEquals(node.getText()==null?"":node.getText()))return node;
   for(int i=0;i<node.getChildCount();i++){
    AccessibilityNodeInfo a=find(node.getChild(i));if(a!=null)return a;
   }
   return null;
 }
 public void onStart(){
  Bundle results=new Bundle();
  try{
   UiAutomation ui=getUiAutomation();
   Context c=getTargetContext();
   c.startActivity(new Intent().setClassName(c,"dk.hduus.homeaudio.MainActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   AccessibilityNodeInfo btn=null;
   for(int i=0;i<25&&btn==null;i++){SystemClock.sleep(500);btn=find(ui.getRootInActiveWindow());}
   results.putString("home",content(ui.getRootInActiveWindow()));
   if(btn==null||!btn.performAction(AccessibilityNodeInfo.ACTION_CLICK))throw new AssertionError("button");
   boolean ready=false;
   for(int i=0;i<45;i++){
     SystemClock.sleep(500);String s=content(ui.getRootInActiveWindow());results.putString("receiver",s);
     if(s.contains("Klar til iPhone")||s.contains("Ready for iPhone")){ready=true;break;}
   }
   if(!ready)throw new AssertionError("registration");
   ui.performGlobalAction(1);
   SystemClock.sleep(2400);
   String home=content(ui.getRootInActiveWindow());
   results.putString("after",home);
   if(find(ui.getRootInActiveWindow())==null)throw new AssertionError("back");
   results.putString("checked","AIRPLAY_RECEIVER_READY");
  }catch(Throwable e){results.putString("error",e.toString());}
  finish(-1,results);
 }
}
JAVA
bt="$ANDROID_HOME/build-tools/35.0.0"
sdk="$ANDROID_HOME/platforms/android-35/android.jar"
javac --release 8 -cp "$sdk" -d classes Check.java
"$bt/d8" --min-api 26 --lib "$sdk" --output dex classes/dk/hduus/tvcheck/Check.class
"$bt/aapt" package -f -M AndroidManifest.xml -I "$sdk" -F test.apk
(cd dex && zip -q ../test.apk classes.dex)
"$bt/apksigner" sign --ks /tmp/test.jks --ks-pass pass:android test.apk
adb install --no-incremental test.apk
adb shell am instrument -w dk.hduus.tvcheck/.Check | tee output
adb logcat -d -b crash | tail -65
grep AIRPLAY_RECEIVER_READY output
