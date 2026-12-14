package ge.usltd.autoconnect;
import ge.usltd.autoconnect.adaptor.AdaptorRegistry;

import android.Manifest;
import android.app.ActivityManager;
import android.app.NotificationManager;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.*;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.*;
import android.provider.Settings;
import android.webkit.WebView;
import java.util.*;

final class Diagnostics {
    static final int GOOD=0xff187638, WARN=0xff9a5700, BAD=0xffb3261e, INFO=0xff475569;
    static final class Row {
        final String key, value; final int color;
        Row(String k,String v,int c){key=k;value=v;color=c;}
    }
    static boolean granted(Context c,String p){return c.checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED;}
    static boolean exempt(Context c){return c.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(c.getPackageName());}
    static boolean xiaomi(Context c){String v=(Build.MANUFACTURER+" "+Build.BRAND).toLowerCase(Locale.ROOT);return v.contains("xiaomi")||v.contains("redmi")||v.contains("poco");}
    static boolean hasPackage(Context c,String p){try{c.getPackageManager().getPackageInfo(p,0);return true;}catch(PackageManager.NameNotFoundException e){return false;}}
    static String webview(){try{PackageInfo p=WebView.getCurrentWebViewPackage();return p==null?"Unavailable":p.packageName+" "+p.versionName;}catch(RuntimeException e){return "Unknown ("+e.getClass().getSimpleName()+")";}}
    static String transports(NetworkCapabilities c){if(c==null)return "none/unknown";List<String> a=new ArrayList<>();if(c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))a.add("Wi-Fi");if(c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR))a.add("Cellular");if(c.hasTransport(NetworkCapabilities.TRANSPORT_VPN))a.add("VPN");if(c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))a.add("Ethernet");return a.isEmpty()?"other":String.join("+",a);}
    static String caps(NetworkCapabilities c){return c==null?"unknown":transports(c)+" internet="+c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)+" captive="+c.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)+" validated="+c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)+" notRestricted="+c.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED);}
    static String dnsMode(Context c){try{String s=Settings.Global.getString(c.getContentResolver(),"private_dns_mode");return s==null?"default/unknown":s;}catch(RuntimeException e){return "unknown";}}
    static String dns(LinkProperties p){if(p==null)return "unknown";String host=p.getPrivateDnsServerName();return (p.isPrivateDnsActive()?"active":"inactive")+(host==null?"":" ("+host+")")+"; DNS servers="+p.getDnsServers();}
    static String link(LinkProperties p){if(p==null)return "link unavailable";return "interface="+p.getInterfaceName()+"; "+dns(p)+"; addresses="+p.getLinkAddresses()+"; routes="+p.getRoutes()+"; default route="+p.getRoutes().stream().anyMatch(RouteInfo::isDefaultRoute)+"; proxy="+p.getHttpProxy();}
    static String device(Context c){return "Device: "+Build.MANUFACTURER+" "+Build.MODEL+"; brand="+Build.BRAND+"; Android="+Build.VERSION.RELEASE+" API "+Build.VERSION.SDK_INT+"; build="+Build.DISPLAY+"; security patch="+Build.VERSION.SECURITY_PATCH+"; WebView="+webview()+"; Xiaomi services="+hasPackage(c,"com.miui.securitycenter")+"/"+hasPackage(c,"com.miui.powerkeeper");}
    static List<Row> rows(Context c){
        List<Row> r=new ArrayList<>();PowerManager pm=c.getSystemService(PowerManager.class);ConnectivityManager cm=c.getSystemService(ConnectivityManager.class);
        boolean fine=State.fine(c),bg=State.background(c),boot=State.prefs(c).getBoolean("boot",false);
        r.add(new Row("Precise location",fine?"Granted":"Missing",fine?GOOD:BAD));
        r.add(new Row("Location services",State.location(c)?"On":"Off",State.location(c)?GOOD:BAD));
        r.add(new Row("Background location",bg?"Granted":boot?"Required for boot":"Optional (boot off)",bg?GOOD:boot?BAD:INFO));
        boolean notify=c.getSystemService(NotificationManager.class).areNotificationsEnabled();r.add(new Row("Notifications",notify?"Allowed":"Blocked",notify?GOOD:WARN));
        r.add(new Row("Battery exemption",exempt(c)?"Granted":"Not granted",exempt(c)?GOOD:WARN));
        boolean restricted=c.getSystemService(ActivityManager.class).isBackgroundRestricted();r.add(new Row("Background restriction",restricted?"Restricted":"Not restricted by Android",restricted?BAD:GOOD));
        r.add(new Row("Battery saver",pm.isPowerSaveMode()?"On":"Off",pm.isPowerSaveMode()?WARN:GOOD));
        r.add(new Row("Device idle / Doze",pm.isDeviceIdleMode()?"Active":"Inactive",pm.isDeviceIdleMode()?WARN:INFO));
        Network active=cm.getActiveNetwork(), bound=cm.getBoundNetworkForProcess();NetworkCapabilities ac=active==null?null:cm.getNetworkCapabilities(active);
        r.add(new Row("Default network",transports(ac),INFO));r.add(new Row("Process binding",bound==null?"System default":transports(cm.getNetworkCapabilities(bound)),INFO));
        boolean vpn=ac!=null&&ac.hasTransport(NetworkCapabilities.TRANSPORT_VPN),cell=false;Network wifi=null;
        for(Network n:cm.getAllNetworks()){NetworkCapabilities nc=cm.getNetworkCapabilities(n);if(nc==null)continue;vpn|=nc.hasTransport(NetworkCapabilities.TRANSPORT_VPN);cell|=nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR);if(nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)&&!nc.hasTransport(NetworkCapabilities.TRANSPORT_VPN)){if(wifi==null||n.equals(bound)||n.equals(active))wifi=n;}}
        r.add(new Row("VPN",vpn?"Detected":"None visible",vpn?WARN:GOOD));r.add(new Row("Cellular network",cell?"Present":"Not visible",INFO));
        WifiManager wm=c.getApplicationContext().getSystemService(WifiManager.class);r.add(new Row("Wi-Fi radio",wm.isWifiEnabled()?"On":"Off",wm.isWifiEnabled()?GOOD:WARN));
        NetworkCapabilities wc=wifi==null?null:cm.getNetworkCapabilities(wifi);LinkProperties lp=wifi==null?null:cm.getLinkProperties(wifi);String ssid="Unknown";if(wifi!=null&&fine){try{WifiInfo w=wm.getConnectionInfo();if(w!=null){String raw=w.getSSID();ssid=raw==null?"Unknown":raw.replaceAll("^\"|\"$", "");}}catch(RuntimeException ignored){}}
        r.add(new Row("Wi-Fi identity",wifi==null?"Not connected":ssid, wifi==null?INFO:AdaptorRegistry.find(ssid,wc!=null&&wc.getTransportInfo() instanceof WifiInfo&&((WifiInfo)wc.getTransportInfo()).getCurrentSecurityType()==WifiInfo.SECURITY_TYPE_OPEN)!=null?GOOD:INFO));
        r.add(new Row("Wi-Fi validation",wc==null?"Unknown":wc.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)?"Validated":wc.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)?"Captive portal":"Pending",wc!=null&&wc.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)?GOOD:WARN));
        String mode=dnsMode(c);r.add(new Row("Private DNS setting",mode,"hostname".equals(mode)?WARN:"off".equals(mode)?GOOD:INFO));
        r.add(new Row("Wi-Fi Private DNS",lp==null?"Unknown":dns(lp),lp==null?INFO:lp.isPrivateDnsActive()||lp.getPrivateDnsServerName()!=null?WARN:GOOD));
        r.add(new Row("Wi-Fi proxy",lp==null?"Unknown":lp.getHttpProxy()==null?"None":lp.getHttpProxy().toString(),lp==null?INFO:lp.getHttpProxy()!=null?WARN:GOOD));
        int restrict=cm.getRestrictBackgroundStatus();r.add(new Row("Data Saver",restrict==ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED?"Restricted":restrict==ConnectivityManager.RESTRICT_BACKGROUND_STATUS_WHITELISTED?"Exempt":"Not restricted",restrict==ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED?WARN:GOOD));
        r.add(new Row("WebView",webview(),INFO));
        r.add(new Row("Airplane mode",Settings.Global.getInt(c.getContentResolver(),Settings.Global.AIRPLANE_MODE_ON,0)==1?"On":"Off",INFO));
        r.add(new Row("App notifications permission",Build.VERSION.SDK_INT<33?"Not required":granted(c,Manifest.permission.POST_NOTIFICATIONS)?"Granted":"Missing",Build.VERSION.SDK_INT<33||granted(c,Manifest.permission.POST_NOTIFICATIONS)?GOOD:WARN));
        if(xiaomi(c)){r.add(new Row("Xiaomi background autostart",hasPackage(c,"com.miui.securitycenter")?"Check manually — OEM state unavailable":"OEM Security app not detected",WARN));r.add(new Row("Xiaomi battery", "Check manually",WARN));}
        return r;
    }
    static void snapshot(Context c,String reason){State.log(c,"[DIAG] "+reason+" | "+device(c));try{for(Row r:rows(c))State.log(c,"[DIAG] "+r.key+": "+r.value);}catch(RuntimeException e){State.log(c,"[DIAG] Partial snapshot: "+exception(e));}}
    // Explicitly requested unredacted diagnostics. Stored in private app files, not logcat.
    static String raw(Uri u){return u==null?"(none)":u.toString();}
    static String exception(Throwable e){java.io.StringWriter writer=new java.io.StringWriter();e.printStackTrace(new java.io.PrintWriter(writer));return writer.toString().trim();}
    private Diagnostics(){}
}
