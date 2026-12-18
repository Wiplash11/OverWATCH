package ch.overwatch.mobile;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

/** OverWATCH 0.2: foreground GNSS and local radio diagnostics only. */
public final class MainActivity extends Activity implements SensorHub.Listener {
    private static final int BG=Color.rgb(7,19,26), CARD=Color.rgb(15,39,47), EDGE=Color.rgb(45,72,80), TXT=Color.rgb(239,249,250), MUTED=Color.rgb(145,175,184), GREEN=Color.rgb(56,237,175), BLUE=Color.rgb(98,188,255), AMBER=Color.rgb(249,195,106);
    private static final int LOC=31,BLE=32,CELL=33,BLE_LOC=34;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private SensorHub hub;
    private SkyView sky;
    private LinearLayout root, body, sidebar, wifiChips, satRows, radarPanel;
    private ScrollView scroll, radarScroll;
    private TextView modeLabel, fixView, coordsView, speedView, altitudeView, satView, satSignal, networkView, cellView, bleView, wifiState;
    private Button modeBtn;
    private boolean demo=true,resumed=false,blePending=false;
    private long lastWifi=0,lastFixTime=-1;
    private int demoTick=0;
    private List<SensorHub.Net> nearby=Collections.emptyList();
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        hub=new SensorHub(this,this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        buildUi();
        setDemo(true);
        applyOrientation(getResources().getConfiguration());
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable bg(int color,int border,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));if(border!=0)g.setStroke(dp(1),border);return g;}
    private TextView text(String s,int sp,int color,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextSize(sp);v.setTextColor(color);v.setGravity(Gravity.CENTER_VERTICAL);if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);v.setPadding(dp(3),dp(3),dp(3),dp(3));return v;}
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private Button button(String s,Runnable action){Button b=new Button(this);b.setText(s);b.setTextColor(TXT);b.setTextSize(12);b.setAllCaps(false);b.setMinHeight(dp(42));b.setMinimumHeight(dp(42));b.setPadding(dp(8),dp(2),dp(8),dp(2));b.setBackground(bg(CARD,EDGE,8));b.setOnClickListener(v->action.run());return b;}
    private void addWeighted(LinearLayout parent,View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1);p.setMargins(dp(2),dp(2),dp(2),dp(2));parent.addView(v,p);}
    private void add(LinearLayout parent,View v){parent.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    private LinearLayout card(String title){LinearLayout c=vertical();c.setBackground(bg(CARD,EDGE,12));c.setPadding(dp(9),dp(7),dp(9),dp(7));TextView header=text(title,12,GREEN,true);add(c,header);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(3),0,dp(5));sidebar.addView(c,p);return c;}
    private void buildUi(){
        root=vertical();root.setPadding(dp(8),dp(5),dp(8),dp(5));root.setBackgroundColor(BG);setContentView(root);
        if(Build.VERSION.SDK_INT>=30)root.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets b=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(dp(8)+b.left,dp(5)+b.top,dp(8)+b.right,dp(5)+b.bottom);return insets;});
        LinearLayout header=row();TextView title=text("OverWATCH",25,GREEN,true);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));modeLabel=text("DEMO · FIKTIV",11,AMBER,true);header.addView(modeLabel);add(root,header);
        LinearLayout tools=row();modeBtn=button("Live starten",this::switchMode);addWeighted(tools,modeBtn);addWeighted(tools,button("Ansicht",this::orientationDialog));addWeighted(tools,button("GPS-Einstellungen",()->openIntent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)));add(root,tools);
        body=vertical();root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        radarScroll=new ScrollView(this);radarScroll.setFillViewport(false);radarPanel=vertical();radarPanel.setPadding(dp(3),dp(3),dp(3),dp(5));radarScroll.addView(radarPanel,new ScrollView.LayoutParams(-1,-2));
        sky=new SkyView(this);radarPanel.addView(sky,new LinearLayout.LayoutParams(-1,dp(240)));
        TextView legend=text("G GPS · E Galileo · R GLONASS · C BeiDou · J QZSS · S SBAS · I NavIC",11,MUTED,false);add(radarPanel,legend);
        satRows=vertical();add(radarPanel,satRows);
        scroll=new ScrollView(this);scroll.setFillViewport(true);sidebar=vertical();sidebar.setPadding(dp(3),0,dp(3),dp(4));scroll.addView(sidebar,new ScrollView.LayoutParams(-1,-2));
        LinearLayout gs=card("GPS · GNSS");fixView=text("Kein Fix",20,BLUE,true);coordsView=text("Koordinaten: —",15,TXT,true);speedView=text("Geschwindigkeit: —",13,MUTED,false);altitudeView=text("Höhe (WGS84): —",13,MUTED,false);satView=text("Satelliten: —",14,GREEN,true);satSignal=text("C/N₀: —",12,MUTED,false);
        add(gs,fixView);add(gs,coordsView);add(gs,speedView);add(gs,altitudeView);add(gs,satView);add(gs,satSignal);
        LinearLayout radio=card("SIGNALE · RF");networkView=text("Netzstatus: —",14,GREEN,true);cellView=text("Mobilfunkstatus: —",13,TXT,false);bleView=text("BLE: —",13,TXT,false);wifiState=text("WLAN: —",12,MUTED,false);add(radio,networkView);add(radio,cellView);add(radio,bleView);add(radio,wifiState);
        LinearLayout rs=row();addWeighted(rs,button("WLAN-Scan",this::scanWifi));addWeighted(rs,button("BLE-Test · 8 s",this::scanBle));add(radio,rs);
        add(radio,button("Mobilfunkmessung freigeben",this::enableCell));
        HorizontalScrollView chips=new HorizontalScrollView(this);chips.setHorizontalScrollBarEnabled(true);wifiChips=row();chips.addView(wifiChips,new ViewGroup.LayoutParams(-2,-2));add(radio,chips);
        add(sidebar,text("Nur lokale Empfangsdiagnostik. Keine Geräteortung, keine Kommunikationsinhalte, keine Netzwerkverbindung durch OverWATCH. Messungen nur im Vordergrund.",11,MUTED,false));
    }
    private void applyOrientation(Configuration config){
        body.removeAllViews();boolean landscape=config.orientation==Configuration.ORIENTATION_LANDSCAPE;
        body.setOrientation(landscape?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);body.setGravity(Gravity.TOP);
        LinearLayout.LayoutParams rp=landscape?new LinearLayout.LayoutParams(0,-1,1f):new LinearLayout.LayoutParams(-1,0,1f);
        LinearLayout.LayoutParams sp=landscape?new LinearLayout.LayoutParams(0,-1,1.15f):new LinearLayout.LayoutParams(-1,0,1.15f);
        rp.setMargins(0,dp(3),landscape?dp(5):0,dp(3));body.addView(radarScroll,rp);body.addView(scroll,sp);
    }
    @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);applyOrientation(c);}
    private void orientationDialog(){String[] opts={"Automatisch","Hochformat","Querformat"};new AlertDialog.Builder(this).setTitle("Bildschirmausrichtung").setItems(opts,(d,w)->setRequestedOrientation(w==1?android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT:w==2?android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE:android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)).show();}
    private void switchMode(){
        if(!demo){setDemo(true);return;}
        new AlertDialog.Builder(this).setTitle("Live-Modus starten?")
            .setMessage("OverWATCH liest die eigene GPS-Position und verfügbare Signalwerte nur im Vordergrund. Es übermittelt keine Daten an externe Dienste.")
            .setNegativeButton("Nein",null).setPositiveButton("Live starten",(d,w)->{setDemo(false);if(!hub.hasLocation())requestLocation(LOC);}).show();
    }
    private void requestLocation(int code){requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},code);}
    private void setDemo(boolean d){
        hub.stop();demo=d;blePending=false;demoTick=0;lastWifi=0;nearby=Collections.emptyList();
        resetFix();onSatellites(Collections.emptyList());
        modeLabel.setText(d?"DEMO · FIKTIV":"LIVE · EIGENMESSUNG");modeLabel.setTextColor(d?AMBER:GREEN);
        modeBtn.setText(d?"Live starten":"Demo anzeigen");bleView.setText(d?"Demo · BLE ungemessen":"BLE: Test starten");
        wifiState.setText(d?"Demo · WLAN":"WLAN: Scan starten");refreshChips();
        if(d)demoUpdate();
        else{networkView.setText(hub.networkStatus());cellView.setText(hub.cellularStatus());if(resumed)hub.start();}
    }
    private void resetFix(){lastFixTime=-1;fixView.setText("Kein aktueller GPS-Fix");coordsView.setText("Koordinaten: —");speedView.setText("Geschwindigkeit: —");altitudeView.setText("Höhe (WGS84): —");}
    private void demoUpdate(){
        if(!demo)return;demoTick++;fixView.setText("Demo · ±2,8 m");coordsView.setText("47.00000°, 8.00000° (Demo)");speedView.setText("Geschwindigkeit: 0 km/h (Demo)");altitudeView.setText("Höhe (WGS84): 450 m (Demo)");
        ArrayList<SensorHub.Sat> list=new ArrayList<>();int[] sys={1,6,1,3,5,6,4,1,7,5,2,3};for(int i=0;i<12;i++)list.add(new SensorHub.Sat(i+1,sys[i],(i*31+demoTick*.4f)%360,25+i%6*9,30+i%4*4,i<9));onSatellites(list);
        networkView.setText("Demo · Netzwerkstatus");cellView.setText("Demo · LTE −87 dBm");if(nearby.isEmpty()){nearby=Arrays.asList(new SensorHub.Net("Demo WLAN","Geschützt",-52,5180,false),new SensorHub.Net("Demo Gastnetz","Offen",-72,2412,true));wifiState.setText("Demo · fiktive WLAN-Messung");refreshChips();}
    }
    @Override public void onFix(Location l){
        if(demo||!resumed)return;
        long now=SystemClock.elapsedRealtime(),received=l.getElapsedRealtimeNanos()/1000000L;
        if(!SignalMath.fresh(now,received))return;
        lastFixTime=received;
        fixView.setText(l.hasAccuracy()?String.format(Locale.GERMAN,"GPS-Fix · ±%.1f m",l.getAccuracy()):"GPS-Fix");
        coordsView.setText(String.format(Locale.US,"%.5f°, %.5f°",l.getLatitude(),l.getLongitude()));
        speedView.setText(l.hasSpeed()?String.format(Locale.GERMAN,"Geschwindigkeit: %.1f km/h",l.getSpeed()*3.6):"Geschwindigkeit: —");
        altitudeView.setText(l.hasAltitude()?String.format(Locale.GERMAN,"Höhe (WGS84): %.1f m",l.getAltitude()):"Höhe (WGS84): —");
    }
    @Override public void onSatellites(List<SensorHub.Sat> list){
        sky.update(list);int used=0;float max=Float.NaN;
        for(SensorHub.Sat s:list){if(s.used)used++;if(Float.isFinite(s.cn0)&&s.cn0>=0)max=Float.isNaN(max)?s.cn0:Math.max(max,s.cn0);}
        satView.setText(list.isEmpty()?"Keine Satellitenmessung":(demo?"Demo · ":"")+used+" / "+list.size()+" im Fix / sichtbar");
        satSignal.setText(Float.isNaN(max)?"C/N₀ max.: —":String.format(Locale.GERMAN,"C/N₀ max.: %.1f dB-Hz",max));
        satRows.removeAllViews();
        if(list.isEmpty()){add(satRows,text("Satellitensignale noch nicht verfügbar",13,MUTED,false));return;}
        ArrayList<SensorHub.Sat> sorted=new ArrayList<>(list);sorted.sort((a,b)->Float.compare(b.cn0,a.cn0));
        add(satRows,text("SATELLIT · C/N₀ (dB-Hz) · FIX",11,GREEN,true));
        for(SensorHub.Sat s:sorted){
            LinearLayout r=row();TextView id=text(SkyView.code(s.system)+s.id,13,SkyView.color(s.system),true);r.addView(id,new LinearLayout.LayoutParams(dp(52),-2));
            ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(60);bar.setProgress(SignalMath.cn0Bar(s.cn0));bar.setProgressTintList(android.content.res.ColorStateList.valueOf(SkyView.color(s.system)));r.addView(bar,new LinearLayout.LayoutParams(0,dp(12),1));
            TextView val=text(SignalMath.cn0Label(s.cn0)+(s.used?" · Fix":""),12,TXT,false);val.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);r.addView(val,new LinearLayout.LayoutParams(dp(95),-2));add(satRows,r);
        }
    }
    @Override public void onWifi(List<SensorHub.Net> list,String status){if(demo||!resumed)return;nearby=list;wifiState.setText(status);refreshChips();}
    @Override public void onBle(String status){if(!demo&&resumed)bleView.setText(status);}
    private void refreshChips(){
        wifiChips.removeAllViews();
        if(nearby.isEmpty()){wifiChips.addView(text("Keine WLAN-Signale",12,MUTED,false));return;}
        for(SensorHub.Net n:nearby){
            String name=SignalMath.clean(n.ssid);
            Button b=button(name+"  "+n.dbm+" dBm",()->new AlertDialog.Builder(this).setTitle(name).setMessage("Signal: "+n.dbm+" dBm\nFrequenz: "+n.mhz+" MHz\nSicherheit: "+n.security+(demo?"\nFiktives Demo-Netz.":"")).setPositiveButton("Schliessen",null).show());
            b.setTextColor(n.open?GREEN:BLUE);wifiChips.addView(b);
        }
    }
    private void scanWifi(){
        if(demo){wifiState.setText("Demo · Beispiel-WLANs (keine Funkmessung)");refreshChips();return;}
        if(!hub.hasLocation()){requestLocation(LOC);return;}lastWifi=SystemClock.elapsedRealtime();hub.scanWifi();
    }
    private void scanBle(){
        if(demo){bleView.setText("Demo · 8 Werbesignale · −64 dBm max.");return;}
        if(!hub.blePermitted()){
            if(Build.VERSION.SDK_INT>=31)requestPermissions(new String[]{Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT},BLE);
            else requestLocation(BLE_LOC);
            return;
        }
        if(resumed)hub.scanBle();else blePending=true;
    }
    private void enableCell(){if(demo){cellView.setText("Demo · LTE −87 dBm");return;}if(!hub.has(Manifest.permission.READ_PHONE_STATE))requestPermissions(new String[]{Manifest.permission.READ_PHONE_STATE},CELL);else cellView.setText(hub.cellularStatus());}
    private final Runnable tick=new Runnable(){@Override public void run(){
        if(!resumed)return;
        if(demo)demoUpdate();
        else{
            networkView.setText(hub.networkStatus());cellView.setText(hub.cellularStatus());long now=SystemClock.elapsedRealtime();
            if(!SignalMath.fresh(now,lastFixTime))resetFix();
            if(!hub.hasLocation())fixView.setText("Präzise Standortfreigabe nötig");
            if(hub.hasLocation()&&now-lastWifi>31000){lastWifi=now;hub.scanWifi();}
        }
        ui.postDelayed(this,1000);
    }};
    private void openIntent(String action){try{startActivity(new Intent(action));}catch(RuntimeException e){toast("Android-Einstellungen nicht verfügbar");}}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    @Override public void onRequestPermissionsResult(int req,String[] permissions,int[] results){
        super.onRequestPermissionsResult(req,permissions,results);if(demo)return;
        if(req==LOC||req==BLE_LOC){hub.stop();if(resumed)hub.start();if(hub.hasLocation()){if(resumed)scanWifi();}else toast("Präziser Standort ist für GNSS und WLAN-Scan erforderlich");}
        if(req==BLE||req==BLE_LOC){if(hub.blePermitted())scanBle();else bleView.setText("BLE-Freigabe fehlt");}
        if(req==CELL)cellView.setText(hub.cellularStatus());
    }
    @Override protected void onResume(){super.onResume();resumed=true;if(!demo){hub.start();if(blePending){blePending=false;hub.scanBle();}}ui.removeCallbacks(tick);ui.post(tick);}
    @Override protected void onPause(){resumed=false;ui.removeCallbacks(tick);hub.stop();if(!demo){resetFix();onSatellites(Collections.emptyList());nearby=Collections.emptyList();wifiState.setText("WLAN: Messung pausiert");refreshChips();bleView.setText("BLE: Test starten");}super.onPause();}
    @Override protected void onDestroy(){ui.removeCallbacksAndMessages(null);hub.stop();super.onDestroy();}
}
