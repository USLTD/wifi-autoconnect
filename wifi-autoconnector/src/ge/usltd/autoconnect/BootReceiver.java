package ge.usltd.autoconnect;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

public final class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i) {
        if(!Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()))return;
        SharedPreferences p=State.prefs(c);
        if(!p.getBoolean("enabled",false)||!p.getBoolean("boot",false))return;
        if(!State.fine(c)||!State.background(c)||!State.location(c)) {
            State.log(c,"Boot start skipped: location permission/settings missing");return;
        }
        try { c.startForegroundService(new Intent(c,MonitorService.class)); }
        catch(RuntimeException e) { State.log(c,"Boot start blocked by Android: "+e.getClass().getSimpleName()); }
    }
}
