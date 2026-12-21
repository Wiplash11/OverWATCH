package ch.signalintel.mobile;

import android.Manifest;
import android.app.*;
import android.content.*;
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
import org.maplibre.android.MapLibre;
import org.maplibre.android.maps.MapView;
import org.maplibre.android.geometry.LatLng;

/** Signal Intel 0.3: live GPS and selectable real map layers, without navigation. */
public final class MainActivity extends Activity implements SensorHub.Listener {
    private static final int BG=Color.rgb(7,19,26), CARD=Color.rgb(15,39,47), EDGE=Color.rgb(45,72,80), TXT=Color.rgb(239,249,250), MUTED=Color.rgb(145,175,184), GREEN=Color.rgb(56,237,175), BLUE=Color.rgb(98,188,255), AMBER=Color.rgb(249,195,106), RED=Color.rgb(255,124,134);
    private static final int LOC=31,BLE=32,CELL=33,BLE_LOC=34,LAN=35;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final MapController map=new MapController();
    private SensorHub hub;
    private LanDiscovery lan;
    private AlertDialog lanDialog,wifiDialog;
    private String pendingLanSsid;
    private android.net.Network pendingLanNetwork;
    private boolean lanPermissionReady=false;
    private MapView mapView;
    private FrameLayout scene;
    private SharedPreferences prefs;
    private HistoryStore history;
    private TextView historyStatus;
    private String lastRecordedConnection;
    private static final int EXPORT_HISTORY=36;
    private int wifiRecordEpoch=0;
    private boolean recordBle=false;
    private TextView mapNotice, headingView;
    private Button onlineBtn;
    private boolean online=false,follow=true,pitched=true;
    private MapMode mapMode=MapMode.OFFLINE;
    private boolean pendingLocate=false,mapLoading=false,mapFailed=false,mapOfferShown=false;
    private Location fix;
    
    private String demoNetwork="Demo · 5G";
    private SkyView sky;
    private PulseView pulse;
    private LinearLayout mapLeft,mapRight,bleRows;
    private TextView pulseStatus,sessionView;
    private Button impulseBtn;
    private SmartSession smart;
    private boolean scanRequested=false,autoDisconnect=true,pendingPulse=false,allowWifiAfterBle=false,permissionInFlight=false;
    private int scanEpoch=0;
    private List<SensorHub.BleNet> bleNearby=Collections.emptyList();
    private LinearLayout root, body, sidebar, wifiChips, satRows;
    private ScrollView scroll;
    private TextView modeLabel, fixView, coordsView, speedView, altitudeView, satView, satSignal, networkView, cellView, bleView, wifiState;
    private Button modeBtn;
    private boolean demo=true,resumed=false,blePending=false;
    private long lastWifi=0,lastFixTime=-1;
    private int demoTick=0;
    private List<SensorHub.Net> nearby=Collections.emptyList();
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        prefs=getSharedPreferences("ow_display",MODE_PRIVATE);history=new HistoryStore(this);MapLibre.getInstance(this);hub=new SensorHub(this,this);lan=new LanDiscovery(this);smart=new SmartSession(this);smart.cleanupStale();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        buildUi();mapView.onCreate(state);mapView.addOnDidFailLoadingMapListener(error->{mapLoading=false;mapFailed=true;updateMapNotice();});mapView.getMapAsync(m->{map.attach(m);loadMap();});
        initializeLive();
        mapMode=MapMode.parse(prefs.getString("live_map_mode","OFFLINE"));online=mapMode!=MapMode.OFFLINE;applyMapMode();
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
        LinearLayout header=row();TextView title=text("Signal Intel",25,GREEN,true);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));modeLabel=text("LIVE · EIGENMESSUNG",11,AMBER,true);header.addView(modeLabel);add(root,header);
        LinearLayout tools=row();modeBtn=button("GPS · Standort",this::locateGps);onlineBtn=button("Kartenansicht",this::chooseMapMode);addWeighted(tools,modeBtn);addWeighted(tools,onlineBtn);addWeighted(tools,button("System",this::settingsDialog));add(root,tools);
        LinearLayout pulseHeader=row();pulseStatus=text("SMART PULSE · Bereit",13,GREEN,true);pulseHeader.addView(pulseStatus,new LinearLayout.LayoutParams(0,-2,1));impulseBtn=button("◉ IMPULS",this::startPulse);impulseBtn.setTextColor(GREEN);impulseBtn.setBackground(bg(Color.rgb(29,83,77),Color.rgb(76,174,155),12));pulseHeader.addView(impulseBtn);add(root,pulseHeader);
        body=vertical();root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        scene=new FrameLayout(this);scene.setBackground(bg(Color.rgb(14,36,46),EDGE,10));scene.setClipToOutline(true);
        mapView=new MapView(this);scene.addView(mapView,new FrameLayout.LayoutParams(-1,-1));
        pulse=new PulseView(this);scene.addView(pulse,new FrameLayout.LayoutParams(-1,-1));
        mapLeft=vertical();mapRight=vertical();
        FrameLayout.LayoutParams leftP=new FrameLayout.LayoutParams(dp(126),-2,Gravity.CENTER_VERTICAL|Gravity.START);leftP.leftMargin=dp(6);scene.addView(mapLeft,leftP);
        FrameLayout.LayoutParams rightP=new FrameLayout.LayoutParams(dp(126),-2,Gravity.CENTER_VERTICAL|Gravity.END);rightP.rightMargin=dp(6);scene.addView(mapRight,rightP);
        sky=new SkyView(this);
        mapNotice=text("GPS · Warte auf Standort",11,BLUE,true);mapNotice.setBackground(bg(Color.argb(235,7,25,32),EDGE,7));mapNotice.setMaxWidth(dp(290));FrameLayout.LayoutParams pNotice=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START);pNotice.setMargins(dp(4),dp(5),dp(4),dp(5));scene.addView(mapNotice,pNotice);
        LinearLayout mapTools=row();Button followBtn=button("◎ Mein Standort",this::locateGps);Button pitchBtn=button("Ansicht wechseln",this::chooseMapMode);mapTools.addView(followBtn);mapTools.addView(pitchBtn);FrameLayout.LayoutParams mp=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.START);mp.setMargins(dp(4),dp(4),dp(4),dp(5));scene.addView(mapTools,mp);
        scroll=new ScrollView(this);scroll.setFillViewport(true);sidebar=vertical();sidebar.setPadding(dp(3),0,dp(3),dp(4));scroll.addView(sidebar,new ScrollView.LayoutParams(-1,-2));
        LinearLayout rfhead=card("SIGNAL INTEL · FUNKUMGEBUNG");add(rfhead,text("Grün: ohne WLAN-Passwort · Rot: geschützt / nicht verbindbar · Gelb: unklar. Symbolpositionen, keine Ortung fremder Geräte.",11,MUTED,false));sessionView=text("Keine temporäre Verbindung",13,TXT,true);add(rfhead,sessionView);
        LinearLayout guard=row();Switch auto=new Switch(this);auto.setText("Auto-Trennen");auto.setTextColor(TXT);auto.setChecked(true);auto.setOnCheckedChangeListener((b,c)->autoDisconnect=c);guard.addView(auto,new LinearLayout.LayoutParams(0,-2,1));guard.addView(button("Trennen",()->{if(demo){demoNetwork="Demo · getrennt";networkView.setText(demoNetwork);sessionView.setText("Demo: temporäre Verbindung getrennt");}else{smart.stop("Temporäre Verbindung beendet");sessionView.setText(smart.status());}}));add(rfhead,guard);add(rfhead,text("Privacy Guard: Keine gespeicherten Zugangsdaten. MAC-Zufall und VPN über Android prüfen. Beim Verlassen der App werden verwaltete Vorschläge bei Auto-Trennen entfernt.",11,MUTED,false));
        LinearLayout gs=card("GPS · GNSS");fixView=text("Kein Fix",20,BLUE,true);coordsView=text("Koordinaten: —",15,TXT,true);speedView=text("Geschwindigkeit: —",13,MUTED,false);altitudeView=text("Höhe (WGS84): —",13,MUTED,false);satView=text("Satelliten: —",14,GREEN,true);satSignal=text("C/N₀: —",12,MUTED,false);
        add(gs,fixView);add(gs,coordsView);add(gs,speedView);add(gs,altitudeView);headingView=text("Kompass: —",13,MUTED,false);add(gs,headingView);add(gs,satView);add(gs,satSignal);add(gs,button("GPS · Standort suchen",this::locateGps));
        LinearLayout radio=card("SMART CONNECT · RF");networkView=text("Netzstatus: —",14,GREEN,true);cellView=text("Mobilfunkstatus: —",13,TXT,false);bleView=text("BLE: —",13,TXT,false);wifiState=text("WLAN: —",12,MUTED,false);add(radio,networkView);add(radio,cellView);add(radio,bleView);add(radio,wifiState);
        LinearLayout rs=row();addWeighted(rs,button("WLAN-Scan",this::scanWifi));addWeighted(rs,button("BLE-Test · 8 s",this::scanBle));add(radio,rs);
        LinearLayout networkTools=row();addWeighted(networkTools,button("Mobilfunk",this::enableCell));addWeighted(networkTools,button("VPN-Einstellungen",()->openIntent(Settings.ACTION_VPN_SETTINGS)));add(radio,networkTools);
        add(radio,button("Geräte im verbundenen WLAN",()->requestLan(null)));
        HorizontalScrollView chips=new HorizontalScrollView(this);chips.setHorizontalScrollBarEnabled(true);wifiChips=row();chips.addView(wifiChips,new ViewGroup.LayoutParams(-2,-2));add(radio,chips);bleRows=vertical();add(radio,bleRows);
        LinearLayout hc=card("MESSHISTORIE · LOKAL");
        Switch logging=new Switch(this);logging.setText("Echte Messungen speichern");logging.setTextColor(TXT);logging.setChecked(history.enabled());add(hc,logging);
        historyStatus=text("",12,MUTED,false);add(hc,historyStatus);
        logging.setOnCheckedChangeListener((b,checked)->{history.enabled(checked);lastRecordedConnection=null;updateHistory();});
        add(hc,text("WLAN-/BLE-Messwerte und eigener WLAN-Status · max. 500 Einträge. Keine Adressen, Standortdaten oder Kommunikationsinhalte.",11,MUTED,false));
        add(hc,button("Historie öffnen · CSV exportieren",this::showHistory));updateHistory();
        LinearLayout gnss=card("SATELLITENSIGNALE");gnss.addView(sky,new LinearLayout.LayoutParams(-1,dp(190)));add(gnss,text("G GPS · E Galileo · R GLONASS · C BeiDou · J QZSS · S SBAS · I NavIC",11,MUTED,false));satRows=vertical();add(gnss,satRows);
        add(sidebar,text("GPS-Karte ohne Zielführung. Symbolische Signalpositionen, keine Lokalisierung fremder Geräte. Lokale Signalmessungen im Vordergrund; Online-Karte nur nach Freigabe. Kein Tracking fremder Geräte.",11,MUTED,false));
    }
    private void applyOrientation(Configuration config){
        body.removeAllViews();boolean landscape=config.orientation==Configuration.ORIENTATION_LANDSCAPE;
        body.setOrientation(landscape?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);body.setGravity(Gravity.TOP);
        LinearLayout.LayoutParams rp=landscape?new LinearLayout.LayoutParams(0,-1,1f):new LinearLayout.LayoutParams(-1,0,1.25f);
        LinearLayout.LayoutParams sp=landscape?new LinearLayout.LayoutParams(0,-1,1.15f):new LinearLayout.LayoutParams(-1,0,1.15f);
        rp.setMargins(0,dp(3),landscape?dp(5):0,dp(3));body.addView(scene,rp);body.addView(scroll,sp);
    }
    @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);applyOrientation(c);}
    private void orientationDialog(){String[] opts={"Automatisch","Hochformat","Querformat"};new AlertDialog.Builder(this).setTitle("Bildschirmausrichtung").setItems(opts,(d,w)->setRequestedOrientation(w==1?android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT:w==2?android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE:android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)).show();}
    private void loadMap(){
        mapLoading=true;mapFailed=false;updateMapNotice();
        map.load(mapMode.uri,mapMode.threeD,()->{mapLoading=false;mapFailed=false;updateMapNotice();});
    }
    private void updateMapNotice(){
        if(mapNotice==null)return;
        String info=mapMode.label+" · "+mapMode.attribution;
        if(mapFailed)info=mapMode.label+" · Karte nicht geladen. Internet prüfen.";
        else if(mapLoading&&mapMode!=MapMode.OFFLINE)info+=" · lädt…";
        if(mapMode.swiss&&fix!=null&&!MapMode.swissArea(fix.getLatitude(),fix.getLongitude()))info+=" · ausserhalb CH-Abdeckung";
        if(fix==null)info+="\nGPS: kein aktueller Fix";
        else info+=fix.hasAccuracy()?String.format(Locale.GERMAN,"\nGPS · ±%.1f m",fix.getAccuracy()):"\nGPS · Genauigkeit unbekannt";
        mapNotice.setText(info);
    }
    private void locateGps(){
        pendingLocate=true;follow=true;map.setFollow(true);
        if(!hub.hasLocation()){requestLocation(LOC);return;}
        if(!hub.gpsEnabled()){
            pendingLocate=false;toast("Standort/GPS in Android aktivieren");
            openIntent(Settings.ACTION_LOCATION_SOURCE_SETTINGS);return;
        }
        pendingLocate=false;
        if(resumed)hub.start();
        if(fix==null||!SignalMath.fresh(SystemClock.elapsedRealtime(),lastFixTime)){
            fixView.setText("GPS sucht Satelliten …");updateMapNotice();
            toast("GPS-Fix wird gesucht. Draussen freie Sicht zum Himmel nutzen.");
        }else{map.recenter();toast("Aktuelle GPS-Position zentriert");}
        if(mapMode==MapMode.OFFLINE&&!mapOfferShown){
            mapOfferShown=true;
            new AlertDialog.Builder(this).setTitle("Echte Umgebung anzeigen?")
            .setMessage("Zur Karte werden Kartenausschnitte online von OpenFreeMap geladen. Ohne Freigabe bleibt die GPS-Position offline sichtbar. Es werden keine Standortverläufe gespeichert.")
            .setNegativeButton("Nur GPS",null).setPositiveButton("3D-Stadt anzeigen",(d,w)->selectMapMode(MapMode.CITY)).show();
        }
    }
    private void chooseMapMode(){
        MapMode[] modes=MapMode.values();String[] names=new String[modes.length];
        for(int i=0;i<modes.length;i++)names[i]=modes[i].label+" — "+modes[i].description;
        new AlertDialog.Builder(this).setTitle("Kartenansicht · reale Geodaten")
            .setItems(names,(d,i)->{
                MapMode chosen=modes[i];
                if(chosen==MapMode.OFFLINE||chosen==mapMode){selectMapMode(chosen);return;}
                if(chosen.swiss&&fix!=null&&!MapMode.swissArea(fix.getLatitude(),fix.getLongitude())){
                    new AlertDialog.Builder(this).setTitle("Schweizer Kartendaten").setMessage("Diese Ansicht ist für die Schweiz und teilweise das Grenzgebiet verfügbar. Am aktuellen Standort können Luftbild/Gelände fehlen. Die weltweite 3D-Stadt oder Landkarte bleibt verfügbar.")
                    .setNegativeButton("Abbrechen",null).setPositiveButton("Trotzdem laden",(x,y)->confirmMap(chosen)).show();return;
                }
                confirmMap(chosen);
            }).setNegativeButton("Schliessen",null).show();
    }
    private void confirmMap(MapMode chosen){
        new AlertDialog.Builder(this).setTitle(chosen.label+" laden?")
            .setMessage(chosen.description+". Kartendienst: "+chosen.attribution+". Der Anbieter erhält Anfragen für den sichtbaren Kartenausschnitt.")
            .setNegativeButton("Abbrechen",null).setPositiveButton("Aktivieren",(d,w)->selectMapMode(chosen)).show();
    }
    private void selectMapMode(MapMode mode){
        mapMode=mode;online=mode!=MapMode.OFFLINE;prefs.edit().putString("live_map_mode",mode.name()).apply();applyMapMode();
    }
    private void applyMapMode(){
        pitched=mapMode.threeD;map.setPitched(pitched);pulse.pitch(pitched);
        onlineBtn.setText(mapMode==MapMode.OFFLINE?"Kartenansicht":mapMode.label);
        follow=true;map.setFollow(true);loadMap();
    }
    private void requestLocation(int code){permissionInFlight=true;requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},code);}
    private void initializeLive(){
        final boolean d=false;
        closeLan();scanEpoch++;wifiRecordEpoch++;recordBle=false;lastRecordedConnection=null;impulseBtn.setEnabled(true);if(wifiDialog!=null)wifiDialog.dismiss();pendingLanSsid=null;pendingLanNetwork=null;lanPermissionReady=false;hub.stop();demo=d;blePending=false;demoTick=0;lastWifi=0;nearby=Collections.emptyList();
        online=false;scanRequested=false;pendingPulse=false;allowWifiAfterBle=false;bleNearby=Collections.emptyList();pulse.reset();smart.stop("Keine temporäre Verbindung");sessionView.setText(smart.status());pulseStatus.setText("SMART PULSE · Bereit");map.clearPosition();headingView.setText("Kompass: —");demoNetwork="Demo · 5G";modeBtn.setText("GPS · Standort");onlineBtn.setText("Kartenansicht");loadMap();
        resetFix();onSatellites(Collections.emptyList());
        modeLabel.setText(d?"DEMO · FIKTIV":"LIVE · EIGENMESSUNG");modeLabel.setTextColor(d?AMBER:GREEN);
        modeBtn.setText("GPS · Standort");bleView.setText(d?"Demo · BLE ungemessen":"BLE: Test starten");
        wifiState.setText(d?"Demo · WLAN":"WLAN: Scan starten");refreshChips();
        if(d)demoUpdate();
        else{networkView.setText(hub.networkStatus());cellView.setText(hub.cellularStatus());if(resumed)hub.start();}
    }
    private void resetFix(){lastFixTime=-1;fix=null;map.clearPosition();fixView.setText("Kein aktueller GPS-Fix · Standort suchen");updateMapNotice();coordsView.setText("Koordinaten: —");speedView.setText("Geschwindigkeit: —");altitudeView.setText("Höhe (WGS84): —");}
    private void settingsDialog(){
        new AlertDialog.Builder(this).setTitle("Signal Intel · System")
            .setItems(new String[]{"Kartenansicht","GPS-Einstellungen","VPN-Einstellungen","Bildschirmausrichtung"},(d,i)->{
                if(i==0)chooseMapMode();else if(i==1)openIntent(Settings.ACTION_LOCATION_SOURCE_SETTINGS);else if(i==2)openIntent(Settings.ACTION_VPN_SETTINGS);else orientationDialog();
            }).setNegativeButton("Schliessen",null).show();
    }
    private void demoUpdate(){
        if(!demo)return;demoTick++;if(demoTick==1){map.setPosition(new LatLng(47,8),0);}headingView.setText("Kompass: 0° (Demo)");fixView.setText("Demo · ±2,8 m");coordsView.setText("47.00000°, 8.00000° (Demo)");speedView.setText("Geschwindigkeit: 0 km/h (Demo)");altitudeView.setText("Höhe (WGS84): 450 m (Demo)");
        ArrayList<SensorHub.Sat> list=new ArrayList<>();int[] sys={1,6,1,3,5,6,4,1,7,5,2,3};for(int i=0;i<12;i++)list.add(new SensorHub.Sat(i+1,sys[i],(i*31+demoTick*.4f)%360,25+i%6*9,30+i%4*4,i<9));onSatellites(list);
        networkView.setText(demoNetwork);cellView.setText("Demo · LTE −87 dBm");if(scanRequested&&nearby.isEmpty())demoSignals();
    }
    @Override public void onFix(Location l){
        if(demo||!resumed)return;
        long now=SystemClock.elapsedRealtime(),received=l.getElapsedRealtimeNanos()/1000000L;
        if(!SignalMath.fresh(now,received))return;
        if(l.isFromMockProvider())return;
        lastFixTime=received;fix=new Location(l);map.setPosition(new LatLng(l.getLatitude(),l.getLongitude()),0,l.hasAccuracy()?l.getAccuracy():Float.NaN);updateMapNotice();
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
    @Override public void onHeading(float h){if(!demo&&resumed){headingView.setText(String.format(Locale.GERMAN,"Kompass (magnetisch): %.0f°",h));}}
    @Override public void onWifi(List<SensorHub.Net> list,String status){if(demo||!resumed||!scanRequested)return;nearby=list;wifiState.setText(status);refreshChips();}
    @Override public void onBle(String status){if(!demo&&resumed){bleView.setText(status);
        if(recordBle&&!status.contains("Empfangsmessung")){recordBle=false;if(history.enabled()){List<org.json.JSONObject> records=new ArrayList<>();records.add(HistoryStore.entry("BLE_SCAN","",null,null,status));
            if(status.contains("erkennbare BLE-Signale"))for(SensorHub.BleNet n:bleNearby)records.add(HistoryStore.entry("BLE",n.name,n.dbm,null,n.connectable?"Verbindbar laut Werbung · Berechtigung unklar":"Nicht verbindbar laut Werbung"));
            history.add(records);updateHistory();}}
    }}
    @Override public void onBleResults(List<SensorHub.BleNet> list){if(!demo&&resumed&&scanRequested){bleNearby=new ArrayList<>(list);refreshChips();}}
    private void demoSignals(){
        nearby=Arrays.asList(new SensorHub.Net("GuestNet","Offen",-48,5180,true),new SensorHub.Net("OfficeNet","WPA2",-67,2437,false),new SensorHub.Net("FreeWiFi","Portal (Demo)",-58,2462,AccessRules.State.UNKNOWN));
        bleNearby=Arrays.asList(new SensorHub.BleNet("BLE Sensor",-64,true),new SensorHub.BleNet("BT Audio",-71,false),new SensorHub.BleNet("BLE Unbekannt",-82,true));
        wifiState.setText("Demo · 3 WLAN-Beispiele");bleView.setText("Demo · 3 BLE-Beispiele");refreshChips();
    }
    private void startPulse(){
        if(demo){final int epoch=++scanEpoch;scanRequested=false;nearby=Collections.emptyList();bleNearby=Collections.emptyList();refreshChips();pulse.pulse();impulseBtn.setEnabled(false);pulseStatus.setText("DEMO · Impuls läuft");ui.postDelayed(()->{if(epoch!=scanEpoch)return;impulseBtn.setEnabled(true);if(demo&&resumed){scanRequested=true;demoSignals();pulseStatus.setText("DEMO · 6 Signale");if(wifiDialog==null&&!nearby.isEmpty())chooseWifi(nearby.get(0));}},4200);return;}
        if(!hub.hasLocation()){pendingPulse=true;requestLocation(LOC);return;}
        if(!hub.blePermitted()&&Build.VERSION.SDK_INT>=31&&!allowWifiAfterBle){pendingPulse=true;permissionInFlight=true;requestPermissions(new String[]{Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT},BLE);return;}
        performPulse();
    }
    private void performPulse(){
        if(demo||!resumed)return;final int epoch=++scanEpoch;pendingPulse=false;scanRequested=true;nearby=Collections.emptyList();bleNearby=Collections.emptyList();refreshChips();
        follow=true;map.setFollow(true);pulse.pulse();pulseStatus.setText("LIVE · Scan angefragt");impulseBtn.setEnabled(false);scanRequested=true;lastWifi=SystemClock.elapsedRealtime();requestWifiScan();if(hub.blePermitted()){recordBle=true;hub.scanBle();}else bleView.setText("Bluetooth-Freigabe fehlt");
        ui.postDelayed(()->{if(epoch!=scanEpoch)return;impulseBtn.setEnabled(true);if(!demo&&resumed){showCount();if(wifiDialog==null&&!smart.active())for(SensorHub.Net n:nearby)if(n.open){chooseWifi(n);break;}}},8500);
    }
    private void showCount(){pulseStatus.setText((demo?"DEMO":"LIVE")+" · "+(nearby.size()+bleNearby.size())+" Signale");}
    private int color(SensorHub.Net n){return n.access==AccessRules.State.OPEN?GREEN:n.access==AccessRules.State.PROTECTED?RED:AMBER;}
    private String access(SensorHub.Net n){return n.access==AccessRules.State.OPEN?"OFFEN":n.access==AccessRules.State.PROTECTED?"GESCHÜTZT":"UNKLAR";}
    private void marker(LinearLayout parent,String t,int color,Runnable action){Button b=button(t,action);b.setTextColor(color);b.setTextSize(10);b.setMaxLines(2);b.setBackground(bg(Color.argb(237,13,42,48),color,9));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(46));p.setMargins(0,dp(3),0,dp(3));parent.addView(b,p);}
    private void chooseBle(SensorHub.BleNet b){
        new AlertDialog.Builder(this).setTitle(SignalMath.clean(b.name)).setMessage("BLE · "+b.dbm+" dBm · "+AccessRules.quality(b.dbm)+"\n"+(b.connectable?"Verbindbar laut Werbesignal; Zugriffsberechtigung unbekannt. Kopplung/Freigabe kann nötig sein.":"Werbesignal meldet nicht verbindbar.")+"\n"+(demo?"Demo: keine echte Verbindung.":"Bluetooth-Verbindung und Kopplung erfolgen nur mit Berechtigung, über Android oder einen passenden Dienst.")).setNegativeButton("Schliessen",null).setPositiveButton("Bluetooth-Einstellungen",(d,w)->{if(!demo)openIntent(Settings.ACTION_BLUETOOTH_SETTINGS);}).show();
    }
    private void refreshChips(){
        wifiChips.removeAllViews();bleRows.removeAllViews();mapLeft.removeAllViews();mapRight.removeAllViews();
        if(nearby.isEmpty())wifiChips.addView(text("Keine WLAN-Signale",12,MUTED,false));
        int ix=0;for(SensorHub.Net n:nearby){String name=SignalMath.clean(n.ssid);Button b=button(name+" · "+access(n)+" · "+n.dbm+" dBm",()->chooseWifi(n));b.setTextColor(color(n));wifiChips.addView(b);if(ix<3)marker(mapLeft,name+"\n"+access(n)+" "+n.dbm,color(n),()->chooseWifi(n));ix++;}
        if(bleNearby.isEmpty())add(bleRows,text("Keine BLE-Signale",12,MUTED,false));
        ix=0;for(SensorHub.BleNet n:bleNearby){int col=n.connectable?AMBER:RED;String state=n.connectable?"UNKLAR":"NICHT VERBINDBAR";Button b=button(SignalMath.clean(n.name)+" · "+state+" · "+n.dbm+" dBm",()->chooseBle(n));b.setTextColor(col);add(bleRows,b);if(ix<3)marker(mapRight,SignalMath.clean(n.name)+"\n"+state+" "+n.dbm,col,()->chooseBle(n));ix++;}
        if(scanRequested)showCount();
    }
    private boolean stationary(){return demo||fix==null||SystemClock.elapsedRealtime()-lastFixTime>=10000||!fix.hasSpeed()||fix.getSpeed()<1.5f;}
    private void chooseWifi(SensorHub.Net n){
        if(wifiDialog!=null)wifiDialog.dismiss();AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle(SignalMath.clean(n.ssid)+" · "+access(n)).setMessage("Signal: "+n.dbm+" dBm · "+AccessRules.quality(n.dbm)+"\nFrequenz: "+n.mhz+" MHz\nSicherheit: "+n.security+"\n"+(demo?"Fiktives Demo-Netz · keine tatsächliche Verbindung.":"Nur mit Berechtigung nutzen. Offene WLANs können ein Anmeldeportal haben. Android entscheidet über Freigabe und Netzwechsel; MAC-Randomisierung und VPN in Einstellungen prüfen."));
        dialog.setNegativeButton("Nein",null).setNeutralButton("Geräte anzeigen",(d,w)->requestLan(n.ssid));
        if(n.open)dialog.setPositiveButton("Ja, verbinden",(d,w)->connect(n));else if(!demo)dialog.setPositiveButton("WLAN-Einstellungen",(d,w)->openIntent(Settings.ACTION_WIFI_SETTINGS));wifiDialog=dialog.create();wifiDialog.setOnDismissListener(d->wifiDialog=null);wifiDialog.show();
    }
    private void connect(SensorHub.Net n){
        if(demo){demoNetwork="Demo · WLAN verbunden: "+SignalMath.clean(n.ssid);networkView.setText(demoNetwork);sessionView.setText("Demo: Verbindung aktiv · Auto-Trennen "+(autoDisconnect?"ein":"aus"));return;}
        if(!n.open)return;
        if(!stationary()){toast("Bitte erst im Stand verbinden");return;}
        if(smart.start(n)){sessionView.setText(smart.status());toast("Android entscheidet über die WLAN-Verbindung");}
        else{sessionView.setText(smart.status());openIntent(Settings.ACTION_WIFI_SETTINGS);}
    }
    private void closeLan(){lan.stop();if(lanDialog!=null){AlertDialog d=lanDialog;lanDialog=null;d.dismiss();}}
    private void requestLan(String tapped){
        if(demo){showDemoLan();return;}
        if(!hub.hasLocation()){
            toast("Präzise Standortfreigabe für die WLAN-Zuordnung erforderlich. Danach erneut auswählen.");
            requestLocation(LOC);return;
        }
        LanDiscovery.Snapshot now=LanDiscovery.current(this);
        if(now==null){toast("Kein eindeutig verbundenes WLAN verfügbar oder VPN aktiv. WLAN-Verbindung prüfen.");return;}
        if(tapped!=null&&!now.ssid.equals(tapped)){
            new AlertDialog.Builder(this).setTitle("Nur verbundenes WLAN").setMessage("Du bist nicht mit dem ausgewählten WLAN verbunden. Die Signalwerte bleiben sichtbar, eine Geräteerkennung ist hier nicht möglich.").setPositiveButton("OK",null).show();return;
        }
        final String selected=now.ssid;
        new AlertDialog.Builder(this).setTitle("Geräteerkennung · "+SignalMath.clean(selected))
            .setMessage("Lokale DNS-SD- und SSDP-Anfragen können sichtbare Geräte und freiwillig veröffentlichte Dienste anzeigen. Nicht alle Geräte antworten; Gast-WLANs können Anfragen blockieren. Nur starten, wenn du zur Geräteerkennung in diesem WLAN berechtigt bist. Keine Portsuche, keine Passwörter, keine Datenübermittlung an externe Server.")
            .setNegativeButton("Abbrechen",null).setPositiveButton("Berechtigt · suchen",(d,w)->{
                pendingLanSsid=selected;pendingLanNetwork=now.network;
                if(Build.VERSION.SDK_INT>=33&&!hub.has(Manifest.permission.NEARBY_WIFI_DEVICES)){
                    lanPermissionReady=false;requestPermissions(new String[]{Manifest.permission.NEARBY_WIFI_DEVICES},LAN);
                }else{lanPermissionReady=true;openPendingLan();}
            }).show();
    }
    private void openPendingLan(){
        if(!resumed||demo||!lanPermissionReady||pendingLanSsid==null)return;
        String selected=pendingLanSsid;android.net.Network selectedNetwork=pendingLanNetwork;pendingLanSsid=null;pendingLanNetwork=null;lanPermissionReady=false;
        LanDiscovery.Snapshot now=LanDiscovery.current(this);
        if(now==null||!now.ssid.equals(selected)||!now.network.equals(selectedNetwork)){toast("WLAN hat sich geändert. Geräteerkennung erneut bestätigen.");return;}
        closeLan();
        LinearLayout content=vertical();content.setPadding(dp(16),dp(8),dp(16),dp(10));
        TextView status=text("Geräteerkennung startet …",13,GREEN,true);add(content,status);
        TextView disclaimer=text("Gefundene IP-Adressen und Dienste, keine vollständige Liste verbundener Geräte. Gateway und eigene IP stammen aus der Android-Netzkonfiguration.",12,MUTED,false);add(content,disclaimer);
        ScrollView sv=new ScrollView(this);LinearLayout results=vertical();sv.addView(results,new ScrollView.LayoutParams(-1,-2));content.addView(sv,new LinearLayout.LayoutParams(-1,dp(270)));
        AlertDialog d=new AlertDialog.Builder(this).setTitle("NETZWERK · "+SignalMath.clean(selected)).setView(content).setPositiveButton("Schliessen",null).create();
        lanDialog=d;
        d.setOnDismissListener(v->{if(lanDialog==d){lan.stop();lanDialog=null;}});
        d.show();
        lan.start(now,(message,entries)->{
            if(lanDialog!=d||!d.isShowing()||!resumed)return;
            status.setText(message);results.removeAllViews();
            if(entries.isEmpty()){add(results,text("Keine lokal sichtbaren Einträge",13,MUTED,false));return;}
            for(LanInventory.Entry entry:entries){
                LinearLayout item=vertical();item.setPadding(dp(7),dp(5),dp(7),dp(8));item.setBackground(bg(CARD,EDGE,8));
                add(item,text(String.join(" · ",entry.labels),14,GREEN,true));add(item,text(entry.ip,13,TXT,true));
                if(!entry.services.isEmpty())add(item,text(String.join(" • ",entry.services),12,MUTED,false));
                LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(3),0,dp(3));results.addView(item,p);
            }
        });
    }
    private void showDemoLan(){
        new AlertDialog.Builder(this).setTitle("DEMO · Netzwerkgeräte").setMessage("Fiktive Beispieldaten – keine tatsächliche Messung.\n\nGateway · 192.168.1.1\nEigenes Smartphone · 192.168.1.15\nDruckdienst · 192.168.1.22\nMultimediagerät · 192.168.1.30").setPositiveButton("Schliessen",null).show();
    }
    private void scanWifi(){
        if(demo){scanRequested=true;demoSignals();return;}
        if(!hub.hasLocation()){requestLocation(LOC);return;}scanRequested=true;lastWifi=SystemClock.elapsedRealtime();requestWifiScan();
    }
    private void scanBle(){
        if(demo){scanRequested=true;demoSignals();return;}
        if(!hub.blePermitted()){
            if(Build.VERSION.SDK_INT>=31)requestPermissions(new String[]{Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT},BLE);
            else requestLocation(BLE_LOC);
            return;
        }
        scanRequested=true;if(resumed){recordBle=true;hub.scanBle();}else blePending=true;
    }
    private void requestWifiScan(){
        final int epoch=++wifiRecordEpoch;
        nearby=Collections.emptyList();wifiState.setText("WLAN: Scan angefragt");refreshChips();hub.scanWifi();
        ui.postDelayed(()->{if(epoch!=wifiRecordEpoch||demo||!resumed||!history.enabled())return;
            String status=wifiState.getText().toString();
            List<org.json.JSONObject> items=new ArrayList<>();
            items.add(HistoryStore.entry("WIFI_SCAN","",null,null,status));
            for(SensorHub.Net n:nearby)items.add(HistoryStore.entry("WIFI",n.ssid,n.dbm,n.mhz,n.security+" · "+status));
            history.add(items);updateHistory();
        },8500);
    }
    private void recordConnection(){
        if(!history.enabled())return;
        String current=hub.networkStatus(),ssid=hub.connectedWifiName(),event=current+" | "+ssid;
        if(!event.equals(lastRecordedConnection)){
            lastRecordedConnection=event;history.add(HistoryStore.entry("NET_STATUS",ssid,null,null,current));updateHistory();
        }
    }
    private void updateHistory(){if(historyStatus!=null)historyStatus.setText((history.enabled()?"Aufzeichnung an":"Aufzeichnung aus")+" · "+history.size()+" / "+HistoryStore.LIMIT+" Einträge");}
    private void showHistory(){
        org.json.JSONArray data=history.records();
        StringBuilder report=new StringBuilder();
        int start=Math.max(0,data.length()-60);
        for(int i=data.length()-1;i>=start;i--){org.json.JSONObject r=data.optJSONObject(i);if(r==null)continue;
            report.append(r.optString("time")).append(" · ").append(r.optString("kind")).append("\n");
            report.append(r.optString("name"));
            if(r.has("dbm"))report.append(" · ").append(r.optInt("dbm")).append(" dBm");
            if(r.has("mhz"))report.append(" · ").append(r.optInt("mhz")).append(" MHz");
            report.append("\n").append(r.optString("state")).append("\n\n");
        }
        new AlertDialog.Builder(this).setTitle("Lokale Historie · "+data.length()+" (UTC)")
            .setMessage(data.length()==0?"Keine gespeicherten Messungen. In Live-Modus die Aufzeichnung aktivieren.":(start>0?"Neueste 60 Einträge. CSV enthält alle Daten.\n\n":"")+report.toString())
            .setNegativeButton("Schliessen",null)
            .setNeutralButton("Löschen",(d,w)->new AlertDialog.Builder(this).setTitle("Historie wirklich löschen?").setNegativeButton("Nein",null).setPositiveButton("Löschen",(x,y)->{history.clear();lastRecordedConnection=null;updateHistory();}).show())
            .setPositiveButton("CSV exportieren",(d,w)->{if(history.size()==0){toast("Keine Daten zum Exportieren");return;}Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT);intent.setType("text/csv");intent.addCategory(Intent.CATEGORY_OPENABLE);intent.putExtra(Intent.EXTRA_TITLE,"Signal-Intel-Messungen.csv");try{startActivityForResult(intent,EXPORT_HISTORY);}catch(RuntimeException ex){toast("Dateiauswahl nicht verfügbar");}}).show();
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=EXPORT_HISTORY||result!=RESULT_OK||data==null||data.getData()==null)return;
        try(java.io.OutputStream out=getContentResolver().openOutputStream(data.getData(),"wt")){
            if(out==null)throw new java.io.IOException("Datei nicht verfügbar");
            out.write(history.csv().getBytes(java.nio.charset.StandardCharsets.UTF_8));toast("CSV gespeichert");
        }catch(Exception ex){toast("CSV-Export fehlgeschlagen");}
    }
    private void enableCell(){if(demo){cellView.setText("Demo · LTE −87 dBm");return;}if(!hub.has(Manifest.permission.READ_PHONE_STATE))requestPermissions(new String[]{Manifest.permission.READ_PHONE_STATE},CELL);else cellView.setText(hub.cellularStatus());}
    private final Runnable tick=new Runnable(){@Override public void run(){
        if(!resumed)return;
        if(demo)demoUpdate();
        else{
            networkView.setText(hub.networkStatus());cellView.setText(hub.cellularStatus());long now=SystemClock.elapsedRealtime();
            if(fix!=null&&!SignalMath.fresh(now,lastFixTime))resetFix();
            if(!hub.hasLocation())fixView.setText("Präzise Standortfreigabe nötig");else if(!hub.gpsEnabled())fixView.setText("GPS ist deaktiviert");
            smart.update(autoDisconnect);sessionView.setText(smart.status());recordConnection();
        }
        ui.postDelayed(this,1000);
    }};
    private void openIntent(String action){try{startActivity(new Intent(action));}catch(RuntimeException e){toast("Android-Einstellungen nicht verfügbar");}}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    @Override public void onRequestPermissionsResult(int req,String[] permissions,int[] results){
        super.onRequestPermissionsResult(req,permissions,results);if(req==LOC||req==BLE||req==BLE_LOC)permissionInFlight=false;if(demo)return;
        if(req==LOC||req==BLE_LOC){hub.stop();if(resumed)hub.start();if(!hub.hasLocation()){pendingPulse=false;pendingLocate=false;toast("Präziser Standort ist für GNSS und WLAN-Scan erforderlich");}else if(pendingLocate&&resumed)locateGps();else if(pendingPulse&&resumed)startPulse();}
        if(req==BLE||req==BLE_LOC){if(pendingPulse){allowWifiAfterBle=true;if(resumed)performPulse();}else if(hub.blePermitted())scanBle();else bleView.setText("BLE-Freigabe fehlt");}
        if(req==CELL)cellView.setText(hub.cellularStatus());
        if(req==LAN){if(Build.VERSION.SDK_INT>=33&&hub.has(Manifest.permission.NEARBY_WIFI_DEVICES)){lanPermissionReady=true;openPendingLan();}else{pendingLanSsid=null;pendingLanNetwork=null;lanPermissionReady=false;toast("Gerätefreigabe fehlt · Geräteerkennung nicht gestartet");}}
    }
    @Override protected void onStart(){super.onStart();mapView.onStart();}
    @Override protected void onResume(){super.onResume();mapView.onResume();resumed=true;if(!demo){hub.start();if(pendingLocate&&!permissionInFlight&&hub.hasLocation())locateGps();if(blePending){blePending=false;recordBle=true;hub.scanBle();}if(pendingPulse&&!permissionInFlight&&hub.hasLocation()){if(allowWifiAfterBle||hub.blePermitted())performPulse();else if(Build.VERSION.SDK_INT>=31)startPulse();}}ui.removeCallbacks(tick);ui.post(tick);openPendingLan();}
    @Override protected void onPause(){resumed=false;scanEpoch++;wifiRecordEpoch++;recordBle=false;lastRecordedConnection=null;impulseBtn.setEnabled(true);if(wifiDialog!=null)wifiDialog.dismiss();closeLan();ui.removeCallbacks(tick);hub.stop();mapView.onPause();if(!demo){headingView.setText("Kompass: —");resetFix();onSatellites(Collections.emptyList());nearby=Collections.emptyList();bleNearby=Collections.emptyList();scanRequested=false;pulse.reset();wifiState.setText("WLAN: Messung pausiert");refreshChips();bleView.setText("BLE: Test starten");}super.onPause();}
    @Override protected void onStop(){mapView.onStop();if(!demo&&smart.active()&&autoDisconnect){smart.stop("App im Hintergrund · temporärer Vorschlag entfernt");sessionView.setText(smart.status());}super.onStop();}
    @Override public void onLowMemory(){super.onLowMemory();mapView.onLowMemory();}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);mapView.onSaveInstanceState(b);}
    @Override protected void onDestroy(){ui.removeCallbacksAndMessages(null);closeLan();hub.stop();smart.stop("App beendet");mapView.onDestroy();super.onDestroy();}
}
