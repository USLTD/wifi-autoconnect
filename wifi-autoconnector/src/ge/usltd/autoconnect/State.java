package ge.usltd.autoconnect;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.LocationManager;
import android.os.SystemClock;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

final class State {
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("state", Context.MODE_PRIVATE); }
    static boolean fine(Context c) { return c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED; }
    static boolean background(Context c) { return c.checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION)==PackageManager.PERMISSION_GRANTED; }
    static boolean location(Context c) { return c.getSystemService(LocationManager.class).isLocationEnabled(); }
    private static final int TAIL_BYTES=48000;
    private static File file(Context c){return new File(c.getFilesDir(),"verbose.log");}
    private static File previous(Context c){return new File(c.getFilesDir(),"verbose.previous.log");}
    private static void append(File f,String s)throws IOException{try(FileOutputStream out=new FileOutputStream(f,true)){out.write(s.getBytes(StandardCharsets.UTF_8));}}
    static synchronized void log(Context c,String message){
        String s=new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z",Locale.US).format(new Date())+" ["+SystemClock.elapsedRealtime()+"] "+message+"\n";
        // Full diagnostics are private to the app and explicit user exports.
        SharedPreferences p=prefs(c);File f=file(c);
        try{String old=p.getString("log","");if(!old.isEmpty()){append(f,old);p.edit().remove("log").apply();}if(f.length()>8*1024*1024){File prev=previous(c);if(prev.exists())prev.delete();if(!f.renameTo(prev))throw new IOException("rotate");}append(f,s);}catch(IOException e){android.util.Log.e("AutoConnect","Log write failed",e);}
        p.edit().putLong("logRevision",p.getLong("logRevision",0)+1).apply();
    }
    private static String read(File f){if(!f.exists())return "";try(FileInputStream in=new FileInputStream(f);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);return new String(out.toByteArray(),StandardCharsets.UTF_8);}catch(IOException e){return "[Log read failed]\n";}}
    static synchronized String full(Context c){return read(previous(c))+read(file(c))+prefs(c).getString("log","");}
    static synchronized String tail(Context c){File f=file(c);try(RandomAccessFile r=new RandomAccessFile(f,"r")){long offset=Math.max(0,r.length()-TAIL_BYTES);r.seek(offset);byte[] b=new byte[(int)(r.length()-offset)];r.readFully(b);String s=new String(b,StandardCharsets.UTF_8);int nl=s.indexOf('\n');return offset==0||nl<0?s:s.substring(nl+1);}catch(IOException e){return prefs(c).getString("log","");}}
    static synchronized boolean hasOlder(Context c){return previous(c).length()>0||file(c).length()>TAIL_BYTES;}
    static synchronized void clear(Context c){file(c).delete();previous(c).delete();SharedPreferences p=prefs(c);p.edit().remove("log").putLong("logRevision",p.getLong("logRevision",0)+1).apply();}
    private State() {}
}
