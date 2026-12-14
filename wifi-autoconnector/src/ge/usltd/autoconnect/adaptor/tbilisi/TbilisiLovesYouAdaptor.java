package ge.usltd.autoconnect.adaptor.tbilisi;
import ge.usltd.autoconnect.adaptor.*;
import java.net.URI;
import java.net.URLDecoder;
import java.util.*;

/** Known Tbilisi Loves You portal family; GET and POST are performed by the provider page. */
public final class TbilisiLovesYouAdaptor implements PortalAdaptor {
    private static final String SSID = "Tbilisi Loves You", HOST = "delta-comm.connect";
    @Override public String id() { return "ge.tbilisi.loves-you"; }
    @Override public String displayName() { return SSID; }
    @Override public boolean matchesNetwork(String ssid, boolean open) { return open && SSID.equals(ssid); }
    @Override public boolean isPortal(URI u) {
        return u != null && "http".equalsIgnoreCase(u.getScheme()) && HOST.equalsIgnoreCase(u.getHost()) &&
            u.getRawUserInfo() == null && (u.getPort() == -1 || u.getPort() == 80);
    }
    private static Map<String,String> query(URI uri) {
        Map<String,String> result = new LinkedHashMap<>();
        if (uri.getRawQuery() == null) return result;
        for (String item : uri.getRawQuery().split("&")) {
            int eq = item.indexOf('=');
            String key = decode(eq < 0 ? item : item.substring(0, eq));
            String value = decode(eq < 0 ? "" : item.substring(eq + 1));
            if (result.containsKey(key)) throw new IllegalArgumentException("Duplicate query parameter");
            result.put(key, value);
        }
        return result;
    }
    private static String decode(String value) {
        try { return URLDecoder.decode(value, "UTF-8"); }
        catch (java.io.UnsupportedEncodingException impossible) { throw new AssertionError(impossible); }
    }
    private static boolean privateIp(String ip){if(ip==null||!ip.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}"))return false;String[] a=ip.split("\\.");int x=Integer.parseInt(a[0]),y=Integer.parseInt(a[1]);for(String v:a)if(Integer.parseInt(v)>255)return false;return x==10||x==192&&y==168||x==172&&y>=16&&y<=31;}
    @Override public PortalSession openSession(URI redirect) {
        if (!isPortal(redirect)) throw new IllegalArgumentException("Unexpected portal origin");
        Map<String,String> q = query(redirect);
        if (SSID.equals(q.get("wlan")) && q.containsKey("switch_url"))
            throw new UnsupportedOperationException("Cisco-style WebAuth");
        String controller = q.get("ga_srvr");
        if (!SSID.equals(q.get("ga_ssid")) || !privateIp(controller))
            throw new IllegalArgumentException("Incomplete Cambium redirect");
        return new CambiumSession(controller);
    }
    private final class CambiumSession implements PortalSession {
        private final String controller;
        CambiumSession(String controller) { this.controller = controller; }
        @Override public String protocol() { return "Cambium"; }
        @Override public boolean allows(URI u) {
            return isPortal(u) || (u != null && "http".equalsIgnoreCase(u.getScheme()) &&
                controller.equals(u.getHost()) && u.getRawUserInfo() == null &&
                u.getPort() == 880 && "/cgi-bin/hotspot_login.cgi".equals(u.getPath()));
        }
        @Override public String stage(URI u) {
            if (u == null || !allows(u)) return null;
            String path = u.getPath();
            if (path == null) return null;
            if (path.equals("/cgi-bin/hotspot_login.cgi") && controller.equals(u.getHost())) return "AP login";
            if (!isPortal(u)) return null;
            if (path.equals("/connect/started")) return "session started";
            if (path.startsWith("/connect/brand-view/")) return "brand-view";
            if (path.startsWith("/connect/confirm/")) return "confirmation";
            if (path.equals("/connect/form")) return "login form";
            if (path.startsWith("/connect/check/")) return "portal verification";
            return null;
        }
        @Override public String readinessScript() { return "(function(){try{if(location.hostname!== 'delta-comm.connect'||typeof connect==='undefined'||typeof button==='undefined'||!button||typeof sessionReady==='undefined'||typeof waitThenConnect!=='function'||typeof afterBrandTransition!=='function'||connect.vendor!=='cambium'||connect.preview||!connect.can_submit||typeof connect.timer!=='number')return 'not-ready';return 'ready:'+connect.timer;}catch(e){return 'not-ready';}})()"; }
        @Override public String continueScript(boolean fast) {
            // Existing opt-in fast mode is retained; normal mode preserves provider timing.
            String edits = fast ? "afterBrandTransition=function(fn){fn();};connect.timer=0;" : "";
            return "(function(){try{if(location.hostname!=='delta-comm.connect'||button.disabled||window.__portalTestClicked)return 'not-clicked';"+edits+"window.__portalTestClicked=true;button.click();return 'clicked';}catch(e){return 'error';}})()";
        }
        @Override public String statusScript() { return "(function(){if(location.hostname!=='delta-comm.connect')return '';let e=document.getElementById('connected-text'),f=document.getElementById('error');if(e&&getComputedStyle(e).display!=='none'&&e.getClientRects().length)return 'connected';if(f&&getComputedStyle(f).display!=='none'&&f.getClientRects().length&&f.textContent.trim())return 'failed';return '';})()"; }
    }
}
