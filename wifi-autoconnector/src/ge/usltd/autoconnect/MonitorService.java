package ge.usltd.autoconnect;

import android.app.*;
import ge.usltd.autoconnect.adaptor.*;
import android.content.*;
import android.graphics.Bitmap;
import android.net.*;
import android.net.wifi.WifiInfo;
import android.os.*;
import android.view.View;
import android.webkit.*;
import java.io.ByteArrayInputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.*;
import java.util.concurrent.*;

public final class MonitorService extends Service {
    static final String RETRY="ge.usltd.autoconnect.RETRY", STOP="ge.usltd.autoconnect.STOP";
    static volatile boolean alive;
    private static MonitorService instance;
    private static long serial;
    private static final String CHANNEL="monitor";
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final Map<Network,NetworkCapabilities> networks=new LinkedHashMap<>();
    private final Map<Network,String> lastCaps=new HashMap<>(), lastLinks=new HashMap<>();
    private ConnectivityManager cm; private ConnectivityManager.NetworkCallback callback;
    private SharedPreferences prefs; private Network selected;
    private long activeId,nextAttempt; private int failures; private boolean closed,preferNormal,attemptFast,unsupported; private String unsupportedBssid;
    private String lastStatus="";
    private BackgroundLogin background; private boolean activeBackground, visibleFallback, backgroundScheduled;
    @Override public IBinder onBind(Intent i){return null;}
    @Override public void onCreate(){super.onCreate();prefs=State.prefs(this);cm=getSystemService(ConnectivityManager.class);}
    @Override public int onStartCommand(Intent intent,int flags,int id){
        String action=intent==null?null:intent.getAction();
        if(STOP.equals(action)||!prefs.getBoolean("enabled",false)){prefs.edit().putBoolean("enabled",false).putString("status","Disabled").apply();stopSelf();return START_NOT_STICKY;}
        if(!alive){
            if(!State.fine(this)||!State.location(this)){prefs.edit().putString("status","Location permission/settings required").apply();stopSelf();return START_NOT_STICKY;}
            try{
                getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CHANNEL,"Wi-Fi monitor",NotificationManager.IMPORTANCE_LOW));
                startForeground(1,notification("Starting monitor"),android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
                alive=true;instance=this;log("Monitor started — adaptor API v"+PortalAdaptor.API_VERSION+"; "+AdaptorRegistry.displayNames());Diagnostics.snapshot(this,"Service start");
                callback=new ConnectivityManager.NetworkCallback(ConnectivityManager.NetworkCallback.FLAG_INCLUDE_LOCATION_INFO){
                    @Override public void onAvailable(Network n){if(!closed)log("Wi-Fi network available: "+n);}
                    @Override public void onCapabilitiesChanged(Network n,NetworkCapabilities c){if(closed)return;networks.put(n,c);String summary=Diagnostics.caps(c);if(c.getTransportInfo() instanceof WifiInfo){WifiInfo w=(WifiInfo)c.getTransportInfo();summary+="; SSID="+w.getSSID()+"; BSSID="+w.getBSSID()+"; client MAC="+w.getMacAddress()+"; networkId="+w.getNetworkId()+"; security="+w.getCurrentSecurityType()+"; RSSI="+w.getRssi()+" dBm; frequency="+w.getFrequency()+" MHz";}if(!Objects.equals(lastCaps.put(n,summary),summary))log("Capabilities "+n+": "+summary);evaluate();}
                    @Override public void onLinkPropertiesChanged(Network n,LinkProperties lp){if(closed)return;String desc=Diagnostics.link(lp);if(!Objects.equals(lastLinks.put(n,desc),desc))log("Link "+n+": "+desc);}
                    @Override public void onBlockedStatusChanged(Network n,boolean blocked){if(!closed)log("Network "+n+" blocked="+blocked); }
                    @Override public void onLost(Network n){if(closed)return;networks.remove(n);lastCaps.remove(n);lastLinks.remove(n);log("Wi-Fi network lost: "+n);evaluate();}
                };
                cm.registerNetworkCallback(new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(),callback,ui);
                ui.post(heartbeat);
            }catch(RuntimeException e){log("Monitor start failed: "+Diagnostics.exception(e));stopSelf();return START_NOT_STICKY;}
        }
        if(RETRY.equals(action)&&activeId==0){failures=0;nextAttempt=0;preferNormal=false;visibleFallback=false;unsupported=false;log("Manual retry requested");}
        evaluate();return START_STICKY;
    }
    private Notification notification(String s){
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,MonitorService.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.stat_notify_sync).setContentTitle("WI-FI AutoConnector").setContentText(s).setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel,"Stop",stop).build()).build();
    }
    private void status(String s){if(s.equals(lastStatus))return;lastStatus=s;log("Status: "+s);prefs.edit().putString("status",s).apply();if(alive)getSystemService(NotificationManager.class).notify(1,notification(s));}
    private void log(String s){State.log(this,s);}
    private final Runnable heartbeat=new Runnable(){@Override public void run(){if(closed||!alive)return;evaluate();ui.postDelayed(this,5000);}};
    private static boolean cap(NetworkCapabilities c,int v){return c!=null&&c.hasCapability(v);}
    private static PortalAdaptor match(NetworkCapabilities c){if(c==null||!(c.getTransportInfo() instanceof WifiInfo))return null;WifiInfo w=(WifiInfo)c.getTransportInfo();return AdaptorRegistry.find(w.getSSID(),w.getCurrentSecurityType()==WifiInfo.SECURITY_TYPE_OPEN);}
    private static boolean matches(NetworkCapabilities c){return match(c)!=null;}
    private String bssid(){NetworkCapabilities c=networks.get(selected);return c!=null&&c.getTransportInfo() instanceof WifiInfo?((WifiInfo)c.getTransportInfo()).getBSSID():null;}
    private Network target(){if(selected!=null&&matches(networks.get(selected)))return selected;for(Map.Entry<Network,NetworkCapabilities> e:networks.entrySet())if(matches(e.getValue()))return e.getKey();return null;}
    private void evaluate(){
        if(closed||!alive)return;
        if(!prefs.getBoolean("enabled",false)){stopSelf();return;}
        if(!State.fine(this)||!State.location(this)){cancel("Location permission/settings changed");status("Location permission/settings required");return;}
        Network n=target();
        if(!Objects.equals(n,selected)){cancel("Wi-Fi lost or identity changed");selected=n;failures=0;nextAttempt=0;preferNormal=false;visibleFallback=false;unsupported=false;if(n!=null)log("Target open Wi-Fi detected; adaptor="+match(networks.get(n)).id());}
        if(n==null){status("Waiting for supported Wi-Fi");return;}
        NetworkCapabilities c=networks.get(n);
        if(activeId!=0){if(activeBackground&&!prefs.getBoolean("backgroundLogin",true)){cancel("Background login disabled");visibleFallback=true;}else return;}
        if(cap(c,NetworkCapabilities.NET_CAPABILITY_VALIDATED)){failures=0;nextAttempt=0;status("Connected — Android validated");return;}
        if(unsupported&&!Objects.equals(unsupportedBssid,bssid())){unsupported=false;preferNormal=false;visibleFallback=false;nextAttempt=0;failures=0;}
        if(unsupported){status("Captive portal — unsupported; use Android sign-in");return;}
        if(SystemClock.elapsedRealtime()<nextAttempt){status(failures==0?"Connected — waiting for Android validation":"Retry cooldown");return;}
        if(!cap(c,NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)){status("Target Wi-Fi — validation pending");return;}
        if(!prefs.getBoolean("backgroundLogin",true)||visibleFallback){status("Captive portal — open app to connect");return;}
        status("Captive portal — connecting…");
        if(!backgroundScheduled){backgroundScheduled=true;ui.postDelayed(()->{backgroundScheduled=false;startBackground();},1200);}
    }
    private boolean ready(){if(closed||!alive||unsupported||!prefs.getBoolean("enabled",false)||!State.fine(this)||!State.location(this)||activeId!=0||selected==null||SystemClock.elapsedRealtime()<nextAttempt)return false;
        NetworkCapabilities c=networks.get(selected);return matches(c)&&!cap(c,NetworkCapabilities.NET_CAPABILITY_VALIDATED)&&cap(c,NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL);}
    private void startBackground(){if(!prefs.getBoolean("backgroundLogin",true)||visibleFallback||!ready())return;
        long id=++serial;activeId=id;activeBackground=true;attemptFast=prefs.getBoolean("fastAuthorized",false)&&!preferNormal;
        status(attemptFast?"Authenticating — fast…":"Authenticating — normal…");log("Launching private presentation; attempt="+id+"; network="+selected+"; mode="+(attemptFast?"F":"B"));
        background=new BackgroundLogin(this,id);background.start(selected,attemptFast);watchdog(id);
    }
    private void watchdog(long id){ui.postDelayed(()->{if(activeId==id){boolean wasBackground=activeBackground;cancel("Attempt watchdog expired");if(wasBackground)visibleFallback=true;failures++;nextAttempt=SystemClock.elapsedRealtime()+15000;status("Retry cooldown");}},60000);}
    // Called only by the resumed, focused dashboard. Never launch activities from background.
    static void offer(Activity host){MonitorService s=instance;if(s==null||!alive||!host.hasWindowFocus()||host.isFinishing())return;s.offerInternal(host);}
    private void offerInternal(Activity host){
        evaluate();if(closed||unsupported||!prefs.getBoolean("enabled",false)||!State.fine(this)||!State.location(this)||activeId!=0||selected==null||SystemClock.elapsedRealtime()<nextAttempt)return;
        NetworkCapabilities c=networks.get(selected);if(!matches(c)||cap(c,NetworkCapabilities.NET_CAPABILITY_VALIDATED)||!cap(c,NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL))return;
        long id=++serial;activeId=id;activeBackground=false;attemptFast=prefs.getBoolean("fastAuthorized",false)&&!preferNormal;
        status(attemptFast?"Authenticating — fast…":"Authenticating — normal…");log("Launching attached Activity WebView; attempt="+id+"; network="+selected+"; mode="+(attemptFast?"F":"B"));
        try{host.startActivity(new Intent(host,LoginActivity.class).putExtra("attemptId",id).putExtra("network",selected).putExtra("fast",attemptFast));}
        catch(RuntimeException e){complete(id,false,"Activity launch failed: "+Diagnostics.exception(e));return;}
        watchdog(id);
    }
    static boolean owns(long id){MonitorService s=instance;return s!=null&&alive&&!s.closed&&s.activeId==id&&id!=0;}
    static void complete(long id,boolean ok,String reason){MonitorService s=instance;if(s!=null&&s.activeId==id)s.completed(ok,reason);}
    private void completed(boolean ok,String reason){
        boolean wasBackground=activeBackground;activeId=0;activeBackground=false;background=null;log((wasBackground?"Background":"Activity")+" result: "+reason);
        if(ok){visibleFallback=false;failures=0;nextAttempt=SystemClock.elapsedRealtime()+90000;status("Connected — "+(reason.startsWith("PASS")?"HTTPS verified":"Android validated"));return;}
        if(reason.startsWith("Unsupported portal protocol")){unsupported=true;unsupportedBssid=bssid();status("Captive portal — unsupported; use Android sign-in");return;}
        boolean cancelled=reason.startsWith("Stopped")||reason.startsWith("App left")||reason.startsWith("Activity closed")||reason.startsWith("Wi-Fi lost")||reason.startsWith("Network identity");
        if(cancelled){failures++;nextAttempt=SystemClock.elapsedRealtime()+15000;status("Retry cooldown");return;}
        if(wasBackground&&(reason.startsWith("Background host:")||reason.startsWith("WebView initialization failed"))){visibleFallback=true;nextAttempt=0;status("Captive portal — open app to connect");return;}
        if(attemptFast){preferNormal=true;nextAttempt=0;status("Fast login failed — normal fallback");return;}
        if(wasBackground){visibleFallback=true;nextAttempt=0;status("Captive portal — open app to connect");return;}
        failures++;long delay=failures==1?15000:failures==2?45000:300000;nextAttempt=SystemClock.elapsedRealtime()+delay;log("Retry in "+(delay/1000)+" s if still captive");status("Retry cooldown");
    }
    private void cancel(String reason){long id=activeId;if(id!=0){activeId=0;log(reason);BackgroundLogin b=background;background=null;activeBackground=false;if(b!=null)b.abort(reason);else LoginActivity.abort(id,reason);}}
    @Override public void onDestroy(){closed=true;alive=false;cancel("Monitor stopped");if(instance==this)instance=null;if(callback!=null)try{cm.unregisterNetworkCallback(callback);}catch(RuntimeException ignored){}ui.removeCallbacksAndMessages(null);stopForeground(STOP_FOREGROUND_REMOVE);if(prefs!=null){prefs.edit().putString("status",prefs.getBoolean("enabled",false)?"Monitor stopped — reopen app":"Disabled").apply();log("Monitor stopped");}super.onDestroy();}
}
