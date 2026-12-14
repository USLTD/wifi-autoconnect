package ge.usltd.autoconnect;

import android.app.Presentation;
import android.content.Context;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.net.Network;
import android.os.*;
import android.util.DisplayMetrics;
import android.view.View;
import android.widget.FrameLayout;

/** Own-content-only display: no screen capture, overlay, or Activity launch. */
final class BackgroundLogin {
    private final MonitorService service;
    private final long id;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private VirtualDisplay display;
    private ImageReader sink;
    private Presentation presentation;
    private LoginEngine engine;
    private PowerManager.WakeLock wake;
    private boolean done;
    BackgroundLogin(MonitorService service,long id){this.service=service;this.id=id;}
    void start(Network network,boolean fast){
        try {
            PowerManager pm=service.getSystemService(PowerManager.class);
            wake=pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"AutoConnect:login");wake.setReferenceCounted(false);wake.acquire(60000);
            DisplayMetrics dm=service.getResources().getDisplayMetrics();
            // Keep phone-like CSS viewport, while bounding off-screen framebuffer memory.
            int density=Math.max(160,Math.min(dm.densityDpi,320));
            int width=Math.max(360,Math.round(420*density/160f));
            int height=Math.round(760*density/160f);
            sink=ImageReader.newInstance(width,height,PixelFormat.RGBA_8888,2);
            sink.setOnImageAvailableListener(reader->{try(Image image=reader.acquireLatestImage()){}catch(IllegalStateException ignored){}},ui);
            DisplayManager manager=service.getSystemService(DisplayManager.class);
            display=manager.createVirtualDisplay("AutoConnect private browser",width,height,density,sink.getSurface(),DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY|DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION,new VirtualDisplay.Callback(){
                @Override public void onStopped(){if(!done)abort("Background host: display stopped");}
            },ui);
            if(display==null||display.getDisplay()==null)throw new IllegalStateException("No private display returned");
            presentation=new Presentation(service,display.getDisplay());
            FrameLayout browser=new FrameLayout(presentation.getContext());
            presentation.setContentView(browser);presentation.setOnDismissListener(d->{if(!done)abort("Background host: presentation dismissed");});
            presentation.show();
            State.log(service,"[attempt "+id+"] Private presentation shown; display="+display.getDisplay().getDisplayId()+"; size="+width+"x"+height+"; density="+density);
            // Wait for real window attachment/layout before using the shared engine.
            Runnable ready=new Runnable(){int tries;public void run(){if(done)return;if(!MonitorService.owns(id)){abort("Background host: expired request");return;}
                if(browser.isAttachedToWindow()&&browser.getWidth()>0&&browser.getHeight()>0){
                    State.log(service,"[attempt "+id+"] Background window attached; size="+browser.getWidth()+"x"+browser.getHeight()+"; visibility="+browser.getWindowVisibility());
                    try{engine=new LoginEngine(presentation.getContext(),browser,id,network,fast,new LoginEngine.Host(){
                        public void stage(String line){} public void state(String value){} public void result(boolean ok,String reason){finish(ok,reason);}
                    });engine.start();}catch(RuntimeException e){abort("Background host: "+Diagnostics.exception(e));}return;
                }
                if(++tries>=30){abort("Background host: window did not attach/layout");return;}ui.postDelayed(this,100);
            }};ui.post(ready);
        }catch(RuntimeException e){abort("Background host: "+Diagnostics.exception(e));}
    }
    void abort(String reason){if(done)return;if(engine!=null)engine.end(reason,false);else finish(false,reason);}
    private void finish(boolean ok,String reason){if(done)return;done=true;ui.removeCallbacksAndMessages(null);
        if(presentation!=null){try{presentation.dismiss();}catch(RuntimeException ignored){}presentation=null;}
        if(display!=null){try{display.release();}catch(RuntimeException ignored){}display=null;}
        if(sink!=null){try{sink.close();}catch(RuntimeException ignored){}sink=null;}
        if(wake!=null){try{if(wake.isHeld())wake.release();}catch(RuntimeException ignored){}wake=null;}
        engine=null;MonitorService.complete(id,ok,reason);
    }
}
