package ge.usltd.portalcapture;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.*;
import android.net.wifi.WifiInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.webkit.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class MainActivity extends Activity {
    private static final String SSID="Tbilisi Loves You", HOST="delta-comm.connect";
    private static final String PROBE="http://connectivitycheck.gstatic.com/generate_204";
    private static final long LIMIT=16L*1024*1024;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final Map<Network,NetworkCapabilities> networks=new LinkedHashMap<>();
    private ConnectivityManager cm; private ConnectivityManager.NetworkCallback callback;
    private Network bound; private WebView web; private Cdp cdp;
    private TextView status, info; private Button capture, stop, save, copy;
    private LinearLayout root; private FrameLayout browser;
    private volatile int session; private volatile boolean recording;
    private boolean seenPortal, validated, capped;
    private File log; private FileOutputStream stream; private long bytes;
    private static JSONObject obj(Object... pairs) {
        JSONObject o=new JSONObject(); try { for(int i=0;i<pairs.length;i+=2) o.put((String)pairs[i],pairs[i+1]==null?JSONObject.NULL:pairs[i+1]); } catch(JSONException e){throw new IllegalArgumentException(e);} return o;
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private Button button(String text,Runnable action){Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setOnClickListener(v->action.run());return b;}
    @Override public void onCreate(Bundle b){super.onCreate(b);cm=getSystemService(ConnectivityManager.class);
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(12),dp(10),dp(12),dp(8));
        TextView title=new TextView(this);title.setText("Portal Capture");title.setTextSize(24);title.setTextColor(Color.BLACK);root.addView(title);
        status=new TextView(this);status.setTextSize(15);root.addView(status);
        info=new TextView(this);info.setText("Connect to Tbilisi Loves You, wait for Sign in, then tap Capture here (not in Android's sign-in window). Raw logs may contain session tokens. Do not enter passwords.");info.setTextSize(13);root.addView(info);
        LinearLayout row=new LinearLayout(this);capture=button("Capture",this::startCapture);stop=button("Finish",()->finishCapture("User finished"));row.addView(capture,new LinearLayout.LayoutParams(0,-2,1));row.addView(stop,new LinearLayout.LayoutParams(0,-2,1));root.addView(row);
        LinearLayout export=new LinearLayout(this);save=button("Save JSONL",this::saveLog);copy=button("Copy log",this::copyLog);export.addView(save,new LinearLayout.LayoutParams(0,-2,1));export.addView(copy,new LinearLayout.LayoutParams(0,-2,1));root.addView(export);
        browser=new FrameLayout(this);root.addView(browser,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
        log=new File(getFilesDir(),"last-capture.jsonl");refresh();
        if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED) requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},1); else monitor();
    }
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==1){monitor();refresh();}}
    private void monitor(){if(callback!=null)return;
        callback=new ConnectivityManager.NetworkCallback(ConnectivityManager.NetworkCallback.FLAG_INCLUDE_LOCATION_INFO){
            @Override public void onCapabilitiesChanged(Network n,NetworkCapabilities c){ui.post(()->{networks.put(n,c);if(recording&&n.equals(bound)){record("capabilities",describe(n,c));if(!matches(c)){finishCapture("Target Wi-Fi changed");return;}if(c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)&&!validated){validated=true;info.setText("Internet validated. Wait a few seconds, then tap Finish and Save JSONL.");record("validated",true);}}refresh();});}
            @Override public void onLost(Network n){ui.post(()->{networks.remove(n);if(recording&&n.equals(bound))finishCapture("Wi-Fi disconnected");refresh();});}
        };
        try{cm.registerNetworkCallback(new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(),callback);}catch(Exception e){callback=null;status.setText(e.toString());}
    }
    private boolean matches(NetworkCapabilities c){if(c==null||!(c.getTransportInfo() instanceof WifiInfo))return false;WifiInfo w=(WifiInfo)c.getTransportInfo();String s=w.getSSID();return (SSID.equals(s)||("\""+SSID+"\"").equals(s))&&w.getCurrentSecurityType()==WifiInfo.SECURITY_TYPE_OPEN;}
    private Network target(){for(Map.Entry<Network,NetworkCapabilities> e:networks.entrySet())if(matches(e.getValue()))return e.getKey();return null;}
    private JSONObject describe(Network n,NetworkCapabilities c){WifiInfo w=c.getTransportInfo() instanceof WifiInfo?(WifiInfo)c.getTransportInfo():null;return obj("network",n.toString(),"ssid",w==null?null:w.getSSID(),"security",w==null?null:w.getCurrentSecurityType(),"rssi",w==null?null:w.getRssi(),"captive",c.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL),"validated",c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED));}
    private void refresh(){Network n=target();NetworkCapabilities c=networks.get(n);boolean captive=c!=null&&c.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL), valid=c!=null&&c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED)status.setText("Precise location permission required to identify SSID.");
        else status.setText(n==null?"Waiting for target Wi-Fi (open; location must be on).":valid?"Wi-Fi validated — internet available":captive?"Captive portal required":"Target Wi-Fi connected; waiting for portal detection");
        capture.setEnabled(!recording&&n!=null&&!valid);stop.setEnabled(recording);save.setEnabled(!recording&&log!=null&&log.length()>0);copy.setEnabled(save.isEnabled());
    }
    private synchronized void record(String type,Object data){if(!recording||stream==null||capped)return;try{byte[] line=(obj("time",System.currentTimeMillis(),"type",type,"data",data).toString()+"\n").getBytes(StandardCharsets.UTF_8);if(bytes+line.length>LIMIT){capped=true;stream.write((obj("type","limit_reached","data","16 MiB limit; remaining events not recorded").toString()+"\n").getBytes(StandardCharsets.UTF_8));stream.flush();return;}stream.write(line);bytes+=line.length;stream.flush();}catch(IOException e){ui.post(()->info.setText("Write failed: "+e));}}
    private void startCapture(){if(recording)return;Network n=target();if(n==null)return;if(log.exists()&&log.length()>0){new android.app.AlertDialog.Builder(this).setTitle("Replace previous recording?").setMessage("Save the previous log first if you need it.").setNegativeButton("Cancel",null).setPositiveButton("Replace",(d,w)->begin(n)).show();}else begin(n);}
    private void begin(Network n){if(recording||!matches(networks.get(n)))return;try{if(!cm.bindProcessToNetwork(n))throw new IOException("Network binding failed");bound=n;stream=new FileOutputStream(log,false);bytes=0;capped=false;recording=true;seenPortal=false;validated=false;int token=++session;record("start",obj("version",1,"probe",PROBE,"expectedHost",HOST,"network",describe(n,networks.get(n)),"android",android.os.Build.VERSION.RELEASE));LinkProperties lp=cm.getLinkProperties(n);if(lp!=null)record("link",obj("dns",lp.getDnsServers().toString(),"privateDns",lp.isPrivateDnsActive(),"privateDnsName",lp.getPrivateDnsServerName()));
        WebView.setWebContentsDebuggingEnabled(true);web=new WebView(this);browser.addView(web,new FrameLayout.LayoutParams(-1,-1));WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setCacheMode(WebSettings.LOAD_NO_CACHE);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setSupportMultipleWindows(false);CookieManager.getInstance().setAcceptCookie(true);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){Uri u=r.getUrl();String scheme=u.getScheme(),host=u.getHost();boolean http="http".equalsIgnoreCase(scheme)||"https".equalsIgnoreCase(scheme);if(!http)return true;if(r.isForMainFrame()&&!seenPortal&&!HOST.equalsIgnoreCase(host)&&!"connectivitycheck.gstatic.com".equalsIgnoreCase(host)){record("unexpected_initial_redirect",u.toString());info.setText("Unexpected portal host blocked: "+host);return true;}return false;}
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){if(token==session)record("webview_request",obj("url",r.getUrl().toString(),"method",r.getMethod(),"headers",new JSONObject(r.getRequestHeaders()),"mainFrame",r.isForMainFrame()));return null;}
            @Override public void onPageStarted(WebView v,String url,android.graphics.Bitmap icon){if(!recording||token!=session)return;record("page_started",url);if(HOST.equalsIgnoreCase(Uri.parse(url).getHost())){seenPortal=true;info.setText("Portal loaded or loading. Tap Connect inside this page only.");}}
            @Override public void onPageFinished(WebView v,String url){if(!recording||token!=session)return;record("page_finished",url);if(HOST.equalsIgnoreCase(Uri.parse(url).getHost())){seenPortal=true;v.evaluateJavascript("document.documentElement.outerHTML",value->{if(token==session)record("dom_html_json_string",value);});v.evaluateJavascript(HOOK,null);}}
            @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(token==session)record("webview_error",obj("url",r.getUrl().toString(),"error",e.getDescription().toString(),"code",e.getErrorCode()));}
            @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse e){if(token==session)record("http_error",obj("url",r.getUrl().toString(),"status",e.getStatusCode()));}
        });
        web.setWebChromeClient(new WebChromeClient(){@Override public boolean onConsoleMessage(ConsoleMessage m){if(token==session&&m.message().startsWith("PORTAL_CAPTURE:"))record("js_event",m.message().substring(15));return true;}});
        info.setText("Preparing recorder…");refresh();web.loadUrl("about:blank");
        Cdp local=new Cdp((kind,data)->{if(token==session)record(kind,data);});cdp=local;
        new Thread(()->{boolean ready=false;try{local.attach();ready=true;}catch(Exception e){if(token==session)record("cdp_unavailable",e.toString());local.close();}final boolean full=ready;ui.post(()->{if(recording&&token==session&&web!=null){info.setText(full?"Full network recorder attached. Opening portal…":"Limited capture: DevTools unavailable. Opening portal…");web.loadUrl(PROBE);}});if(ready)try{local.listen();}catch(Exception e){if(token==session&&recording)record("cdp_disconnected",e.toString());}finally{local.close();}},"portal-cdp").start();
    }catch(Exception e){finishCapture("Cannot start: "+e);}}
    // Fallback: form/fetch/XHR metadata (not guaranteed to include all POST bodies).
    private static final String HOOK="(function(){if(window.__portalCapture)return;window.__portalCapture=true;const log=(k,v)=>{try{console.log('PORTAL_CAPTURE:'+JSON.stringify({kind:k,data:v}));}catch(e){}};const form=f=>{try{return {action:f.action,method:f.method,fields:Array.from(new FormData(f).entries()).map(([k,v])=>[k,typeof v==='string'?v:'[file]'])};}catch(e){return {action:f.action,method:f.method};}};document.addEventListener('submit',e=>log('submit',form(e.target)),true);const old=HTMLFormElement.prototype.submit;HTMLFormElement.prototype.submit=function(){log('programmatic_submit',form(this));return old.apply(this,arguments);};document.addEventListener('click',e=>{let b=e.target.closest('button,input[type=submit],a');if(b)log('click',{text:b.innerText||b.value||'',href:b.href||'',form:b.form?form(b.form):null});},true);const fetch0=window.fetch;window.fetch=function(input,opts){log('fetch',{url:String(input.url||input),method:opts&&opts.method||input.method||'GET',body:opts&&typeof opts.body==='string'?opts.body:null});return fetch0.apply(this,arguments);};const open=XMLHttpRequest.prototype.open,send=XMLHttpRequest.prototype.send;XMLHttpRequest.prototype.open=function(m,u){this.__pc={method:m,url:String(u)};return open.apply(this,arguments);};XMLHttpRequest.prototype.send=function(b){log('xhr',{request:this.__pc,body:typeof b==='string'?b:null});return send.apply(this,arguments);};})();";
    private void finishCapture(String reason){record("finish",reason);recording=false;++session;if(cdp!=null){cdp.close();cdp=null;}if(web!=null){web.stopLoading();browser.removeView(web);web.destroy();web=null;}WebView.setWebContentsDebuggingEnabled(false);if(bound!=null){cm.bindProcessToNetwork(null);bound=null;}synchronized(this){if(stream!=null)try{stream.close();}catch(IOException ignored){}stream=null;}if(info!=null)info.setText(reason+". Recording saved privately; use Save JSONL to export.");if(status!=null)refresh();}
    private void saveLog(){if(recording||!log.exists())return;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"portal-capture-"+System.currentTimeMillis()+".jsonl");startActivityForResult(i,2);}
    @Override protected void onActivityResult(int r,int c,Intent d){super.onActivityResult(r,c,d);if(r==2&&c==RESULT_OK&&d!=null&&d.getData()!=null){try(InputStream in=new FileInputStream(log);OutputStream out=getContentResolver().openOutputStream(d.getData(),"w")){if(out==null)throw new IOException("No output stream");byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);info.setText("Exported. Review private tokens before sharing.");}catch(Exception e){info.setText("Export error: "+e);}}}
    private void copyLog(){if(recording||!log.exists())return;if(log.length()>300000){info.setText("Log too large for safe clipboard use. Use Save JSONL instead.");return;}try(FileInputStream in=new FileInputStream(log);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);ClipData clip=ClipData.newPlainText("Private portal capture",out.toString("UTF-8"));android.os.PersistableBundle extras=new android.os.PersistableBundle();extras.putBoolean("android.content.extra.IS_SENSITIVE",true);clip.getDescription().setExtras(extras);getSystemService(android.content.ClipboardManager.class).setPrimaryClip(clip);info.setText("Copied private capture to clipboard.");}catch(Exception e){info.setText("Copy failed: "+e);}}
    @Override protected void onDestroy(){if(recording||bound!=null)finishCapture("Activity closed");if(callback!=null)cm.unregisterNetworkCallback(callback);super.onDestroy();}
}
