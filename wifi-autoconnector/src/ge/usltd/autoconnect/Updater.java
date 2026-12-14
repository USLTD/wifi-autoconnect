package ge.usltd.autoconnect;

import android.app.Activity;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;

/** User-initiated GitHub release checks and downloads, isolated from captive portal WebViews. */
final class Updater {
    interface Callback<T>{void done(T value,String error);}
    interface Progress{void changed(int percent);}
    interface Work<T>{T run()throws Exception;}
    static final class Release{
        final String version,url,sha256,notes;final long code,size;final boolean prerelease;
        Release(String version,String url,String sha256,String notes,long code,long size,boolean prerelease){
            this.version=version;this.url=url;this.sha256=sha256;this.notes=notes;this.code=code;this.size=size;this.prerelease=prerelease;
        }
    }
    private final Context context;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private volatile boolean closed;
    private volatile HttpsURLConnection active;
    Updater(Context c){context=c.getApplicationContext();}
    static String message(Exception e){String m=e.getMessage();return m==null||m.isEmpty()?e.getClass().getSimpleName():m;}
    private PackageInfo installed()throws PackageManager.NameNotFoundException{
        return context.getPackageManager().getPackageInfo(context.getPackageName(),PackageManager.GET_SIGNING_CERTIFICATES);
    }
    String installedLabel(){try{PackageInfo i=installed();return i.versionName+" ("+i.getLongVersionCode()+")";}catch(Exception e){return "Unknown version";}}
    private void ensureOpen()throws IOException{if(closed||Thread.currentThread().isInterrupted())throw new IOException("Cancelled");}
    private <T> void submit(Work<T> work,Callback<T> callback){
        if(closed)return;
        worker.execute(()->{
            T result=null;String error=null;
            try{ensureOpen();result=work.run();}
            catch(Exception e){error=message(e);if(!closed)State.log(context,"Updater: "+e.getClass().getSimpleName()+": "+error);}
            final T value=result;final String failure=error;
            ui.post(()->{if(!closed)callback.done(value,failure);});
        });
    }
    private Network internet()throws IOException{
        ConnectivityManager cm=context.getSystemService(ConnectivityManager.class);
        Network current=cm.getActiveNetwork();
        if(validated(cm,current))return current;
        for(Network n:cm.getAllNetworks())if(validated(cm,n))return n;
        throw new IOException("No validated internet connection");
    }
    private static boolean validated(ConnectivityManager cm,Network n){
        if(n==null)return false;
        NetworkCapabilities caps=cm.getNetworkCapabilities(n);
        return caps!=null&&caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)&&caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }
    private HttpsURLConnection open(Network network,String url,String accept)throws Exception{
        URI uri=new URI(url);
        for(int i=0;i<6;i++){
            ensureOpen();if(!UpdatePolicy.trustedHttps(uri))throw new IOException("Unexpected update download host");
            URLConnection raw=network.openConnection(uri.toURL());
            if(!(raw instanceof HttpsURLConnection))throw new IOException("HTTPS required");
            HttpsURLConnection connection=(HttpsURLConnection)raw;active=connection;
            connection.setInstanceFollowRedirects(false);connection.setConnectTimeout(12000);connection.setReadTimeout(20000);
            connection.setUseCaches(false);connection.setRequestProperty("User-Agent","WI-FI-AutoConnector");connection.setRequestProperty("Accept",accept);
            connection.setRequestProperty("Accept-Encoding","identity");
            int code;
            try{code=connection.getResponseCode();}catch(Exception e){connection.disconnect();active=null;throw e;}
            if(code==200)return connection;
            String location=connection.getHeaderField("Location");connection.disconnect();active=null;
            if(code==301||code==302||code==303||code==307||code==308){
                if(location==null)throw new IOException("Missing download redirect");
                uri=uri.resolve(location);continue;
            }
            throw new IOException("GitHub HTTP "+code+(code==403||code==429?" — try again later":""));
        }
        throw new IOException("Too many download redirects");
    }
    private String read(Network network,String url,int max,String accept)throws Exception{
        HttpsURLConnection c=open(network,url,accept);
        try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int count;
            while((count=in.read(buf))!=-1){ensureOpen();if(out.size()+count>max)throw new IOException("Release metadata too large");out.write(buf,0,count);}
            return new String(out.toByteArray(),StandardCharsets.UTF_8);
        }finally{c.disconnect();active=null;}
    }
    private static JSONObject asset(JSONArray list,String name)throws Exception{
        JSONObject found=null;
        for(int i=0;i<list.length();i++){
            JSONObject a=list.getJSONObject(i);
            if(name.equals(a.optString("name"))){
                if(found!=null)throw new IOException("Duplicate release asset");
                found=a;
            }
        }
        return found;
    }
    void check(boolean includePrereleases,Callback<Release> callback){
        submit(()->{
            Network network=internet();long installedCode=installed().getLongVersionCode();
            JSONArray releases=new JSONArray(read(network,"https://api.github.com/repos/"+UpdatePolicy.REPO+"/releases?per_page=30",2*1024*1024,"application/vnd.github+json"));
            Release best=null;int examined=0;
            for(int i=0;i<releases.length()&&examined<8;i++){
                ensureOpen();JSONObject release=releases.getJSONObject(i);
                boolean pre=release.optBoolean("prerelease");
                if(release.optBoolean("draft")||pre&&!includePrereleases)continue;
                String tag=release.optString("tag_name");
                if(!tag.startsWith("v"))continue;
                String version=tag.substring(1);
                if(!UpdatePolicy.version(version)||pre!=version.contains("-dev."))continue;
                JSONArray assets=release.getJSONArray("assets");String name=UpdatePolicy.apkName(version);
                JSONObject apk=asset(assets,name),metadata=asset(assets,"latest.json");
                // Older releases without the renamed main APK are not update candidates.
                if(apk==null||metadata==null)continue;
                examined++;
                String apkUrl=apk.getString("browser_download_url"),metaUrl=metadata.getString("browser_download_url");
                if(!UpdatePolicy.releaseAsset(apkUrl,version,name)||!UpdatePolicy.releaseAsset(metaUrl,version,"latest.json"))
                    throw new IOException("Unexpected release asset URL");
                JSONObject data=new JSONObject(read(network,metaUrl,256*1024,"application/octet-stream"));
                if(!version.equals(data.getString("version"))||!tag.equals(data.getString("tag"))||pre!=data.getBoolean("prerelease"))
                    throw new IOException("Release metadata does not match tag");
                JSONObject entry=null;JSONArray items=data.getJSONArray("assets");
                for(int j=0;j<items.length();j++){
                    JSONObject item=items.getJSONObject(j);
                    if("wifi-autoconnector".equals(item.optString("app"))){if(entry!=null)throw new IOException("Duplicate app metadata");entry=item;}
                }
                if(entry==null||!name.equals(entry.getString("file"))||!UpdatePolicy.PACKAGE.equals(entry.getString("package"))||!version.equals(entry.getString("versionName")))
                    throw new IOException("Invalid app metadata");
                long code=entry.getLong("versionCode"),size=entry.getLong("size");
                String hash=entry.getString("sha256");
                if(size<=0||size>UpdatePolicy.MAX_APK||size!=apk.getLong("size")||!UpdatePolicy.hash(hash))
                    throw new IOException("Invalid APK size or checksum");
                if(!UpdatePolicy.eligible(installedCode,code,pre,includePrereleases))continue;
                String notes=release.optString("body","");if(notes.length()>6000)notes=notes.substring(0,6000)+"\n…";
                if(best==null||code>best.code)best=new Release(version,apkUrl,hash,notes,code,size,pre);
            }
            return best;
        },callback);
    }
    void download(Release release,Progress progress,Callback<File> callback){
        submit(()->{
            Network network=internet();
            File directory=new File(context.getCacheDir(),"updates");
            if(!directory.isDirectory()&&!directory.mkdirs())throw new IOException("Cannot create update directory");
            File part=File.createTempFile("update-",".part",directory),result=new File(directory,"verified.apk");
            try{
                MessageDigest digest=MessageDigest.getInstance("SHA-256");
                HttpsURLConnection c=open(network,release.url,"application/octet-stream");
                try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(part)){
                    long expected=c.getContentLengthLong();if(expected>=0&&expected!=release.size)throw new IOException("Unexpected download size");
                    byte[] buf=new byte[16384];long total=0;int count,last=-1;
                    while((count=in.read(buf))!=-1){
                        ensureOpen();total+=count;if(total>release.size||total>UpdatePolicy.MAX_APK)throw new IOException("APK exceeds expected size");
                        digest.update(buf,0,count);out.write(buf,0,count);int percent=(int)(100*total/release.size);
                        if(percent!=last){last=percent;ui.post(()->{if(!closed)progress.changed(percent);});}
                    }
                    if(total!=release.size)throw new IOException("Incomplete APK download");
                    out.getFD().sync();
                }finally{c.disconnect();active=null;}
                StringBuilder hex=new StringBuilder();for(byte b:digest.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));
                if(!release.sha256.equalsIgnoreCase(hex.toString()))throw new IOException("APK checksum mismatch");
                verifyArchive(part,release);ensureOpen();
                if(result.exists()&&!result.delete())throw new IOException("Cannot replace previous update");
                if(!part.renameTo(result))throw new IOException("Cannot store verified update");
                State.log(context,"Update verified: "+release.version+" ("+release.code+")");
                return result;
            }finally{if(part.exists())part.delete();}
        },callback);
    }
    private void verifyArchive(File apk,Release release)throws Exception{
        PackageInfo current=installed();
        PackageInfo info=context.getPackageManager().getPackageArchiveInfo(apk.getAbsolutePath(),PackageManager.GET_SIGNING_CERTIFICATES);
        if(info==null||!context.getPackageName().equals(info.packageName)||!UpdatePolicy.PACKAGE.equals(info.packageName))
            throw new IOException("APK package identity mismatch");
        if(info.getLongVersionCode()!=release.code||!release.version.equals(info.versionName)||info.getLongVersionCode()<=current.getLongVersionCode())
            throw new IOException("APK version mismatch or downgrade");
        if(info.signingInfo==null||current.signingInfo==null)throw new IOException("APK signing certificate unavailable");
        Signature[] a=info.signingInfo.getApkContentsSigners(),b=current.signingInfo.getApkContentsSigners();
        if(a==null||b==null||a.length==0||!new HashSet<>(Arrays.asList(a)).equals(new HashSet<>(Arrays.asList(b))))
            throw new IOException("Signing certificate differs from installed app");
    }
    void install(Activity activity,File file)throws IOException{
        File expected=new File(new File(context.getCacheDir(),"updates"),"verified.apk");
        if(!expected.equals(file)||!file.isFile())throw new IOException("Verified update no longer available");
        Intent intent=new Intent(Intent.ACTION_VIEW).setDataAndType(UpdateFileProvider.URI,"application/vnd.android.package-archive");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.setClipData(ClipData.newRawUri("Verified APK",UpdateFileProvider.URI));
        activity.startActivity(intent);
    }
    void close(){closed=true;HttpsURLConnection c=active;if(c!=null)c.disconnect();worker.shutdownNow();ui.removeCallbacksAndMessages(null);}
}
