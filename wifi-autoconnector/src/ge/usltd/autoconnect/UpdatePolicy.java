package ge.usltd.autoconnect;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Pattern;

/** Pure Java validation for GitHub release metadata and HTTPS download targets. */
final class UpdatePolicy {
    static final String REPO="USLTD/wifi-autoconnect";
    static final String PACKAGE="ge.usltd.autoconnect";
    static final long MAX_APK=32L*1024*1024;
    private static final Pattern VERSION=Pattern.compile("[0-9]+\\.[0-9]+\\.[0-9]+(?:-dev\\.[0-9]+)?");
    private static final Pattern SHA256=Pattern.compile("[a-fA-F0-9]{64}");
    private UpdatePolicy(){}
    static boolean version(String value){return value!=null&&value.length()<=80&&VERSION.matcher(value).matches();}
    static boolean hash(String value){return value!=null&&SHA256.matcher(value).matches();}
    static boolean eligible(long installed,long candidate,boolean prerelease,boolean includePrereleases){
        return candidate>installed&&candidate<=2100000000L&&(!prerelease||includePrereleases);
    }
    static String apkName(String version){if(!version(version))throw new IllegalArgumentException("Invalid release version");return "wifi-autoconnector-"+version+".apk";}
    static boolean releaseAsset(String url,String version,String file){
        if(!version(version)||(!"latest.json".equals(file)&&!apkName(version).equals(file)))return false;
        return ("https://github.com/"+REPO+"/releases/download/v"+version+"/"+file).equals(url);
    }
    static boolean trustedHttps(URI u){
        if(u==null||!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null||u.getRawUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443)||u.getFragment()!=null)return false;
        String host=u.getHost().toLowerCase(Locale.ROOT);
        return host.equals("api.github.com")||host.equals("github.com")||host.equals("release-assets.githubusercontent.com")||host.equals("objects.githubusercontent.com")||host.equals("github-releases.githubusercontent.com");
    }
}
