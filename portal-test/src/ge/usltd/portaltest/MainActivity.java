package ge.usltd.portaltest;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.*;
import android.net.wifi.WifiInfo;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.net.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public final class MainActivity extends Activity {
    private static final String SSID="Tbilisi Loves You", HOST="delta-comm.connect";
    private static final String HTTP="http://connectivitycheck.gstatic.com/generate_204";
    private static final String HTTPS="https://www.google.com/generate_204";
    private static final String[] MODES={"A — Manual (original)","B — Auto Continue (original)","C — Skip transition only", "D — 2-second countdown", "E — Zero countdown", "F — Zero countdown + no transition"};
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Map<Network,NetworkCapabilities> networks=new LinkedHashMap<>();
    private final StringBuilder journal=new StringBuilder();
    private final Set<String> seen=new HashSet<>();
    private ConnectivityManager cm; private ConnectivityManager.NetworkCallback callback;
    private TextView status, log; private Spinner modes; private Button start, stop; private FrameLayout browser;
    private WebView web; private Network bound; private int generation=0,mode; private long begin, clickAt; private boolean running, clicked, portalSeen, probeBusy, portalReady; private volatile String apHost;
    private volatile int activeGeneration; private boolean destroyed;
    @Override public void onCreate(Bundle b){super.onCreate(b);cm=getSystemService(ConnectivityManager.class);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);int p=dp(8);root.setPadding(p,p,p,p);setContentView(root);
        status=new TextView(this);status.setTextSize(15);root.addView(status);
        modes=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,MODES);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);modes.setAdapter(a);modes.setSelection(1);root.addView(modes,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout buttons=new LinearLayout(this);root.addView(buttons);start=button(buttons,"Run",v->requestRun());stop=button(buttons,"Stop",v->finish("Stopped"));button(buttons,"Copy log",v->copy());button(buttons,"Clear",v->{if(!running){journal.setLength(0);log.setText("");}});
        ScrollView scroll=new ScrollView(this);log=new TextView(this);log.setTextSize(11);log.setTypeface(android.graphics.Typeface.MONOSPACE);log.setTextIsSelectable(true);scroll.addView(log);root.addView(scroll,new LinearLayout.LayoutParams(-1,dp(135)));
        browser=new FrameLayout(this);root.addView(browser,new LinearLayout.LayoutParams(-1,0,1));
        callback=new ConnectivityManager.NetworkCallback(ConnectivityManager.NetworkCallback.FLAG_INCLUDE_LOCATION_INFO){
            @Override public void onCapabilitiesChanged(Network n,NetworkCapabilities c){ui.post(()->{if(destroyed)return;networks.put(n,c);if(running&&n.equals(bound)&&!matches(c)){finish("Network identity changed");}refresh();});}
            @Override public void onLost(Network n){ui.post(()->{if(destroyed)return;networks.remove(n);if(running&&n.equals(bound))finish("Wi-Fi lost");refresh();});}
        };cm.registerNetworkCallback(new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(),callback);
        if(!permission())requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},1);refresh();
    }
    private int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
    private Button button(LinearLayout parent,String text,View.OnClickListener action){Button b=new Button(this);b.setText(text);b.setTextSize(12);b.setPadding(0,0,0,0);b.setOnClickListener(action);parent.addView(b,new LinearLayout.LayoutParams(0,-2,1));return b;}
    private boolean permission(){return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;}
    private boolean matches(NetworkCapabilities c){if(c==null||!(c.getTransportInfo() instanceof WifiInfo))return false;WifiInfo w=(WifiInfo)c.getTransportInfo();String s=w.getSSID();return (SSID.equals(s)||("\""+SSID+"\"").equals(s))&&w.getCurrentSecurityType()==WifiInfo.SECURITY_TYPE_OPEN;}
    private Network target(){for(Map.Entry<Network,NetworkCapabilities> e:networks.entrySet())if(matches(e.getValue()))return e.getKey();return null;}
    private boolean cap(NetworkCapabilities c,int v){return c!=null&&c.hasCapability(v);}
    private void refresh(){Network n=target();NetworkCapabilities c=networks.get(n);status.setText(!permission()?"Grant precise location and enable location":n==null?"Waiting for open Tbilisi Loves You":cap(c,NetworkCapabilities.NET_CAPABILITY_VALIDATED)?"Wi-Fi validated":cap(c,NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)?"Captive portal detected":"Target Wi-Fi; validation pending");start.setEnabled(!running&&n!=null&&permission());stop.setEnabled(running);modes.setEnabled(!running);}
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==1&&permission()){cm.unregisterNetworkCallback(callback);networks.clear();cm.registerNetworkCallback(new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(),callback);}refresh();}
    private void say(String s){String line=String.format(Locale.US,"%6.2fs  %s\n",begin==0?0:(SystemClock.elapsedRealtime()-begin)/1000.0,s);if(journal.length()>65000)journal.delete(0,20000);journal.append(line);log.setText(journal.toString());ScrollView sv=(ScrollView)log.getParent();sv.post(()->sv.fullScroll(View.FOCUS_DOWN));}
    private void copy(){getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Portal test log",journal.toString()));Toast.makeText(this,"Log copied",Toast.LENGTH_SHORT).show();}
    private void requestRun(){if(running)return;Network n=target();if(n==null)return;int choice=modes.getSelectedItemPosition();if(choice>=2)new android.app.AlertDialog.Builder(this).setTitle("Timing experiment").setMessage("Use accelerated tests only if the hotspot operator permits them. The real login and server checks remain unchanged. Run one fresh captive session per test.").setNegativeButton("Cancel",null).setPositiveButton("Run",(d,w)->run(n,choice)).show();else run(n,choice);}
    private boolean current(int t){return running&&generation==t&&!destroyed;}
    private void run(Network n,int choice){if(running||!matches(networks.get(n)))return;mode=choice;begin=SystemClock.elapsedRealtime();clickAt=0;clicked=false;portalSeen=false;portalReady=false;probeBusy=false;apHost=null;seen.clear();running=true;bound=n;int t=++generation;activeGeneration=t;say("--- "+MODES[mode]+" ---");refresh();
        if(cap(networks.get(n),NetworkCapabilities.NET_CAPABILITY_VALIDATED)){finish("ALREADY ONLINE — not a valid test");return;}
        say("Android captive="+cap(networks.get(n),NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)+"; validated=false");
        LinkProperties lp=cm.getLinkProperties(n);
        if(lp!=null)say("DNS servers: "+lp.getDnsServers().size()+"; private DNS="+lp.isPrivateDnsActive());
        open(t,n,HTTP);
        ui.postDelayed(()->{if(current(t))finish(portalSeen?"TIMEOUT — no independently verified internet":"TIMEOUT — no portal redirect received");},45000);
    }
    
    private static void configure(HttpURLConnection c){c.setInstanceFollowRedirects(false);c.setConnectTimeout(2500);c.setReadTimeout(2500);c.setUseCaches(false);c.setRequestProperty("Cache-Control","no-cache");}
    private static int check(Network n,String url)throws Exception{HttpURLConnection c=(HttpURLConnection)n.openConnection(new URL(url));try{configure(c);return c.getResponseCode();}finally{c.disconnect();}}
    private static boolean portal(URL u){return "http".equalsIgnoreCase(u.getProtocol())&&HOST.equalsIgnoreCase(u.getHost())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==80);}
    private static boolean portal(Uri u){return "http".equalsIgnoreCase(u.getScheme())&&HOST.equalsIgnoreCase(u.getHost())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==80);}
    private static boolean privateIp(String ip){if(ip==null||!ip.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}"))return false;String[] a=ip.split("\\.");int x=Integer.parseInt(a[0]),y=Integer.parseInt(a[1]);for(String v:a)if(Integer.parseInt(v)>255)return false;return x==10||x==192&&y==168||x==172&&y>=16&&y<=31;}
    private static boolean discovery(Uri u){return HTTP.equals(u.toString());}
    private boolean allowed(Uri u){return discovery(u)||portal(u)||("http".equalsIgnoreCase(u.getScheme())&&apHost!=null&&apHost.equals(u.getHost())&&u.getUserInfo()==null&&u.getPort()==880&&"/cgi-bin/hotspot_login.cgi".equals(u.getPath()));}
    private String stage(Uri u){String p=u.getPath();if(p==null)return null;if(p.equals("/connect/started"))return "session started";if(p.startsWith("/connect/brand-view/"))return "brand-view";if(p.startsWith("/connect/confirm/"))return "confirmation";if(p.equals("/connect/form"))return "login form";if(p.equals("/cgi-bin/hotspot_login.cgi"))return "AP login";if(p.startsWith("/connect/check/"))return "portal verification";return null;}
    private void open(int t,Network n,String url){if(!cm.bindProcessToNetwork(n)){finish("Unable to bind WebView to Wi-Fi");return;}say("Wi-Fi bound; discovering portal in WebView");web=new WebView(this);browser.addView(web,new FrameLayout.LayoutParams(-1,-1));if(mode!=0)web.setOnTouchListener((v,e)->true);WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setCacheMode(WebSettings.LOAD_NO_CACHE);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setSupportMultipleWindows(false);android.webkit.CookieManager.getInstance().setAcceptCookie(true);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){boolean ok=allowed(r.getUrl());if(!ok&&r.isForMainFrame())ui.post(()->{if(current(t))say("Blocked unexpected main-frame redirect");});return !ok;}
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){Uri u=r.getUrl();if(!allowed(u))return new WebResourceResponse("text/plain","UTF-8",403,"Blocked",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));String k=stage(u);if(k!=null)ui.post(()->{if(current(t)&&seen.add(k)){say("Request: "+k);if(k.equals("brand-view")&&!clicked){clicked=true;clickAt=SystemClock.elapsedRealtime();}}});return null;}
            @Override public void onPageStarted(WebView v,String url,Bitmap icon){if(!current(t))return;Uri u=Uri.parse(url);if(discovery(u)){say("HTTP discovery page started");return;}if(portal(u)){if(!portalSeen){String server=u.getQueryParameter("ga_srvr");if(!privateIp(server)||!SSID.equals(u.getQueryParameter("ga_ssid"))){finish("Unexpected or incomplete portal redirect");return;}apHost=server;say("Fresh portal redirect received");}if(portalSeen&&portalReady&&!clicked){finish("Portal unexpectedly reloaded before login");return;}if(portalSeen&&clicked){finish("Portal reloaded — rejected or failed");return;}portalSeen=true;}}
            @Override public void onPageFinished(WebView v,String url){if(!current(t)||!portal(Uri.parse(url))||portalReady)return;inspect(t,0);}
            @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse e){if(!current(t))return;String k=stage(r.getUrl());if(k!=null)say("HTTP "+e.getStatusCode()+" at "+k);}
            @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(current(t)&&r.isForMainFrame()){say("Main page error: "+e.getErrorCode()+" ("+(discovery(r.getUrl())?"discovery":portal(r.getUrl())?"portal":"other")+")");finish("Navigation failed; check Wi-Fi and Sign In notification");}}
            @Override public void onReceivedSslError(WebView v,SslErrorHandler h,android.net.http.SslError e){h.cancel();}
        });
        web.loadUrl(url);ui.postDelayed(()->poll(t),700);
    }
    private void inspect(int t,int attempt){if(!current(t)||web==null||portalReady)return;if(cap(networks.get(bound),NetworkCapabilities.NET_CAPABILITY_VALIDATED)&&!clicked){finish("ALREADY ONLINE — not a valid test");return;}if(attempt>=25){finish("Portal script not recognized");return;}
        // Read only the shape and timer, never session tokens or credentials.
        String js="(function(){try{if(location.hostname!== 'delta-comm.connect'||typeof connect==='undefined'||typeof button==='undefined'||!button||typeof sessionReady==='undefined'||typeof waitThenConnect!=='function'||typeof afterBrandTransition!=='function'||connect.vendor!=='cambium'||connect.preview||!connect.can_submit||typeof connect.timer!=='number')return 'not-ready';return 'ready:'+connect.timer;}catch(e){return 'not-ready';}})()";
        web.evaluateJavascript(js,v->{if(!current(t))return;if(v==null||!v.startsWith("\"ready:")){ui.postDelayed(()->inspect(t,attempt+1),200);return;}portalReady=true;say("Portal recognized; original timer "+v.substring(7,v.length()-1)+" s");if(mode==0){say("Tap Continue in the page");return;}apply(t);});
    }
    private void apply(int t){if(!current(t)||web==null||clicked)return;
        // Preserve the actual click handler, sessionReady, brand-view and all login requests.
        String edits="";if(mode==2||mode==5)edits+="afterBrandTransition=function(fn){fn();};";if(mode==3)edits+="connect.timer=Math.min(connect.timer,2);";if(mode==4||mode==5)edits+="connect.timer=0;";
        String js="(function(){try{if(location.hostname!=='delta-comm.connect'||button.disabled||window.__portalTestClicked)return 'not-clicked';"+edits+"window.__portalTestClicked=true;button.click();return 'clicked';}catch(e){return 'error';}})()";
        web.evaluateJavascript(js,v->{if(!current(t))return;if("\"clicked\"".equals(v)){if(!clicked){clicked=true;clickAt=SystemClock.elapsedRealtime();}say("Continue clicked automatically");}else finish("Could not apply test; no automatic retry");});
    }
    private void poll(int t){if(!current(t)||web==null)return;web.evaluateJavascript("(function(){if(location.hostname!=='delta-comm.connect')return '';let e=document.getElementById('connected-text'),f=document.getElementById('error');if(e&&getComputedStyle(e).display!=='none'&&e.getClientRects().length)return 'connected';if(f&&getComputedStyle(f).display!=='none'&&f.getClientRects().length&&f.textContent.trim())return 'failed';return '';})()",v->{if(!current(t))return;if("\"connected\"".equals(v)&&seen.add("portal-success"))say("Portal reports connected (not proof)");if("\"failed\"".equals(v)&&seen.add("portal-failure")){say("Portal error shown; waiting briefly for verification");ui.postDelayed(()->{if(current(t))finish("Portal reported failure; no verified internet");},3000);}});
        if(clicked&&!probeBusy){probeBusy=true;Network n=bound;worker.execute(()->{int result=-1;try{result=check(n,HTTPS);}catch(Exception ignored){}final int code=result;ui.post(()->{if(!current(t))return;probeBusy=false;if(code==204){long elapsed=SystemClock.elapsedRealtime()-clickAt;say(String.format(Locale.US,"HTTPS 204; %.2f s after Continue",elapsed/1000.0));try{cm.reportNetworkConnectivity(n,true);}catch(Exception ignored){}finish("PASS — internet verified on target Wi-Fi");}});});}
        ui.postDelayed(()->poll(t),700);
    }
    private void finish(String reason){if(!running)return;say(reason);running=false;activeGeneration=++generation;if(web!=null){web.stopLoading();browser.removeView(web);web.destroy();web=null;}if(bound!=null){cm.bindProcessToNetwork(null);bound=null;}refresh();}
    @Override protected void onStop(){super.onStop();if(running)finish("App left foreground — test cancelled");}
    @Override protected void onDestroy(){destroyed=true;if(running)finish("Activity closed");if(callback!=null)cm.unregisterNetworkCallback(callback);worker.shutdownNow();ui.removeCallbacksAndMessages(null);super.onDestroy();}
}
