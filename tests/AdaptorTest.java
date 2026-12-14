import ge.usltd.autoconnect.adaptor.*;
import java.net.URI;

public class AdaptorTest {
    private static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
    private static URI u(String s) { return URI.create(s); }
    private static void reject(Runnable r, Class<? extends RuntimeException> type) {
        try { r.run(); } catch (RuntimeException e) { check(type.isInstance(e), "Wrong exception: " + e); return; }
        throw new AssertionError("Expected " + type.getSimpleName());
    }
    public static void main(String[] args) {
        PortalAdaptor a = AdaptorRegistry.find("\"Tbilisi Loves You\"", true);
        check(a != null && a.apiVersion() == 1, "Quoted SSID");
        check(AdaptorRegistry.find("Tbilisi Loves You", false) == null, "Protected network");
        check(AdaptorRegistry.find("Other", true) == null, "Unknown network");
        check(AdaptorRegistry.find("Tbilisi Loves You", true) == a, "Unquoted SSID");
        String root = "http://delta-comm.connect/";
        PortalSession first = a.openSession(u(root+"?ga_ssid=Tbilisi%20Loves%20You&ga_srvr=10.1.2.3&ga_nas_id=CNP-1234"));
        PortalSession second = a.openSession(u(root+"?ga_ssid=Tbilisi+Loves+You&ga_srvr=10.1.2.4&ga_nas_id=custom&ap_loc="));
        check(first.protocol().equals("Cambium"), "Protocol");
        check(first.allows(u("http://10.1.2.3:880/cgi-bin/hotspot_login.cgi")), "POST controller");
        check(second.allows(u("http://10.1.2.4:880/cgi-bin/hotspot_login.cgi?fixture=1")), "GET controller");
        check(!first.allows(u("http://10.1.2.4:880/cgi-bin/hotspot_login.cgi")), "Session isolation");
        check(!first.allows(u("http://10.1.2.3:880/other")), "Unexpected path");
        check(!first.allows(u("http://10.1.2.3:80/cgi-bin/hotspot_login.cgi")), "Unexpected port");
        check(!first.allows(u("http://delta-comm.connect.evil.example/")), "Origin suffix");
        check(!first.allows(u("http://fake@delta-comm.connect/")), "User info");
        check("portal verification".equals(first.stage(u(root+"connect/check/123"))), "Verification stage");
        check(!first.continueScript(false).contains("connect.timer=0"), "Normal preserves countdown");
        reject(()->a.openSession(u(root+"?wlan=Tbilisi%20Loves%20You&switch_url=http://2.2.2.2/login.html")),UnsupportedOperationException.class);
        reject(()->a.openSession(u(root+"?ga_ssid=Tbilisi%20Loves%20You&ga_srvr=8.8.8.8")),IllegalArgumentException.class);
        reject(()->a.openSession(u(root+"?ga_ssid=Tbilisi%20Loves%20You&ga_srvr=10.1.2.3&ga_srvr=10.1.2.4")),IllegalArgumentException.class);
        System.out.println("Adaptor tests passed.");
    }
}
