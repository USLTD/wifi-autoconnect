package ge.usltd.autoconnect;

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

public final class LoginActivity extends Activity {
    private static LoginActivity visible;
    private long attemptId; private boolean reported; private LoginEngine engine;
    private TextView status, log; private Button stop; private FrameLayout browser;
    private final StringBuilder journal=new StringBuilder();
    @Override public void onCreate(Bundle b){super.onCreate(b);
        attemptId=getIntent().getLongExtra("attemptId",-1);Network requested=getIntent().getParcelableExtra("network");boolean fast=getIntent().getBooleanExtra("fast",false);
        if(requested==null||!MonitorService.owns(attemptId)){reported=true;MonitorService.complete(attemptId,false,"Invalid or expired Activity request");super.finish();return;}
        visible=this;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(0xff101318);getWindow().setNavigationBarColor(0xff101318);
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);int p=dp(8);root.setPadding(p,p,p,p);root.setBackgroundColor(0xff101318);setContentView(root);
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);status=new TextView(this);status.setTextSize(15);status.setTextColor(0xffe6edf6);header.addView(status,new LinearLayout.LayoutParams(0,-2,1));stop=button(header,"Stop",v->stop("Stopped by user"));root.addView(header);
        ScrollView scroll=new ScrollView(this);log=new TextView(this);log.setTextSize(11);log.setTextColor(0xff9baabd);log.setTypeface(android.graphics.Typeface.MONOSPACE);log.setTextIsSelectable(true);scroll.addView(log);root.addView(scroll,new LinearLayout.LayoutParams(-1,dp(135)));
        browser=new FrameLayout(this);root.addView(browser,new LinearLayout.LayoutParams(-1,0,1));
        engine=new LoginEngine(this,browser,attemptId,requested,fast,new LoginEngine.Host(){
            public void stage(String line){if(journal.length()>65000)journal.delete(0,20000);journal.append(line);log.setText(journal.toString());ScrollView sv=(ScrollView)log.getParent();sv.post(()->sv.fullScroll(View.FOCUS_DOWN));}
            public void state(String value){status.setText(value);}
            public void result(boolean ok,String reason){reported=true;MonitorService.complete(attemptId,ok,reason);LoginActivity.this.finish();}
        });
        engine.start();
    }
    static void abort(long id,String reason){LoginActivity a=visible;if(a!=null&&a.attemptId==id)a.stop(reason);}
    private void stop(String reason){if(!reported&&engine!=null)engine.end(reason,false);}
    private int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
    private Button button(LinearLayout parent,String text,View.OnClickListener action){Button b=new Button(this);b.setText(text);b.setTextSize(12);b.setPadding(0,0,0,0);b.setOnClickListener(action);parent.addView(b,new LinearLayout.LayoutParams(0,-2,1));return b;}
    @Override public void onBackPressed(){stop("Stopped by user");}
    @Override protected void onStop(){super.onStop();stop("App left foreground — test cancelled");}
    @Override protected void onDestroy(){stop("Activity closed");if(visible==this)visible=null;super.onDestroy();}
}
