package ge.usltd.autoconnect;
import java.net.URI;

public final class UpdatePolicyTest {
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    public static void main(String[] args){
        check(UpdatePolicy.version("1.8.0-dev.6"),"Prerelease");
        check(UpdatePolicy.version("1.8.0"),"Stable");
        check(!UpdatePolicy.version("../bad"),"Invalid version");
        check(UpdatePolicy.eligible(1006,1007,true,true),"Newer prerelease");
        check(!UpdatePolicy.eligible(1006,1007,true,false),"Stable channel");
        check(!UpdatePolicy.eligible(1006,1006,false,true),"Same code");
        check(!UpdatePolicy.eligible(1006,1005,false,true),"Downgrade");
        check(UpdatePolicy.eligible(1006,1008,false,false),"Newer stable");
        String url="https://github.com/USLTD/wifi-autoconnect/releases/download/v1.8.0-dev.6/wifi-autoconnector-1.8.0-dev.6.apk";
        check(UpdatePolicy.releaseAsset(url,"1.8.0-dev.6","wifi-autoconnector-1.8.0-dev.6.apk"),"Expected asset");
        check(!UpdatePolicy.releaseAsset(url.replace("USLTD","other"),"1.8.0-dev.6","wifi-autoconnector-1.8.0-dev.6.apk"),"Other repository");
        check(!UpdatePolicy.releaseAsset(url,"1.8.0","wifi-autoconnector-1.8.0.apk"),"Wrong release");
        check(UpdatePolicy.trustedHttps(URI.create("https://release-assets.githubusercontent.com/example?token=x")),"CDN");
        check(!UpdatePolicy.trustedHttps(URI.create("http://github.com/example")),"HTTP");
        check(!UpdatePolicy.trustedHttps(URI.create("https://github.com.evil.example/")),"Lookalike");
        check(!UpdatePolicy.trustedHttps(URI.create("https://user@github.com/")),"Userinfo");
        check(!UpdatePolicy.trustedHttps(URI.create("https://github.com:444/")),"Unexpected port");
        check(UpdatePolicy.hash("0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"),"SHA-256");
        check(!UpdatePolicy.hash("0123"),"Short hash");
        System.out.println("Update policy tests passed.");
    }
}
