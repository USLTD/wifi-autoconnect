package ge.usltd.autoconnect;
import ge.usltd.autoconnect.adaptor.AdaptorRegistry;
import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.View;
import android.view.Gravity;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import java.util.Locale;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.widget.*;

public final class MainActivity extends Activity {
    private SharedPreferences p;
    private Switch enable, boot, fast, backgroundLogin;
    private TextView normalModeLabel, fastModeLabel;
    private TextView status, log, statusBadge, logPageLabel;
    private Button older, newer, latest;
    private LinearLayout pagination;
    private boolean allDiagnostics;
    private long renderedRevision=Long.MIN_VALUE;
    private static final int PAGE_CHARS=48000;
    private Switch follow;
    private FrameLayout content;
    private final View[] pages=new View[4];
    private final Button[] tabs=new Button[4];
    private static final String[] TAB_ICONS={"home","pulse","terminal","download"};
    private Updater updater;
    private Updater.Release availableUpdate;
    private java.io.File verifiedUpdate;
    private TextView updateStatus,updateNotes,updateVersion;
    private Button checkUpdate,installUpdate;
    private ProgressBar updateProgress;
    private Switch prereleases;
    private boolean updateBusy;
    private int activeTab=0, historyStart=0, historyEnd=0;
    private String history=null;
    private boolean changingFollow;
    private ScrollView logScroll;
    private static final int BG=0xff101318, SURFACE=0xff191f27, WHITE=0xfff4f7fc, INK=0xffe6edf6, MUTED=0xff9baabd, LINE=0xff303a48, BLUE=0xff83b8ff, GREEN=0xff72dba2, AMBER=0xffffc477, RED=0xffff9298, BUTTON=0xff26364a, LOG_BG=0xff0c1015;
    private Button retry;
    private LinearLayout diagnostics;
    private boolean diagnosticsVisible=false;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final Runnable tick=new Runnable(){public void run(){refresh();refreshDiagnostics();MonitorService.offer(MainActivity.this);ui.postDelayed(this,1000);}};
    private boolean drawing;
    private final Runnable renderLog=()->updateLog();
    private final SharedPreferences.OnSharedPreferenceChangeListener listener=(prefs,key)->{if("logRevision".equals(key)){ui.removeCallbacks(renderLog);ui.postDelayed(renderLog,200);}else ui.post(()->refresh());};
    @Override public void onCreate(Bundle savedState) {
        super.onCreate(savedState);p=State.prefs(this);p.edit().remove("success").remove("fail").remove("last").apply();
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(0);getWindow().setNavigationBarContrastEnforced(false);
        LinearLayout shell=column();shell.setBackgroundColor(BG);shell.setPadding(dp(8),dp(6),dp(8),dp(6));setContentView(shell);
        ScrollView page=new ScrollView(this);page.setFillViewport(true);pages[0]=page;
        LinearLayout root=column();root.setPadding(0,dp(4),0,dp(4));page.addView(root);
        LinearLayout header=row();header.setGravity(Gravity.CENTER_VERTICAL);
        android.widget.ImageView logo=new android.widget.ImageView(this);logo.setImageDrawable(new UiIcon("wifi",BG,dp(20)));logo.setScaleType(android.widget.ImageView.ScaleType.CENTER);logo.setBackground(round(BLUE,8,0));header.addView(logo,new LinearLayout.LayoutParams(dp(36),dp(36)));
        LinearLayout heading=column();LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(0,-2,1);hp.leftMargin=dp(8);header.addView(heading,hp);
        heading.addView(text("WI-FI AutoConnector",16,INK,true));heading.addView(text(AdaptorRegistry.displayNames(),11,MUTED,false));
        android.widget.ImageView settings=new android.widget.ImageView(this);settings.setImageDrawable(new UiIcon("settings",BLUE,dp(20)));settings.setScaleType(android.widget.ImageView.ScaleType.CENTER);settings.setBackground(touch(BUTTON,0));settings.setContentDescription("Android app settings");settings.setOnClickListener(v->openSettings());header.addView(settings,new LinearLayout.LayoutParams(dp(40),dp(40)));shell.addView(header);space(shell,4);
        LinearLayout nav=row();String[] labels={"Status","Diagnostics","Logs","Updates"};
        for(int i=0;i<tabs.length;i++){final int index=i;Button b=action(TAB_ICONS[i],labels[i],v->showTab(index));b.setTextSize(11);b.setSingleLine(true);b.setEllipsize(android.text.TextUtils.TruncateAt.END);b.setPadding(dp(2),dp(3),dp(2),dp(3));b.setCompoundDrawablePadding(dp(2));LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(0,dp(48),1);if(i>0)np.leftMargin=dp(4);nav.addView(b,np);tabs[i]=b;}
        shell.addView(nav);space(shell,4);content=new FrameLayout(this);shell.addView(content,new LinearLayout.LayoutParams(-1,0,1));

        LinearLayout overview=panel(root);LinearLayout top=row();top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=text("Wi-Fi status",13,INK,true);title.setCompoundDrawablesWithIntrinsicBounds(new UiIcon("wifi",BLUE,dp(16)),null,null,null);title.setCompoundDrawablePadding(dp(5));top.addView(title,new LinearLayout.LayoutParams(0,-2,1));statusBadge=badge("IDLE",MUTED);top.addView(statusBadge);overview.addView(top);
        LinearLayout connectionActions=row();connectionActions.setGravity(Gravity.CENTER_VERTICAL);
        status=text("Disabled",15,INK,true);connectionActions.addView(status,new LinearLayout.LayoutParams(0,-2,1));
        retry=action("refresh","Retry",v->start(MonitorService.RETRY));LinearLayout.LayoutParams retryParams=new LinearLayout.LayoutParams(dp(82),dp(38));retryParams.leftMargin=dp(5);connectionActions.addView(retry,retryParams);overview.addView(connectionActions);
        LinearLayout options=panel(root);
        enable=switchRow(options,"power","Auto-connect");rule(options);fast=modeRow(options);rule(options);backgroundLogin=switchRow(options,"layers","Background sign-in");rule(options);boot=switchRow(options,"boot","Start on boot");
        ScrollView diagPage=new ScrollView(this);diagPage.setFillViewport(true);pages[1]=diagPage;LinearLayout diagRoot=column();diagRoot.setPadding(0,dp(4),0,dp(4));diagPage.addView(diagRoot);
        LinearLayout diag=panel(diagRoot);LinearLayout diagHead=row();diagHead.setGravity(Gravity.CENTER_VERTICAL);TextView diagTitle=text("System diagnostics",13,INK,true);diagTitle.setCompoundDrawablesWithIntrinsicBounds(new UiIcon("pulse",BLUE,dp(16)),null,null,null);diagTitle.setCompoundDrawablePadding(dp(5));diagHead.addView(diagTitle,new LinearLayout.LayoutParams(0,-2,1));Button details=action("filter","All",null);details.setContentDescription("Show all diagnostics");details.setOnClickListener(v->{allDiagnostics=!allDiagnostics;details.setText(allDiagnostics?"Relevant":"All");details.setContentDescription(allDiagnostics?"Show relevant diagnostics":"Show all diagnostics");diagSignature="";refreshDiagnostics();});diagHead.addView(details,new LinearLayout.LayoutParams(dp(96),dp(36)));diag.addView(diagHead);diagnostics=column();diag.addView(diagnostics);

        LinearLayout logs=column();logs.setPadding(0,dp(4),0,0);pages[2]=logs;
        LinearLayout buttons=row();addAction(buttons,"copy","Copy",v->{ClipData clip=ClipData.newPlainText("AutoConnect log (displayed)",log.getText().toString());PersistableBundle extras=new PersistableBundle();extras.putBoolean("android.content.extra.IS_SENSITIVE",true);clip.getDescription().setExtras(extras);getSystemService(ClipboardManager.class).setPrimaryClip(clip);Toast.makeText(this,"Copied",Toast.LENGTH_SHORT).show();});addAction(buttons,"download","Export",v->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("text/plain").putExtra(Intent.EXTRA_TITLE,"autoconnect-verbose.log").addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,30);});addAction(buttons,"clipboard","Snapshot",v->Diagnostics.snapshot(this,"Manual snapshot"));addAction(buttons,"trash","Clear",v->new android.app.AlertDialog.Builder(this).setTitle("Clear logs?").setMessage("Delete the current and archived logs.").setNegativeButton("Cancel",null).setPositiveButton("Clear",(d,w)->{State.clear(this);history=null;renderedRevision=Long.MIN_VALUE;log.setText("");setFollow(true);updateLog();}).show());logs.addView(buttons);space(logs,3);
        LinearLayout logHeader=row();logHeader.setGravity(Gravity.CENTER_VERTICAL);logPageLabel=text("Recent log",12,MUTED,true);logHeader.addView(logPageLabel,new LinearLayout.LayoutParams(0,-2,1));follow=new Switch(this);follow.setText("Follow");follow.setTextColor(INK);follow.setTextSize(12);follow.setChecked(true);follow.setMinHeight(dp(36));styleSwitch(follow);logHeader.addView(follow);logs.addView(logHeader);
        pagination=row();older=action("up","Older",v->olderPage());newer=action("down","Newer",v->newerPage());latest=action("bottom","Latest",v->{history=null;renderedRevision=Long.MIN_VALUE;setFollow(true);updateLog();bottom();});for(Button b:new Button[]{older,newer,latest}){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(34),1);if(pagination.getChildCount()>0)lp.leftMargin=dp(4);pagination.addView(b,lp);}logs.addView(pagination);space(logs,3);
        logScroll=new ScrollView(this);logScroll.setFillViewport(true);logScroll.setVerticalScrollBarEnabled(true);logScroll.setScrollbarFadingEnabled(false);logScroll.setBackground(round(LOG_BG,8,LINE));log=new TextView(this);log.setTextSize(10);log.setTypeface(Typeface.MONOSPACE);log.setTextColor(INK);log.setTextIsSelectable(true);log.setPadding(dp(5),dp(4),dp(5),dp(4));log.setIncludeFontPadding(false);log.setLineSpacing(0,1.02f);logScroll.addView(log,new ScrollView.LayoutParams(-1,-2));logs.addView(logScroll,new LinearLayout.LayoutParams(-1,0,1));
        follow.setOnCheckedChangeListener((v,on)->{if(changingFollow)return;if(on){history=null;renderedRevision=Long.MIN_VALUE;updateLog();bottom();}else updateLogControls();});
        logScroll.setOnTouchListener((v,event)->{if(event.getActionMasked()==android.view.MotionEvent.ACTION_DOWN&&follow.isChecked())setFollow(false);return false;});
        log.setOnTouchListener((v,event)->{if(event.getActionMasked()==android.view.MotionEvent.ACTION_DOWN&&follow.isChecked())setFollow(false);return false;});
        buildUpdatesPage();
        showTab(savedState==null?0:Math.max(0,Math.min(pages.length-1,savedState.getInt("tab",0))));
        enable.setOnCheckedChangeListener((v,on)->{if(drawing)return;if(on)enable();else {p.edit().putBoolean("enabled",false).putString("status","Disabled").apply();stopService(new Intent(this,MonitorService.class));refresh();}});
        fast.setOnCheckedChangeListener((v,on)->{updateModeAppearance(on);if(!drawing)p.edit().putBoolean("fastAuthorized",on).apply();});
        backgroundLogin.setOnCheckedChangeListener((v,on)->{if(!drawing)p.edit().putBoolean("backgroundLogin",on).apply();});
        boot.setOnCheckedChangeListener((v,on)->{if(drawing)return;if(on&&(!State.fine(this)||!State.background(this))){refresh();if(!State.fine(this)){requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},12);}else openSettings();return;}p.edit().putBoolean("boot",on).apply();});
        refresh();
    }
    private void buildUpdatesPage(){
        updater=new Updater(this);
        ScrollView page=new ScrollView(this);page.setFillViewport(true);pages[3]=page;
        LinearLayout body=column();body.setPadding(0,dp(4),0,dp(4));page.addView(body);
        LinearLayout installed=panel(body);section(installed,"package","Installed version");
        installed.addView(text(updater.installedLabel(),15,INK,true));space(installed,3);
        prereleases=switchRow(installed,"filter","Include prereleases");
        prereleases.setChecked(p.getBoolean("updatePrereleases",true));
        prereleases.setOnCheckedChangeListener((v,on)->{p.edit().putBoolean("updatePrereleases",on).apply();availableUpdate=null;verifiedUpdate=null;renderUpdate("Ready to check for updates",false);});
        LinearLayout card=panel(body);section(card,"download","Software update");
        updateStatus=text("Ready to check for updates",13,MUTED,false);card.addView(updateStatus);space(card,4);
        updateVersion=text("",14,INK,true);card.addView(updateVersion);
        updateProgress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);updateProgress.setMax(100);updateProgress.setProgressTintList(ColorStateList.valueOf(BLUE));updateProgress.setIndeterminateTintList(ColorStateList.valueOf(BLUE));card.addView(updateProgress,new LinearLayout.LayoutParams(-1,dp(8)));
        LinearLayout buttons=row();checkUpdate=action("refresh","Check for updates",v->checkForUpdate());installUpdate=action("download","Download",v->downloadOrInstall());
        buttons.addView(checkUpdate,new LinearLayout.LayoutParams(0,dp(44),1));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(44),1);lp.leftMargin=dp(4);buttons.addView(installUpdate,lp);card.addView(buttons);
        LinearLayout notes=panel(body);section(notes,"clipboard","Release notes");updateNotes=text("",12,INK,false);updateNotes.setTextIsSelectable(true);notes.addView(updateNotes);
        renderUpdate("Ready to check for updates",false);
    }
    private void renderUpdate(String message,boolean busy){
        updateBusy=busy;updateStatus.setText(message);updateStatus.setTextColor(message.startsWith("Error:")?RED:busy?BLUE:INK);
        checkUpdate.setEnabled(!busy);prereleases.setEnabled(!busy);installUpdate.setEnabled(!busy);
        updateProgress.setVisibility(busy?View.VISIBLE:View.GONE);if(busy){updateProgress.setIndeterminate(true);}
        boolean has=availableUpdate!=null;updateVersion.setVisibility(has?View.VISIBLE:View.GONE);installUpdate.setVisibility(has?View.VISIBLE:View.GONE);
        if(has){
            updateVersion.setText(availableUpdate.version+" · "+(availableUpdate.prerelease?"Prerelease":"Stable")+" · "+String.format(Locale.US,"%.1f MB",availableUpdate.size/1048576.0));
            installUpdate.setText(verifiedUpdate==null?"Download update":"Install update");
            installUpdate.setCompoundDrawablesWithIntrinsicBounds(new UiIcon(verifiedUpdate==null?"download":"package",BLUE,dp(16)),null,null,null);
            updateNotes.setText(availableUpdate.notes.isEmpty()?"No release notes.":availableUpdate.notes);
        }
        ((View)updateNotes.getParent()).setVisibility(has?View.VISIBLE:View.GONE);
    }
    private void checkForUpdate(){
        if(updateBusy)return;availableUpdate=null;verifiedUpdate=null;renderUpdate("Checking GitHub Releases…",true);
        updater.check(prereleases.isChecked(),(release,error)->{
            if(error!=null){renderUpdate("Error: "+error,false);return;}
            availableUpdate=release;renderUpdate(release==null?"You are up to date":"Update available",false);
        });
    }
    private void downloadOrInstall(){
        if(updateBusy||availableUpdate==null)return;
        if(verifiedUpdate!=null){
            try{
                if(!getPackageManager().canRequestPackageInstalls()){
                    renderUpdate("Allow installation from this app, then tap Install update again.",false);
                    startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));return;
                }
                updater.install(this,verifiedUpdate);renderUpdate("Ready to install — confirm in Android",false);
            }catch(Exception e){renderUpdate("Error: "+Updater.message(e),false);}
            return;
        }
        renderUpdate("Downloading update…",true);
        updater.download(availableUpdate,percent->{
            updateProgress.setIndeterminate(false);updateProgress.setProgress(percent);updateStatus.setText("Downloading update · "+percent+"%");
        },(file,error)->{
            if(error!=null){renderUpdate("Error: "+error,false);return;}
            verifiedUpdate=file;renderUpdate("Verified — ready to install",false);
        });
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private LinearLayout row(){LinearLayout r=new LinearLayout(this);r.setOrientation(LinearLayout.HORIZONTAL);return r;}
    private LinearLayout column(){LinearLayout r=new LinearLayout(this);r.setOrientation(LinearLayout.VERTICAL);return r;}
    private TextView text(String value,int sp,int color,boolean bold){TextView t=new TextView(this);t.setText(value);t.setTextSize(sp);t.setTextColor(color);t.setIncludeFontPadding(false);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    private GradientDrawable round(int fill,int radius,int border){GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(dp(radius));if(border!=0)g.setStroke(dp(1),border);return g;}
    private Drawable touch(int fill,int stroke){return new RippleDrawable(ColorStateList.valueOf(0x3383b8ff),round(fill,8,stroke),round(WHITE,8,0));}
    private void space(LinearLayout parent,int n){View v=new View(this);parent.addView(v,new LinearLayout.LayoutParams(1,dp(n)));}
    private void rule(LinearLayout parent){View v=new View(this);v.setBackgroundColor(LINE);parent.addView(v,new LinearLayout.LayoutParams(-1,dp(1)));}
    private LinearLayout panel(LinearLayout parent){LinearLayout c=column();c.setBackground(round(SURFACE,8,LINE));c.setPadding(dp(8),dp(6),dp(8),dp(6));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(4);parent.addView(c,p);return c;}
    private void section(LinearLayout parent,String icon,String label){TextView t=text(label,13,INK,true);t.setCompoundDrawablesWithIntrinsicBounds(new UiIcon(icon,BLUE,dp(16)),null,null,null);t.setCompoundDrawablePadding(dp(5));t.setPadding(0,0,0,dp(4));parent.addView(t);}
    private int tint(int c){return Color.rgb((Color.red(c)+Color.red(SURFACE)*4)/5,(Color.green(c)+Color.green(SURFACE)*4)/5,(Color.blue(c)+Color.blue(SURFACE)*4)/5);}
    private TextView badge(String label,int color){TextView b=text(label,11,color,true);b.setGravity(Gravity.CENTER);b.setPadding(dp(5),dp(2),dp(5),dp(2));b.setBackground(round(tint(color),7,0));return b;}
    private void styleSwitch(Switch s){s.setShowText(false);s.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{BLUE,0xff8292a5}));s.setTrackTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{0xff365b85,0xff3d4958}));}
    private Switch switchRow(LinearLayout parent,String icon,String label){Switch s=new Switch(this);s.setText(label);s.setTextColor(INK);s.setTextSize(13);s.setMinHeight(dp(44));s.setPadding(dp(1),0,dp(1),0);s.setCompoundDrawablesWithIntrinsicBounds(new UiIcon(icon,BLUE,dp(16)),null,null,null);s.setCompoundDrawablePadding(dp(6));styleSwitch(s);parent.addView(s,new LinearLayout.LayoutParams(-1,-2));return s;}
    private Switch modeRow(LinearLayout parent){
        LinearLayout r=row();r.setGravity(Gravity.CENTER_VERTICAL);r.setMinimumHeight(dp(44));r.setPadding(dp(1),0,dp(1),0);
        TextView label=text("Sign-in mode",13,INK,false);label.setCompoundDrawablesWithIntrinsicBounds(new UiIcon("bolt",BLUE,dp(16)),null,null,null);label.setCompoundDrawablePadding(dp(6));r.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        normalModeLabel=text("Normal",11,MUTED,true);fastModeLabel=text("Fast",11,MUTED,true);
        for(TextView t:new TextView[]{normalModeLabel,fastModeLabel}){t.setGravity(Gravity.CENTER);t.setPadding(dp(3),0,dp(3),0);t.setMinimumHeight(dp(44));t.setFocusable(true);}
        Switch control=new Switch(this);styleSwitch(control);control.setSwitchMinWidth(dp(36));control.setMinimumHeight(dp(44));control.setGravity(Gravity.CENTER);control.setPadding(dp(3),0,dp(3),0);control.setContentDescription("Authentication mode");
        r.addView(normalModeLabel,new LinearLayout.LayoutParams(-2,-2));r.addView(control,new LinearLayout.LayoutParams(-2,-2));r.addView(fastModeLabel,new LinearLayout.LayoutParams(-2,-2));
        normalModeLabel.setOnClickListener(v->control.setChecked(false));fastModeLabel.setOnClickListener(v->control.setChecked(true));
        parent.addView(r,new LinearLayout.LayoutParams(-1,-2));return control;
    }
    private void updateModeAppearance(boolean on){
        normalModeLabel.setTextColor(on?MUTED:BLUE);fastModeLabel.setTextColor(on?BLUE:MUTED);
        normalModeLabel.setSelected(!on);fastModeLabel.setSelected(on);
        fast.setStateDescription(on?"Fast":"Normal");
    }
    private Button action(String icon,String label,View.OnClickListener l){Button b=new Button(this);b.setAllCaps(false);b.setText(label);b.setTextSize(13);b.setTextColor(BLUE);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setMinHeight(0);b.setMinimumHeight(0);b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(4),dp(3),dp(4),dp(3));b.setGravity(Gravity.CENTER);b.setIncludeFontPadding(false);b.setCompoundDrawablesWithIntrinsicBounds(new UiIcon(icon,BLUE,dp(16)),null,null,null);b.setCompoundDrawablePadding(dp(5));b.setBackground(touch(BUTTON,0));b.setOnClickListener(l);return b;}
    private void addAction(LinearLayout row,String icon,String label,View.OnClickListener l){
        Button b=action(icon,label,l);b.setTextSize(11);b.setSingleLine(true);
        b.setContentDescription(label.equals("Copy")?"Copy displayed log":label.equals("Export")?"Export full verbose log":label.equals("Clear")?"Clear logs":label.equals("Snapshot")?"Record diagnostic snapshot":label);
        b.setCompoundDrawablesWithIntrinsicBounds(null,new UiIcon(icon,BLUE,dp(16)),null,null);
        b.setCompoundDrawablePadding(dp(2));b.setPadding(dp(2),dp(3),dp(2),dp(3));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(44),1);if(row.getChildCount()>0)lp.leftMargin=dp(4);row.addView(b,lp);
    }
    private void showTab(int index){activeTab=index;content.removeAllViews();content.addView(pages[index],new FrameLayout.LayoutParams(-1,-1));for(int i=0;i<tabs.length;i++){tabs[i].setBackground(touch(i==index?BUTTON:SURFACE,i==index?BLUE:0));tabs[i].setTextColor(i==index?BLUE:MUTED);tabs[i].setCompoundDrawablesWithIntrinsicBounds(null,new UiIcon(TAB_ICONS[i],i==index?BLUE:MUTED,dp(16)),null,null);tabs[i].setSelected(i==index);}diagnosticsVisible=index==1;if(index==1)refreshDiagnostics();if(index==2){updateLog();if(follow.isChecked())bottom();}}
    @Override public void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);out.putInt("tab",activeTab);}
    @Override public void onBackPressed(){if(activeTab!=0)showTab(0);else super.onBackPressed();}
    private void setFollow(boolean value){changingFollow=true;follow.setChecked(value);changingFollow=false;updateLogControls();}
    private void bottom(){logScroll.post(()->{if(follow.isChecked()&&activeTab==2)logScroll.scrollTo(0,Math.max(0,log.getHeight()-logScroll.getHeight()));});}
    private void updateLogControls(){if(follow==null)return;boolean live=follow.isChecked();boolean hasOlder=history==null?State.hasOlder(this):historyStart>0,hasNewer=history!=null&&historyEnd<history.length();logPageLabel.setText(history!=null?"History":live?"Live":"Paused");older.setVisibility(hasOlder?View.VISIBLE:View.GONE);newer.setVisibility(hasNewer?View.VISIBLE:View.GONE);latest.setVisibility(!live||history!=null?View.VISIBLE:View.GONE);pagination.setVisibility(hasOlder||hasNewer||!live?View.VISIBLE:View.GONE);}
    private void updateLog(){if(log==null||activeTab!=2||!follow.isChecked())return;long revision=p.getLong("logRevision",0);if(revision==renderedRevision)return;renderedRevision=revision;String next=State.tail(this);if(!next.contentEquals(log.getText())){log.setText(colorLog(next));bottom();}updateLogControls();}
    private void olderPage(){setFollow(false);if(history==null){history=State.full(this);String shown=log.getText().toString();int offset=shown.isEmpty()?-1:history.lastIndexOf(shown);historyEnd=offset<0?history.length():offset+shown.length();historyStart=offset<0?Math.max(0,historyEnd-PAGE_CHARS):offset;if(offset<0&&historyStart>0){int nl=history.indexOf('\n',historyStart);if(nl>=0)historyStart=nl+1;}}if(historyStart>0){historyEnd=historyStart;historyStart=Math.max(0,historyEnd-PAGE_CHARS);if(historyStart>0){int nl=history.indexOf('\n',historyStart);if(nl>=0&&nl<historyEnd-1)historyStart=nl+1;}}renderHistory(false);}
    private void newerPage(){if(history==null||historyEnd>=history.length())return;historyStart=historyEnd;historyEnd=Math.min(history.length(),historyStart+PAGE_CHARS);if(historyEnd<history.length()){int nl=history.lastIndexOf('\n',historyEnd-1);if(nl>=historyStart)historyEnd=nl+1;}renderHistory(false);}
    private void renderHistory(boolean atEnd){log.setText(colorLog(history.substring(historyStart,historyEnd)));logScroll.post(()->logScroll.scrollTo(0,atEnd?Math.max(0,log.getHeight()-logScroll.getHeight()):0));updateLogControls();}
    private CharSequence colorLog(String value){
        SpannableStringBuilder out=new SpannableStringBuilder(value);int start=0;
        while(start<value.length()){int end=value.indexOf('\n',start);if(end<0)end=value.length();String l=value.substring(start,end).toLowerCase(Locale.ROOT);int color=INK;
            if(l.contains("console error")||l.contains("exception")||l.contains("timed out")||l.contains("failed")||l.contains("webview error")||l.contains("http 400"))color=RED;
            else if(l.contains("https 204")||l.contains("android validated")||l.contains("http 204"))color=GREEN;
            else if(l.contains("console warning")||l.contains("fallback")||l.contains("cooldown")||l.contains("retry"))color=AMBER;
            else if(l.contains("[diag]"))color=MUTED;
            else if(l.contains("status:")||l.contains("request ")||l.contains("portal completion"))color=BLUE;
            if(end>start)out.setSpan(new ForegroundColorSpan(color),start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);start=end+1;
        }return out;
    }
    private void openSettings(){startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}
    private void enable(){
        if(!State.fine(this)){refresh();requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},10);return;}
        if(!State.location(this)){refresh();startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));return;}
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED&&!p.getBoolean("notificationAsked",false)){p.edit().putBoolean("notificationAsked",true).apply();requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},11);return;}
        start(null);
        maybeRequestBattery();
    }
    private void maybeRequestBattery(){if(!Diagnostics.exempt(this)&&!p.getBoolean("batteryAsked",false)){p.edit().putBoolean("batteryAsked",true).apply();requestBattery();}}
    private void start(String action){
        if(!State.fine(this)||!State.location(this)){enable();return;}
        SharedPreferences.Editor editor=p.edit().putBoolean("enabled",true);if(!MonitorService.alive)editor.putString("status","Starting monitor…");editor.apply();
        try{startForegroundService(new Intent(this,MonitorService.class).setAction(action));}catch(RuntimeException e){p.edit().putBoolean("enabled",false).putString("status","Android blocked service start").apply();State.log(this,Diagnostics.exception(e));}refresh();
    }
    @Override public void onRequestPermissionsResult(int r,String[] permissions,int[] grants){super.onRequestPermissionsResult(r,permissions,grants);if(r==10&&State.fine(this)||r==11)enable();else refresh();}
    @Override protected void onResume(){super.onResume();p.registerOnSharedPreferenceChangeListener(listener);refresh();refreshDiagnostics();ui.removeCallbacks(tick);ui.post(tick);if(p.getBoolean("enabled",false)){if(!MonitorService.alive&&State.fine(this)&&State.location(this))start(null);maybeRequestBattery();}}
    @Override protected void onDestroy(){if(updater!=null)updater.close();super.onDestroy();}
    @Override protected void onPause(){ui.removeCallbacks(tick);ui.removeCallbacks(renderLog);p.unregisterOnSharedPreferenceChangeListener(listener);super.onPause();}
    private boolean launch(Intent i){try{startActivity(i);return true;}catch(RuntimeException e){State.log(this,"Settings shortcut unavailable: "+i.getAction()+" "+Diagnostics.exception(e));return false;}}
    private void requestBattery(){if(Diagnostics.exempt(this)){Toast.makeText(this,"Already exempt",Toast.LENGTH_SHORT).show();return;}if(!launch(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,Uri.parse("package:"+getPackageName()))))launch(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));}
    private void xiaomiAutostart(){if(launch(new Intent().setClassName("com.miui.securitycenter","com.miui.permcenter.autostart.AutoStartManagementActivity")))return;if(launch(new Intent("miui.intent.action.OP_AUTO_START").setPackage("com.miui.securitycenter")))return;openSettings();}
    private void xiaomiBattery(){Intent i=new Intent().setClassName("com.miui.powerkeeper","com.miui.powerkeeper.ui.HiddenAppsConfigActivity").putExtra("package_name",getPackageName()).putExtra("package_label","WI-FI AutoConnector");if(!launch(i))openSettings();}
    private String diagValue(Diagnostics.Row r){switch(r.key){case "Background location":return r.value.startsWith("Optional")?"Optional":r.value.startsWith("Required")?"Missing":r.value;case "Background restriction":return r.value.startsWith("Not restricted")?"Unrestricted":r.value;case "Xiaomi background autostart":return r.value.startsWith("Check")?"Manual check":"Unavailable";case "Private DNS setting":return r.value.equals("default/unknown")?"Unknown":r.value;case "WebView":return r.value.startsWith("com.google.android.webview ")?r.value.substring("com.google.android.webview ".length()):r.value;case "Wi-Fi Private DNS":return r.value.split("; DNS servers=",2)[0];default:return r.value;}}
    private String diagIcon(String key){switch(key){
        case "Precise location":case "Location services":case "Background location":return "pin";
        case "Notifications":case "App notifications permission":return "bell";
        case "Battery exemption":case "Battery saver":case "Xiaomi battery":return "battery";
        case "Background restriction":return "shield";
        case "Device idle / Doze":return "moon";
        case "Default network":return "network";
        case "Process binding":return "link";
        case "VPN":return "lock";
        case "Cellular network":case "Data Saver":return "signal";
        case "Wi-Fi radio":case "Wi-Fi identity":return "wifi";
        case "Wi-Fi validation":return "check";
        case "Private DNS setting":case "Wi-Fi Private DNS":return "globe";
        case "Wi-Fi proxy":return "network";
        case "WebView":return "browser";
        case "Airplane mode":return "plane";
        case "Xiaomi background autostart":return "boot";
        default:return "info";
    }}
    private String diagLabel(String key){switch(key){
        case "Precise location":return "Location permission";
        case "Background location":return "Background location";
        case "Battery exemption":return "Battery optimization exemption";
        case "Background restriction":return "Background restriction";
        case "Device idle / Doze":return "Device idle (Doze)";
        case "Wi-Fi identity":return "Connected Wi-Fi";
        case "Wi-Fi validation":return "Internet validation";
        case "Private DNS setting":return "Private DNS";
        case "App notifications permission":return "Notification permission";
        case "Xiaomi background autostart":return "Xiaomi autostart";
        default:return key;
    }}
    private String diagSignature="";
    private boolean showDiagnostic(Diagnostics.Row r,boolean wifiConnected){
        if(allDiagnostics)return true;
        switch(r.key){
            case "Background location":return p.getBoolean("boot",false);
            case "App notifications permission":return r.color!=Diagnostics.GOOD;
            case "Wi-Fi validation":return wifiConnected;
            case "Wi-Fi Private DNS":case "Wi-Fi proxy":return wifiConnected&&r.color!=Diagnostics.GOOD;
            case "Process binding":return !r.value.equals("System default");
            case "Battery saver":case "Device idle / Doze":case "Data Saver":case "VPN":return r.color==Diagnostics.WARN||r.color==Diagnostics.BAD;
            case "Private DNS setting":return r.color==Diagnostics.WARN;
            case "Airplane mode":return r.value.equals("On");
            case "Wi-Fi radio":return r.value.equals("Off");
            case "Cellular network":case "WebView":return false;
            default:return true;
        }
    }
    private View.OnClickListener diagnosticAction(Diagnostics.Row r){switch(r.key){
        case "Precise location":case "Background location":case "Notifications":case "App notifications permission":case "Background restriction":return r.color==Diagnostics.GOOD?null:v->openSettings();
        case "Location services":return r.color==Diagnostics.GOOD?null:v->launch(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
        case "Battery exemption":return r.color==Diagnostics.GOOD?null:v->requestBattery();
        case "Private DNS setting":case "Wi-Fi Private DNS":return v->launch(new Intent(Settings.ACTION_WIRELESS_SETTINGS));
        case "VPN":return v->launch(new Intent(Settings.ACTION_VPN_SETTINGS));
        case "Wi-Fi radio":case "Wi-Fi identity":return v->launch(new Intent(Settings.ACTION_WIFI_SETTINGS));
        case "Xiaomi background autostart":return v->xiaomiAutostart();
        case "Xiaomi battery":return v->xiaomiBattery();
        default:return null;
    }}
    private void refreshDiagnostics(){if(diagnostics==null||!diagnosticsVisible)return;try{
        java.util.List<Diagnostics.Row> rows=Diagnostics.rows(this);boolean wifiConnected=false;for(Diagnostics.Row r:rows)if(r.key.equals("Wi-Fi identity"))wifiConnected=!r.value.equals("Not connected");
        StringBuilder sig=new StringBuilder();for(Diagnostics.Row r:rows)if(showDiagnostic(r,wifiConnected))sig.append(r.key).append(r.value).append(r.color);if(sig.toString().equals(diagSignature))return;diagSignature=sig.toString();diagnostics.removeAllViews();
        for(Diagnostics.Row r:rows){if(!showDiagnostic(r,wifiConnected))continue;LinearLayout line=row();line.setGravity(Gravity.CENTER_VERTICAL);line.setPadding(0,dp(2),0,dp(2));line.setMinimumHeight(dp(32));TextView key=text(diagLabel(r.key),12,INK,false);key.setCompoundDrawablesWithIntrinsicBounds(new UiIcon(diagIcon(r.key),MUTED,dp(16)),null,null,null);key.setCompoundDrawablePadding(dp(5));line.addView(key,new LinearLayout.LayoutParams(0,-2,1));int c=r.color==Diagnostics.GOOD?GREEN:r.color==Diagnostics.BAD?RED:r.color==Diagnostics.WARN?AMBER:MUTED;if(r.value.equalsIgnoreCase("Unknown")||r.value.equals("default/unknown"))c=MUTED;TextView val=badge(diagValue(r),c);val.setMaxWidth(dp(165));val.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);line.addView(val,new LinearLayout.LayoutParams(-2,-2));View.OnClickListener action=diagnosticAction(r);if(action!=null){line.setBackground(touch(SURFACE,0));line.setOnClickListener(action);ImageView arrow=new ImageView(this);arrow.setImageDrawable(new UiIcon("chevron",BLUE,dp(14)));arrow.setScaleType(ImageView.ScaleType.CENTER);line.addView(arrow,new LinearLayout.LayoutParams(dp(20),dp(24)));}diagnostics.addView(line);}
        }catch(RuntimeException e){diagSignature="";diagnostics.removeAllViews();diagnostics.addView(text("Unavailable",12,MUTED,false));}}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==30&&result==RESULT_OK&&data!=null&&data.getData()!=null){try(java.io.OutputStream out=getContentResolver().openOutputStream(data.getData())){if(out==null)throw new java.io.IOException("No output");out.write(State.full(this).getBytes(java.nio.charset.StandardCharsets.UTF_8));Toast.makeText(this,"Full log saved",Toast.LENGTH_SHORT).show();}catch(Exception e){State.log(this,"Export failed: "+Diagnostics.exception(e));Toast.makeText(this,"Export failed",Toast.LENGTH_SHORT).show();}}}
    private void refresh(){if(enable==null||log==null)return;drawing=true;boolean desired=p.getBoolean("enabled",false);enable.setChecked(desired);fast.setChecked(p.getBoolean("fastAuthorized",false));updateModeAppearance(fast.isChecked());backgroundLogin.setChecked(p.getBoolean("backgroundLogin",true));boot.setChecked(p.getBoolean("boot",false));String saved=p.getString("status","Starting monitor…");String st=desired?(MonitorService.alive?saved: saved.startsWith("Starting")?"Starting monitor…":!State.fine(this)||!State.location(this)?"Location permission/settings required":"Monitor stopped — tap Retry"):"Disabled";status.setText(st);boolean canRetry=desired&&State.fine(this)&&State.location(this)&&(st.contains("cooldown")||st.contains("validation pending")||st.startsWith("Captive portal")||st.startsWith("Monitor stopped"));retry.setEnabled(canRetry);retry.setVisibility(canRetry?View.VISIBLE:View.GONE);String tag="IDLE";int color=MUTED;if(st.startsWith("Connected")){tag="ONLINE";color=GREEN;}else if(st.startsWith("Verifying")){tag="VERIFYING";color=BLUE;}else if(st.startsWith("Authenticating")||st.startsWith("Fast login")||st.startsWith("Starting")){tag="WORKING";color=BLUE;}else if(st.startsWith("Captive portal")){tag="SIGN IN";color=AMBER;}else if(st.contains("cooldown")){tag="RETRY";color=AMBER;}else if(st.contains("required")||st.startsWith("Monitor stopped")){tag="INACTIVE";color=RED;}else if(desired){tag="WAITING";color=BLUE;}statusBadge.setText(tag);statusBadge.setTextColor(color);statusBadge.setBackground(round(tint(color),7,0));updateLog();drawing=false;}
}
