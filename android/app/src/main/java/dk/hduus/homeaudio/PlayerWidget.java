// SPDX-License-Identifier: GPL-3.0-or-later
package dk.hduus.homeaudio;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.Bitmap;
import android.widget.RemoteViews;
import android.view.View;

public final class PlayerWidget extends AppWidgetProvider {
 static java.lang.ref.WeakReference<PlaybackService> owner=new java.lang.ref.WeakReference<>(null);
 public void onUpdate(Context context,AppWidgetManager manager,int[] ids){
  PlaybackService p=owner.get();
  if(p!=null)p.refreshWidget();else render(context,null,"Home Audio Player","",null,false);
 }
 static void bindTrack(RemoteViews v,String station,String title,String artist,Bitmap image){
  boolean radio=!station.isEmpty();
  if(radio){
   if(station.equalsIgnoreCase(title))title="";
   if(station.equalsIgnoreCase(artist)||"Home Audio Player".equals(artist))artist="";
  }
  v.setTextViewText(R.id.w_station,station);
  v.setViewVisibility(R.id.w_station,radio?0:8);
  v.setTextViewText(R.id.w_title,title);
  v.setViewVisibility(R.id.w_title,title.isEmpty()?8:0);
  v.setTextViewText(R.id.w_artist,artist);
  v.setViewVisibility(R.id.w_artist,artist.isEmpty()?8:0);
  // The station is always a label. Only the playing track supplies the cover.
  if(image!=null){
   v.setImageViewBitmap(R.id.w_art,image);
  }else if(radio){
   v.setImageViewBitmap(R.id.w_art,null);
  }else{
   v.setImageViewResource(R.id.w_art,R.drawable.logo);
  }
  v.setViewVisibility(R.id.w_art,radio&&image==null?View.GONE:View.VISIBLE);
 }
 static void render(Context c,PlaybackService p,String title,String artist,Bitmap image,boolean playing){
  AppWidgetManager manager=AppWidgetManager.getInstance(c);
  ComponentName component=new ComponentName(c,PlayerWidget.class);
  if(manager==null||manager.getAppWidgetIds(component).length==0)return;
  RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.player_widget);
  PendingIntent open=PendingIntent.getActivity(c,16,new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  String station=p==null?"":p.widgetStation();
  bindTrack(v,station,title,artist,image);
  v.setImageViewResource(R.id.w_play,playing?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play);
  for(int id:new int[]{R.id.w_art,R.id.w_station,R.id.w_title,R.id.w_artist})v.setOnClickPendingIntent(id,open);
  v.setOnClickPendingIntent(R.id.w_previous,p==null?open:p.action("prev",3));
  v.setOnClickPendingIntent(R.id.w_play,p==null?open:p.action("toggle",2));
  v.setOnClickPendingIntent(R.id.w_next,p==null?open:p.action("next",1));
  manager.updateAppWidget(component,v);
 }
}